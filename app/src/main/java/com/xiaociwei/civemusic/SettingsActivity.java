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
public class SettingsActivity extends Activity {

    private TextView txtVersion;
    private TextView txtStatus;

    private BroadcastReceiver downloadReceiver;
    private long pendingDownloadId = -1;

    @Override
    protected void onCreate(Bundle state) {
        Theme.apply(this);
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        txtVersion = findViewById(R.id.txtVersion);
        txtStatus = findViewById(R.id.txtStatus);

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

        findViewById(R.id.btnCheckUpdate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkUpdate();
            }
        });

        downloadReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id == pendingDownloadId) {
                    installDownloaded(id);
                }
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadReceiver, filter);
        }
    }

    private void applyTheme(String mode) {
        Theme.setMode(this, mode);
        recreate();
    }

    private void checkUpdate() {
        txtStatus.setText("检查更新中...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject v = Api.getVersion(SettingsActivity.this);
                    final int remoteCode = v.optInt("versionCode", BuildConfig.VERSION_CODE);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (remoteCode <= BuildConfig.VERSION_CODE) {
                                txtStatus.setText("已是最新版");
                                return;
                            }
                            final String apkUrl = v.optString("apkUrl", "");
                            final String changelog = v.optString("changelog", "");
                            final String versionName = v.optString("versionName", "");
                            if (apkUrl.isEmpty()) {
                                txtStatus.setText("新版本配置缺少 apkUrl");
                                return;
                            }
                            txtStatus.setText("发现新版本 v" + versionName);
                            new AlertDialog.Builder(SettingsActivity.this)
                                    .setTitle("发现新版本 v" + versionName)
                                    .setMessage(changelog.isEmpty() ? "要下载安装吗？" : changelog)
                                    .setPositiveButton("下载", new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            downloadApk(apkUrl, versionName);
                                        }
                                    })
                                    .setNegativeButton("稍后", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtStatus.setText("检查失败：" + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void downloadApk(String apkUrl, String versionName) {
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(apkUrl))
                    .setTitle("CiveMusic " + versionName)
                    .setDescription("正在下载新版本")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                            "CiveMusic-" + versionName + ".apk")
                    .setMimeType("application/vnd.android.package-archive");
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            pendingDownloadId = dm.enqueue(req);
            txtStatus.setText("下载中…完成后会自动弹出安装");
        } catch (Exception e) {
            txtStatus.setText("下载启动失败：" + e.getMessage());
        }
    }

    private void installDownloaded(long downloadId) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Uri uri = dm.getUriForDownloadedFile(downloadId);
            if (uri == null) {
                txtStatus.setText("下载完成，请到文件管理器安装");
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            txtStatus.setText("安装拉起失败：" + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (downloadReceiver != null) unregisterReceiver(downloadReceiver);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
