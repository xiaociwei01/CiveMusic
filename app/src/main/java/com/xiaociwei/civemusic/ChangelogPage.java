package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 更新日志页（Page） */
public class ChangelogPage extends Page {

            private static final String[][] LOGS = {
            {"v1.1", "2026-12-13",
                    "· 单 Activity 架构，底栏固定不动\n"
                            + "· 底栏左右滑动切歌（跟手）\n"
                            + "· 点击底栏展开播放面板（无白屏）\n"
                            + "· 搜索历史 / 播放历史\n"
                            + "· 存储空间管理（数据/音乐缓存）\n"
                            + "· 封面缓存 + 列表错位修复"},
            {"v1.0.2", "2026-12-12",
                    "· 通知栏系统媒体卡 + 超级岛\n"
                            + "· 修复快速切歌信息错配\n"
                            + "· 前台服务保活"},
            {"v1.0.1", "2026-12-11",
                    "· 关于页精简\n"
                            + "· 图标居中"},
            {"v1.0.0", "2026-12-11",
                    "· 首个正式版"}
    };

    public ChangelogPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_changelog, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        LinearLayout container = root.findViewById(R.id.changelogContainer);
        Config cfg = Config.loadCached(host);
        if (cfg.changelog != null && !cfg.changelog.trim().isEmpty()) {
            // 服务器下发的功能介绍（热更新）
            container.addView(buildEntry("功能介绍", "", cfg.changelog));
        } else {
            for (String[] log : LOGS) {
                container.addView(buildEntry(log[0], log[1], log[2]));
            }
        }
        return root;
    }

    private View buildEntry(String version, String date, String content) {
        LinearLayout block = new LinearLayout(host);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        block.setLayoutParams(lp);
        block.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(host);
        title.setText("CiveMusic " + version);
        title.setTextSize(15);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        android.util.TypedValue tv = new android.util.TypedValue();
        host.getTheme().resolveAttribute(R.attr.c_text, tv, true);
        title.setTextColor(tv.data);
        block.addView(title);

        TextView dateTv = new TextView(host);
        dateTv.setText(date);
        dateTv.setTextSize(12);
        host.getTheme().resolveAttribute(R.attr.c_muted, tv, true);
        dateTv.setTextColor(tv.data);
        dateTv.setPadding(0, dp(3), 0, dp(8));
        block.addView(dateTv);

        TextView body = new TextView(host);
        body.setText(content);
        body.setTextSize(13);
        body.setLineSpacing(dp(4), 1f);
        host.getTheme().resolveAttribute(R.attr.c_text, tv, true);
        body.setTextColor(tv.data);
        block.addView(body);
        return block;
    }

    private int dp(int v) {
        return Math.round(host.getResources().getDisplayMetrics().density * v);
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
