package io.github.jeremywang01.applyvault;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.webkit.WebView;

import org.json.JSONObject;

import java.security.KeyStore;
import java.security.UnrecoverableKeyException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Biometric fast-unlock for the vault.
 *
 * The vault's AES key (not the master password) is wrapped by an AES key held
 * in Android Keystore. The Keystore key requires a fresh Class 3 ("strong")
 * biometric authentication for every use and is invalidated when biometrics
 * are enrolled again. Android's BiometricPrompt chooses whichever strong
 * biometric the device provides (Huawei fingerprint and, when exposed to the
 * APK, 3D structured-light face). No biometric data is read by this class;
 * Android only returns success/failure.
 */
final class BiometricUnlockManager {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "applyvault.biometric.v1";
    private static final String PREFS = "applyvault_biometric";
    private static final String PREF_CT = "ct";
    private static final String PREF_IV = "iv";
    private static final String PREF_SALT = "salt";
    private static final int MIN_KEY_BYTES = 32;
    private static final int MAX_KEY_BYTES = 32;

    private final Activity activity;
    private final WebView webView;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private CancellationSignal cancellation;
    private boolean promptActive = false;
    private boolean destroyed = false;

    BiometricUnlockManager(Activity activity, WebView webView) {
        this.activity = activity;
        this.webView = webView;
    }

