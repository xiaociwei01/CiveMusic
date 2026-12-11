package com.xiaociwei.civemusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 通知栏按钮接收器：上一首/下一首/播放暂停/收藏/歌词 */
public class PlayerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        if (a == null) return;
        if ("prev".equals(a)) {
            PlayerManager.get().prev();
        } else if ("next".equals(a)) {
            PlayerManager.get().next();
        } else if ("toggle".equals(a)) {
            PlayerManager.get().toggle();
        } else if ("fav".equals(a)) {
            PlayerManager.get().toggleFavorite();
        } else if ("lyrics".equals(a)) {
            try {
                Intent i = new Intent(ctx, PlayerActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                ctx.startActivity(i);
            } catch (Exception ignored) {
            }
        }
    }
}
