package com.xiaociwei.civemusic;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 本地数据库：收藏 / 歌单 / 专辑收藏 / 离线下载
 */
public class MusicDb extends SQLiteOpenHelper {

    private static final String DB_NAME = "civemusic.db";
    private static final int DB_VERSION = 1;

    private static MusicDb instance;

    public static synchronized MusicDb get(Context ctx) {
        if (instance == null) instance = new MusicDb(ctx.getApplicationContext());
        return instance;
    }

    private MusicDb(Context ctx) {
        super(ctx, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS favorites (" +
                "song_id TEXT PRIMARY KEY, song_json TEXT, added_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS playlists (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, description TEXT, created_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS playlist_songs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, playlist_id INTEGER, song_id TEXT, song_json TEXT, pos INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS albums (" +
                "album_id TEXT PRIMARY KEY, name TEXT, artist TEXT, cover TEXT, size INTEGER, added_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS offline (" +
                "song_id TEXT PRIMARY KEY, song_json TEXT, file_path TEXT, added_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS play_history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, song_id TEXT UNIQUE, song_json TEXT, ts INTEGER)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_ts ON play_history(ts DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 简单升级策略：保留数据，不删表；补建新表
        onCreate(db);
    }

    /** 记录一次播放（保留最近 1000 条） */
    public void addPlayHistory(Song s) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("song_id", s.id);
            v.put("song_json", s.toJson().toString());
            v.put("ts", System.currentTimeMillis());
            db.insertWithOnConflict("play_history", null, v, SQLiteDatabase.CONFLICT_REPLACE);
            db.execSQL("DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY ts DESC LIMIT 1000)");
        } catch (Exception ignored) {
        }
    }

    /** 播放历史（最近 N 首） */
    public List<Song> listPlayHistory(int limit) {
        List<Song> out = new ArrayList<>();
        try {
            SQLiteDatabase db = getReadableDatabase();
            Cursor c = db.rawQuery("SELECT song_json FROM play_history ORDER BY ts DESC LIMIT " + limit, null);
            while (c.moveToNext()) {
                try {
                    out.add(Song.fromJson(new org.json.JSONObject(c.getString(0))));
                } catch (Exception ignored) {
                }
            }
            c.close();
        } catch (Exception ignored) {
        }
        return out;
    }

    // ---------------- 收藏 ----------------

    public boolean isFavorite(String songId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM favorites WHERE song_id=?", new String[]{songId});
        boolean has = c.moveToFirst();
        c.close();
        return has;
    }

    public void addFavorite(Song s) {
        ContentValues cv = new ContentValues();
        cv.put("song_id", s.id);
        cv.put("song_json", s.toJson().toString());
        cv.put("added_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                "favorites", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void removeFavorite(String songId) {
        getWritableDatabase().delete("favorites", "song_id=?", new String[]{songId});
    }

    public List<Song> listFavorites() {
        List<Song> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT song_json FROM favorites ORDER BY added_at DESC", null);
        while (c.moveToNext()) {
            try {
                out.add(Song.fromJson(new JSONObject(c.getString(0))));
            } catch (Exception ignored) {
            }
        }
        c.close();
        return out;
    }

    // ---------------- 歌单 ----------------

    public static class Playlist {
        public long id;
        public String name = "";
        public String description = "";
        public int count;
    }

    public long createPlaylist(String name, String desc) {
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("description", desc);
        cv.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("playlists", null, cv);
    }

    public void deletePlaylist(long id) {
        getWritableDatabase().delete("playlists", "id=?", new String[]{String.valueOf(id)});
        getWritableDatabase().delete("playlist_songs", "playlist_id=?", new String[]{String.valueOf(id)});
    }

    public List<Playlist> listPlaylists() {
        List<Playlist> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT p.id, p.name, p.description, " +
                        "(SELECT COUNT(*) FROM playlist_songs WHERE playlist_id=p.id) FROM playlists p ORDER BY p.created_at DESC",
                null);
        while (c.moveToNext()) {
            Playlist p = new Playlist();
            p.id = c.getLong(0);
            p.name = c.getString(1);
            p.description = c.getString(2);
            p.count = c.getInt(3);
            out.add(p);
        }
        c.close();
        return out;
    }

    public void addToPlaylist(long playlistId, Song s) {
        ContentValues cv = new ContentValues();
        cv.put("playlist_id", playlistId);
        cv.put("song_id", s.id);
        cv.put("song_json", s.toJson().toString());
        cv.put("pos", System.currentTimeMillis());
        getWritableDatabase().insert("playlist_songs", null, cv);
    }

    public List<Song> listPlaylistSongs(long playlistId) {
        List<Song> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT song_json FROM playlist_songs WHERE playlist_id=? ORDER BY pos", 
                new String[]{String.valueOf(playlistId)});
        while (c.moveToNext()) {
            try {
                out.add(Song.fromJson(new JSONObject(c.getString(0))));
            } catch (Exception ignored) {
            }
        }
        c.close();
        return out;
    }

    // ---------------- 专辑收藏 ----------------

    public static class Album {
        public String id = "";
        public String name = "";
        public String artist = "";
        public String cover = "";
        public int size;
    }

    public boolean isAlbumFavorite(String albumId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM albums WHERE album_id=?", new String[]{albumId});
        boolean has = c.moveToFirst();
        c.close();
        return has;
    }

    public void addAlbum(Album a) {
        ContentValues cv = new ContentValues();
        cv.put("album_id", a.id);
        cv.put("name", a.name);
        cv.put("artist", a.artist);
        cv.put("cover", a.cover);
        cv.put("size", a.size);
        cv.put("added_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                "albums", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void removeAlbum(String albumId) {
        getWritableDatabase().delete("albums", "album_id=?", new String[]{albumId});
    }

    public List<Album> listAlbums() {
        List<Album> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT album_id, name, artist, cover, size FROM albums ORDER BY added_at DESC", null);
        while (c.moveToNext()) {
            Album a = new Album();
            a.id = c.getString(0);
            a.name = c.getString(1);
            a.artist = c.getString(2);
            a.cover = c.getString(3);
            a.size = c.getInt(4);
            out.add(a);
        }
        c.close();
        return out;
    }

    // ---------------- 离线下载 ----------------

    public static class Offline {
        public Song song;
        public String path;
    }

    public void addOffline(Song s, String path) {
        ContentValues cv = new ContentValues();
        cv.put("song_id", s.id);
        cv.put("song_json", s.toJson().toString());
        cv.put("file_path", path);
        cv.put("added_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                "offline", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public String getOfflinePath(String songId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT file_path FROM offline WHERE song_id=?", new String[]{songId});
        String p = c.moveToFirst() ? c.getString(0) : null;
        c.close();
        return p;
    }

    public List<Offline> listOffline() {
        List<Offline> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT song_json, file_path FROM offline ORDER BY added_at DESC", null);
        while (c.moveToNext()) {
            try {
                Offline o = new Offline();
                o.song = Song.fromJson(new JSONObject(c.getString(0)));
                o.path = c.getString(1);
                out.add(o);
            } catch (Exception ignored) {
            }
        }
        c.close();
        return out;
    }
}
