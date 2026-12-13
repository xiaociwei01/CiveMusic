package com.xiaociwei.civemusic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 封面缓存：内存 LRU + 磁盘文件，跨页面、跨适配器共享。
 * 收藏页、歌单页反复进出时，封面直接命中缓存，不再重新下载。
 */
public class CoverCache {

    private static final int MEM_BYTES = 24 * 1024 * 1024;
    private static final android.util.LruCache<String, Bitmap> MEM =
            new android.util.LruCache<String, Bitmap>(MEM_BYTES) {
                @Override
                protected int sizeOf(String key, Bitmap b) {
                    return b.getByteCount();
                }
            };
    private static final Set<String> LOADING = Collections.synchronizedSet(new HashSet<String>());
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static String keyOf(Song s) {
        if (s == null) return null;
        if (s.picId != null && !s.picId.isEmpty()) return s.picId;
        return s.id;
    }

    public static Bitmap memory(String key) {
        return key == null ? null : MEM.get(key);
    }

    public static void put(String key, Bitmap bmp) {
        if (key != null && bmp != null) MEM.put(key, bmp);
    }

    private static File dir(Context ctx) {
        File d = new File(ctx.getCacheDir(), "covers");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] b = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }

    public static File fileFor(Context ctx, String key) {
        return new File(dir(ctx), md5(key) + ".jpg");
    }

    /** 内存命中就直接设，绝不重下 */
    public static void loadInto(Context ctx, String key, ImageView iv) {
        Bitmap mem = memory(key);
        if (mem != null) iv.setImageBitmap(mem);
    }

    /**
     * 异步加载：内存 → 磁盘 → 网络，命中后写盘。
     * expectTag 用来防止 ListView 复用导致图片串行。
     */
    public static void load(final Context ctx, final Song s, final ImageView iv, final String expectTag) {
        final String key = keyOf(s);
        if (key == null) return;
        Bitmap mem = MEM.get(key);
        if (mem != null) {
            iv.setImageBitmap(mem);
            return;
        }
        if (!LOADING.add(key)) return;
        final File f = fileFor(ctx, key);
        new Thread(new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = null;
                try {
                    if (f.exists() && f.length() > 0) {
                        bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                    }
                    if (bmp == null) {
                        String url = Api.getPicUrl(ctx, s);
                        if (url != null && !url.isEmpty()) {
                            final byte[] data = Api.getBytes(url);
                            bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                            if (bmp != null && data != null) {
                                FileOutputStream out = null;
                                try {
                                    out = new FileOutputStream(f);
                                    out.write(data);
                                } catch (Exception ignored) {
                                } finally {
                                    if (out != null) try {
                                        out.close();
                                    } catch (Exception ignored) {
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    LOADING.remove(key);
                }
                final Bitmap out = bmp;
                if (out == null) return;
                MEM.put(key, out);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (expectTag == null || expectTag.equals(iv.getTag())) {
                            iv.setImageBitmap(out);
                        }
                    }
                });
            }
        }).start();
    }
}
