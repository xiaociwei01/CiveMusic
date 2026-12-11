package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 主题：浅色 / 深色 / 跟随系统 */
public class Theme {

    private static final String PREFS = "theme";
    private static final String KEY_MODE = "mode"; // light / dark / system

    public static String mode(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_MODE, "system");
    }

    public static void setMode(Context ctx, String mode) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_MODE, mode).apply();
    }

    public static boolean isDark(Context ctx) {
        String m = mode(ctx);
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        int ui = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return ui == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 在 setContentView 之前调用 */
    public static void apply(Activity act) {
        act.setTheme(isDark(act) ? R.style.AppThemeDark : R.style.AppThemeLight);
    }

    /** 抽屉菜单的半透明主题 */
    public static void applyMenu(Activity act) {
        act.setTheme(isDark(act) ? R.style.AppThemeMenu : R.style.AppThemeMenuLight);
    }
}
