package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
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
 * 完整播放页组件。
 * 既做 PlayerActivity 的唯一内容，也被 MainActivity 当成可拖拽面板（底栏上滑拉出来）。
 * 两处是同一份实现、同一个 PlayerManager 监听，所以状态天然同步。
 */
public class PlayerPanel extends FrameLayout implements PlayerManager.Listener {

    /** 用户点返回 / 下滑关闭 */
    public interface OnCloseListener {
        void onClose();
    }

    private final Activity host;
    private OnCloseListener closeListener;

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
    private View queueSheet;

    private Song song;
    private boolean userSeeking = false;
    private boolean userScrolling = false;
    private android.animation.ValueAnimator lyricAnimator;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler scrollHandler = new Handler(Looper.getMainLooper());

    private final List<long[]> lrcTimes = new ArrayList<>();
    private final List<String> lrcTexts = new ArrayList<>();
    private final List<TextView> lyricViews = new ArrayList<>();
    private int lastHighlight = -1;
    private boolean listening = false;

    private final Runnable resumeAutoScroll = new Runnable() {
        @Override
        public void run() {
            userScrolling = false;
            if (!lrcTimes.isEmpty()) scrollTo(PlayerManager.get().position());
        }
    };

    public PlayerPanel(Activity host) {
        super(host);
        this.host = host;
        LayoutInflater.from(host).inflate(R.layout.activity_player, this, true);
        setClickable(true);
        bind();
    }

    public void setOnCloseListener(OnCloseListener l) {
        this.closeListener = l;
    }

