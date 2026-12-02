package com.qw.ide.oauth;

import com.qw.ide.BuildConfig;

/** OAuth/Custom-Tab constants for Qwen Code Android (no androidx.browser dependency). */
public final class OAuthConstants {

    public static final String TAG = "OAuthManager";

    public static final String CHROME_PACKAGE = "com.android.chrome";

    public static final String EXTRA_SESSION = "android.support.customtabs.extra.SESSION";
    public static final String EXTRA_TOOLBAR_COLOR =
            "android.support.customtabs.extra.TOOLBAR_COLOR";
    public static final String EXTRA_APP_ID = "com.android.browser.application_id";
    public static final int TOOLBAR_COLOR_DARK = 0xFF0D0D0D;

    public static final String CALLBACK_SCHEME = BuildConfig.OAUTH_SCHEME;
    public static final String CALLBACK_HOST = "oauth-success";
    public static final String CALLBACK_HOST_COMPAT = "auth-success";

    /** Qwen Code persists OAuth credentials in <filesDir>/.qwen/oauth_creds.json. */
    public static final String TOKEN_DIR = ".qwen";
    public static final String TOKEN_NAME = "oauth_creds.json";

    private OAuthConstants() {
    }
}
