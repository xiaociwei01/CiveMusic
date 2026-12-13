package com.xiaociwei.civemusic;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局播放器：
 * - 跨页面保持播放
 * - 播放模式：列表循环 / 单曲循环 / 随机
 * - 本地优先（离线下载 / 本地音乐），否则网络直链
 * - 通知栏：收藏 / 播放暂停 / 歌词
 */
public class PlayerManager {

    public interface Listener {
        void onStateChanged();

        void onProgress(int position, int duration);
    }

    public static final int MODE_ALL = 0;
    public static final int MODE_ONE = 1;
    public static final int MODE_SHUFFLE = 2;

    private static PlayerManager instance;

    public static PlayerManager get() {
        if (instance == null) instance = new PlayerManager();
        return instance;
    }

    private static final String CHANNEL_ID = "civemusic_play";
    private static final int NOTIFY_ID = 1001;

    private MediaSession mediaSession;
    private android.app.Notification lastNotification;

    private MediaPlayer player;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler tickHandler = new Handler(Looper.getMainLooper());

    private List<Song> list = new ArrayList<>();
    private int index = -1;
    private Song song;
    private boolean prepared = false;
    private boolean loading = false;
    private int restoredPos = 0;
    private int playToken = 0;
    private int mode = MODE_ALL;
    private final java.util.List<Listener> listeners =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private void notifyStateChanged() {
        for (Listener l : listeners) l.onStateChanged();
    }

    private void notifyProgress(int pos, int dur) {
        for (Listener l : listeners) l.onProgress(pos, dur);
    }

