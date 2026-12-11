package com.xiaociwei.civemusic;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 离线下载登记队列：
 * 下载时记录（歌曲 + 目标文件），App 启动时检查文件已存在 → 写入 offline 表，
 * 之后播放该歌曲会自动优先使用本地文件。
 */
public class OfflineQueue {

    private static final String PREFS = "offline_queue";

    private static class Entry {
        Song song;
        String fileName; // 相对 Music 目录，如 CiveMusic/《歌名》-歌手.mp3
    }

    public static void add(Context ctx, Song song, String fileName) {
        List<Entry> list = load(ctx);
        Entry e = new Entry();
        e.song = song;
        e.fileName = fileName;
        list.add(e);
        save(ctx, list);
    }

    /** 启动时同步：文件已存在就登记到 offline 表 */
    public static void sync(Context ctx) {
        List<Entry> list = load(ctx);
        if (list.isEmpty()) return;
        List<Entry> keep = new ArrayList<>();
        File musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
        for (Entry e : list) {
            File f = new File(musicDir, e.fileName);
            if (f.exists() && f.length() > 0) {
                try {
                    MusicDb.get(ctx).addOffline(e.song, f.getAbsolutePath());
                } catch (Exception ignored) {
                }
            } else {
                keep.add(e); // 可能还在下载，保留
            }
        }
        save(ctx, keep);
    }

    private static List<Entry> load(Context ctx) {
        List<Entry> out = new ArrayList<>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String raw = sp.getString("entries", "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Entry e = new Entry();
                e.song = Song.fromJson(o.getJSONObject("song"));
                e.fileName = o.optString("fileName", "");
                if (e.fileName != null && !e.fileName.isEmpty()) out.add(e);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void save(Context ctx, List<Entry> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Entry e : list) {
                JSONObject o = new JSONObject();
                o.put("song", e.song.toJson());
                o.put("fileName", e.fileName);
                arr.put(o);
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString("entries", arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}
