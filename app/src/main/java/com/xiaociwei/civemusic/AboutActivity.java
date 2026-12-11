package com.xiaociwei.civemusic;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** 关于：正式介绍（文案支持服务器热更新） */
public class AboutActivity extends Activity {

    private static final String DEFAULT_DESC =
            "CiveMusic 是一款自用的音乐播放应用。\n\n" +
            "· 搜索：来自自建的 Meting 服务（网易云音乐公开接口）\n" +
            "· 播放/歌词/收藏/歌单：全部在设备端完成，数据仅保存在本机\n" +
            "· 下载与离线缓存：保存到设备 Music/CiveMusic 目录\n" +
            "· 系统集成：MediaSession 媒体会话，支持锁屏与控制中心控制\n\n" +
            "技术栈：Android 原生（Java）、SQLite、MediaSession。\n" +
            "服务端：Termux · Meting · Cloudflare Tunnel。";

    private TextView txtTitle;
    private TextView txtDesc;
    private TextView txtFooter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_about);

        txtTitle = findViewById(R.id.txtAboutTitle);
        txtDesc = findViewById(R.id.txtAboutDesc);
        txtFooter = findViewById(R.id.txtAboutFooter);

        ((TextView) findViewById(R.id.txtAboutVersion)).setText(
                "版本 v" + BuildConfig.VERSION_NAME + "（build " + BuildConfig.VERSION_CODE + "）");

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // 先应用缓存，再后台刷新
        apply(Config.loadCached(this));
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Config cfg = Config.load(AboutActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        apply(cfg);
                    }
                });
            }
        }).start();
    }

    private void apply(Config cfg) {
        if (cfg == null) return;
        txtTitle.setText(cfg.aboutTitle != null && !cfg.aboutTitle.isEmpty()
                ? cfg.aboutTitle : "CiveMusic");
        txtDesc.setText(cfg.aboutDesc != null && !cfg.aboutDesc.isEmpty()
                ? cfg.aboutDesc : DEFAULT_DESC);
        txtFooter.setText(cfg.aboutFooter != null && !cfg.aboutFooter.isEmpty()
                ? cfg.aboutFooter : "Made by LouFung");
    }
}
