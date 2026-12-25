package io.github.jeremywang01.applyvault;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BrowserActivity extends Activity {
    private static final String EXTRA_ID = "school_id";
    private static final String EXTRA_URL = "school_url";
    private static final String EXTRA_LABEL = "school_label";
    private static final String EXTRA_USERNAME = "cred_username";
    private static final String EXTRA_EMAIL = "cred_email";
    private static final String EXTRA_PASSWORD = "cred_password";
    private static final String EXTRA_EXTRA = "cred_extra";
    private static final String EXTRA_ANSWERS = "cred_answers";
    private static final String EXTRA_AUTOFILL = "autofill";
    private static final String EXTRA_UNLOCKED = "unlocked";
    private static final String EXTRA_ALLOWED_DOMAINS = "allowed_domains";

    private static final int COLOR_NORMAL = 0xFF475569;
    private static final int COLOR_OK = 0xFF047857;
    private static final int COLOR_WARN = 0xFF9A3412;
    private static final int COLOR_ERROR = 0xFFB91C1C;

    private WebView webView;
    private TextView titleView;
    private TextView urlView;
    private TextView statusView;
    private TextView retryView;

    private String schoolId = "";
    private String startUrl = "";
    private String label = "";
    private String username = "";
    private String email = "";
    private String password = "";
    private String extra = "";
    private String answersJson = "[]";
    private boolean unlocked = false;
    private boolean autoFillWanted = false;
    private boolean pilot = false;
    private boolean autoFillSession = false;
    private String fillScript;
    private int navGeneration = 0;
    private int fillSequence = 0;
    private String fillToken = "";
    private final List<String> allowedDomains = new ArrayList<>();

    public static Intent createIntent(Context context, String id, String url, String label,
                                      String username, String email, String password, String extra,
                                      String answersJson, boolean autoFill, boolean unlocked,
                                      String allowedDomains) {
        Intent intent = new Intent(context, BrowserActivity.class);
        intent.putExtra(EXTRA_ID, id);
        intent.putExtra(EXTRA_URL, url);
        intent.putExtra(EXTRA_LABEL, label);
        intent.putExtra(EXTRA_USERNAME, username);
        intent.putExtra(EXTRA_EMAIL, email);
        intent.putExtra(EXTRA_PASSWORD, password);
        intent.putExtra(EXTRA_EXTRA, extra);
        intent.putExtra(EXTRA_ANSWERS, answersJson);
        intent.putExtra(EXTRA_AUTOFILL, autoFill);
        intent.putExtra(EXTRA_UNLOCKED, unlocked);
        intent.putExtra(EXTRA_ALLOWED_DOMAINS, allowedDomains);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        schoolId = safe(in.getStringExtra(EXTRA_ID));
        startUrl = safe(in.getStringExtra(EXTRA_URL));
        label = safe(in.getStringExtra(EXTRA_LABEL));
        username = safe(in.getStringExtra(EXTRA_USERNAME));
        email = safe(in.getStringExtra(EXTRA_EMAIL));
        password = safe(in.getStringExtra(EXTRA_PASSWORD));
        extra = safe(in.getStringExtra(EXTRA_EXTRA));
        answersJson = safe(in.getStringExtra(EXTRA_ANSWERS));
        if (answersJson.isEmpty()) answersJson = "[]";
        autoFillWanted = in.getBooleanExtra(EXTRA_AUTOFILL, false);
        unlocked = in.getBooleanExtra(EXTRA_UNLOCKED, false);
        String domainsCsv = safe(in.getStringExtra(EXTRA_ALLOWED_DOMAINS));
        if (!domainsCsv.isEmpty()) {
            for (String d : domainsCsv.split(",")) {
                String v = d.trim().toLowerCase(Locale.US);
                if (!v.isEmpty()) allowedDomains.add(v);
            }
        }
        pilot = !allowedDomains.isEmpty();
        autoFillSession = autoFillWanted && pilot;

        if (!(startUrl.startsWith("https://") || startUrl.startsWith("http://"))) {
            Toast.makeText(this, "无效的登录地址", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        buildUi();
        configureWebView();
        showInitialStatus();
        urlView.setText(displayUrl(startUrl));
        webView.loadUrl(startUrl);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF3F5F9);
        root.setFitsSystemWindows(true);

        LinearLayout topbar = new LinearLayout(this);
        topbar.setOrientation(LinearLayout.HORIZONTAL);
        topbar.setGravity(Gravity.CENTER_VERTICAL);
        topbar.setBackgroundColor(0xFF0B1B36);
        topbar.setPadding(dp(3), dp(3), dp(3), dp(3));

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(Color.WHITE);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        topbar.addView(back, new LinearLayout.LayoutParams(dp(42), dp(44)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(2), 0, dp(4), 0);

        titleView = new TextView(this);
        titleView.setText(label.isEmpty() ? "内置浏览器" : label);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(titleView);

        urlView = new TextView(this);
        urlView.setTextColor(0xFFB6C4DB);
        urlView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        urlView.setSingleLine(true);
        urlView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        titles.addView(urlView);

        topbar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView external = new TextView(this);
        external.setText("↗");
        external.setTextColor(Color.WHITE);
        external.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        external.setGravity(Gravity.CENTER);
        external.setContentDescription("用系统浏览器打开");
        external.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String current = webView == null ? null : webView.getUrl();
                if (current == null || current.isEmpty()) current = startUrl;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(current)));
                } catch (Exception e) {
                    Toast.makeText(BrowserActivity.this, "没有可用的系统浏览器", Toast.LENGTH_SHORT).show();
                }
            }
        });
        topbar.addView(external, new LinearLayout.LayoutParams(dp(42), dp(44)));

        root.addView(topbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setBackgroundColor(0xFFEEF3FB);
        statusRow.setPadding(dp(12), dp(6), dp(6), dp(6));

        statusView = new TextView(this);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setTextColor(COLOR_NORMAL);
        statusView.setLineSpacing(0, 1.2f);
        statusRow.addView(statusView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        retryView = new TextView(this);
        retryView.setText("重填");
        retryView.setTextColor(0xFF1D4ED8);
        retryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        retryView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        retryView.setPadding(dp(10), dp(6), dp(6), dp(6));
        retryView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!unlocked) {
                    setStatus("保险箱已锁定：请返回解锁后再打开。", COLOR_WARN);
                    return;
                }
                if (!pilot) return;
                if (webView == null || !isAllowedHost(webView.getUrl())) {
                    setStatus("当前域名不在自动填白名单，未填入账号。可用右上角 ↗ 去系统浏览器。", COLOR_WARN);
                    return;
                }
                autoFillSession = true;
                startFill(navGeneration);
            }
        });
        statusRow.addView(retryView);

        root.addView(statusRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        webView.setBackgroundColor(0xFFF3F5F9);
        root.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        retryView.setVisibility(pilot && unlocked ? View.VISIBLE : View.GONE);
    }

    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));

        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new BrowserBridge(), "AndroidBrowser");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (url != null) urlView.setText(displayUrl(url));
                // The old document can still run timers while the new page is
                // loading. Invalidate its report token immediately and give
                // the new document several chances to initialize. Waiting
                // only for onPageFinished loses pages (CityU, PolyU) whose
                // load event never completes.
                navGeneration++;
                fillToken = "";
                if (autoFillSession && pilot && isAllowedHost(url)) {
                    scheduleFill(url, navGeneration, 250);
                    scheduleFill(url, navGeneration, 1100);
                    scheduleFill(url, navGeneration, 2800);
                    scheduleFill(url, navGeneration, 6500);
                }
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                if (autoFillSession && pilot && isAllowedHost(url)) {
                    scheduleFill(url, navGeneration, 60);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null) urlView.setText(displayUrl(url));
                if (autoFillSession && pilot) {
                    if (isAllowedHost(url)) {
                        scheduleFill(url, navGeneration, 60);
                    } else {
                        setStatus("当前域名不在自动填白名单，未填入账号。如果页面跳回学校域名会再尝试；也可用右上角 ↗ 去系统浏览器。", COLOR_WARN);
                    }
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("https".equals(scheme) || "http".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception e) {
                    Toast.makeText(BrowserActivity.this, "无法打开这个链接", Toast.LENGTH_SHORT).show();
                }
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                Uri uri = Uri.parse(url);
                String scheme = uri.getScheme();
                if ("https".equals(scheme) || "http".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception e) {
                    Toast.makeText(BrowserActivity.this, "无法打开这个链接", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
                showJsDialog(message, result, false);
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
                showJsDialog(message, result, true);
                return true;
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                return true;
            }
        });
    }

    private void showJsDialog(String message, final JsResult result, boolean confirm) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        result.confirm();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        result.cancel();
                    }
                });
        if (confirm) {
            builder.setNegativeButton("取消", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    result.cancel();
                }
            });
        }
        builder.show();
    }

    private void showInitialStatus() {
        if (!unlocked) {
            setStatus("保险箱未解锁：本次不会自动填。请返回解锁后再点「打开登录」。", COLOR_WARN);
        } else if (!pilot) {
            setStatus("这所学校没有配置可自动填写的登录域名。可以浏览登录页，或点右上角 ↗ 用系统浏览器。", COLOR_NORMAL);
        } else if (!autoFillWanted) {
            setStatus("还没有保存邮箱 / 密码：本次不会自动填。请返回填写后再试。", COLOR_WARN);
        } else if (!isAllowedHost(startUrl)) {
            setStatus("当前域名不在自动填白名单（只对 " + allowedHostLabel() + " 生效）。", COLOR_WARN);
        } else {
            setStatus("自动填：会通用识别登录框并填入已保存的邮箱/用户名和密码（不会自动提交）。如果这是入口页，请点页内的 Sign in / Login，出现登录表单后会自动填。", COLOR_NORMAL);
        }
    }

    private void setStatus(String text, int color) {
        if (statusView == null) return;
        statusView.setText(text);
        statusView.setTextColor(color);
    }

    private void scheduleFill(final String expectedUrl, final int generation, final long delayMs) {
        if (webView == null) return;
        webView.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (webView == null || generation != navGeneration || !autoFillSession || !pilot) return;
                String current = webView.getUrl();
                if (current == null || !isAllowedHost(current) || !isAllowedHost(expectedUrl)) return;
                startFill(generation);
            }
        }, delayMs);
    }

    private void startFill(int generation) {
        if (webView == null) return;
        String current = webView.getUrl();
        if (!autoFillWanted || !pilot || !isAllowedHost(current)) {
            setStatus("当前域名不在自动填白名单，未填入账号。", COLOR_WARN);
            return;
        }
        try {
            if (fillScript == null) fillScript = readAsset("autofill.js");

            JSONObject payload = new JSONObject();
            payload.put("schoolId", schoolId);
            payload.put("username", username);
            payload.put("email", email);
            payload.put("password", password);
            payload.put("extra", extra);
            fillToken = schoolId + ":" + generation + ":" + (++fillSequence);
            payload.put("token", fillToken);
            try { payload.put("answers", new JSONArray(answersJson)); }
            catch (Exception e) { payload.put("answers", new JSONArray()); }
            JSONArray domains = new JSONArray();
            for (String d : allowedDomains) domains.put(d);
            payload.put("domains", domains);

            String quoted = JSONObject.quote(payload.toString());
            webView.evaluateJavascript(fillScript + "\n;window.__applyVaultFill(" + quoted + ");", null);
            setStatus("正在查找登录框并填入…", COLOR_NORMAL);
        } catch (Exception e) {
            autoFillSession = false;
            setStatus("自动填出错，请手动填写或点 ↗ 用系统浏览器。", COLOR_ERROR);
        }
    }

    private String readAsset(String name) throws Exception {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private String allowedHostLabel() {
        if (allowedDomains.isEmpty()) return "未配置";
        return TextUtils.join(" / ", allowedDomains);
    }

    private boolean isAllowedHost(String url) {
        if (url == null) return false;
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equals(uri.getScheme())) return false;
            String host = uri.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.US);
            for (String domain : allowedDomains) {
                if (host.equals(domain) || host.endsWith("." + domain)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static String displayUrl(String url) {
        if (url == null) return "";
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost() == null ? url : u.getHost();
            String path = u.getPath() == null ? "" : u.getPath();
            return host + path;
        } catch (Exception e) {
            return url;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class BrowserBridge {
        @JavascriptInterface
        public void reportFill(final String state, final String detail, final String token) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    // A page can still have timers from the previous document.
                    // Ignore reports that do not belong to the current injection.
                    if (!autoFillSession) return;
                    if (token == null || !token.equals(fillToken)) return;
                    if ("ok".equals(state)) {
                        autoFillSession = false;
                        String d = TextUtils.isEmpty(detail) ? "邮箱和密码" : detail;
                        setStatus("✅ 已自动填入：" + d + "。请检查后手动点登录 — 本应用不会自动提交。", COLOR_OK);
                    } else if ("step".equals(state)) {
                        setStatus("已自动填入：" + safe(detail) + "。请点页面上的「下一步 / 继续」；出现密码框后会自动继续。", COLOR_NORMAL);
                    } else if ("partial".equals(state)) {
                        setStatus("自动填没有完成：" + safe(detail) + "。请检查或在保险箱补充后点「重填」。", COLOR_WARN);
                    } else if ("blocked".equals(state)) {
                        setStatus("自动填已暂停：" + safe(detail) + "。请手动处理或点「重填」；不会自动提交。", COLOR_WARN);
                    } else if ("opening".equals(state)) {
                        String d = safe(detail);
                        if (d.length() > 42) d = d.substring(0, 42) + "…";
                        setStatus("已发现登录入口「" + d + "」，正在前往并识别表单…", COLOR_NORMAL);
                    } else if ("loading".equals(state)) {
                        setStatus("页面还在加载，暂时看不到登录框；加载完成后会继续识别。也可以点页面上的 Sign in / Login，或稍后点「重填」。", COLOR_NORMAL);
                    } else if ("notfound".equals(state)) {
                        setStatus("页面已加载，但这一页没有可识别的登录框。如果这是入口/说明页，请点页内的 Sign in / Login / My Status；出现登录表单后仍会自动识别。也可以点「重填」或右上角 ↗。", COLOR_WARN);
                    }
                }
            });
        }
    }
}
