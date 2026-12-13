package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

import org.json.JSONObject;

/** 检查更新（关于页「版本更新」使用） */
public class UpdateUtil {

    public static void check(final Activity act) {
        Toast.makeText(act, "检查更新中…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject v = Api.getVersion(act);
                    final int remoteCode = v.optInt("versionCode", BuildConfig.VERSION_CODE);
                    act.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (remoteCode <= BuildConfig.VERSION_CODE) {
                                Toast.makeText(act, "已是最新版本 v" + BuildConfig.VERSION_NAME,
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            final String apkUrl = v.optString("apkUrl", "");
                            final String changelog = v.optString("changelog", "");
                            final String versionName = v.optString("versionName", "");
                            if (apkUrl.isEmpty()) {
                                Toast.makeText(act, "新版本配置缺少 apkUrl",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            RoundedDialog dlg = new RoundedDialog(act);
                            dlg.setTitle("发现新版本 v" + versionName);
                            android.widget.TextView msg = new android.widget.TextView(act);
                            msg.setText(changelog.isEmpty() ? "要下载安装吗？" : changelog);
                            msg.setTextSize(14);
                            msg.setLineSpacing(8, 1f);
                            android.util.TypedValue tv = new android.util.TypedValue();
                            act.getTheme().resolveAttribute(R.attr.c_text, tv, true);
                            msg.setTextColor(tv.data);
                            dlg.setContentView(msg);
                            dlg.setButtons("下载", new android.view.View.OnClickListener() {
                                @Override
                                public void onClick(android.view.View v) {
                                    download(act, apkUrl, versionName);
                                }
                            }, "稍后", null);
                            dlg.show();
                        }
                    });
                } catch (final Exception e) {
                    act.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(act, "检查失败：" + e.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }).start();
    }

    private static void download(Activity act, String apkUrl, String versionName) {
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(apkUrl))
                    .setTitle("CiveMusic " + versionName)
                    .setDescription("正在下载新版本")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                            "CiveMusic-" + versionName + ".apk")
                    .setMimeType("application/vnd.android.package-archive");
            DownloadManager dm = (DownloadManager) act.getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(req);
            Toast.makeText(act, "下载中…完成后从通知栏安装", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(act, "下载启动失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
