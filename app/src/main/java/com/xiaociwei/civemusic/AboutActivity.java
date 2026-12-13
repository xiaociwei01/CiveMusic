package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** 关于：图标 + 版本 + 功能介绍 / 版本更新 / GitHub / 个人主页 / 开源协议 */
public class AboutActivity extends BaseActivity {

    private static final String REPO_URL = "https://github.com/xiaociwei01/CiveMusic";
    private static final String PROFILE_URL = "https://github.com/xiaociwei01";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_about);

        ((TextView) findViewById(R.id.txtAboutVersion)).setText(
                "Version " + BuildConfig.VERSION_NAME);
        ((TextView) findViewById(R.id.txtLatestVersion)).setText("v" + BuildConfig.VERSION_NAME);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        View.OnClickListener openChangelog = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(AboutActivity.this, ChangelogActivity.class));
            }
        };
        findViewById(R.id.rowIntro).setOnClickListener(openChangelog);
        // 版本更新：直接检查更新（原设置页功能已迁移到这里）
        findViewById(R.id.rowChangelog).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UpdateUtil.check(AboutActivity.this);
            }
        });

        findViewById(R.id.rowGithub).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(REPO_URL);
            }
        });
        findViewById(R.id.rowProfile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(PROFILE_URL);
            }
        });
        findViewById(R.id.rowLicense).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLicense();
            }
        });

        // 页脚（支持热更新覆盖）
        final TextView footer = findViewById(R.id.txtAboutFooter);
        Config cached = Config.loadCached(this);
        footer.setText(cached.aboutFooter != null && !cached.aboutFooter.isEmpty()
                ? cached.aboutFooter : "Made by LouFung");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Config cfg = Config.load(AboutActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (cfg.aboutFooter != null && !cfg.aboutFooter.isEmpty()) {
                            footer.setText(cfg.aboutFooter);
                        }
                    }
                });
            }
        }).start();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private void showLicense() {
        String text = "MIT License\n\n"
                + "Copyright (c) 2026 LouFung\n\n"
                + "Permission is hereby granted, free of charge, to any person obtaining a copy "
                + "of this software and associated documentation files (the \"Software\"), to deal "
                + "in the Software without restriction, including without limitation the rights "
                + "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
                + "copies of the Software, and to permit persons to whom the Software is "
                + "furnished to do so, subject to the following conditions:\n\n"
                + "The above copyright notice and this permission notice shall be included in all "
                + "copies or substantial portions of the Software.\n\n"
                + "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR "
                + "IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, "
                + "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE "
                + "AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER "
                + "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, "
                + "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE "
                + "SOFTWARE.";
        RoundedDialog dlg = new RoundedDialog(this);
        dlg.setTitle("MIT License");
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setLineSpacing(6, 1f);
        android.util.TypedValue tvv = new android.util.TypedValue();
        getTheme().resolveAttribute(R.attr.c_text, tvv, true);
        tv.setTextColor(tvv.data);
        sv.addView(tv);
        sv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, dp(360)));
        dlg.setContentView(sv);
        dlg.setButtons("关闭", null, null, null);
        dlg.show();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
