package com.qw.ide.ui.splash;

import android.webkit.WebView;

/**
 * Renders the official Qwen Code animated geometric emblem + subtle three-dot loader
 * while CoreInstaller / Qwen Host starts up.
 */
public final class SplashLoadingHtml {

    private static final String QWEN_LOGO_SVG =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"54\" height=\"54\" fill=\"none\" viewBox=\"17.5 27.7 135.6 135.6\">"
            + "<path fill=\"#082DFF\" d=\"M130.06,43.66h-33.37c0-1.42-.37-2.84-1.1-4.11l-4.47-7.74c-1.47-2.54-4.18-4.11-7.12-4.11h-8.93c-2.94,0-5.65,1.57-7.12,4.11l-13.68,23.69c-1.47,2.54-1.47,5.67,0,8.22l4.47,7.74c1.47,2.54,4.18,4.11,7.12,4.11h64.19c2.94,0,5.65-1.57,7.12-4.11l4.47-7.74c1.47-2.54,1.47-5.67,0-8.22l-4.47-7.74c-1.47-2.54-4.18-4.11-7.12-4.11Z\">"
            + "<animate attributeName=\"opacity\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.38;1\"/>"
            + "</path>"
            + "<path fill=\"#082DFF\" d=\"M19.75,83.66l16.68,28.9c-1.23.71-2.27,1.74-3.01,3.01l-4.47,7.74c-1.47,2.54-1.47,5.67,0,8.22l4.47,7.74c1.47,2.54,4.18,4.11,7.12,4.11h27.35c2.94,0,5.65-1.57,7.12-4.11l4.47-7.74c1.47-2.54,1.47-5.67,0-8.22l-32.1-55.59c-1.47-2.54-4.18-4.11-7.12-4.11h-8.93c-2.94,0-5.65,1.57-7.12,4.11l-4.47,7.74c-1.47,2.54-1.47,5.67,0,8.22Z\">"
            + "<animate attributeName=\"opacity\" begin=\"0.5s\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.38;1\"/>"
            + "</path>"
            + "<path fill=\"#082DFF\" d=\"M109.55,159.19l16.68-28.9c1.23.71,2.64,1.1,4.11,1.1h8.93c2.94,0,5.65-1.57,7.12-4.11l4.47-7.74c1.47-2.54,1.47-5.67,0-8.22l-13.68-23.69c-1.47-2.54-4.18-4.11-7.12-4.11h-8.93c-2.94,0-5.65,1.57-7.12,4.11l-32.1,55.59c-1.47,2.54-1.47,5.67,0,8.22l4.47,7.74c1.47,2.54,4.18,4.11,7.12,4.11h8.93c2.94,0,5.65-1.57,7.12-4.11Z\">"
            + "<animate attributeName=\"opacity\" begin=\"1.0s\" dur=\"1.5s\" repeatCount=\"indefinite\" values=\"1;0.38;1\"/>"
            + "</path>"
            + "</svg>";

    private SplashLoadingHtml() {
    }

    public static String getLoadingHtml(String foregroundColor, String backgroundColor) {
        return "<!DOCTYPE html>\n"
                + "<html>\n"
                + "<head>\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "<style>\n"
                + "  :root { --bg: " + backgroundColor + "; --fg: " + foregroundColor + "; }\n"
                + "  html, body {\n"
                + "    margin: 0; padding: 0; height: 100%; width: 100%;\n"
                + "    background: var(--bg); color: var(--fg);\n"
                + "    display: flex; flex-direction: column; gap: 20px;\n"
                + "    align-items: center; justify-content: center;\n"
                + "    overflow: hidden; -webkit-user-select: none;\n"
                + "  }\n"
                + "  .qw-shell {\n"
                + "    width: 92px; height: 92px; border-radius: 24px;\n"
                + "    background: linear-gradient(180deg, #0a0b12 0%, #141726 100%);\n"
                + "    border: 1px solid rgba(255,255,255,0.12);\n"
                + "    box-shadow: 0 18px 32px rgba(8,45,255,0.18), 0 8px 20px rgba(0,0,0,0.35);\n"
                + "    display: flex; align-items: center; justify-content: center;\n"
                + "  }\n"
                + "  @keyframes dot-bounce {\n"
                + "    0%, 100% { transform: translateY(0); opacity: 0.4; }\n"
                + "    25% { transform: translateY(-3px); opacity: 1; }\n"
                + "    50% { transform: translateY(0); opacity: 0.4; }\n"
                + "  }\n"
                + "  .animate-dot-bounce {\n"
                + "    display: inline-block; width: 4.5px; height: 4.5px; border-radius: 50%;\n"
                + "    background-color: var(--fg);\n"
                + "    animation: dot-bounce 1.4s ease-in-out infinite;\n"
                + "  }\n"
                + "</style>\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"qw-shell\">" + QWEN_LOGO_SVG + "</div>\n"
                + "  <span style=\"display:inline-flex;align-items:center;gap:5px;height:16px;padding:0 4px;\" aria-label=\"Loading\">\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:0ms;\"></span>\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:140ms;\"></span>\n"
                + "    <span class=\"animate-dot-bounce\" style=\"animation-delay:280ms;\"></span>\n"
                + "  </span>\n"
                + "</body>\n"
                + "</html>\n";
    }

    public static void load(WebView splashView, String foregroundColor, String backgroundColor) {
        if (splashView == null) {
            return;
        }
        splashView.loadDataWithBaseURL(null, getLoadingHtml(foregroundColor, backgroundColor),
                "text/html", "utf-8", null);
    }
}
