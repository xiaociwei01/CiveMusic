package com.xiaociwei.civemusic;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** 前台服务：进程保活 + 常驻通知（通知内容由 PlayerManager 更新） */
public class MusicService extends Service {

    private static final int NOTIFY_ID = 1001;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = PlayerManager.get().getLastNotification();
        if (n == null) {
            // 兜底：必须有通知，否则 Android 12+ 会抛 ForegroundServiceDidNotStartInTimeException
            String ch = "civemusic_play";
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                n = new Notification.Builder(this, ch)
                        .setSmallIcon(R.drawable.ic_stat_music)
                        .setContentTitle("CiveMusic")
                        .build();
            } else {
                n = new Notification.Builder(this)
                        .setSmallIcon(R.drawable.ic_stat_music)
                        .setContentTitle("CiveMusic")
                        .build();
            }
        }
        try {
            startForeground(NOTIFY_ID, n);
        } catch (Exception ignored) {
        }
        return START_STICKY;
    }
}
