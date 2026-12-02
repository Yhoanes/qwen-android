package com.qw.ide.oauth;

import android.net.Uri;

import java.util.Locale;

/** Recognizes provider OAuth URLs that must open in Chrome Custom Tabs instead of WebView. */
public final class AuthUrlMatcher {

    public boolean isAuthUrl(String url) {
        if (url == null) {
            return false;
        }
        Uri uri;
        try {
            uri = Uri.parse(url);
        } catch (Exception e) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            return false;
        }
        String host = uri.getHost();
        if (host == null) {
            return false;
        }
        host = host.toLowerCase(Locale.US);
        String path = uri.getPath();
        if (path == null) {
            path = "";
        }

        // Qwen / Alibaba Cloud Model Studio / DashScope OAuth & device login flows
        if (host.equals("qwen.ai") || host.endsWith(".qwen.ai")
                || host.equals("aliyun.com") || host.endsWith(".aliyun.com")
                || host.equals("alibabacloud.com") || host.endsWith(".alibabacloud.com")
                || host.equals("tongyi.com") || host.endsWith(".tongyi.com")) {
            return path.contains("oauth") || path.contains("login") || path.contains("authorize")
                    || path.contains("auth") || path.contains("device") || path.contains("signin");
        }
        if (host.equals("accounts.google.com") || host.endsWith(".accounts.google.com")
                || host.equals("accounts.googleusercontent.com")
                || host.equals("oauth2.googleapis.com")
                || host.equals("auth.openai.com")
                || host.equals("claude.ai")
                || host.equals("console.anthropic.com")
                || host.equals("login.microsoftonline.com")) {
            return true;
        }
        if ((host.equals("google.com") || host.endsWith(".google.com"))
                && path.contains("/o/oauth2")) {
            return true;
        }
        if (host.equals("github.com") && path.startsWith("/login/")) {
            return true;
        }
        return false;
    }
}
