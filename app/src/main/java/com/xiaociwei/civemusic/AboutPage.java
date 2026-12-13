package com.xiaociwei.civemusic;

import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** 关于页（Page） */
public class AboutPage extends Page {

    private static final String REPO_URL = "https://github.com/xiaociwei01/CiveMusic";
    private static final String PROFILE_URL = "https://github.com/xiaociwei01";

    public AboutPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_about, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        ((TextView) root.findViewById(R.id.txtAboutVersion)).setText(
                "Version " + BuildConfig.VERSION_NAME);
        ((TextView) root.findViewById(R.id.txtLatestVersion)).setText("v" + BuildConfig.VERSION_NAME);

        View.OnClickListener toChangelog = v -> host.push(new ChangelogPage(host));
        root.findViewById(R.id.rowIntro).setOnClickListener(toChangelog);
        root.findViewById(R.id.rowChangelog).setOnClickListener(v -> UpdateUtil.check(host));
        root.findViewById(R.id.rowGithub).setOnClickListener(v -> openUrl(REPO_URL));
        root.findViewById(R.id.rowProfile).setOnClickListener(v -> openUrl(PROFILE_URL));
        root.findViewById(R.id.rowLicense).setOnClickListener(v -> showLicense());

        ((TextView) root.findViewById(R.id.txtAboutFooter)).setText("Made by LouFung");
        applyHotConfig();
        return root;
    }

    /** 关于页文案热更新 */
    private void applyHotConfig() {
        try {
            Config cfg = Config.loadCached(host);
            if (cfg == null) return;
            if (cfg.aboutTitle != null && !cfg.aboutTitle.trim().isEmpty()) {
                android.widget.TextView name = root.findViewById(R.id.txtAboutName);
                if (name != null) name.setText(cfg.aboutTitle);
            }
            if (cfg.aboutFooter != null && !cfg.aboutFooter.trim().isEmpty()) {
                android.widget.TextView footer = root.findViewById(R.id.txtAboutFooter);
                if (footer != null) footer.setText(cfg.aboutFooter);
            }
        } catch (Exception ignored) {
        }
    }

    private void openUrl(String url) {
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private void showLicense() {
        RoundedDialog dlg = new RoundedDialog(host);
        dlg.setTitle("MIT License");
        android.widget.ScrollView sv = new android.widget.ScrollView(host);
        TextView tv = new TextView(host);
        tv.setText("MIT License\n\n"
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
                + "SOFTWARE.");
        tv.setTextSize(13);
        tv.setLineSpacing(6, 1f);
        sv.addView(tv);
        dlg.setContentView(sv);
        dlg.setButtons("关闭", null, null, null);
        dlg.show();
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
