package com.xiaociwei.civemusic;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONObject;

/**
 * 热更新配置：服务器 /app/config.json 下发。
 * 本地缓存上次成功拉到的配置，启动时先读缓存（避免颜色闪烁），后台再刷新。
 */
public class Config {
    public int accent = 0;
    public String welcome = "";
    public boolean enableDownload = true;
    // 可热更新的文案
    public String searchHint = "搜索歌曲 / 歌手";
    public String aboutTitle = "CiveMusic";
    public String aboutDesc = "";
    public String aboutFooter = "Made by LouFung";
    // 新增可热更新项
    public String changelog = "";
    public int searchCount = 100;
    public int bitrate = 320;
    public int historyMax = 5;

    private static final String CACHE_PREFS = "config_cache";

    /** 读本地缓存（同步、无网络，启动时立即用） */
    public static Config loadCached(Context ctx) {
        Config cfg = new Config();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
            cfg.accent = sp.getInt("accent", 0);
            cfg.welcome = sp.getString("welcome", "");
            cfg.enableDownload = sp.getBoolean("enableDownload", true);
            cfg.searchHint = sp.getString("searchHint", cfg.searchHint);
            cfg.aboutTitle = sp.getString("aboutTitle", cfg.aboutTitle);
            cfg.aboutDesc = sp.getString("aboutDesc", cfg.aboutDesc);
            cfg.aboutFooter = sp.getString("aboutFooter", cfg.aboutFooter);
            cfg.changelog = sp.getString("changelog", cfg.changelog);
            cfg.searchCount = sp.getInt("searchCount", cfg.searchCount);
            cfg.bitrate = sp.getInt("bitrate", cfg.bitrate);
            cfg.historyMax = sp.getInt("historyMax", cfg.historyMax);
        } catch (Exception ignored) {
        }
        return cfg;
    }

    /** 从服务器拉取（后台线程调用），成功则写缓存 */
    public static Config load(Context ctx) {
        Config cfg = loadCached(ctx);
        try {
            JSONObject o = Api.getConfig(ctx);
            String accent = o.optString("accent", "");
            if (!accent.isEmpty()) {
                try {
                    cfg.accent = Color.parseColor(accent);
                } catch (Exception ignored) {
                }
            }
            String welcome = o.optString("welcome", "");
            if (!welcome.isEmpty()) cfg.welcome = welcome;
            cfg.enableDownload = o.optBoolean("enableDownload", true);
            cfg.searchHint = o.optString("searchHint", cfg.searchHint);
            cfg.aboutTitle = o.optString("aboutTitle", cfg.aboutTitle);
            cfg.aboutDesc = o.optString("aboutDesc", cfg.aboutDesc);
            cfg.aboutFooter = o.optString("aboutFooter", cfg.aboutFooter);
            cfg.changelog = o.optString("changelog", cfg.changelog);
            cfg.searchCount = o.optInt("searchCount", cfg.searchCount);
            cfg.bitrate = o.optInt("bitrate", cfg.bitrate);
            cfg.historyMax = o.optInt("historyMax", cfg.historyMax);

            SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
            sp.edit()
                    .putInt("accent", cfg.accent)
                    .putString("welcome", cfg.welcome)
                    .putBoolean("enableDownload", cfg.enableDownload)
                    .putString("searchHint", cfg.searchHint)
                    .putString("aboutTitle", cfg.aboutTitle)
                    .putString("aboutDesc", cfg.aboutDesc)
                    .putString("aboutFooter", cfg.aboutFooter)
                    .putString("changelog", cfg.changelog)
                    .putInt("searchCount", cfg.searchCount)
                    .putInt("bitrate", cfg.bitrate)
                    .putInt("historyMax", cfg.historyMax)
                    .apply();
        } catch (Exception ignored) {
            // 服务器不可用：用缓存，不影响使用
        }
        return cfg;
    }
}
