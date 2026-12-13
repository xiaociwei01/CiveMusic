package com.xiaociwei.civemusic;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

/**
 * 音频本地缓存：
 * - 边播边下到 xxx.part
 * - 整首放完调 markFinished() 转正成 xxx.audio
 * - 下次播放同一首直接命中，不走网络
 */
public class SongCache {

    private static final Set<String> RUNNING = new HashSet<>();

    private static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "audio");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String key(Song s) {
        if (s == null) return null;
        String raw = s.id == null ? s.name : s.id;
        if (raw == null || raw.isEmpty()) return null;
        return raw.replaceAll("[^0-9A-Za-z_-]", "_");
    }

    /** 已成型的缓存路径，没有返回 null */
    public static String path(Context ctx, Song s) {
        if (ctx == null || s == null) return null;
        String k = key(s);
        if (k == null) return null;
        File f = new File(dir(ctx), k + ".audio");
        if (f.exists() && f.length() > 64 * 1024) return f.getAbsolutePath();
        return null;
    }

    /** 整首放完才转正 */
    public static void markFinished(Context ctx, Song s) {
        if (ctx == null || s == null) return;
        String k = key(s);
        if (k == null) return;
        File part = new File(dir(ctx), k + ".part");
        File done = new File(dir(ctx), k + ".audio");
        try {
            if (part.exists() && part.length() > 64 * 1024) {
                if (done.exists()) done.delete();
                part.renameTo(done);
            }
        } catch (Exception ignored) {
        }
    }

    /** 播放时后台把这首歌也下下来 */
    public static void prefetch(final Context ctx, final Song s, final String url) {
        if (ctx == null || s == null || url == null || url.isEmpty()) return;
        final String k = key(s);
        if (k == null) return;
        synchronized (RUNNING) {
            if (RUNNING.contains(k)) return;
            RUNNING.add(k);
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                File part = new File(dir(ctx), k + ".part");
                File done = new File(dir(ctx), k + ".audio");
                if (done.exists() && done.length() > 64 * 1024) {
                    synchronized (RUNNING) { RUNNING.remove(k); }
                    return;
                }
                HttpURLConnection c = null;
                InputStream in = null;
                FileOutputStream out = null;
                try {
                    URL u = new URL(url);
                    c = (HttpURLConnection) u.openConnection();
                    c.setConnectTimeout(12000);
                    c.setReadTimeout(20000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0");
                    c.connect();
                    if (c.getResponseCode() / 100 != 2) return;
                    long total = c.getContentLength();
                    in = c.getInputStream();
                    out = new FileOutputStream(part, false);
                    byte[] buf = new byte[16384];
                    int n;
                    long got = 0;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        if (total > 0 && got > total) break;
                    }
                    out.flush();
                } catch (Exception ignored) {
                } finally {
                    try { if (out != null) out.close(); } catch (Exception ignored) {}
                    try { if (in != null) in.close(); } catch (Exception ignored) {}
                    try { if (c != null) c.disconnect(); } catch (Exception ignored) {}
                    synchronized (RUNNING) { RUNNING.remove(k); }
                }
            }
        }).start();
    }

    public static long size(Context ctx) {
        long total = 0;
        File[] fs = dir(ctx).listFiles();
        if (fs == null) return 0;
        for (File f : fs) total += f.length();
        return total;
    }
}