    String statusJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("available", isStrongBiometricAvailable());
            o.put("enrolled", hasEnvelope());
            o.put("salt", getPrefs().getString(PREF_SALT, ""));
            return o.toString();
        } catch (Exception e) {
            return "{\"available\":false,\"enrolled\":false,\"salt\":\"\"}";
        }
    }

    void enroll(final String keyBase64, final String saltBase64) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!destroyed) enrollOnUi(keyBase64, saltBase64);
            }
        });
    }

    void unlock() {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!destroyed) unlockOnUi();
            }
        });
    }

    void disable() {
        if (destroyed) return;
        promptActive = false;
        if (cancellation != null) {
            try { cancellation.cancel(); } catch (Exception ignored) {}
            cancellation = null;
        }
        clearEnvelope();
        try { deleteKey(); } catch (Exception ignored) {}
    }

    void destroy() {
        destroyed = true;
        if (cancellation != null) {
            try { cancellation.cancel(); } catch (Exception ignored) {}
            cancellation = null;
        }
        promptActive = false;
        ui.removeCallbacksAndMessages(null);
    }

    private void enrollOnUi(String keyBase64, String saltBase64) {
        if (!isStrongBiometricAvailable()) {
            deliverError(false, true, "这台设备的系统没有提供可用的强指纹 / 3D 人脸认证");
            return;
        }
        if (promptActive) {
            deliverError(false, false, "正在等待系统验证，请先完成或取消上一次验证");
            return;
        }
        byte[] raw = null;
        try {
            if (keyBase64 == null || saltBase64 == null) throw new Exception("缺少要启用的保险箱密钥");
            raw = Base64.decode(keyBase64, Base64.DEFAULT);
            if (raw.length < MIN_KEY_BYTES || raw.length > MAX_KEY_BYTES) throw new Exception("保险箱密钥格式不对");
            // Enrollment is always a fresh binding. Deleting the old Keystore
            // key makes old wrapped material unusable (the JS side also clears
            // the old envelope before asking to enroll after a password change).
            try { deleteKey(); } catch (Exception ignored) {}
            SecretKey key = createKey();
            Cipher cipher = initEncrypt(key);
            startPrompt(true, cipher, raw, saltBase64);
            raw = null;
        } catch (Exception e) {
            if (raw != null) Arrays.fill(raw, (byte) 0);
            deliverError(false, false, "无法启用指纹 / 人脸解锁：" + safeMessage(e));
        }
    }

    private void unlockOnUi() {
        if (!isStrongBiometricAvailable()) {
            deliverError(false, true, "系统当前没有可用的强指纹 / 3D 人脸认证");
            return;
        }
        if (promptActive) {
            deliverError(false, false, "正在等待系统验证，请先完成或取消上一次验证");
            return;
        }
        if (!hasEnvelope()) {
            deliverError(false, true, "还没有启用指纹 / 人脸解锁");
            return;
        }
        byte[] iv = null, ciphertext = null;
        try {
            iv = Base64.decode(getPrefs().getString(PREF_IV, ""), Base64.DEFAULT);
            ciphertext = Base64.decode(getPrefs().getString(PREF_CT, ""), Base64.DEFAULT);
            if (iv.length < 12 || ciphertext.length < 16) throw new Exception("已保存的指纹 / 人脸凭据不完整");
            SecretKey key = loadKey();
            if (key == null) throw new Exception("key missing");
            Cipher cipher = initDecrypt(key, iv);
            startPrompt(false, cipher, ciphertext, null);
        } catch (KeyPermanentlyInvalidatedException e) {
            clearEnvelope();
            deliverError(false, false, "指纹 / 人脸信息已变更，请用主密码解锁后在保险箱里重新启用");
        } catch (Exception e) {
            if (String.valueOf(e.getMessage()).contains("invalidated")) {
                clearEnvelope();
                deliverError(false, false, "指纹 / 人脸信息已变更，请用主密码解锁后在保险箱里重新启用");
            } else {
                deliverError(false, false, "无法启动指纹 / 人脸解锁：" + safeMessage(e));
            }
        } finally {
            if (iv != null) Arrays.fill(iv, (byte) 0);
        }
    }

    private Cipher initEncrypt(SecretKey key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        return cipher;
    }

    private Cipher initDecrypt(SecretKey key, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        return cipher;
    }

    private void startPrompt(final boolean enroll, Cipher cipher, final byte[] extra, final String saltBase64) {
        try {
            BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity);
            if (enroll) {
                builder.setTitle("启用指纹 / 人脸解锁");
                builder.setSubtitle("请验证指纹或 3D 人脸");
                builder.setDescription("验证通过后，以后打开保险箱可用系统生物识别解锁，不必每次输入主密码。");
            } else {
                builder.setTitle("指纹 / 人脸解锁");
                builder.setSubtitle("验证后打开申请账号保险箱");
                builder.setDescription("只使用系统提供的强生物识别，不读取或上传你的指纹、人脸数据。");
            }
            builder.setNegativeButton("使用主密码", activity.getMainExecutor(),
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            // The callback normally fires with ERROR_NEGATIVE_BUTTON.
                            // Taking care of it here as well makes some vendor
                            // implementations behave consistently.
                            if (promptActive) {
                                promptActive = false;
                                cancellation = null;
                                deliverError(enroll, true, null);
                            }
                        }
                    });
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG);
            builder.setConfirmationRequired(false);
            cancellation = new CancellationSignal();
            promptActive = true;
            final BiometricPrompt prompt = builder.build();
            prompt.authenticate(new BiometricPrompt.CryptoObject(cipher), cancellation,
                    activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    if (!promptActive) return;
                    promptActive = false;
                    cancellation = null;
                    boolean cancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT;
                    String msg = cancelled ? null : "生物识别失败（" + errorCode + "）"
                            + (errString == null ? "" : "：" + errString);
                    deliverError(false, cancelled, msg);
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT
                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT
                            || errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS) {
                        // Leave the wrapped key intact. The next password unlock
                        // can still be followed by enabling biometrics again.
                    }
                }

                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    if (!promptActive) return;
                    promptActive = false;
                    cancellation = null;
                    Cipher unlockedCipher = result == null || result.getCryptoObject() == null
                            ? null : result.getCryptoObject().getCipher();
                    if (unlockedCipher == null) {
                        deliverError(false, false, "系统没有返回可用的验证结果，请重试");
                        return;
                    }
                    try {
                        if (enroll) {
                            byte[] ciphertext = unlockedCipher.doFinal(extra);
                            storeEnvelope(ciphertext, unlockedCipher.getIV(), saltBase64);
                            if (extra != null) Arrays.fill(extra, (byte) 0);
                            deliverSuccess(true, null);
                        } else {
                            byte[] plain = unlockedCipher.doFinal(extra);
                            boolean good = plain.length == 32;
                            String keyBase64 = good ? Base64.encodeToString(plain, Base64.NO_WRAP) : null;
                            Arrays.fill(plain, (byte) 0);
                            if (good) deliverSuccess(false, keyBase64);
                            else {
                                clearEnvelope();
                                deliverError(false, false, "指纹 / 人脸凭据无效，请用主密码解锁后重新启用");
                            }
                        }
                    } catch (Exception e) {
                        if (enroll) {
                            deliverError(false, false, "无法保存指纹 / 人脸解锁，请重试");
                        } else {
                            clearEnvelope();
                            deliverError(false, false, "指纹 / 人脸凭据已失效，请用主密码解锁后重新启用");
                        }
                    }
                }

                @Override
                public void onAuthenticationFailed() {
                    // BiometricPrompt keeps showing and allows retry. Do not
                    // notify JS yet; only error/success end the operation.
                }
            });
        } catch (Exception e) {
            promptActive = false;
            cancellation = null;
            deliverError(false, false, "无法打开系统指纹 / 人脸验证：" + safeMessage(e));
        }
    }

    private boolean isStrongBiometricAvailable() {
        if (Build.VERSION.SDK_INT < 30) return false;
        try {
            BiometricManager manager = activity.getSystemService(BiometricManager.class);
            return manager != null && manager.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Exception e) {
            return false;
        }
    }

    private SecretKey createKey() throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        }
        generator.init(builder.build());
        return generator.generateKey();
    }

    private SecretKey loadKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (!ks.containsAlias(KEY_ALIAS)) return null;
        java.security.Key key = ks.getKey(KEY_ALIAS, null);
        return key instanceof SecretKey ? (SecretKey) key : null;
    }

    private void deleteKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS);
    }

    private SharedPreferences getPrefs() {
        return activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private boolean hasEnvelope() {
        SharedPreferences p = getPrefs();
        String ct = p.getString(PREF_CT, "");
        String iv = p.getString(PREF_IV, "");
        String salt = p.getString(PREF_SALT, "");
        return !ct.isEmpty() && !iv.isEmpty() && !salt.isEmpty();
    }

    private void storeEnvelope(byte[] ciphertext, byte[] iv, String saltBase64) {
        getPrefs().edit()
                .putString(PREF_CT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                .putString(PREF_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(PREF_SALT, saltBase64 == null ? "" : saltBase64)
                .apply();
    }

    private void clearEnvelope() {
        getPrefs().edit().remove(PREF_CT).remove(PREF_IV).remove(PREF_SALT).apply();
    }

    private void deliverError(boolean enroll, boolean cancelled, String error) {
        deliverRaw(enroll, false, cancelled, null, error);
    }

    private void deliverSuccess(boolean enroll, String keyBase64) {
        deliverRaw(enroll, true, false, keyBase64, null);
    }

    private void deliverRaw(boolean enroll, boolean ok, boolean cancelled, String keyBase64, String error) {
        if (destroyed || webView == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("op", enroll ? "enroll" : "unlock");
            o.put("ok", ok);
            if (ok && keyBase64 != null) o.put("key", keyBase64);
            if (!ok && cancelled) o.put("cancelled", true);
            if (!ok && error != null) o.put("error", error);
            webView.evaluateJavascript("window.__avBiometricResult && window.__avBiometricResult("
                    + JSONObject.quote(o.toString()) + ");", null);
        } catch (Exception ignored) {
        }
    }

    private static String safeMessage(Exception e) {
        String m = e == null ? null : e.getMessage();
        if (m == null || m.isEmpty()) return "未知错误";
        return m.length() > 120 ? m.substring(0, 120) + "…" : m;
    }
}
