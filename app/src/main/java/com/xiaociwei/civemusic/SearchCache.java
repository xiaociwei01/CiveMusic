package com.xiaociwei.civemusic;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;

/**
 * 搜索结果本地缓存：同一关键词第二次搜，秒出结果
 * 存 cache/search/<md5>.json，7 天过期
 */
public class SearchCache {

    private static final long TTL = 7L * 24 * 3600 * 1000;

    private static File dir(Context ctx) {
        File d = new File(ctx.getCacheDir(), "search");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String hash(String q) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] b = md.digest(q.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(q.hashCode());
        }
    }

    public static String load(Context ctx, String q) {
        if (ctx == null || q == null || q.isEmpty()) return null;
        File f = new File(dir(ctx), hash(q) + ".json");
        if (!f.exists()) return null;
        if (System.currentTimeMillis() - f.lastModified() > TTL) {
            f.delete();
            return null;
        }
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n <= 0) break;
                off += n;
            }
            in.close();
            return new String(buf, 0, off, "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    public static void save(Context ctx, String q, String body) {
        if (ctx == null || q == null || q.isEmpty() || body == null) return;
        if (body.length() < 4) return;
        try {
            File f = new File(dir(ctx), hash(q) + ".json");
            FileOutputStream out = new FileOutputStream(f, false);
            out.write(body.getBytes("UTF-8"));
            out.flush();
            out.close();
        } catch (Exception ignored) {
        }
    }

    public static void clear(Context ctx) {
        File[] fs = dir(ctx).listFiles();
        if (fs == null) return;
        for (File f : fs) f.delete();
    }
}
