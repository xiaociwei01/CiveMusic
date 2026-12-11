package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 播放页：封面 + 可滑动歌词（点击滚动到该段并播放）+ 进度 + 控制。
 * 歌词与网页端一致：当前行绿色加粗、可上下滑动、点某行跳到该段。
 */
public class PlayerActivity extends Activity implements PlayerManager.Listener {

    private ImageButton btnPlayPause;
    private ImageButton btnFav;
    private ImageButton btnMode;
    private ImageView coverBig;
    private TextView txtTitle;
    private TextView txtArtist;
    private LinearLayout lyricContainer;
    private ScrollView scrollLyric;
    private SeekBar seek;
    private TextView txtPos;
    private TextView txtDur;

    private Song song;
    private boolean userSeeking = false;
    private boolean userScrolling = false;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler scrollHandler = new Handler(Looper.getMainLooper());

    private final List<long[]> lrcTimes = new ArrayList<>();
    private final List<String> lrcTexts = new ArrayList<>();
    private final List<TextView> lyricViews = new ArrayList<>();
    private int lastHighlight = -1;
    private boolean lastDark;

    private final Runnable resumeAutoScroll = new Runnable() {
        @Override
        public void run() {
            userScrolling = false;
            if (!lrcTimes.isEmpty()) scrollTo(playerPosition());
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        PlayerManager.ContextHolder.ctx = getApplicationContext();
        lastDark = Theme.isDark(this);
        setContentView(R.layout.activity_player);

        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnFav = findViewById(R.id.btnFav);
        btnMode = findViewById(R.id.btnMode);
        coverBig = findViewById(R.id.coverBig);
        txtTitle = findViewById(R.id.txtTitle);
        txtArtist = findViewById(R.id.txtArtist);
        lyricContainer = findViewById(R.id.lyricContainer);
        scrollLyric = findViewById(R.id.scrollLyric);
        seek = findViewById(R.id.seek);
        txtPos = findViewById(R.id.txtPos);
        txtDur = findViewById(R.id.txtDur);

        song = PlayerManager.get().current();
        if (song == null) {
            finish();
            return;
        }

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().toggle();
            }
        });
        btnFav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().toggleFavorite();
                updateModeAndFavIcons();
            }
        });
        // 长按爱心：选择收藏到哪个歌单
        btnFav.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                PlaylistPicker.show(PlayerActivity.this, song);
                return true;
            }
        });
        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().cycleMode();
                updateModeAndFavIcons();
            }
        });
        findViewById(R.id.btnPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().prev();
            }
        });
        findViewById(R.id.btnNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().next();
            }
        });
        findViewById(R.id.btnDownload).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                downloadCurrent();
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) userSeeking = true;
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                userSeeking = false;
                PlayerManager.get().seekTo(bar.getProgress());
            }
        });

        // 用户手动滑动歌词时暂停自动滚动，3 秒后恢复
        scrollLyric.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    userScrolling = true;
                    scrollHandler.removeCallbacks(resumeAutoScroll);
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    scrollHandler.postDelayed(resumeAutoScroll, 8000);
                }
                return false;
            }
        });

        updateHeader();
        loadCover();
        loadLyric();
        PlayerManager.get().setListener(this);
        // 页面进入动画
        View root = findViewById(android.R.id.content);
        root.setAlpha(0f);
        root.setTranslationY(24f);
        root.animate().alpha(1f).translationY(0f).setDuration(260).start();
        seek.setMax(Math.max(1, PlayerManager.get().duration()));
        seek.setProgress(PlayerManager.get().position());
        txtPos.setText(fmt(PlayerManager.get().position()));
        txtDur.setText(fmt(PlayerManager.get().duration()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Theme.isDark(this) != lastDark) {
            lastDark = Theme.isDark(this);
            recreate();
            return;
        }
        PlayerManager.get().setListener(this);
    }

    private int playerPosition() {
        return PlayerManager.get().position();
    }

    private void updateModeAndFavIcons() {
        int mode = PlayerManager.get().getMode();
        btnMode.setImageResource(mode == PlayerManager.MODE_ONE ? R.drawable.ic_repeat_one
                : mode == PlayerManager.MODE_SHUFFLE ? R.drawable.ic_shuffle : R.drawable.ic_repeat);
        btnFav.setImageResource(PlayerManager.get().isFavorite()
                ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
    }

    private void updateHeader() {
        txtTitle.setText(song.name);
        txtArtist.setText(song.artist);
        boolean playingNow = PlayerManager.get().isPlaying();
        boolean loading = !playingNow && !PlayerManager.get().isPrepared();
        btnPlayPause.setImageResource(playingNow || loading ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    @Override
    public void onStateChanged() {
        Song cur = PlayerManager.get().current();
        if (cur == null) {
            finish();
            return;
        }
        if (!cur.id.equals(song.id)) {
            song = cur;
            updateHeader();
            loadCover();
            loadLyric();
            return;
        }
        boolean playingNow = PlayerManager.get().isPlaying();
        boolean loading = !playingNow && !PlayerManager.get().isPrepared();
        btnPlayPause.setImageResource(playingNow || loading ? R.drawable.ic_pause : R.drawable.ic_play);
        updateModeAndFavIcons();
    }

    @Override
    public void onProgress(int position, int duration) {
        if (duration > 0) {
            seek.setMax(duration);
            if (!userSeeking) seek.setProgress(position);
        }
        txtPos.setText(fmt(position));
        txtDur.setText(fmt(duration));
        if (!userScrolling) {
            applyHighlightAndScroll(position);
        }
    }

    private void loadCover() {
        final Song s = song;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = Api.getPicUrl(PlayerActivity.this, s);
                    final byte[] data = Api.getBytes(url);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                coverBig.setImageBitmap(BitmapFactory.decodeByteArray(data, 0, data.length));
                                coverBig.setAlpha(0f);
                                coverBig.animate().alpha(1f).setDuration(280).start();
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private void loadLyric() {
        lrcTimes.clear();
        lrcTexts.clear();
        lyricViews.clear();
        lyricContainer.removeAllViews();
        lastHighlight = -1;
        final Song s = song;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String lrc = Api.getLyric(PlayerActivity.this, s);
                    parseLrc(lrc);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (lrcTexts.isEmpty()) {
                                TextView tv = new TextView(PlayerActivity.this);
                                tv.setText(getString(R.string.no_lyric));
                                tv.setTextColor(getColor(R.color.light_lyric_dim));
                                tv.setTextSize(13);
                                tv.setGravity(android.view.Gravity.CENTER);
                                tv.setPadding(0, 30, 0, 30);
                                lyricContainer.addView(tv);
                                return;
                            }
                            renderLyricLines();
                            applyHighlightAndScroll(playerPosition());
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            TextView tv = new TextView(PlayerActivity.this);
                            tv.setText(getString(R.string.no_lyric));
                            tv.setGravity(android.view.Gravity.CENTER);
                            tv.setPadding(0, 30, 0, 30);
                            lyricContainer.addView(tv);
                        }
                    });
                }
            }
        }).start();
    }

    private static final java.util.regex.Pattern LRC_TS =
            java.util.regex.Pattern.compile("\\[(\\d+):(\\d+)(?:\\.(\\d+))?\\]");

    private void parseLrc(String lrc) {
        if (lrc == null) return;
        String[] lines = lrc.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            java.util.regex.Matcher m = LRC_TS.matcher(line);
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
            // 去掉残留的 [xx:xx] 前缀（兜底）
            text = text.replaceAll("^\\[[^\\]]*\\]+", "").trim();
            if (text.isEmpty()) continue;
            for (Long t : times) {
                lrcTimes.add(new long[]{t});
                lrcTexts.add(text);
            }
        }
    }

    /** 歌词逐行渲染（可点击 → 跳到该段播放） */
    private void renderLyricLines() {
        int dim = getThemeAttrColor(R.attr.c_lyric_dim);
        for (int i = 0; i < lrcTexts.size(); i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(lrcTexts.get(i));
            tv.setTextSize(15);
            tv.setTextColor(dim);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setPadding(0, dp(7), 0, dp(7));
            // 不消费滑动：触摸位移小于阈值才算点击（点歌词跳到该段）
            tv.setClickable(false);
            tv.setOnTouchListener(new View.OnTouchListener() {
                float downX, downY;
                boolean moved;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_DOWN) {
                        downX = event.getRawX();
                        downY = event.getRawY();
                        moved = false;
                    } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                        if (Math.abs(event.getRawX() - downX) > 16
                                || Math.abs(event.getRawY() - downY) > 16) {
                            moved = true;
                        }
                    } else if (event.getAction() == MotionEvent.ACTION_UP) {
                        if (!moved) {
                            userScrolling = false;
                            scrollHandler.removeCallbacks(resumeAutoScroll);
                            PlayerManager.get().seekTo((int) lrcTimes.get(idx)[0]);
                            applyHighlightAndScroll((int) lrcTimes.get(idx)[0]);
                        }
                    }
                    return false;
                }
            });
            lyricContainer.addView(tv);
            lyricViews.add(tv);
        }
    }

    private int getThemeAttrColor(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void applyHighlightAndScroll(int position) {
        if (lrcTimes.isEmpty()) return;
        int idx = -1;
        for (int i = 0; i < lrcTimes.size(); i++) {
            if (lrcTimes.get(i)[0] <= position) idx = i;
            else break;
        }
        if (idx < 0) idx = 0;
        if (idx != lastHighlight) {
            lastHighlight = idx;
            int active = getThemeAttrColor(R.attr.c_lyric_active);
            int dim = getThemeAttrColor(R.attr.c_lyric_dim);
            for (int i = 0; i < lyricViews.size(); i++) {
                TextView tv = lyricViews.get(i);
                if (i == idx) {
                    tv.setTextColor(active);
                    tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    tv.setTextSize(17);
                } else if (tv.getTypeface() != null && tv.getTypeface().isBold() || tv.getTextSize() > 16 * getResources().getDisplayMetrics().scaledDensity) {
                    tv.setTextColor(dim);
                    tv.setTypeface(android.graphics.Typeface.DEFAULT);
                    tv.setTextSize(15);
                }
            }
        }
        scrollTo(position);
    }

    /** 滚动到当前行（居中） */
    private void scrollTo(int position) {
        if (lyricViews.isEmpty()) return;
        int idx = -1;
        for (int i = 0; i < lrcTimes.size(); i++) {
            if (lrcTimes.get(i)[0] <= position) idx = i;
            else break;
        }
        if (idx < 0) return;
        final TextView target = lyricViews.get(Math.min(idx, lyricViews.size() - 1));
        target.post(new Runnable() {
            @Override
            public void run() {
                int y = target.getTop() + target.getHeight() / 2 - scrollLyric.getHeight() / 2;
                scrollLyric.scrollTo(0, Math.max(0, y));
            }
        });
    }

    private void downloadCurrent() {
        Toast.makeText(this, "开始下载：" + song.name, Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String url = Api.getPlayUrl(PlayerActivity.this, song, 320);
                    if (url.isEmpty()) throw new Exception("直链获取失败");
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url))
                            .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36")
                            .addRequestHeader("Referer", "https://music.163.com/")
                            .setTitle(song.name)
                            .setDescription(song.artist)
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                                    "《" + song.name + "》-" + song.artist + ".mp3");
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    dm.enqueue(req);
                    OfflineQueue.add(PlayerActivity.this, song,
                            "CiveMusic/《" + song.name + "》-" + song.artist + ".mp3");
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(PlayerActivity.this, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private static String fmt(int ms) {
        int total = ms / 1000;
        int m = total / 60;
        int s = total % 60;
        return String.format(java.util.Locale.US, "%d:%02d", m, s);
    }

    @Override
    protected void onDestroy() {
        scrollHandler.removeCallbacksAndMessages(null);
        PlayerManager.get().setListener(null);
        super.onDestroy();
    }
}
