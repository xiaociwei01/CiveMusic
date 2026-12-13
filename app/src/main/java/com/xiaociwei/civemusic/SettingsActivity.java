package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import org.json.JSONObject;

/** 设置页：主题切换 + 检查更新 */
public class SettingsActivity extends BaseActivity {

    private TextView txtVersion;


    @Override
    protected void onCreate(Bundle state) {
        Theme.apply(this);
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        txtVersion = findViewById(R.id.txtVersion);

        txtVersion.setText("当前版本：v" + BuildConfig.VERSION_NAME + "（code " + BuildConfig.VERSION_CODE + "）");

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnThemeLight).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyTheme("light");
            }
        });
        findViewById(R.id.btnThemeDark).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyTheme("dark");
            }
        });
        findViewById(R.id.btnThemeSystem).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyTheme("system");
            }
        });


    }

    private void applyTheme(String mode) {
        Theme.setMode(this, mode);
        recreate();
    }



}
