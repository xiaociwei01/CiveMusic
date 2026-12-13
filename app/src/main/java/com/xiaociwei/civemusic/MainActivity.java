package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 单 Activity 架构主界面：
 * - contentContainer 里切换 Page（页面），底栏固定不动
 * - 侧滑/菜单打开抽屉
 */
public class MainActivity extends Activity implements PlayerManager.Listener {

    private FrameLayout contentContainer;
    private LinearLayout miniBar;
    /** 页面转场统一时长，和抽屉滑出同速 */
    /** 抽屉滑出/收回的时长，保持不变 */
    private static final int PAGE_MS = 280;
    /** 整屏宽度的页面转场：比抽屉稍长一点，不至于显得赶，也不至于拖 */
    private static final int TRAVEL_MS = 320;

    private int pageMs() {
        return TRAVEL_MS;
    }
    private PlayerPanel playerPanel;
    private boolean panelOpen = false;
    private int barDir = 0;              // 0 未定 1 横向 2 纵向
    private int scrH;
    private boolean barTrack = false;
    private boolean barAnimating = false; // 切歌动画中（防重复）
    private float barDownY = 0f;
    private float barTravel = 1f;   // 手指从底栏滑到屏幕顶的距离
    private View scrim;
    private LinearLayout sideMenu;
    private ImageButton miniPlay, miniMode;
    private TextView miniTitle, miniArtist;
    private final List<Page> stack = new ArrayList<>();
    private boolean menuOpen = false;
    /** 从抽屉进入页面后，返回主界面时恢复抽屉打开状态 */
    private boolean restoreMenuAfterPop = false;
    private boolean skipNextAnimation = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        PlayerManager.ContextHolder.ctx = getApplicationContext();
        // 恢复上次的播放模式（单曲循环 / 随机 / 列表）
        PlayerManager.get().loadMode(this);
        setContentView(R.layout.activity_main_next);

        // 启动时后台刷新服务器配置（热更新：文案/功能介绍/搜索数量/音质等）
        refreshConfig();

        contentContainer = findViewById(R.id.contentContainer);
        miniBar = findViewById(R.id.miniBar);
        applyEdgeToEdge();
        scrH = getResources().getDisplayMetrics().heightPixels;
        scrim = findViewById(R.id.scrim);
        sideMenu = findViewById(R.id.sideMenu);

        // 侧栏宽度 = 屏幕一半（左右等边）
        int half = getResources().getDisplayMetrics().widthPixels / 2;
        sideMenu.getLayoutParams().width = half;
        sideMenu.setTranslationX(-half);
        sideMenu.requestLayout();

        setupMiniBar();
        ensurePlayerPanel();
        setupDrawer();
        showCachedCover();
        // 先读取上次页面（必须在下层 push 之前，否则会被覆盖成 SearchPage）
        String last = getSharedPreferences("nav", 0).getString("page", "");
        Page restored = createPage(last);
        push(new SearchPage(this));
        if (restored != null && !(restored instanceof SearchPage)) {
            skipNextAnimation = true; // 主题切换恢复：不播放页面动画
            push(restored);
        }

