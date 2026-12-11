package com.xiaociwei.civemusic;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 本地音乐扫描：
 * - 自动扫描：MediaStore 全量扫描系统识别的音频（mp3/flac/m4a/ogg/wav 等）
 * - 目录扫描：遍历指定文件夹（手动选择）
 */
public class LocalScanner {

    public static class LocalTrack {
        public String title = "";
        public String artist = "";
        public String album = "";
        public String path = "";   // 文件路径
        public String uri = "";    // content:// （SAF 选择时）
        public long duration = 0;

        public Song toSong() {
            Song s = new Song();
            s.id = "local:" + (uri.isEmpty() ? path : uri);
            s.name = title.isEmpty() ? "未知歌曲" : title;
            s.artist = artist;
            s.album = album;
            s.source = "local";
            s.path = uri.isEmpty() ? path : uri;
            return s;
        }
    }

    private static final Set<String> AUDIO_EXT = new HashSet<>();

    static {
        String[] exts = {"mp3", "flac", "m4a", "aac", "ogg", "wav", "wma", "ape", "opus", "amr"};
        for (String e : exts) AUDIO_EXT.add(e);
    }

    public static boolean isAudio(String name) {
        if (name == null) return false;
        int dot = name.lastIndexOf('.');
        if (dot < 0) return false;
        return AUDIO_EXT.contains(name.substring(dot + 1).toLowerCase());
    }

    /** 自动扫描：系统 MediaStore（全量） */
    public static List<LocalTrack> scanMediaStore(Context ctx) {
        List<LocalTrack> out = new ArrayList<>();
        try {
            String[] proj = {
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.DURATION
            };
            Cursor c = ctx.getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    proj,
                    MediaStore.Audio.Media.IS_MUSIC + "!=0",
                    null,
                    MediaStore.Audio.Media.TITLE + " ASC");
            if (c != null) {
                while (c.moveToNext()) {
                    LocalTrack t = new LocalTrack();
                    t.title = nullToEmpty(c.getString(0));
                    t.artist = nullToEmpty(c.getString(1));
                    t.album = nullToEmpty(c.getString(2));
                    t.path = nullToEmpty(c.getString(3));
                    t.duration = c.getLong(4);
                    if (!t.path.isEmpty()) out.add(t);
                }
                c.close();
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** 手动扫描：遍历指定文件/文件夹（全局遍历，自动过滤音频格式） */
    public static List<LocalTrack> scanFiles(List<String> paths) {
        List<LocalTrack> out = new ArrayList<>();
        for (String p : paths) {
            File f = new File(p);
            if (f.isFile()) {
                if (isAudio(f.getName())) out.add(fromFile(f));
            } else if (f.isDirectory()) {
                walk(f, out);
            }
        }
        return out;
    }

    private static void walk(File dir, List<LocalTrack> out) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                walk(f, out);
            } else if (isAudio(f.getName())) {
                out.add(fromFile(f));
            }
        }
    }

    private static LocalTrack fromFile(File f) {
        LocalTrack t = new LocalTrack();
        t.path = f.getAbsolutePath();
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        t.title = dot > 0 ? name.substring(0, dot) : name;
        t.artist = "";
        t.album = "";
        return t;
    }

    /** SAF 选择的音频 Uri → LocalTrack（标题用文件名） */
    public static LocalTrack fromUri(Context ctx, Uri uri) {
        LocalTrack t = new LocalTrack();
        t.uri = uri.toString();
        try {
            String name = null;
            Cursor c = ctx.getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx);
                c.close();
            }
            if (name == null) name = uri.getLastPathSegment();
            int dot = name == null ? -1 : name.lastIndexOf('.');
            t.title = name == null ? "未知歌曲" : (dot > 0 ? name.substring(0, dot) : name);
        } catch (Exception ignored) {
        }
        return t;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
