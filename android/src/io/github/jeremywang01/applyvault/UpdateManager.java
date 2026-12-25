package io.github.jeremywang01.applyvault;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * In-app update through the project's GitHub Releases.
 *
 * The small android-update.json asset is served from
 *   https://github.com/JeremyWang01/apply-vault/releases/latest/download/android-update.json
 * and points at an APK asset on the same repository. Android does not allow a
 * normal app to silently install an APK; after downloading and checking it we
 * hand it to the system installer, which still asks the user to confirm.
 */
final class UpdateManager {
    private static final String MANIFEST_URL =
            "https://github.com/JeremyWang01/apply-vault/releases/latest/download/android-update.json";
    private static final String RELEASES_URL =
            "https://github.com/JeremyWang01/apply-vault/releases/latest";
    private static final String PREFS = "applyvault_ota";
    private static final String PREF_LAST_CHECK = "last_check_ms";
    private static final long AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;
    private static final long MAX_MANIFEST_BYTES = 64L * 1024L;
    private static final long MAX_APK_BYTES = 64L * 1024L * 1024L;
    private static final int REQ_INSTALL_PERMISSION = 11001;

    static final String APK_NAME = "update.apk";
    static final String OTA_AUTHORITY_SUFFIX = ".ota";

    private final Activity activity;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final long currentVersionCode;
    private final String currentVersionName;

    private volatile boolean destroyed = false;
    private volatile boolean cancelRequested = false;
    private boolean checking = false;
    private boolean downloading = false;
    private AlertDialog progressDialog;
    private AlertDialog updateDialog;
    private UpdateInfo pendingUpdate;
    private volatile File pendingApk;

