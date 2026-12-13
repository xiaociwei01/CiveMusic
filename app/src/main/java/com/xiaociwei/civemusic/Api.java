package com.xiaociwei.civemusic;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Termux 点歌服务（Meting）的 HTTP 封装。
 * 默认地址：http://127.0.0.1:5200（同一台手机上的 Termux）
 */
public class Api {

    public static final String DEFAULT_BASE = "https://music.loufung.cn";
    private static final String PREFS = "civemusic";
    private static final String KEY_BASE = "base_url";

    public static String baseUrl(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String b = sp.getString(KEY_BASE, DEFAULT_BASE);
        if (b == null || b.trim().isEmpty()) b = DEFAULT_BASE;
        return b.trim().replaceAll("/+$", "");
    }

    public static void setBaseUrl(Context ctx, String url) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_BASE, url.trim()).apply();
    }

    /** 搜索歌曲 */
    public static List<Song> search(Context ctx, String query) throws Exception {
        return parseSearch(searchRaw(ctx, query));
    }

    /** 只负责把原始 JSON 抓回来，给缓存用 */
    public static String searchRaw(Context ctx, String query) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=search&source=netease&name="
                + URLEncoder.encode(query, "UTF-8") + "&count="
                + Math.max(10, Math.min(200, Config.loadCached(ctx).searchCount));
        return get(url);
    }

    /** 把 searchRaw 的原文解析成结果 */
    public static List<Song> parseSearch(String body) throws Exception {
        List<Song> out = new ArrayList<>();
        JSONArray arr = new JSONArray(body);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Song s = new Song();
            s.id = o.optString("id");
            s.name = o.optString("name", "未知歌曲");
            s.artist = artistOf(o);
            s.album = o.optString("album", "");
            s.picId = o.optString("pic_id", s.id);
            s.urlId = o.optString("url_id", s.id);
            s.lyricId = o.optString("lyric_id", s.id);
            s.source = o.optString("source", "netease");
            out.add(s);
        }
        return out;
    }

    /** 歌曲 320k 直链 */
    public static String getPlayUrl(Context ctx, Song s, int br) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=url&source=" + s.source
                + "&id=" + URLEncoder.encode(s.urlId, "UTF-8") + "&br=" + br;
        JSONObject o = new JSONObject(get(url));
        return o.optString("url", "");
    }

    /** 歌词 */
    public static String getLyric(Context ctx, Song s) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=lyric&source=" + s.source
                + "&id=" + URLEncoder.encode(s.lyricId, "UTF-8");
        JSONObject o = new JSONObject(get(url));
        return o.optString("lyric", "");
    }

    /** 封面图地址 */
    public static String getPicUrl(Context ctx, Song s) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=pic&source=" + s.source
                + "&id=" + URLEncoder.encode(s.picId, "UTF-8") + "&size=300";
        JSONObject o = new JSONObject(get(url));
        return o.optString("url", "");
    }

    /** 专辑搜索 */
    public static List<MusicDb.Album> searchAlbum(Context ctx, String name) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=album-search&source=netease&name="
                + URLEncoder.encode(name, "UTF-8") + "&count=10";
        List<MusicDb.Album> out = new ArrayList<>();
        JSONArray arr = new JSONArray(get(url));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            MusicDb.Album a = new MusicDb.Album();
            a.id = o.optString("id", "");
            a.name = o.optString("name", "未知专辑");
            a.artist = parseArtist(o.opt("artist"));
            a.cover = o.optString("picUrl", o.optString("cover", ""));
            a.size = o.optInt("size", 0);
            if (!a.id.isEmpty()) out.add(a);
        }
        return out;
    }

    /** 兼容 artist 字段的三种形态：字符串 / JSON 数组 / JSON 对象字符串 */
    private static String parseArtist(Object artist) {
        if (artist == null) return "";
        if (artist instanceof JSONArray) {
            JSONArray ar = (JSONArray) artist;
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < ar.length(); j++) {
                try {
                    Object it = ar.get(j);
                    if (it instanceof JSONObject) sb.append(((JSONObject) it).optString("name", ""));
                    else sb.append(String.valueOf(it));
                } catch (Exception ignored) {
                }
                if (j < ar.length() - 1) sb.append("/");
            }
            return sb.toString();
        }
        String raw = String.valueOf(artist).trim();
        if (raw.startsWith("{") && raw.endsWith("}")) {
            try {
                return new JSONObject(raw).optString("name", raw);
            } catch (Exception ignored) {
            }
        }
        if (raw.startsWith("[") && raw.endsWith("]")) {
            try {
                JSONArray ar = new JSONArray(raw);
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < ar.length(); j++) {
                    if (j > 0) sb.append("/");
                    Object it = ar.get(j);
                    if (it instanceof JSONObject) sb.append(((JSONObject) it).optString("name", ""));
                    else sb.append(String.valueOf(it));
                }
                return sb.toString();
            } catch (Exception ignored) {
            }
        }
        return raw;
    }

    /** 专辑曲目 */
    public static List<Song> albumSongs(Context ctx, String albumId) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=album-songs&source=netease&id="
                + URLEncoder.encode(albumId, "UTF-8");
        List<Song> out = new ArrayList<>();
        JSONArray arr = new JSONArray(get(url));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Song s = new Song();
            s.id = o.optString("id");
            s.name = o.optString("name", "未知歌曲");
            s.artist = artistOf(o);
            s.album = o.optString("album", "");
            s.picId = o.optString("pic_id", s.id);
            s.urlId = o.optString("url_id", s.id);
            s.lyricId = o.optString("lyric_id", s.id);
            s.source = o.optString("source", "netease");
            out.add(s);
        }
        return out;
    }

    /** 热更新配置 */
    /** 网易云歌单（Meting playlist 接口） */
    public static List<Song> getPlaylist(Context ctx, String playlistId) throws Exception {
        String url = baseUrl(ctx) + "/api.php?types=playlist&source=netease&id="
                + java.net.URLEncoder.encode(playlistId, "UTF-8");
        String body = get(url);
        JSONObject root = new JSONObject(body);
        List<Song> out = new ArrayList<>();
        JSONObject pl = root.optJSONObject("playlist");
        if (pl == null) pl = root.optJSONObject("result"); // 网易云 playlist/detail 格式
        JSONArray tracks = null;
        if (pl != null) tracks = pl.optJSONArray("tracks");
        if (tracks == null) tracks = root.optJSONArray("tracks");
        if (tracks == null) return out;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t == null) continue;
            Song s = new Song();
            s.id = String.valueOf(t.opt("id"));
            s.name = t.optString("name");
            s.artist = parseArtist(t.opt("ar") != null ? t.opt("ar") : t.opt("artists"));
            // 专辑：兼容 JSONObject / JSON 字符串 / 纯文本
            String albumName = "";
            Object alObj = t.opt("al");
            if (alObj instanceof JSONObject) {
                albumName = ((JSONObject) alObj).optString("name");
            } else if (alObj instanceof String) {
                String raw = (String) alObj;
                try {
                    albumName = new JSONObject(raw).optString("name");
                } catch (Exception e) {
                    albumName = extractJsonName(raw);
                }
                if (albumName.isEmpty()) albumName = extractJsonName(raw);
            }
            if (albumName.isEmpty()) albumName = t.optString("album");
            s.album = albumName;
            s.picId = s.id;
            s.urlId = s.id;
            s.lyricId = s.id;
            s.source = "netease";
            out.add(s);
        }
        return out;
    }

    /** 从 JSON 字符串里提取 "name" 字段（兜底） */
    private static String extractJsonName(String raw) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"name\"\\s*:\\s*\"([^\"]*)\"").matcher(raw);
            if (m.find()) return m.group(1);
        } catch (Exception ignored) {
        }
        return raw;
    }

    public static JSONObject getConfig(Context ctx) throws Exception {
        return new JSONObject(get(baseUrl(ctx) + "/app/config.json"));
    }

    /** 版本信息 */
    public static JSONObject getVersion(Context ctx) throws Exception {
        return new JSONObject(get(baseUrl(ctx) + "/app/version.json"));
    }

    /** 下载任意 URL 到字节（小文件用，如封面） */
    public static byte[] getBytes(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "CiveMusic/1.0");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    private static String artistOf(JSONObject o) {
        Object a = o.opt("artist");
        if (a instanceof JSONArray) {
            JSONArray arr = (JSONArray) a;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                if (i > 0) sb.append("/");
                sb.append(arr.optString(i));
            }
            return sb.toString();
        }
        return o.optString("artist", "");
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "CiveMusic/1.0");
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) throw new Exception("HTTP " + code);
            try (InputStream input = in) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = input.read(buf)) > 0) bos.write(buf, 0, n);
                return bos.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            c.disconnect();
        }
    }
}
