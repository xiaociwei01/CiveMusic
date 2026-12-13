package com.xiaociwei.civemusic;

import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 搜索页（单 Activity 架构） */
public class SearchPage extends Page implements SongAdapter.Listener {

    private static final String PREF_SEARCH = "search_history";
    private static final int HISTORY_MAX_DEFAULT = 5;

    private EditText editQuery;
    private ListView listSongs;
    private TextView txtEmpty;
    private SongAdapter adapter;
    private final List<Song> songs = new ArrayList<>();
    private HorizontalScrollView historyScroll;
    private boolean chipsAttached = false;
    private LinearLayout historyChips;

    public SearchPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.page_search, parent, false);
        editQuery = root.findViewById(R.id.editQuery);
        listSongs = root.findViewById(R.id.listSongs);
        txtEmpty = root.findViewById(R.id.txtEmpty);

        adapter = new SongAdapter(host, songs, this);
        setupHistoryChips();
        try {
            android.view.animation.LayoutAnimationController lac =
                    android.view.animation.AnimationUtils.loadLayoutAnimation(host, R.anim.layout_row_in);
            listSongs.setLayoutAnimation(lac);
        } catch (Exception ignored) {
        }
        listSongs.setAdapter(adapter);

        root.findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openMenu();
            }
        });
        root.findViewById(R.id.btnSearch).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch();
            }
        });
        editQuery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistoryChips();
            }
        });
        editQuery.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    showHistoryChips();
                } else {
                    hideHistoryChips();
                }
            }
        });
        editQuery.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(android.widget.TextView v, int actionId, android.view.KeyEvent e) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                        || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                        || (e != null && e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    doSearch();
                    return true;
                }
                return false;
            }
        });
        // 不自动搜索：只在点「搜索」或回车时请求
        applyHotConfig();
        return root;
    }

    @Override
    public void onShow() {
        applyHotConfig();
        // 平时不露脸，点了输入框才出来
        hideHistoryChips();
    }

    // ===== 搜索 =====
    private void doSearch() {
        final String q = editQuery.getText().toString().trim();
        if (q.isEmpty()) return;
        hideHistoryChips();
        txtEmpty.setVisibility(View.GONE);
        final String cached = SearchCache.load(host, q);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Song> list;
                    if (cached != null) {
                        list = Api.parseSearch(cached);
                    } else {
                        final String raw = Api.searchRaw(host, q);
                        SearchCache.save(host, q, raw);
                        list = Api.parseSearch(raw);
                    }
                    host.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            songs.clear();
                            songs.addAll(list);
                            adapter.notifyDataSetChanged();
                            saveSearchHistory(q);
                            txtEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                            if (list.isEmpty()) txtEmpty.setText("没搜到，换个关键词试试");
                        }
                    });
                } catch (final Exception e) {
                    host.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtEmpty.setVisibility(View.VISIBLE);
                            txtEmpty.setText("搜索失败：" + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    // ===== 搜索历史 chip =====
    private void setupHistoryChips() {
        if (historyScroll == null) {
            historyScroll = new HorizontalScrollView(host);
            historyScroll.setHorizontalScrollBarEnabled(false);
            historyChips = new LinearLayout(host);
            historyChips.setOrientation(LinearLayout.HORIZONTAL);
            int pad = dp(12);
            historyChips.setPadding(pad, dp(10), pad, dp(10));
            historyScroll.addView(historyChips);
            historyScroll.setVisibility(View.VISIBLE);
        }
        if (!chipsAttached) {
            listSongs.addHeaderView(historyScroll);
            chipsAttached = true;
        }
    }

    /**
     * 收起搜索历史。
     * 注意：不能只 setVisibility(GONE)——ListView 的 header 在 GONE 时不参与 measure，
     * 会保留上一次的 measuredHeight，于是第一首歌前面留一大片空。
     * 必须真正 removeHeaderView，让 ListView 重排。
     */
    private void hideHistoryChips() {
        if (historyScroll == null || !chipsAttached) return;
        try {
            listSongs.removeHeaderView(historyScroll);
        } catch (Exception ignored) {
        }
        chipsAttached = false;
    }

    private void showHistoryChips() {
        android.content.SharedPreferences sp = host.getSharedPreferences(PREF_SEARCH, 0);
        String raw = sp.getString("list", "");
        List<String> items = new ArrayList<>();
        for (String x : raw.split("\n")) {
            if (!x.trim().isEmpty()) items.add(x.trim());
        }
        if (items.isEmpty()) return;
        setupHistoryChips();
        historyChips.removeAllViews();
        for (final String item : items) {
            TextView chip = new TextView(host);
            chip.setText(item);
            chip.setTextSize(13);
            android.util.TypedValue tv = new android.util.TypedValue();
            host.getTheme().resolveAttribute(R.attr.c_text, tv, true);
            chip.setTextColor(tv.data);
            chip.setBackgroundResource(R.drawable.bg_search_pill);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
            lp.setMargins(0, 0, dp(8), 0);
            chip.setLayoutParams(lp);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    editQuery.setText(item);
                    editQuery.setSelection(item.length());
                    doSearch();
                }
            });
            historyChips.addView(chip);
        }
        historyScroll.setVisibility(View.VISIBLE);
    }

    private void saveSearchHistory(String q) {
        if (q == null || q.trim().isEmpty()) return;
        q = q.trim();
        android.content.SharedPreferences sp = host.getSharedPreferences(PREF_SEARCH, 0);
        String raw = sp.getString("list", "");
        List<String> items = new ArrayList<>();
        for (String x : raw.split("\n")) {
            if (!x.trim().isEmpty()) items.add(x.trim());
        }
        items.remove(q);
        items.add(0, q);
        int max = Math.max(1, Math.min(20, Config.loadCached(host).historyMax));
        while (items.size() > max) items.remove(items.size() - 1);
        sp.edit().putString("list", String.join("\n", items)).apply();
    }

    private int dp(int v) {
        return Math.round(host.getResources().getDisplayMetrics().density * v);
    }

    // ===== 列表交互 =====
    @Override
    public void onPlay(int position) {
        List<Song> data = new ArrayList<>(songs);
        // 直接播放，不跳播放页（页面由迷你条进入，与 1.0.2 一致）
        PlayerManager.get().play(data.get(position), data, position);
    }

    @Override
    public void onDownload(int position) {
    }

    @Override
    public void onLongPress(int position) {
        PlaylistPicker.show(host, songs.get(position));
    }

    /** 应用热更新配置（欢迎语/搜索提示/主题色） */
    private void applyHotConfig() {
        try {
            Config cfg = Config.loadCached(host);
            if (cfg == null) return;
            if (cfg.welcome != null && !cfg.welcome.trim().isEmpty()) {
                android.widget.TextView tv = root.findViewById(R.id.txtEmpty);
                if (tv != null) tv.setText(cfg.welcome);
            }
            if (cfg.searchHint != null && !cfg.searchHint.trim().isEmpty() && editQuery != null) {
                editQuery.setHint(cfg.searchHint);
            }
            if (cfg.accent != 0) {
                android.view.View btn = root.findViewById(R.id.btnSearch);
                if (btn != null) {
                    btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(cfg.accent));
                }
            }
        } catch (Exception ignored) {
        }
    }
}
