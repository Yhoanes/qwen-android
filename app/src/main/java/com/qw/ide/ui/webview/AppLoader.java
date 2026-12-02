package com.qw.ide.ui.webview;

import android.content.Context;
import android.os.Build;
import android.util.Log;
import android.webkit.CookieManager;
import android.webkit.WebView;

import com.qw.ide.bridge.AndroidBridge;
import com.qw.ide.core.CoreRuntimeState;
import com.qw.ide.runtime.RuntimePaths;
import com.qw.ide.theme.ThemeManager;

import java.io.File;
import java.net.URLEncoder;

/**
 * Loads the authenticated local Qwen Code Web Shell (`http://127.0.0.1:<port>/#token=<token>`),
 * using Qwen Code's official URL-fragment bearer token handoff (never sent over HTTP headers or logs).
 */
public final class AppLoader {

    private static final String TAG = "WebViewHost";

    private AppLoader() {
    }

    public static void load(Context context, WebView webView, ThemeManager theme,
                            AndroidBridge bridge) {
        int port = bridge.getEnginePort();
        if (theme != null) {
            theme.applyToWebView(webView);
        }

        String origin = "http://127.0.0.1:" + port;
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                cm.setAcceptThirdPartyCookies(webView, false);
            }
        } catch (Exception e) {
            Log.w(TAG, "cookie setup warning: " + e.getMessage());
        }

        String resolvedTheme = (theme != null) ? theme.getTheme() : "dark";
        if (!"light".equals(resolvedTheme)) {
            resolvedTheme = "dark";
        }

        String token = CoreRuntimeState.sessionToken;
        if (token == null || token.isEmpty()) {
            token = bridge.getInternalCsrfToken();
        }
        LocalAssetServer.setHostThemeHint(resolvedTheme);
        LocalAssetServer.setDaemonTokenHint(token);
        bridge.setCoreOriginActive(true);
        try {
            File defaultWs = new RuntimePaths(context).getDefaultWorkspaceDir();
            if (defaultWs != null && !defaultWs.isDirectory()) {
                defaultWs.mkdirs();
            }
        } catch (Exception e) {
            Log.w(TAG, "default workspace mkdirs warning: " + e.getMessage());
        }

        String targetUrl = origin + "/";
        if (token != null && !token.isEmpty()) {
            try {
                targetUrl = origin + "/#token=" + URLEncoder.encode(token, "UTF-8");
            } catch (Exception ignored) {
                targetUrl = origin + "/#token=" + token;
            }
        }
        webView.loadUrl(targetUrl);
    }
}
