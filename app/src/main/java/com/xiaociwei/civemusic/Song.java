package com.xiaociwei.civemusic;

import org.json.JSONObject;

/** 歌曲数据模型 */
public class Song {
    public String id = "";
    public String name = "";
    public String artist = "";
    public String album = "";
    public String picId = "";
    public String urlId = "";
    public String lyricId = "";
    public String source = "netease";
    /** 本地歌曲：文件路径或 content:// URI */
    public String path = "";

    public String subtitle() {
        String a = cleanName(album);
        return a.isEmpty() ? cleanName(artist) : (cleanName(artist) + " · " + a);
    }

    /** 清洗 JSON 串形式的字段（旧导入数据兜底） */
    static String cleanName(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (!raw.startsWith("{")) return raw;
        try {
            return new org.json.JSONObject(raw).optString("name");
        } catch (Exception e) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"name\"\\s*:\\s*\"([^\"]*)\"").matcher(raw);
            return m.find() ? m.group(1) : raw;
        }
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("artist", artist);
            o.put("album", album);
            o.put("picId", picId);
            o.put("urlId", urlId);
            o.put("lyricId", lyricId);
            o.put("source", source);
            o.put("path", path);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Song fromJson(JSONObject o) {
        Song s = new Song();
        s.id = o.optString("id", "");
        s.name = o.optString("name", "");
        s.artist = o.optString("artist", "");
        s.album = o.optString("album", "");
        // optString 的默认值只在 key 缺失时生效，老数据里是空串，必须显式兜底
        s.picId = o.optString("picId", "");
        if (s.picId.isEmpty()) s.picId = s.id;
        s.urlId = o.optString("urlId", "");
        if (s.urlId.isEmpty()) s.urlId = s.id;
        s.lyricId = o.optString("lyricId", "");
        if (s.lyricId.isEmpty()) s.lyricId = s.id;
        s.source = o.optString("source", "");
        if (s.source.isEmpty()) s.source = "netease";
        s.path = o.optString("path", "");
        return s;
    }
}