    UpdateManager(Activity activity) {
        this.activity = activity;
        PackageInfo info = null;
        try {
            info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        currentVersionCode = info == null ? 0 : versionCodeOf(info);
        currentVersionName = info == null || info.versionName == null ? "" : info.versionName;
    }

    static File updateFile(Context context) {
        return new File(new File(context.getCacheDir(), "ota"), APK_NAME);
    }

    void scheduleAutoCheck() {
        try {
            long last = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong(PREF_LAST_CHECK, 0L);
            if (System.currentTimeMillis() - last < AUTO_CHECK_INTERVAL_MS) return;
        } catch (Exception ignored) {
        }
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!destroyed) check(false);
            }
        }, 2200L);
    }

    void checkNow() {
        check(true);
    }

    private void check(final boolean manual) {
        if (destroyed) return;
        if (checking || downloading) {
            if (manual) toast("正在检查或下载更新，请稍候…");
            return;
        }
        if (updateDialog != null && updateDialog.isShowing()) {
            if (manual) toast("已经显示更新信息");
            return;
        }
        checking = true;
        if (manual) toast("正在检查更新…");
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] raw = httpBytes(MANIFEST_URL, MAX_MANIFEST_BYTES);
                    final UpdateInfo update = parseManifest(new JSONObject(
                            new String(raw, StandardCharsets.UTF_8)));
                    markChecked();
                    if (update.versionCode > currentVersionCode) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                checking = false;
                                if (!destroyed) showUpdate(update);
                            }
                        });
                    } else {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                checking = false;
                                if (!destroyed && manual) showLatest();
                            }
                        });
                    }
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            checking = false;
                            if (!destroyed && manual) showCheckError(e);
                        }
                    });
                }
            }
        }, "ota-check");
        t.start();
    }

    private void markChecked() {
        try {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putLong(PREF_LAST_CHECK, System.currentTimeMillis()).apply();
        } catch (Exception ignored) {
        }
    }

    private void showLatest() {
        new AlertDialog.Builder(activity)
                .setTitle("已是最新版本")
                .setMessage("当前版本 " + currentVersionName + "（versionCode " + currentVersionCode + "）。\n\n"
                        + "已连接 GitHub Releases 检查。")
                .setPositiveButton("好", null)
                .show();
    }

    private void showCheckError(Exception error) {
        String detail = error == null ? "" : error.getMessage();
        if (detail == null) detail = "";
        if (detail.length() > 160) detail = detail.substring(0, 160) + "…";
        new AlertDialog.Builder(activity)
                .setTitle("暂时无法检查更新")
                .setMessage("无法读取 GitHub 上的更新信息，请检查网络后重试。"
                        + (detail.isEmpty() ? "" : "\n\n" + detail))
                .setPositiveButton("重试", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        checkNow();
                    }
                })
                .setNeutralButton("查看 GitHub", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openReleases();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showUpdate(final UpdateInfo u) {
        if (updateDialog != null && updateDialog.isShowing()) return;
        StringBuilder message = new StringBuilder();
        message.append("当前版本 ").append(currentVersionName).append("（").append(currentVersionCode).append("）")
                .append("\n新版本 ").append(u.versionName).append("（").append(u.versionCode).append("）\n\n");
        if (!u.notes.isEmpty()) {
            message.append("更新内容：\n").append(u.notes).append("\n\n");
        }
        message.append("安装包约 ").append(formatSize(u.size)).append("。下载后会校验 SHA-256 与开发者签名，再交给系统安装器确认；不会静默安装。");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("发现新版本 " + u.versionName)
                .setMessage(message.toString())
                .setPositiveButton("下载并安装", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startDownload(u);
                    }
                })
                .setNeutralButton("查看 GitHub", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openReleases();
                    }
                })
                .setNegativeButton("稍后", null)
                .create();
        updateDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (updateDialog == d) updateDialog = null;
            }
        });
        dialog.show();
    }

    private void startDownload(final UpdateInfo u) {
        if (downloading) return;
        downloading = true;
        cancelRequested = false;
        pendingUpdate = u;
        pendingApk = null;
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("正在下载更新")
                .setMessage("正在连接 GitHub…")
                .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        cancelRequested = true;
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        cancelRequested = true;
                    }
                })
                .create();
        progressDialog = dialog;
        dialog.show();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                downloadInBackground(u);
            }
        }, "ota-download");
        t.start();
    }

    private void downloadInBackground(final UpdateInfo u) {
        File dir = updateFile(activity).getParentFile();
        File part = new File(dir, APK_NAME + ".part");
        boolean success = false;
        boolean cancelled = false;
        boolean badPackage = false;
        String error = "";
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建更新缓存目录");
            part.delete();
            HttpURLConnection conn = openHttps(u.apkUrl);
            long total = u.size;
            long contentLength = conn.getContentLengthLong();
            if (contentLength > 0 && contentLength != total) {
                conn.disconnect();
                throw new IOException("更新包大小与清单不一致");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long done = 0;
            long lastPercent = -1;
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (destroyed || cancelRequested || Thread.currentThread().isInterrupted()) {
                        cancelled = true;
                        break;
                    }
                    out.write(buf, 0, n);
                    digest.update(buf, 0, n);
                    done += n;
                    if (done > MAX_APK_BYTES) throw new IOException("更新包过大");
                    long percent = total > 0 ? Math.min(100, done * 100 / total) : -1;
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        final String message = percent >= 0
                                ? "正在下载更新… " + percent + "%"
                                : "正在下载更新… " + (done / 1024) + " KB";
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed && progressDialog != null) progressDialog.setMessage(message);
                            }
                        });
                    }
                }
            } finally {
                conn.disconnect();
            }
            if (cancelled) throw new Cancelled();
            if (done != total) throw new IOException("更新包没有下载完整");
            String actual = hex(digest.digest());
            if (!constantTimeEquals(actual, u.sha256)) {
                badPackage = true;
                throw new IOException("SHA-256 校验失败");
            }
            if (!isOurSignedPackage(part, u)) {
                badPackage = true;
                throw new IOException("更新包签名或版本与清单不一致");
            }
            File target = updateFile(activity);
            if (target.exists() && !target.delete()) throw new IOException("无法替换旧更新包");
            if (!part.renameTo(target)) throw new IOException("无法保存更新包");
            pendingApk = target;
            success = true;
        } catch (Cancelled c) {
            cancelled = true;
        } catch (Exception e) {
            error = e.getMessage() == null ? "" : e.getMessage();
        }
        if (!success) {
            try { part.delete(); } catch (Exception ignored) {}
        }
        final boolean fSuccess = success;
        final boolean fCancelled = cancelled;
        final boolean fBadPackage = badPackage;
        final String fError = error;
        ui.post(new Runnable() {
            @Override
            public void run() {
                downloading = false;
                if (progressDialog != null) {
                    try { progressDialog.dismiss(); } catch (Exception ignored) {}
                    progressDialog = null;
                }
                if (destroyed || fCancelled) return;
                if (fSuccess) {
                    toast("下载完成，正在打开系统安装器…");
                    requestInstall();
                } else if (fBadPackage) {
                    showBadPackage(fError);
                } else {
                    showDownloadError(fError, u);
                }
            }
        });
    }

    private void showDownloadError(String error, final UpdateInfo update) {
        new AlertDialog.Builder(activity)
                .setTitle("更新下载失败")
                .setMessage("请检查网络后重试。" + (error.isEmpty() ? "" : "\n\n" + error))
                .setPositiveButton("重试", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startDownload(update);
                    }
                })
                .setNeutralButton("查看 GitHub", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openReleases();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showBadPackage(String error) {
        new AlertDialog.Builder(activity)
                .setTitle("更新包未通过校验")
                .setMessage("没有安装任何内容。可能是下载损坏，也可能更新包不是由原签名密钥签发的。"
                        + (error.isEmpty() ? "" : "\n\n" + error)
                        + "\n\n可到 GitHub Releases 手动下载同名 APK。")
                .setPositiveButton("查看 GitHub", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openReleases();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void requestInstall() {
        if (pendingApk == null || !pendingApk.isFile()) {
            toast("更新包不见了，请重新检查更新");
            return;
        }
        try {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(activity)
                        .setTitle("允许安装这个更新")
                        .setMessage("Android 需要你允许本应用安装未知来源的应用，才能更新自己。\n\n点击「去设置」→ 打开「允许此来源的应用」→ 返回后会自动继续。")
                        .setPositiveButton("去设置", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                openInstallPermission();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return;
            }
        } catch (Exception ignored) {
            showInstallError();
            return;
        }
        launchInstaller();
    }

    private void openInstallPermission() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName()));
            activity.startActivityForResult(intent, REQ_INSTALL_PERMISSION);
        } catch (Exception e) {
            toast("无法打开安装权限设置，请到系统设置中手动允许");
        }
    }

    boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_INSTALL_PERMISSION) return false;
        if (pendingApk != null && pendingApk.isFile()) {
            try {
                if (activity.getPackageManager().canRequestPackageInstalls()) {
                    launchInstaller();
                } else {
                    toast("还没有允许安装未知应用，更新未安装");
                }
            } catch (Exception e) {
                showInstallError();
            }
        }
        return true;
    }

    private void launchInstaller() {
        if (pendingApk == null || !pendingApk.isFile()) return;
        Uri uri = UpdateFileProvider.uriFor(activity);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("Apply Vault update", uri));
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            showInstallError();
        }
    }

    private void showInstallError() {
        new AlertDialog.Builder(activity)
                .setTitle("无法打开系统安装器")
                .setMessage("更新包已经下载好。可以到 GitHub Releases 手动下载安装。")
                .setPositiveButton("查看 GitHub", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openReleases();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openReleases() {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)));
        } catch (Exception e) {
            toast("无法打开 GitHub Releases");
        }
    }

    private boolean isOurSignedPackage(File apk, UpdateInfo expected) {
        try {
            PackageManager pm = activity.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES
                    : PackageManager.GET_SIGNATURES;
            PackageInfo archive = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (archive == null || !activity.getPackageName().equals(archive.packageName)) return false;
            if (versionCodeOf(archive) != expected.versionCode) return false;
            PackageInfo self = pm.getPackageInfo(activity.getPackageName(), flags);
            List<String> a = certFingerprints(archive);
            List<String> b = certFingerprints(self);
            if (a.isEmpty() || b.isEmpty() || a.size() != b.size()) return false;
            Collections.sort(a);
            Collections.sort(b);
            return a.equals(b);
        } catch (Exception e) {
            return false;
        }
    }

    private static List<String> certFingerprints(PackageInfo info) {
        List<String> out = new ArrayList<>();
        try {
            Signature[] sigs = null;
            if (Build.VERSION.SDK_INT >= 28) {
                SigningInfo si = info.signingInfo;
                if (si != null) sigs = si.getApkContentsSigners();
            }
            if (sigs == null || sigs.length == 0) sigs = info.signatures;
            if (sigs == null) return out;
            for (Signature sig : sigs) {
                if (sig == null) continue;
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                out.add(hex(md.digest(sig.toByteArray())));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static long versionCodeOf(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) return info.getLongVersionCode();
        return info.versionCode;
    }

    private static UpdateInfo parseManifest(JSONObject o) throws Exception {
        UpdateInfo u = new UpdateInfo();
        u.versionCode = o.getLong("versionCode");
        u.versionName = o.optString("versionName", "").trim();
        u.apkUrl = o.optString("apkUrl", "").trim();
        u.sha256 = o.optString("sha256", "").trim().toLowerCase(Locale.US);
        u.size = o.optLong("size", -1);
        if (u.versionCode < 1) throw new IOException("更新清单 versionCode 无效");
        if (u.versionName.isEmpty() || u.versionName.length() > 40) throw new IOException("更新清单版本名无效");
        if (u.apkUrl.isEmpty() || u.apkUrl.length() > 1000) throw new IOException("更新清单 apkUrl 无效");
        if (!u.apkUrl.startsWith("https://") || !u.apkUrl.toLowerCase(Locale.US).endsWith(".apk")) {
            throw new IOException("更新清单必须使用 HTTPS APK 地址");
        }
        if (!u.sha256.matches("[0-9a-f]{64}")) throw new IOException("更新清单 sha256 无效");
        if (u.size < 1024 || u.size > MAX_APK_BYTES) throw new IOException("更新清单 size 无效");
        StringBuilder notes = new StringBuilder();
        JSONArray arr = o.optJSONArray("notes");
        if (arr != null) {
            for (int i = 0; i < arr.length() && i < 20; i++) {
                String line = arr.optString(i, "").trim();
                if (line.isEmpty()) continue;
                if (notes.length() > 0) notes.append("\n");
                notes.append("• ").append(line);
            }
        } else {
            String line = o.optString("notes", "").trim();
            if (!line.isEmpty()) notes.append("• ").append(line);
        }
        if (notes.length() > 2400) notes.setLength(2400);
        u.notes = notes.toString();
        return u;
    }

    private byte[] httpBytes(String url, long maxBytes) throws Exception {
        HttpURLConnection conn = openHttps(url);
        try {
            long len = conn.getContentLengthLong();
            if (len > maxBytes) throw new IOException("更新清单过大");
            try (InputStream in = conn.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                long total = 0;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > maxBytes) throw new IOException("更新清单过大");
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            conn.disconnect();
        }
    }

    private HttpURLConnection openHttps(String text) throws IOException {
        URL url = new URL(text);
        for (int hop = 0; hop < 6; hop++) {
            if (!"https".equalsIgnoreCase(url.getProtocol())) throw new IOException("只允许 HTTPS 更新地址");
            if (url.getUserInfo() != null) throw new IOException("更新地址不允许包含用户信息");
            if (!isUpdateHost(url.getHost())) throw new IOException("更新地址不是 GitHub");
            if (url.getPort() != -1 && url.getPort() != 443) throw new IOException("更新地址端口无效");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream, */*");
            conn.setRequestProperty("User-Agent", "ApplyVault-Android/" + currentVersionName + " OTA");
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) throw new IOException("重定向地址为空");
                url = new URL(url, location);
                continue;
            }
            if (code != 200) {
                conn.disconnect();
                throw new IOException("GitHub 返回 HTTP " + code);
            }
            return conn;
        }
        throw new IOException("重定向次数过多");
    }

    private static boolean isUpdateHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.US);
        return h.equals("github.com") || h.endsWith(".github.com")
                || h.equals("github.io") || h.endsWith(".github.io")
                || h.endsWith(".githubusercontent.com");
    }

    private static String formatSize(long bytes) {
        if (bytes >= 1024L * 1024L) return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        return ((bytes + 1023L) / 1024L) + " KB";
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) s.append(String.format(Locale.US, "%02x", b & 0xff));
        return s.toString();
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private void toast(String text) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
    }

    void destroy() {
        destroyed = true;
        cancelRequested = true;
        ui.removeCallbacksAndMessages(null);
        if (progressDialog != null) {
            try { progressDialog.dismiss(); } catch (Exception ignored) {}
            progressDialog = null;
        }
        if (updateDialog != null) {
            try { updateDialog.dismiss(); } catch (Exception ignored) {}
            updateDialog = null;
        }
    }

    private static final class UpdateInfo {
        long versionCode;
        String versionName = "";
        String apkUrl = "";
        String sha256 = "";
        long size;
        String notes = "";
    }

    private static final class Cancelled extends Exception {
    }
}
