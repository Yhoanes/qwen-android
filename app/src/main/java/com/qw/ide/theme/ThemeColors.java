package com.qw.ide.theme;

/** Resolved colors and mode names matching Qwen Code Desktop (Dark #0D0D0D / Light #FFFFFF / Pure Black OLED #000000). */
public final class ThemeColors {

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_DARK = 1;
    public static final int MODE_LIGHT = 2;

    public static final int COLOR_DARK = 0xFF0D0D0D;
    public static final int COLOR_OLED = 0xFF000000;
    public static final int COLOR_LIGHT = 0xFFFFFFFF;

    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";

    public static final String BG_DARK_HEX = "#0d0d0d";
    public static final String BG_LIGHT_HEX = "#ffffff";
    public static final String FG_DARK_HEX = "#fafafa";
    public static final String FG_LIGHT_HEX = "#0a0a0b";

    private ThemeColors() {
    }
}