    private void bind() {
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
        if (song == null) song = new Song();

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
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
        btnFav.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (PlayerManager.get().current() != null) {
                    PlaylistPicker.show(host, PlayerManager.get().current());
                }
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
        View downloadBtn = findViewById(R.id.btnDownload);
        Config hotCfg = Config.loadCached(host);
        if (downloadBtn != null) {
            downloadBtn.setVisibility(hotCfg.enableDownload ? View.VISIBLE : View.GONE);
        }
        findViewById(R.id.btnDownload).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                downloadCurrent();
            }
        });
        findViewById(R.id.btnQueue).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQueueSheet();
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

        scrollLyric.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    userScrolling = true;
                    if (lyricAnimator != null) lyricAnimator.cancel();
                    scrollHandler.removeCallbacks(resumeAutoScroll);
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    scrollHandler.postDelayed(resumeAutoScroll, 8000);
                }
                return false;
            }
        });

        updateHeader();
        updateModeAndFavIcons();
        loadCover();
        loadLyric();
        seek.setMax(Math.max(1, PlayerManager.get().duration()));
        seek.setProgress(PlayerManager.get().position());
        txtPos.setText(fmt(PlayerManager.get().position()));
        txtDur.setText(fmt(PlayerManager.get().duration()));
    }

    // ===== 生命周期：附着即监听 =====
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!listening) {
            PlayerManager.get().addListener(this);
            listening = true;
        }
        Song cur = PlayerManager.get().current();
        if (cur != null && song != null && !cur.id.equals(song.id)) {
            song = cur;
            updateHeader();
            loadCover();
            loadLyric();
        }
        updateModeAndFavIcons();
        seek.setMax(Math.max(1, PlayerManager.get().duration()));
        seek.setProgress(PlayerManager.get().position());
        txtPos.setText(fmt(PlayerManager.get().position()));
        txtDur.setText(fmt(PlayerManager.get().duration()));
        applyHighlightAndScroll(PlayerManager.get().position());
    }

    @Override
    protected void onDetachedFromWindow() {
        scrollHandler.removeCallbacksAndMessages(null);
        if (listening) {
            PlayerManager.get().removeListener(this);
            listening = false;
        }
        super.onDetachedFromWindow();
    }

    private void updateModeAndFavIcons() {
        int mode = PlayerManager.get().getMode();
        btnMode.setImageResource(mode == PlayerManager.MODE_ONE ? R.drawable.ic_repeat_one
                : mode == PlayerManager.MODE_SHUFFLE ? R.drawable.ic_shuffle : R.drawable.ic_repeat);
        btnFav.setImageResource(PlayerManager.get().isFavorite()
                ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
    }

    private void updateHeader() {
        if (song == null) return;
        txtTitle.setText(song.name);
        txtArtist.setText(song.artist);
        boolean playingNow = PlayerManager.get().isPlaying();
        boolean loading = PlayerManager.get().isLoading();
        btnPlayPause.setImageResource(playingNow || loading ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    @Override
    public void onStateChanged() {
        Song cur = PlayerManager.get().current();
        if (cur == null) return;
        if (song == null || !cur.id.equals(song.id)) {
            song = cur;
            updateHeader();
            loadCover();
            loadLyric();
            return;
        }
        boolean playingNow = PlayerManager.get().isPlaying();
        boolean loading = PlayerManager.get().isLoading();
        btnPlayPause.setImageResource(playingNow || loading ? R.drawable.ic_pause : R.drawable.ic_play);
        updateModeAndFavIcons();
    }

    @Override
    public void onProgress(int position, int duration) {
        if (gestureActive) {     // 手势中只记下来，不动视图
            pendPos = position;
            pendDur = duration;
            return;
        }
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
        if (s == null) return;
        // 命中缓存就不发请求，直接出图（含模糊背景）
        android.graphics.Bitmap cached = CoverCache.memory(CoverCache.keyOf(s));
        if (cached != null) {
            applyCover(cached);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = Api.getPicUrl(host, s);
                    final byte[] data = Api.getBytes(url);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                android.graphics.Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                                CoverCache.put(CoverCache.keyOf(s), bmp);
                                coverBig.setAlpha(0f);
                                coverBig.animate().alpha(1f).setDuration(280).start();
                                applyCover(bmp);
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private android.graphics.Bitmap coverBitmap;   // 原图（模糊源）

    private void applyCover(final android.graphics.Bitmap bmp) {
        if (bmp == null) return;
        coverBitmap = bmp;
        coverBig.setImageBitmap(bmp);
        coverBig.setAlpha(1f);
        final ImageView bg = findViewById(R.id.coverBg);
        if (bg == null) return;
        // 原来的特色背景：实时高斯模糊，保持不动
        bg.setImageBitmap(bmp);
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            try {
                bg.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                        40f, 40f, android.graphics.Shader.TileMode.CLAMP));
            } catch (Exception ignored) {
            }
        }
    }

    /** 手势期间冻结 UI 刷新：面板内容不动，硬件纹理才不会每帧重录（背景模糊也就不会重算） */
    private boolean gestureActive = false;
    private int pendPos = -1, pendDur = -1;

    public void onMotionStart() {
        gestureActive = true;
    }

    public void onMotionEnd() {
        gestureActive = false;
        if (pendPos >= 0) {
            int p = pendPos, d = pendDur;
            pendPos = -1;
            onProgress(p, d);
        }
    }

    private void loadLyric() {
        final Song s = song;
        if (s == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<long[]> times = new ArrayList<>();
                final List<String> texts = new ArrayList<>();
                try {
                    String lrc = Api.getLyric(host, s);
                    parseInto(lrc, times, texts);
                } catch (Exception ignored) {
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (s != song) return;
                        lrcTimes.clear();
                        lrcTimes.addAll(times);
                        lrcTexts.clear();
                        lrcTexts.addAll(texts);
                        lyricContainer.removeAllViews();
                        lyricViews.clear();
                        lastHighlight = -1;
                        if (lrcTexts.isEmpty()) {
                            TextView tv = new TextView(host);
                            tv.setText(host.getString(R.string.no_lyric));
                            tv.setTextColor(host.getColor(R.color.light_lyric_dim));
                            tv.setTextSize(13);
                            tv.setGravity(android.view.Gravity.CENTER);
                            tv.setPadding(0, 30, 0, 30);
                            lyricContainer.addView(tv);
                            return;
                        }
                        renderLyricLines();
                        applyHighlightAndScroll(PlayerManager.get().position());
                    }
                });
            }
        }).start();
    }

    private static final java.util.regex.Pattern LRC_TS =
            java.util.regex.Pattern.compile("\\[(\\d+):(\\d+)(?:\\.(\\d+))?\\]");

    private void parseInto(String lrc, List<long[]> times, List<String> texts) {
        if (lrc == null) return;
        String[] lines = lrc.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            java.util.regex.Matcher m = LRC_TS.matcher(line);
            java.util.List<Long> ts = new java.util.ArrayList<>();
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
                ts.add(min * 60 * 1000L + sec * 1000L + ms);
                lastEnd = m.end();
            }
            if (ts.isEmpty()) continue;
            String text = line.substring(lastEnd).trim();
            text = text.replaceAll("^\\[[^\\]]*\\]+", "").trim();
            if (text.isEmpty()) continue;
            for (Long t : ts) {
                times.add(new long[]{t});
                texts.add(text);
            }
        }
    }

    private void renderLyricLines() {
        int dim = themeColor(R.attr.c_lyric_dim);
        for (int i = 0; i < lrcTexts.size(); i++) {
            final int idx = i;
            TextView tv = new TextView(host);
            tv.setText(lrcTexts.get(i));
            tv.setTextSize(15);
            tv.setTextColor(dim);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setPadding(0, dp(7), 0, dp(7));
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
                        if (!moved && idx < lrcTimes.size()) {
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

    private int themeColor(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        host.getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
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
            int active = themeColor(R.attr.c_lyric_active);
            int dim = themeColor(R.attr.c_lyric_dim);
            for (int i = 0; i < lyricViews.size(); i++) {
                TextView tv = lyricViews.get(i);
                if (i == idx) {
                    tv.setTextColor(active);
                    tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    tv.setTextSize(17);
                } else {
                    tv.setTextColor(dim);
                    tv.setTypeface(android.graphics.Typeface.DEFAULT);
                    tv.setTextSize(15);
                }
            }
        }
        scrollTo(position);
    }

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
                smoothScrollLyric(Math.max(0, y));
            }
        });
    }

    private void smoothScrollLyric(int targetY) {
        final int startY = scrollLyric.getScrollY();
        int distance = Math.abs(targetY - startY);
        if (distance < 2) return;
        if (lyricAnimator != null) lyricAnimator.cancel();
        int duration = 260 + Math.min(220, distance / 3);
        lyricAnimator = android.animation.ValueAnimator.ofInt(startY, targetY);
        lyricAnimator.setDuration(duration);
        lyricAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
        lyricAnimator.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                scrollLyric.scrollTo(0, (int) (Integer) a.getAnimatedValue());
            }
        });
        lyricAnimator.start();
    }

    // ===== 手势：横滑切歌（跟手）、下滑关闭 =====
    private float swipeX0, swipeY0;
    private boolean swiping = false;
    private boolean draggingDown = false;
    private boolean downFromCover = false;

    private OnDragDownListener dragDownListener;

    /** 面板在全屏态被下滑时，交给宿主决定怎么收回去 */
    public interface OnDragDownListener {
        void onDragDown(float dy, boolean atBottom);
        void onDragUp(float dy, boolean atBottom);
    }

    public void setOnDragDownListener(OnDragDownListener l) {
        this.dragDownListener = l;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        View seekV = seek;   // 复用字段，别再每帧 findViewById 遍历整棵树
        if (seekV != null) {
            int[] loc = new int[2];
            seekV.getLocationOnScreen(loc);
            float rawY = ev.getRawY();
            if (rawY >= loc[1] - dp(14) && rawY <= loc[1] + seekV.getHeight() + dp(14)) {
                return super.dispatchTouchEvent(ev);
            }
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // 必须用屏幕坐标：面板自己在移动，getY() 的基准会跟着漂，
                // 一漂就形成负反馈——面板下移→坐标变小→面板回弹，看着就是抖/拖影
                swipeX0 = ev.getRawX();
                swipeY0 = ev.getRawY();
                swiping = false;
                draggingDown = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - swipeX0;
                float dy = ev.getRawY() - swipeY0;
                if (!swiping && !draggingDown) {
                    // 任意位置往下拖都算收起；往上推仍然交给歌词滚动
                    if (Math.abs(dy) > dp(8) && Math.abs(dy) > Math.abs(dx) * 1.2f
                            && dy > 0 && dragDownListener != null) {
                        draggingDown = true;
                    } else if (Math.abs(dx) > dp(26) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                        swiping = true;
                    }
                }
                if (draggingDown) {
                    // 恢复到 1:1 实时跟手：手指移多少面板走多少
                    boolean atBottom = ev.getRawY()
                            >= getResources().getDisplayMetrics().heightPixels - dp(10);
                    dragDownListener.onDragDown(Math.max(0f, dy), atBottom);
                    return true;
                }
                if (swiping) {
                    View cover = findViewById(R.id.coverBig);
                    if (cover != null) {
                        float limit = dp(180);
                        float tx = Math.max(-limit, Math.min(limit, dx * 0.55f));
                        cover.setTranslationX(tx);
                        cover.setAlpha(1f - Math.min(Math.abs(tx) / limit, 1f) * 0.35f);
                    }
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (draggingDown) {
                    draggingDown = false;
                    boolean atBottom = ev.getRawY()
                            >= getResources().getDisplayMetrics().heightPixels - dp(10);
                    dragDownListener.onDragUp(Math.max(0f, ev.getRawY() - swipeY0), atBottom);
                    return true;
                }
                if (swiping) {
                    float dx2 = ev.getRawX() - swipeX0;
                    View cover = findViewById(R.id.coverBig);
                    if (cover != null) {
                        cover.animate().translationX(0f).alpha(1f).setDuration(180).start();
                    }
                    if (Math.abs(dx2) > dp(90)) {
                        if (dx2 < 0) PlayerManager.get().next();
                        else PlayerManager.get().prev();
                    }
                    swiping = false;
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void showQueueSheet() {
        final java.util.List<Song> list = PlayerManager.get().getList();
        if (list.isEmpty()) {
            Toast.makeText(host, "播放列表是空的", Toast.LENGTH_SHORT).show();
            return;
        }
        if (queueSheet == null) {
            queueSheet = LayoutInflater.from(host).inflate(R.layout.queue_sheet, this, false);
            addView(queueSheet, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            queueSheet.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideQueueSheet();
                }
            });
            queueSheet.findViewById(R.id.btnSheetClose).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideQueueSheet();
                }
            });
            ((TextView) queueSheet.findViewById(R.id.txtSheetTitle))
                    .setText("播放列表（" + list.size() + " 首）");
            android.widget.ListView lv = queueSheet.findViewById(R.id.queueList);
            final java.util.List<Song> data = new java.util.ArrayList<>(list);
            lv.setAdapter(new SongAdapter(host, data, new SongAdapter.Listener() {
                @Override
                public void onPlay(int position) {
                    PlayerManager.get().play(data.get(position), data, position);
                    hideQueueSheet();
                }

                @Override
                public void onDownload(int position) {
                }

                @Override
                public void onLongPress(int position) {
                }
            }));
        }
        View card0 = queueSheet.findViewById(R.id.sheetCard);
        if (card0.getLayoutParams().height <= 0) {
            card0.getLayoutParams().height =
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
            card0.requestLayout();
        }
        queueSheet.setVisibility(View.VISIBLE);
        View card = queueSheet.findViewById(R.id.sheetCard);
        card.setTranslationY(card.getHeight() > 0 ? card.getHeight() : dp(600));
        card.animate().translationY(0f).setDuration(240).start();
    }

    private void hideQueueSheet() {
        if (queueSheet == null) return;
        View card = queueSheet.findViewById(R.id.sheetCard);
        card.animate().translationY(card.getHeight()).setDuration(200)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        queueSheet.setVisibility(View.GONE);
                    }
                }).start();
    }

    private void downloadCurrent() {
        if (song == null) return;
        Toast.makeText(host, "开始下载：" + song.name, Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String url = Api.getPlayUrl(host, song, 320);
                    if (url.isEmpty()) throw new Exception("直链获取失败");
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url))
                            .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36")
                            .addRequestHeader("Referer", "https://music.163.com/")
                            .setTitle(song.name)
                            .setDescription(song.artist)
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                                    "《" + song.name + "》-" + song.artist + ".mp3");
                    DownloadManager dm = (DownloadManager) host.getSystemService(Context.DOWNLOAD_SERVICE);
                    dm.enqueue(req);
                    OfflineQueue.add(host, song,
                            "CiveMusic/《" + song.name + "》-" + song.artist + ".mp3");
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(host, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    public void close() {
        if (closeListener != null) closeListener.onClose();
    }
}
