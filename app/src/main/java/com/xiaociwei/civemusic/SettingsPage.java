package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** 设置页（Page） */
public class SettingsPage extends Page {

    public SettingsPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_settings, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        ((TextView) root.findViewById(R.id.txtVersion)).setText(
                "CiveMusic " + BuildConfig.VERSION_NAME + "（" + BuildConfig.VERSION_CODE + "）");

        root.findViewById(R.id.btnClearCache).setOnClickListener(v -> host.push(new StoragePage(host)));
        root.findViewById(R.id.btnThemeLight).setOnClickListener(v -> applyTheme("light"));
        root.findViewById(R.id.btnThemeDark).setOnClickListener(v -> applyTheme("dark"));
        root.findViewById(R.id.btnThemeSystem).setOnClickListener(v -> applyTheme("system"));
        return root;
    }

    private void applyTheme(String mode) {
        Theme.setMode(host, mode);
        host.recreate();
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
