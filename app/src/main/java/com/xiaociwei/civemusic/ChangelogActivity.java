package com.xiaociwei.civemusic;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 更新日志：当前版本介绍 + 历史版本列表（微信"功能介绍"同款） */
public class ChangelogActivity extends BaseActivity {

    private static final String[][] LOGS = {
            // 版本, 日期, 内容
            {"v1.0.2", "2026-12-12",
                    "· 通知栏升级为系统媒体卡：大卡片 + 超级岛（澎湃 OS 4）\n"
                            + "· 修复快速切歌时通知两行信息错配\n"
                            + "· 底栏与播放页/通知栏状态同步\n"
                            + "· 前台服务保活，切后台不中断播放\n"
                            + "· 白底新图标 + 状态栏声波图标\n"
                            + "· 顶栏/底栏玻璃样式统一"},
            {"v1.0.1", "2026-12-11",
                    "· 关于页精简\n"
                            + "· App 图标居中\n"
                            + "· 搜索键独立、播放列表列表页\n"
                            + "· 修复二重奏、切歌空白、列表图标错位"},
            {"v1.0.0", "2026-12-11",
                    "· 首个正式版\n"
                            + "· 搜索/播放/歌词/收藏/歌单/离线\n"
                            + "· 通知栏控制、播放模式、深浅主题\n"
                            + "· 热更新 + 应用内更新"}
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_changelog);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        LinearLayout container = findViewById(R.id.changelogContainer);
        for (String[] log : LOGS) {
            container.addView(buildEntry(log[0], log[1], log[2]));
        }
    }

    private View buildEntry(String version, String date, String content) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        block.setLayoutParams(lp);
        block.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("CiveMusic " + version + " 主要更新");
        title.setTextSize(15);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        // 主题色文字
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.c_text, tv, true);
        title.setTextColor(tv.data);
        block.addView(title);

        TextView dateTv = new TextView(this);
        dateTv.setText(date);
        dateTv.setTextSize(12);
        getTheme().resolveAttribute(R.attr.c_muted, tv, true);
        dateTv.setTextColor(tv.data);
        dateTv.setPadding(0, dp(3), 0, dp(8));
        block.addView(dateTv);

        TextView body = new TextView(this);
        body.setText(content);
        body.setTextSize(13);
        body.setLineSpacing(dp(4), 1f);
        getTheme().resolveAttribute(R.attr.c_text, tv, true);
        body.setTextColor(tv.data);
        block.addView(body);

        return block;
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