    // 通知栏：实时歌词 + 封面
    private final java.util.List<long[]> lrcTimes = new java.util.ArrayList<>();
    private final java.util.List<String> lrcTexts = new java.util.ArrayList<>();
    private String notifLyric = "";
    private android.graphics.Bitmap notifCoverBmp;
    private int notifTickCounter = 0;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (player != null && prepared) {
                int dur = 0;
                try {
                    dur = player.getDuration();
                } catch (Exception ignored) {
                }
                int pos = 0;
                try {
                    pos = player.getCurrentPosition();
                } catch (Exception ignored) {
                }
                notifyProgress(pos, dur);
                notifTickCounter++;
                if (notifTickCounter % 2 == 0) updateSessionState();
                String line = currentLyric(pos);
                if (!line.equals(notifLyric)) {
                    notifLyric = line;
                    updateSessionState();   // 第二行歌词靠 metadata 刷新，必须同步
                    updateNotification();
                } else if (notifTickCounter % 4 == 0) {
                    updateNotification();
                }
            }
            tickHandler.postDelayed(this, 500);
        }
    };

    private PlayerManager() {
        tickHandler.postDelayed(tick, 500);
    }

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public void setListener(Listener l) {
        listeners.clear();
        if (l != null) listeners.add(l);
        if (l != null) l.onStateChanged();
    }

    public Song current() {
        return song;
    }

    public java.util.List<Song> getList() {
        return new java.util.ArrayList<>(list);
    }

    public int getIndex() {
        return index;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int m) {
        mode = m;
        persistMode();
        updateNotification();
        notifyStateChanged();
    }

    public int cycleMode() {
        mode = (mode + 1) % 3;
        persistMode();
        updateNotification();
        notifyStateChanged();
        return mode;
    }

    /** 启动时把上次的播放模式读回来（单曲循环/随机 之类的选择跟着走） */
    public void loadMode(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences sp = ctx.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
            int m = sp.getInt("mode", mode);
            if (m < 0 || m > MODE_SHUFFLE) m = MODE_ALL;
            mode = m;
            notifyStateChanged();
        } catch (Exception ignored) {
        }
    }

    private void persistMode() {
        try {
            Context ctx = ContextHolder.ctx;
            if (ctx == null) return;
            ctx.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                    .edit().putInt("mode", mode).apply();
        } catch (Exception ignored) {
        }
    }

    public boolean isPlaying() {
        try {
            return player != null && prepared && player.isPlaying();
        } catch (Exception e) {
            return false;
        }
    }

    public int position() {
        try {
            return player != null && prepared ? player.getCurrentPosition() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public int duration() {
        try {
            return player != null && prepared ? player.getDuration() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 是否已准备好（加载中= false） */
    public boolean isPrepared() {
        return prepared;
    }

    public android.app.Notification getLastNotification() {
        return lastNotification;
    }

    /** 是否正在加载音频（用户刚点播，等直链中） */
    public boolean isLoading() {
        return loading;
    }

    public boolean isFavorite() {
        if (song == null || ContextHolder.ctx == null) return false;
        try {
            return MusicDb.get(ContextHolder.ctx).isFavorite(song.id);
        } catch (Exception e) {
            return false;
        }
    }

    public void toggleFavorite() {
        if (song == null || ContextHolder.ctx == null) return;
        MusicDb db = MusicDb.get(ContextHolder.ctx);
        if (db.isFavorite(song.id)) {
            db.removeFavorite(song.id);
        } else {
            db.addFavorite(song);
        }
        updateNotification();
        notifyStateChanged();
    }

    /** 播放指定歌曲（列表内切换） */
    public void play(final Song s, List<Song> newList, int idx) {
        final int token = ++playToken;
        this.song = s;
        if (newList != null) {
            this.list = new ArrayList<>(newList);
            this.index = idx;
        }
        // 记录播放历史
        try {
            if (ContextHolder.ctx != null) MusicDb.get(ContextHolder.ctx).addPlayHistory(s);
        } catch (Exception ignored) {
        }
        prepared = false;
        loading = true;
        if (player != null) {
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        notifyStateChanged();
        initMediaSession();
        updateSessionState();
        updateNotification();
        saveState();
        // 前台服务保活（Android 12+ 用 startForegroundService）
        try {
            Intent si = new Intent(ContextHolder.ctx, MusicService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                ContextHolder.ctx.startForegroundService(si);
            } else {
                ContextHolder.ctx.startService(si);
            }
        } catch (Exception ignored) {
        }
        // 歌词/封面：后台并行加载，不阻塞开播
        new Thread(new Runnable() {
            @Override
            public void run() {
                loadExtras(s);
                if (song == s) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            updateNotification();
                        }
                    });
                }
            }
        }).start();
        // 直链优先：先开播
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String local = resolveLocalSource(s);
                    if (local != null) {
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                if (token != playToken) return;
                                prepareSource(local);
                            }
                        });
                        return;
                    }
                    final String url = Api.getPlayUrl(ContextHolder.ctx, s, Config.loadCached(ContextHolder.ctx).bitrate);
                    SongCache.prefetch(ContextHolder.ctx, s, url);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (token != playToken) return;
                            prepareSource(url);
                        }
                    });
                } catch (Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            prepared = false;
                            notifyStateChanged();
                        }
                    });
                }
            }
        }).start();
    }

    /** 本地优先：本地音乐 / 离线下载文件 */
    private String resolveLocalSource(Song s) {
        if (s == null) return null;
        if ("local".equals(s.source) && s.path != null && !s.path.isEmpty()) {
            return s.path;
        }
        if (ContextHolder.ctx == null) return null;
        String cached = SongCache.path(ContextHolder.ctx, s);
        if (cached != null) return cached;
        try {
            String off = MusicDb.get(ContextHolder.ctx).getOfflinePath(s.id);
            if (off != null && new File(off).exists()) return off;
        } catch (Exception ignored) {
        }
        return null;
    }

    private void prepareSource(String src) {
        try {
            if (player != null) {
                try {
                    player.release();
                } catch (Exception ignored) {
                }
                player = null;
            }
            player = new MediaPlayer();
            final Context ctx = ContextHolder.ctx;
            if (src.startsWith("http://") || src.startsWith("https://")) {
                Map<String, String> headers = new HashMap<>();
                headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36");
                headers.put("Referer", "https://music.163.com/");
                player.setDataSource(ctx, Uri.parse(src), headers);
            } else if (src.startsWith("content://") || src.startsWith("file://")) {
                player.setDataSource(ctx, Uri.parse(src));
            } else {
                player.setDataSource(src);
            }
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    if (mp != player) {
                        try {
                            mp.release();
                        } catch (Exception ignored) {
                        }
                        return;
                    }
                    prepared = true;
                    loading = false;
                    if (restoredPos > 0) {
                        try {
                            mp.seekTo(restoredPos);
                        } catch (Exception ignored) {
                        }
                        restoredPos = 0;
                    }
                    mp.start();
                    notifyStateChanged();
                    notifyProgress(0, mp.getDuration());
                    updateSessionState();
                    updateNotification();
                    saveState();
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    onTrackEnd();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    prepared = false;
                    loading = false;
                    notifyStateChanged();
                    // 直链过期（长歌/长时间暂停）自动恢复：重新取 URL → 从当前位置续播
                    final Song s = song;
                    final int token = playToken;
                    if (s == null || mp != player) return true;
                    int resumePos = 0;
                    try {
                        resumePos = mp.getCurrentPosition();
                    } catch (Exception ignored) {
                    }
                    final int posAtError = resumePos;
                    if (posAtError <= 0 && s != song) return true;
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                if (resolveLocalSource(s) != null) return; // 本地文件出错不恢复
                                final String url = Api.getPlayUrl(ContextHolder.ctx, s, Config.loadCached(ContextHolder.ctx).bitrate);
                                if (url == null || url.isEmpty()) return;
                                main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        // 代际校验：期间没切歌才恢复
                                        if (token != playToken || song != s) return;
                                        restoredPos = posAtError;
                                        prepareSource(url);
                                    }
                                });
                            } catch (Exception ignored) {
                            }
                        }
                    }).start();
                    return true;
                }
            });
            player.prepareAsync();
        } catch (Exception e) {
            prepared = false;
            loading = false;
            notifyStateChanged();
        }
    }

    private void onTrackEnd() {
        if (song != null && !"local".equals(song.source)) {
            SongCache.markFinished(ContextHolder.ctx, song);
        }
        if (mode == MODE_ONE) {
            seekTo(0);
            try {
                player.start();
            } catch (Exception ignored) {
            }
            notifyStateChanged();
        } else if (mode == MODE_SHUFFLE && list.size() > 1) {
            int r = index;
            while (r == index) r = (int) (Math.random() * list.size());
            play(list.get(r), list, r);
        } else {
            next();
        }
    }

    public void toggle() {
        if (player == null || !prepared) {
            if (song != null) play(song, list, index);
            return;
        }
        try {
            if (player.isPlaying()) player.pause();
            else player.start();
        } catch (Exception ignored) {
        }
        notifyStateChanged();
        updateSessionState();
        updateNotification();
        saveState();
    }

    public void next() {
        if (list.isEmpty()) return;
        if (mode == MODE_SHUFFLE && list.size() > 1) {
            int r = index;
            while (r == index) r = (int) (Math.random() * list.size());
            play(list.get(r), list, r);
            return;
        }
        int nxt = (index + 1) % list.size();
        play(list.get(nxt), list, nxt);
    }

    public void prev() {
        if (list.isEmpty()) return;
        int prev = (index - 1 + list.size()) % list.size();
        play(list.get(prev), list, prev);
    }

    public void seekTo(int ms) {
        try {
            if (player != null && prepared) player.seekTo(ms);
        } catch (Exception ignored) {
        }
    }

    // ---------------- 通知栏 ----------------

    /** 系统媒体会话：耳机/蓝牙按键（不挂通知，避免系统媒体卡片覆盖自定义通知） */
    private void initMediaSession() {
        if (mediaSession != null) return;
        final Context ctx = ContextHolder.ctx;
        if (ctx == null) return;
        mediaSession = new MediaSession(ctx, "CiveMusic");
        try {
            mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                    | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        } catch (Exception ignored) {
        }
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                if (!isPlaying()) toggle();
            }

            @Override
            public void onPause() {
                if (isPlaying()) toggle();
            }

            @Override
            public void onSkipToNext() {
                next();
            }

            @Override
            public void onSkipToPrevious() {
                prev();
            }

            @Override
            public void onSeekTo(long pos) {
                seekTo((int) pos);
            }

            @Override
            public void onCustomAction(String action, android.os.Bundle extras) {
                if ("fav".equals(action)) {
                    toggleFavorite();
                } else if ("lyrics".equals(action)) {
                    Context c = ContextHolder.ctx;
                    if (c != null) {
                        try {
                            Intent i = new Intent(c, PlayerActivity.class);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            c.startActivity(i);
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        });
        mediaSession.setActive(true);
    }

    private void updateSessionState() {
        if (mediaSession == null) return;
        try {
            PlaybackState.Builder b = new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY
                            | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_PLAY_PAUSE
                            | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                            | PlaybackState.ACTION_SEEK_TO)
                    .setState(isPlaying() ? PlaybackState.STATE_PLAYING
                            : PlaybackState.STATE_PAUSED, position(), 1.0f);
            // Android 13+ 的媒体卡片第 4、5 个按钮只认自定义 action，不看 Notification.Action
            Context c = ContextHolder.ctx;
            if (c != null) {
                // 第三个参数是图标资源 id（不是 Icon 对象）
                b.addCustomAction(new PlaybackState.CustomAction.Builder(
                        "fav", "收藏", R.drawable.ic_fav_border).build());
                b.addCustomAction(new PlaybackState.CustomAction.Builder(
                        "lyrics", "词", R.drawable.ic_lyrics).build());
            }
            mediaSession.setPlaybackState(b.build());

            String name0 = song != null && song.name != null ? song.name.trim() : "";
            String artist0 = song != null && song.artist != null ? song.artist.trim() : "";
            // 第一行：歌名 - 歌手
            String titleLine = artist0.isEmpty() ? name0
                    : (name0.isEmpty() ? artist0 : name0 + " - " + artist0);
            // 第二行：实时歌词，没歌词时退回歌手
            String lyricLine = notifLyric != null ? notifLyric.trim() : "";
            String subLine = lyricLine.isEmpty() ? artist0 : lyricLine;
            if (subLine.length() > 30) subLine = subLine.substring(0, 30) + "…";
            if (titleLine.isEmpty()) titleLine = "CiveMusic";

            MediaMetadata.Builder md = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, titleLine)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, subLine)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, titleLine)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, subLine)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, duration());
            if (notifCoverBmp != null) {
                md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, notifCoverBmp);
            }
            mediaSession.setMetadata(md.build());
        } catch (Exception ignored) {
        }
    }

    /** 加载歌词与封面（后台线程） */
    private void loadExtras(Song s) {
        notifLyric = "";
        notifCoverBmp = null;
        lrcTimes.clear();
        lrcTexts.clear();
        if (s == null || ContextHolder.ctx == null) return;
        try {
            String lrc = Api.getLyric(ContextHolder.ctx, s);
            if (song != s) return; // 快速切歌：旧歌词丢弃
            parseLyric(lrc);
        } catch (Exception ignored) {
        }
        try {
            String pic = Api.getPicUrl(ContextHolder.ctx, s);
            if (pic != null && !pic.isEmpty()) {
                byte[] data = Api.getBytes(pic);
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length);
                if (song != s) return; // 快速切歌：旧封面丢弃
                notifCoverBmp = bmp;
            }
        } catch (Exception ignored) {
        }
    }

    private void parseLyric(String lrc) {
        if (lrc == null) return;
        java.util.regex.Pattern pat = java.util.regex.Pattern
                .compile("\\[(\\d+):(\\d+)(?:\\.(\\d+))?\\]");
        for (String raw : lrc.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            java.util.regex.Matcher m = pat.matcher(line);
            java.util.List<Long> times = new java.util.ArrayList<>();
            int lastEnd = 0;
            while (m.find()) {
                int min = Integer.parseInt(m.group(1));
                int sec = Integer.parseInt(m.group(2));
                int ms = 0;
                String msStr = m.group(3);
                if (msStr != null) {
                    try {
                        if (msStr.length() >= 3) ms = Integer.parseInt(msStr.substring(0, 3));
                        else if (msStr.length() == 2) ms = Integer.parseInt(msStr) * 10;
                        else ms = Integer.parseInt(msStr) * 100;
                    } catch (Exception ignored) {
                    }
                }
                times.add(min * 60 * 1000L + sec * 1000L + ms);
                lastEnd = m.end();
            }
            if (times.isEmpty()) continue;
            String text = line.substring(lastEnd).trim();
            text = text.replaceAll("^\\[[^\\]]*\\]+", "").trim();
            if (text.isEmpty()) continue;
            for (Long t : times) {
                lrcTimes.add(new long[]{t});
                lrcTexts.add(text);
            }
        }
    }

    private String currentLyric(int pos) {
        if (lrcTimes.isEmpty()) return "";
        int idx = -1;
        for (int i = 0; i < lrcTimes.size(); i++) {
            if (lrcTimes.get(i)[0] <= pos) idx = i;
            else break;
        }
        return idx >= 0 ? lrcTexts.get(idx) : "";
    }

    /** 通知栏：封面 + 歌名/作者 + 实时歌词 + 进度 + 5 个按钮 */
    private void updateNotification() {
        final Context ctx = ContextHolder.ctx;
        if (ctx == null) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "播放控制", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent favPi = PendingIntent.getBroadcast(ctx, 5,
                    new Intent(ctx, PlayerReceiver.class).setAction("fav"), flags);
            PendingIntent prevPi = PendingIntent.getBroadcast(ctx, 7,
                    new Intent(ctx, PlayerReceiver.class).setAction("prev"), flags);
            PendingIntent togglePi = PendingIntent.getBroadcast(ctx, 2,
                    new Intent(ctx, PlayerReceiver.class).setAction("toggle"), flags);
            PendingIntent nextPi = PendingIntent.getBroadcast(ctx, 8,
                    new Intent(ctx, PlayerReceiver.class).setAction("next"), flags);
            PendingIntent lyricsPi = PendingIntent.getBroadcast(ctx, 6,
                    new Intent(ctx, PlayerReceiver.class).setAction("lyrics"), flags);
            PendingIntent contentPi = PendingIntent.getActivity(ctx, 4,
                    new Intent(ctx, PlayerActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    flags);

            // 系统媒体通知（MediaStyle）：大卡片 + 5 个 action + 系统进度条（网易云同款）
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL_ID)
                    : new Notification.Builder(ctx);
            String name1 = song != null && song.name != null ? song.name.trim() : "";
            String artist1 = song != null && song.artist != null ? song.artist.trim() : "";
            String titleLine1 = artist1.isEmpty() ? name1
                    : (name1.isEmpty() ? artist1 : name1 + " - " + artist1);
            if (titleLine1.isEmpty()) titleLine1 = "CiveMusic";
            String lyric1 = notifLyric != null ? notifLyric.trim() : "";
            String sub = lyric1.isEmpty() ? artist1 : lyric1;
            if (sub.length() > 30) sub = sub.substring(0, 30) + "…";
            b.setSmallIcon(R.drawable.ic_stat_music)
                    .setLargeIcon(notifCoverBmp)
                    .setContentTitle(titleLine1)
                    .setContentText(sub)
                    .setContentIntent(contentPi)
                    .setOnlyAlertOnce(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setOngoing(isPlaying())
                    .addAction(R.drawable.ic_fav_border, "收藏", favPi)
                    .addAction(R.drawable.ic_prev, "上一首", prevPi)
                    .addAction(isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play,
                            "播放/暂停", togglePi)
                    .addAction(R.drawable.ic_next, "下一首", nextPi)
                    .addAction(R.drawable.ic_lyrics, "歌词", lyricsPi);
            // 统一走 MediaStyle：Android 13+ 由系统渲染成媒体大卡片（网易云同款）
            if (mediaSession != null) {
                b.setStyle(new Notification.MediaStyle()
                        .setMediaSession(mediaSession.getSessionToken())
                        .setShowActionsInCompactView(1, 2, 3));
            }

            Notification notif = b.build();
            lastNotification = notif;
            nm.notify(NOTIFY_ID, notif);
        } catch (Exception ignored) {
        }
    }

    private static String fmt(int ms) {
        int total = ms / 1000;
        int m = total / 60;
        int s = total % 60;
        return String.format(java.util.Locale.US, "%d:%02d", m, s);
    }

    // ---------------- 状态持久化 ----------------

    private static final String STATE_PREFS = "player_state";

    public void saveState() {
        final Context ctx = ContextHolder.ctx;
        if (ctx == null || song == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Song s : list) arr.put(s.toJson());
            ctx.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE).edit()
                    .putString("song", song.toJson().toString())
                    .putString("list", arr.toString())
                    .putInt("index", index)
                    .putInt("pos", position())
                    .putBoolean("playing", isPlaying())
                    .putInt("mode", mode)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public boolean restoreState(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
            String songJson = sp.getString("song", null);
            if (songJson == null) return false;
            song = Song.fromJson(new JSONObject(songJson));
            list.clear();
            String listJson = sp.getString("list", "");
            if (!listJson.isEmpty()) {
                JSONArray arr = new JSONArray(listJson);
                for (int i = 0; i < arr.length(); i++) {
                    list.add(Song.fromJson(arr.getJSONObject(i)));
                }
            }
            if (list.isEmpty()) list.add(song);
            index = sp.getInt("index", 0);
            if (index < 0 || index >= list.size()) index = 0;
            prepared = false;
            loading = false;
            restoredPos = sp.getInt("pos", 0);
            int m = sp.getInt("mode", mode);
            if (m >= 0 && m <= MODE_SHUFFLE) mode = m;
            notifyStateChanged();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static class ContextHolder {
        public static android.content.Context ctx;
    }
}