        if (PlayerManager.get().current() == null) {
            PlayerManager.get().restoreState(this);
        }
        onStateChanged();
    }

    /** 根据页面 key 重建页面（主题切换后恢复） */
    private Page createPage(String key) {
        if (key == null || key.isEmpty() || "SearchPage".equals(key)) return null;
        switch (key) {
            case "FavoritesPage":
                return new FavoritesPage(this);
            case "PlaylistsPage":
                return new PlaylistsPage(this);
            case "HistoryPage":
                return new HistoryPage(this);
            case "SettingsPage":
                return new SettingsPage(this);
            case "AboutPage":
                return new AboutPage(this);
            case "ChangelogPage":
                return new ChangelogPage(this);
            case "QueuePage":
                return new QueuePage(this);
            default:
                return null;
        }
    }

    private void savePageKey(Page page) {
        if (page == null) return;
        getSharedPreferences("nav", 0).edit()
                .putString("page", page.getClass().getSimpleName()).apply();
    }

    // ===== 页面栈 =====
    /** 从抽屉进入页面：关闭抽屉并记下，返回时恢复 */
    private void openPageFromMenu(Page page) {
        restoreMenuAfterPop = true;
        // 抽屉即时复位，只留一趟干净的 280ms 滑入，不再和收回动画叠加
        resetMenuImmediate();
        push(page);
    }

    public void push(Page page) {
        if (menuOpen) resetMenuImmediate();
        contentContainer.setTranslationX(0f);
        if (!stack.isEmpty()) stack.get(stack.size() - 1).onHide();
        View v = page.onCreateView(getLayoutInflater(), contentContainer);
        int w = getResources().getDisplayMetrics().widthPixels;
        boolean animated = stack.size() > 0 && !skipNextAnimation; // 首次进入/主题恢复不播动画
        skipNextAnimation = false;
        // 旧页左移淡出（如果已有页面）
        if (animated) {
            View old = stack.get(stack.size() - 1).getRoot();
            old.animate().translationX(-w * 0.28f).alpha(0.6f).setDuration(pageMs()).start();
        }
        stack.add(page);
        contentContainer.removeAllViews();
        contentContainer.addView(v);
        if (animated) {
            // 新页从右滑入（整体向左运动）
            v.setTranslationX(w);
            v.animate().translationX(0f).setDuration(pageMs()).start();
        } else {
            v.setTranslationX(0f);
        }
        page.onShow();
        savePageKey(page);
        ensureMiniBarVisible();
    }

    public boolean pop() {
        if (stack.size() <= 1) return false;
        final Page top = stack.remove(stack.size() - 1);
        final boolean fromMenu = restoreMenuAfterPop && stack.size() == 1;
        if (fromMenu) {
            // 返回主界面：和"刚进 APP 左滑出侧边栏"完全同一套动作——
            // 内容整体右移、抽屉滑入、遮罩淡入，同一个时长同一条曲线
            final View topRoot = top.getRoot();
            final Page under = stack.get(stack.size() - 1);
            final View underRoot = under.getRoot();
            contentContainer.removeAllViews();
            contentContainer.addView(underRoot);
            underRoot.setTranslationX(0f);
            underRoot.setAlpha(1f);
            under.onShow();
            savePageKey(under);
            restoreMenuAfterPop = false;

            contentContainer.addView(topRoot);
            contentContainer.setTranslationX(0f);
            topRoot.animate().alpha(0f).setDuration(PAGE_MS)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            contentContainer.removeView(topRoot);
                        }
                    }).start();

            final int pshift = sideMenu.getWidth();
            contentContainer.animate().translationX(pshift).setDuration(PAGE_MS).start();
            sideMenu.animate().translationX(0f).setDuration(PAGE_MS).start();
            scrim.setVisibility(View.VISIBLE);
            scrim.setAlpha(0f);
            scrim.animate().alpha(1f).setDuration(PAGE_MS).start();
            menuOpen = true;
            ensureMiniBarVisible();
            return true;
        }
        int w = getResources().getDisplayMetrics().widthPixels;
        // 当前页右移滑出
        top.getRoot().animate().translationX(w).alpha(0.6f).setDuration(pageMs())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        contentContainer.removeView(top.getRoot());
                    }
                }).start();
        final Page under = stack.get(stack.size() - 1);
        contentContainer.removeAllViews();
        contentContainer.addView(under.getRoot());
        under.getRoot().setTranslationX(-w * 0.28f);
        under.getRoot().setAlpha(0.6f);
        under.getRoot().animate().translationX(0f).alpha(1f).setDuration(pageMs()).start();
        under.onShow();
        savePageKey(under);
        return true;
    }

    @Override
    public void onBackPressed() {
        if (isPanelShowing()) {
            hidePlayerPanel(true);
            return;
        }
        if (menuOpen) {
            closeMenu();
            return;
        }
        if (!pop()) {
            super.onBackPressed();
        }
    }

    // ===== 底栏 =====
    private void setupMiniBar() {
        miniPlay = findViewById(R.id.miniPlay);
        miniMode = findViewById(R.id.miniMode);
        miniTitle = findViewById(R.id.miniTitle);
        miniArtist = findViewById(R.id.miniArtist);

        miniPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().toggle();
            }
        });
        findViewById(R.id.miniPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().prev();
            }
        });
        findViewById(R.id.miniNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().next();
            }
        });
        findViewById(R.id.miniQueue).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQueueSheet();
            }
        });
        miniMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().cycleMode();
                onStateChanged();
            }
        });
        miniBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPlayer();
            }
        });
    }

    public void openPlayer() {
        // 直接用常驻面板展开：歌词/封面早已加载好，不会像新 Activity 那样白等一次
        ensurePlayerPanel();
        if (panelOpen || playerPanel == null) return;
        playerPanel.setVisibility(View.VISIBLE);
        playerPanel.setTranslationY(panelClosedY());
        beginPanelMotion();
        playerPanel.animate().translationY(0f).setDuration(240)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        panelOpen = true;
                        endPanelMotion();
                        if (miniBar != null) miniBar.setVisibility(View.INVISIBLE);
                    }
                }).start();

    }

    private android.os.Handler syncHandler;
    private boolean barBusy = false;

    private void pauseSync() {
        if (syncHandler != null) syncHandler.removeCallbacks(syncTask);
    }

    private void resumeSync() {
        if (syncHandler != null) {
            syncHandler.removeCallbacks(syncTask);
            syncHandler.postDelayed(syncTask, 600);
        }
    }
    private final Runnable syncTask = new Runnable() {
        @Override
        public void run() {
            onStateChanged();
            if (syncHandler != null) syncHandler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        PlayerManager.get().addListener(this);
        onStateChanged();
    }

    @Override
    protected void onPause() {
        super.onPause();
        PlayerManager.get().removeListener(this);
    }

    @Override
    public void onStateChanged() {
        Song cur = PlayerManager.get().current();
        if (cur == null) {
            miniBar.setVisibility(View.GONE);
            return;
        }
        miniBar.setVisibility(View.VISIBLE);
        miniTitle.setText(cur.name);
        miniArtist.setText(cur.subtitle());
        boolean playing = PlayerManager.get().isPlaying();
        boolean loading = PlayerManager.get().isLoading();
        miniPlay.setImageResource(playing || loading ? R.drawable.ic_pause : R.drawable.ic_play);
        int mode = PlayerManager.get().getMode();
        miniMode.setImageResource(mode == PlayerManager.MODE_ONE ? R.drawable.ic_repeat_one
                : mode == PlayerManager.MODE_SHUFFLE ? R.drawable.ic_shuffle
                : R.drawable.ic_repeat);
        loadMiniCover(cur);
        // 队列面板可见时实时刷新
        if (queueSheet != null && queueSheet.getVisibility() == View.VISIBLE) {
            queueData.clear();
            queueData.addAll(PlayerManager.get().getList());
            if (queueAdapter != null) queueAdapter.notifyDataSetChanged();
            ((android.widget.TextView) queueSheet.findViewById(R.id.txtSheetTitle))
                    .setText("播放列表（" + queueData.size() + " 首）");
        }
    }

    private String lastCoverId = "";

    /** 启动时先显示上次缓存的封面（不等网络） */
    private void showCachedCover() {
        try {
            java.io.File f = new java.io.File(getCacheDir(), "last_cover.png");
            if (f.exists()) {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    ((android.widget.ImageView) findViewById(R.id.miniCover)).setImageBitmap(bmp);
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** 封面写入本地缓存 */
    private void saveCoverCache(final android.graphics.Bitmap bmp) {
        if (bmp == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.io.File f = new java.io.File(getCacheDir(), "last_cover.png");
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, fos);
                    fos.close();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private void loadMiniCover(Song s) {
        final android.widget.ImageView cover = findViewById(R.id.miniCover);
        if (s == null) return;
        final String key = CoverCache.keyOf(s);
        if (key == null) return;
        if (key.equals(lastCoverId) && cover.getDrawable() != null) return;
        lastCoverId = key;
        // CoverCache：内存/磁盘命中立刻出图，没有再走网络
        android.graphics.Bitmap mem = CoverCache.memory(key);
        if (mem != null) {
            cover.setImageBitmap(mem);
            saveCoverCache(mem);
            return;
        }
        java.io.File f = CoverCache.fileFor(this, key);
        if (f.exists() && f.length() > 0) {
            android.graphics.Bitmap disk = android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath());
            if (disk != null) {
                CoverCache.put(key, disk);
                cover.setImageBitmap(disk);
                saveCoverCache(disk);
                return;
            }
        }
        cover.setTag(key);
        CoverCache.load(this, s, cover, key);
        saveCoverCache(CoverCache.memory(key));
    }

    @Override
    public void onProgress(int pos, int dur) {
    }

    // ===== 播放列表半屏面板（主界面）=====
    private View queueSheet;
    private SongAdapter queueAdapter;
    private final java.util.List<Song> queueData = new ArrayList<>();

    private void showQueueSheet() {
        final java.util.List<Song> list = PlayerManager.get().getList();
        if (list.isEmpty()) {
            android.widget.Toast.makeText(this, "播放列表是空的", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        android.widget.FrameLayout root = findViewById(android.R.id.content);
        if (queueSheet == null) {
            queueSheet = getLayoutInflater().inflate(R.layout.queue_sheet, root, false);
            root.addView(queueSheet, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            queueSheet.setOnClickListener(v -> hideQueueSheet());
            queueSheet.findViewById(R.id.btnSheetClose).setOnClickListener(v -> hideQueueSheet());
            ((android.widget.TextView) queueSheet.findViewById(R.id.txtSheetTitle))
                    .setText("播放列表（" + list.size() + " 首）");
            queueData.clear();
            queueData.addAll(list);
            android.widget.ListView lv = queueSheet.findViewById(R.id.queueList);
            queueAdapter = new SongAdapter(this, queueData, new SongAdapter.Listener() {
                @Override
                public void onPlay(int position) {
                    java.util.List<Song> snapshot = new java.util.ArrayList<>(queueData);
                    PlayerManager.get().play(snapshot.get(position), snapshot, position);
                    hideQueueSheet();
                }

                @Override
                public void onDownload(int position) {
                }

                @Override
                public void onLongPress(int position) {
                }
            });
            lv.setAdapter(queueAdapter);
        }
        // 实时刷新队列数据（不重建面板）
        queueData.clear();
        queueData.addAll(PlayerManager.get().getList());
        if (queueAdapter != null) queueAdapter.notifyDataSetChanged();
        ((android.widget.TextView) queueSheet.findViewById(R.id.txtSheetTitle))
                .setText("播放列表（" + queueData.size() + " 首）");
        View card = queueSheet.findViewById(R.id.sheetCard);
        android.view.ViewGroup.LayoutParams lp = card.getLayoutParams();
        if (lp.height <= 0) {
            lp.height = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
            card.setLayoutParams(lp);
        }
        queueSheet.setVisibility(View.VISIBLE);
        card.setTranslationY(lp.height);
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

    // ===== 底栏上滑 → 完整播放面板 =====
    // 直接用 PlayerPanel（和播放页是同一个组件、同一份状态），跟手一路拖到全屏，不设终点。

    /** 主界面也铺到状态栏/导航栏下面，拖出来的面板才能和播放页一样全屏 */
    private void applyEdgeToEdge() {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!Theme.isDark(this)) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        try {
            getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
            getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
        int sb = statusBarHeight();
        int nav = navBarHeight();
        if (contentContainer != null) {
            contentContainer.setPadding(0, sb, 0, 0);
        }
        if (miniBar != null && miniBar.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) miniBar.getLayoutParams();
            lp.bottomMargin = dp(18) + nav;
            miniBar.setLayoutParams(lp);
        }
    }

    private int navBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private float menuBarBaseX() {
        return 0f;   // 底栏永远在屏幕原位，横滑切歌也从 0 起算
    }

    /** 页面切换后兜底：面板没开着就必须让底栏可见 */
    private void ensureMiniBarVisible() {
        if (miniBar == null) return;
        if (isPanelShowing()) return;
        if (PlayerManager.get().current() == null) return;
        miniBar.setVisibility(View.VISIBLE);
        miniBar.setAlpha(1f);
        miniBar.setTranslationY(0f);
    }

    private boolean inMiniBar(float rawY) {
        if (miniBar == null || miniBar.getVisibility() != View.VISIBLE) return false;
        if (miniBar.getHeight() == 0) return false;
        int[] loc = new int[2];
        miniBar.getLocationOnScreen(loc);
        return rawY >= loc[1] - dp(8) && rawY <= loc[1] + miniBar.getHeight() + dp(8);
    }

    /** 面板收起时停在底栏底边，而不是屏幕最底端 */
    private float panelClosedY() {
        if (miniBar != null && miniBar.getHeight() > 0) {
            int[] loc = new int[2];
            miniBar.getLocationOnScreen(loc);
            int y = loc[1] + miniBar.getHeight();
            if (y > dp(160) && y <= scrH) return y;
        }
        return scrH - dp(84);
    }

    /** 用位置判断面板是否挡在前面，避免为了隐藏去切 visibility（切一次整棵 relayout 一次） */
    private boolean isPanelShowing() {
        return playerPanel != null && playerPanel.getVisibility() == View.VISIBLE
                && playerPanel.getTranslationY() < panelClosedY() - dp(4);
    }

    private void ensurePlayerPanel() {
        if (playerPanel != null) return;
        playerPanel = new PlayerPanel(this);
        FrameLayout root = findViewById(android.R.id.content);
        root.addView(playerPanel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        playerPanel.setVisibility(View.INVISIBLE);
        playerPanel.setTranslationY(panelClosedY());
        playerPanel.setOnCloseListener(new PlayerPanel.OnCloseListener() {
            @Override
            public void onClose() {
                hidePlayerPanel(true);
            }
        });
        playerPanel.setOnDragDownListener(new PlayerPanel.OnDragDownListener() {
            @Override
            public void onDragDown(float dy, boolean atBottom) {
                if (playerPanel != null) {
                    beginPanelMotion();
                    // 1:1 跟手；一路可以拖到屏幕外，不在底栏位置留边
                    float ty = atBottom ? scrH : Math.min(Math.max(0f, dy), scrH);
                    playerPanel.setTranslationY(ty);

                }
            }

            @Override
            public void onDragUp(float dy, boolean atBottom) {
                if (playerPanel == null) return;
                float closed = panelClosedY();
                if (atBottom || dy > closed * 0.22f) {
                    hidePlayerPanel(true);
                } else {
                    playerPanel.animate().translationY(0f).setDuration(200)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                            .withEndAction(new Runnable() {
                                @Override
                                public void run() {
                                    endPanelMotion();
                                    if (miniBar != null) {
                                        miniBar.setAlpha(0f);
                                        miniBar.setVisibility(View.INVISIBLE);
                                    }
                                }
                            }).start();
                }
            }
        });
        View content = playerPanel.findViewById(R.id.playerContent);
        if (content != null) {
            content.setPadding(content.getPaddingLeft(), dp(14) + statusBarHeight(),
                    content.getPaddingRight(), content.getPaddingBottom() + dp(14));
        }
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    /**
     * 面板运动时只挂一次硬件层。背景已经是静态预模糊图，
     * 没有任何逐帧滤镜，位移时只做纹理平移，不会留拖影。
     */
    private boolean panelMotionOn = false;

    private void beginPanelMotion() {
        if (playerPanel == null || panelMotionOn) return;
        panelMotionOn = true;
        // 不在这帧创建图层（录制全屏+模糊要几十毫秒，起手会顿一下）
        // 手势期间面板自身不刷新，位移就只是变换，模糊不会被重算
        playerPanel.onMotionStart();
    }

    private void endPanelMotion() {
        if (playerPanel == null || !panelMotionOn) return;
        panelMotionOn = false;
        playerPanel.onMotionEnd();
    }

    private void hidePlayerPanel(boolean animate) {
        if (playerPanel == null) return;
        panelOpen = false;
        if (miniBar != null) {
            miniBar.setVisibility(View.VISIBLE);
            miniBar.setTranslationY(0f);
            miniBar.setTranslationX(0f);
            miniBar.setAlpha(1f);   // 直接到位，不再和面板动画抢同一段
        }
        final float endY = scrH * 1.15f;   // 越过屏底一截，杜绝任何边缘残留
        beginPanelMotion();   // 和展开同一套：手势期间冻结刷新
        if (animate) {
            playerPanel.animate().translationY(endY).setDuration(240)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (playerPanel != null) {
                                playerPanel.setTranslationY(endY);
                                // 画面结束后再彻底收走：这时的 relayout 不在动画帧上
                                playerPanel.postDelayed(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (playerPanel != null
                                                && playerPanel.getTranslationY() >= endY - dp(2)) {
                                            playerPanel.setVisibility(View.INVISIBLE);
                                        }
                                        endPanelMotion();
                                    }
                                }, 120);
                            }
                            ensureMiniBarVisible();
                        }
                    }).start();
        } else {
            playerPanel.setTranslationY(endY);
            endPanelMotion();
            ensureMiniBarVisible();
        }
    }

    /** 底栏左右滑切歌：整块滑出、整块滑入，全程纯位移，不做透明度叠化（叠化最容易留拖影） */
    private void swipeBarSong(final boolean next) {
        if (miniBar == null || barAnimating) return;
        barAnimating = true;
        // 兜底：动画被中断（页面切换/视图重建）时也要解锁，otherwise 底栏会彻底划不动
        miniBar.postDelayed(new Runnable() {
            @Override
            public void run() {
                barAnimating = false;
            }
        }, 600);
        final int w = getResources().getDisplayMetrics().widthPixels;
        if (next) PlayerManager.get().next();
        else PlayerManager.get().prev();
        onStateChanged();
        miniBar.animate().translationX(next ? -w : w)
                .withLayer().setDuration(170).start();
        miniBar.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (miniBar == null) {
                    barAnimating = false;
                    return;
                }
                miniBar.setTranslationX((next ? w : -w) + menuBarBaseX());
                miniBar.animate().translationX(menuBarBaseX())
                        .withLayer().setDuration(220)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                barAnimating = false;
                            }
                        }).start();
            }
        }, 175);
    }

    // ===== 抽屉 =====

    /**
     * 顶栏 / 侧栏内容块 / 底栏 三段的间距等分。
     * 全部按实测像素算（getLocationOnScreen），不看 dp、不猜比例，任何 dpi 和分辨率都成立。
     */
    private void layoutSideMenu() {
        View block = findViewById(R.id.menuBlock);
        View space = findViewById(R.id.menuTopSpace);
        if (block == null || space == null) return;
        int blockH = block.getHeight();
        if (blockH == 0 || sideMenu.getHeight() == 0) return;

        int[] sm = new int[2];
        sideMenu.getLocationOnScreen(sm);

        // 上边界：顶栏底边
        int topY;
        View topbar = findViewById(R.id.topbar);
        if (topbar != null && topbar.isShown() && topbar.getHeight() > 0) {
            int[] t = new int[2];
            topbar.getLocationOnScreen(t);
            topY = t[1] + topbar.getHeight() - sm[1];
        } else {
            // 当前页面没有自己的顶栏，按状态栏 + 顶栏标准高度兜底
            int statusBar = 0;
            try {
                android.graphics.Rect r = new android.graphics.Rect();
                getWindow().getDecorView().getWindowVisibleDisplayFrame(r);
                statusBar = r.top;
            } catch (Exception ignored) {
            }
            topY = statusBar + dp(76) - sm[1];
        }

        // 下边界：底栏顶边；没歌时底栏是 GONE，按底栏标准高度兜底，避免块掉到底
        int bottomY = sideMenu.getHeight() - dp(72);
        if (miniBar != null && miniBar.getVisibility() == View.VISIBLE && miniBar.getHeight() > 0) {
            int[] b = new int[2];
            miniBar.getLocationOnScreen(b);
            bottomY = b[1] - sm[1];
        }

        // 中间只有两段空白，等分
        int gap = (bottomY - topY - blockH) / 2;
        if (gap < 0) gap = 0;
        int target = topY + gap - sideMenu.getPaddingTop();
        if (target < 0) target = 0;

        if (Math.abs(space.getHeight() - target) > 1) {
            space.getLayoutParams().height = target;
            space.requestLayout();
        }
    }

    private void setupDrawer() {
        // 只算一次：放进 onGlobalLayout 会和 requestLayout 形成死循环，菜单会上下跳
        sideMenu.post(new Runnable() {
            @Override
            public void run() {
                layoutSideMenu();
            }
        });

        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
            }
        });
        findViewById(R.id.menuFavorites).setOnClickListener(v -> openPageFromMenu(new FavoritesPage(this)));
        findViewById(R.id.menuPlaylists).setOnClickListener(v -> openPageFromMenu(new PlaylistsPage(this)));
        findViewById(R.id.menuHistory).setOnClickListener(v -> openPageFromMenu(new HistoryPage(this)));
        findViewById(R.id.menuSettings).setOnClickListener(v -> openPageFromMenu(new SettingsPage(this)));
        findViewById(R.id.menuAbout).setOnClickListener(v -> openPageFromMenu(new AboutPage(this)));
    }

    public void openMenu() {
        menuOpen = true;
        layoutSideMenu();
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate().alpha(1f).setDuration(250).start();
        contentContainer.animate().translationX(sideMenu.getWidth()).setDuration(280).start();
        sideMenu.animate().translationX(0f).setDuration(280).start();
        // 底栏固定在原位，不跟抽屉走
        if (miniBar != null) miniBar.setTranslationX(0f);
    }

    /** 无动画复位：页面切换前用，避免 menuOpen 残留把底栏手势吃掉 */
    private void resetMenuImmediate() {
        menuOpen = false;
        scrim.animate().cancel();
        scrim.setAlpha(0f);
        scrim.setVisibility(View.GONE);
        contentContainer.animate().cancel();
        sideMenu.animate().cancel();
        contentContainer.setTranslationX(0f);
        sideMenu.setTranslationX(-sideMenu.getWidth());
        if (miniBar != null) miniBar.setTranslationX(0f);
    }

    public void closeMenu() {
        if (!menuOpen) return;
        menuOpen = false;
        // 内容与抽屉同步左移（同一条隐形分界线，同时移动）
        contentContainer.animate().cancel();
        contentContainer.animate().translationX(0f).setDuration(280).start();
        sideMenu.animate().translationX(-sideMenu.getWidth()).setDuration(280).start();
        if (miniBar != null) miniBar.setTranslationX(0f);
        scrim.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
            @Override
            public void run() {
                scrim.setVisibility(View.GONE);
            }
        }).start();
    }

    // 侧滑手势
    private float swipeX0, swipeY0;
    private boolean swipeTracking, swipeFired;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (menuOpen) {
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    swipeX0 = ev.getX();
                    swipeY0 = ev.getY();
                    barTrack = inMiniBar(ev.getRawY());
                    barDir = 0;
                    barDownY = ev.getY();
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (barTrack) {
                        float up = barDownY - ev.getY();
                        float ddx = ev.getX() - swipeX0;
                        if (barDir == 0) {
                            if (Math.abs(ddx) > dp(12) && Math.abs(ddx) >= Math.abs(up)) barDir = 1;
                        }
                        if (barDir == 1) {
                            float limit = getResources().getDisplayMetrics().widthPixels * 0.5f;
                            float tx = Math.max(-limit, Math.min(limit, ddx));
                            if (miniBar != null) miniBar.setTranslationX(menuBarBaseX() + tx);
                            return true;
                        }
                    }
                    if (swipeX0 - ev.getX() > dp(70) && Math.abs(ev.getY() - swipeY0) < dp(140)) {
                        closeMenu();
                        return true;
                    }
                    break;
                default:
                    if (barDir == 1) {
                        float dxEnd = ev.getX() - swipeX0;
                        if (Math.abs(dxEnd) > dp(70)) {
                            swipeBarSong(dxEnd < 0);
                        } else if (miniBar != null) {
                            miniBar.animate().translationX(menuBarBaseX()).setDuration(170).start();
                        }
                        barDir = 0;
                        barTrack = false;
                        return true;
                    }
                    barDir = 0;
                    barTrack = false;
                    break;
            }
            return super.dispatchTouchEvent(ev);
        }
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                swipeX0 = ev.getX();
                swipeY0 = ev.getY();
                swipeTracking = !inMiniBar(ev.getRawY());
                swipeFired = false;
                // 底栏：起手落在迷你条上才跟踪
                barTrack = inMiniBar(ev.getRawY());
                barDir = 0;
                barDownY = ev.getY();
                if (barTrack && miniBar != null) {
                    int[] loc = new int[2];
                    miniBar.getLocationOnScreen(loc);
                    barTravel = Math.max(dp(240), loc[1]);
                    pauseSync();
                }
                break;
            case android.view.MotionEvent.ACTION_MOVE:
                // 侧栏手势优先：左 30% 起手右滑，先于底栏横滑/上滑判定
                if (swipeTracking && !swipeFired) {
                    float sdx = ev.getX() - swipeX0;
                    float sdy = Math.abs(ev.getY() - swipeY0);
                    if (sdx > dp(16) && sdx > sdy * 1.2f) {
                        swipeFired = true;
                        barTrack = false;
                        barDir = 0;
                        if (miniBar != null) miniBar.setTranslationX(0f);
                        openMenu();
                        return true;
                    }
                }
                if (barTrack) {
                    float up = barDownY - ev.getY();
                    float ddx = ev.getX() - swipeX0;
                    // 方向锁：谁先走够 10dp 就锁死，横的只切歌，纵的才拉播放页
                    if (barDir == 0) {
                        // 只保留横向切歌，纵向拉面板已经砍掉
                        if (Math.abs(ddx) > dp(8) && Math.abs(ddx) >= Math.abs(up)) barDir = 1;
                    }
                    if (barDir == 1) {
                        float limit = getResources().getDisplayMetrics().widthPixels * 0.55f;
                        float tx = Math.max(-limit, Math.min(limit, ddx));
                        if (miniBar != null) {
                            miniBar.setTranslationX(tx);
                        }
                        return true;
                    }
                }
                break;
            default:

                if (barTrack) resumeSync();
                if (barDir == 1) {
                    float dxEnd = ev.getX() - swipeX0;
                    if (Math.abs(dxEnd) > dp(70)) {
                        swipeBarSong(dxEnd < 0);      // 从当前位置直接滑出去，不回弹
                    } else if (miniBar != null) {
                        miniBar.animate().translationX(0f).alpha(1f).setDuration(170).start();
                    }
                    barDir = 0;
                    barTrack = false;
                    return true;
                }
                barTrack = false;
                barDir = 0;
                swipeTracking = false;
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    /** 后台拉取服务器配置，刷新本地缓存（各页面读缓存即可生效） */
    private void refreshConfig() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Config cfg = Config.load(MainActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (cfg != null && cfg.accent != 0) {
                                // 主题色热更新（搜索按钮等 accent 控件）
                            }
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
