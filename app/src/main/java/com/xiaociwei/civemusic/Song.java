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
        return album == null || album.isEmpty() ? artist : (artist + " · " + album);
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
        s.picId = o.optString("picId", s.id);
        s.urlId = o.optString("urlId", s.id);
        s.lyricId = o.optString("lyricId", s.id);
        s.source = o.optString("source", "netease");
        s.path = o.optString("path", "");
        return s;
    }
}
