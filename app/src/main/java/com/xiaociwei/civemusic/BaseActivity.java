package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashMap;

/**
 * 所有页面的基类：
 * - 全局播放条（除主界面/播放页外自动出现在底部，状态与播放器同步）
 */
public class BaseActivity extends Activity {

    private static final HashMap<String, Bitmap> COVER_CACHE = new HashMap<>();

    private View globalBar;
    private boolean barShownOnce = false;
    private String lastCoverKey = "";
    private Handler handler;
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateGlobalBar();
            if (handler != null) handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onPostCreate(Bundle state) {
        super.onPostCreate(state);
        if (showsGlobalBar()) {
            attachGlobalBar();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (showsGlobalBar()) {
            if (handler == null) handler = new Handler(Looper.getMainLooper());
            handler.removeCallbacks(ticker);
            handler.post(ticker);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (handler != null) handler.removeCallbacks(ticker);
    }

    @Override
    public void startActivity(Intent intent) {
        super.startActivity(intent);
        overridePendingTransition(R.anim.slide_in_up, R.anim.hold);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.hold, R.anim.slide_out_down);
    }

    /** 子类可关闭全局播放条（主界面有自己的底栏、播放页不需要） */
    protected boolean showsGlobalBar() {
        return true;
    }

    private void attachGlobalBar() {
        FrameLayout root = findViewById(android.R.id.content);
        if (root == null || globalBar != null) return;
        globalBar = getLayoutInflater().inflate(R.layout.mini_bar_global, root, false);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(dp(10), 0, dp(10), dp(10));
        root.addView(globalBar, lp);

        globalBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPlayer();
            }
        });
        bindButton(R.id.gMiniPlay, () -> {
            PlayerManager.get().toggle();
            updateGlobalBar();
        });
        bindButton(R.id.gMiniPrev, () -> {
            PlayerManager.get().prev();
            updateGlobalBar();
        });
        bindButton(R.id.gMiniNext, () -> {
            PlayerManager.get().next();
            updateGlobalBar();
        });
        // 单 Activity 架构下队列由主界面处理，这里不再跳转 QueueActivity
        bindButton(R.id.gMiniMode, () -> {
            PlayerManager.get().cycleMode();
            updateGlobalBar();
        });
        updateGlobalBar();
    }

    private void bindButton(int id, final Runnable action) {
        View v = globalBar.findViewById(id);
        if (v == null) return;
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
    }

    private void openPlayer() {
        try {
            Intent i = new Intent(this, PlayerActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private void updateGlobalBar() {
        if (globalBar == null) return;
        Song cur = PlayerManager.get().current();
        ImageView cover = globalBar.findViewById(R.id.gMiniCover);
        TextView title = globalBar.findViewById(R.id.gMiniTitle);
        TextView artist = globalBar.findViewById(R.id.gMiniArtist);
        ImageButton play = globalBar.findViewById(R.id.gMiniPlay);
        ImageButton mode = globalBar.findViewById(R.id.gMiniMode);
        TextView empty = globalBar.findViewById(R.id.gMiniEmpty);
        View row = globalBar.findViewById(R.id.gMiniRow);

        if (cur == null) {
            // 一旦显示过就不要再收起来，避免切歌瞬间闪空
            if (!barShownOnce) {
                if (empty != null) empty.setVisibility(View.VISIBLE);
                if (row != null) row.setVisibility(View.GONE);
            }
            return;
        }
        barShownOnce = true;
        if (empty != null) empty.setVisibility(View.GONE);
        if (row != null) row.setVisibility(View.VISIBLE);
        title.setText(cur.name);
        artist.setText(cur.subtitle());
        boolean playing = PlayerManager.get().isPlaying();
        boolean loading = PlayerManager.get().isLoading();
        play.setImageResource(playing || loading ? R.drawable.ic_pause : R.drawable.ic_play);
        int m = PlayerManager.get().getMode();
        mode.setImageResource(m == PlayerManager.MODE_ONE ? R.drawable.ic_repeat_one
                : m == PlayerManager.MODE_SHUFFLE ? R.drawable.ic_shuffle
                : R.drawable.ic_repeat);
        if (cover != null) {
            cover.setVisibility(View.VISIBLE);
            cover.setTag(cur.id);
            loadCover(cur, cover);
        }
    }

    private void loadCover(final Song s, ImageView iv) {
        if (iv == null) return;
        final String key = (s.picId == null || s.picId.isEmpty()) ? s.id : s.picId;
        if (key.equals(lastCoverKey)) return;
        lastCoverKey = key;
        Bitmap cached;
        synchronized (COVER_CACHE) {
            cached = COVER_CACHE.get(key);
        }
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = Api.getPicUrl(BaseActivity.this, s);
                    if (url == null || url.isEmpty()) return;
                    byte[] data = Api.getBytes(url);
                    final Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (bmp == null) return;
                    synchronized (COVER_CACHE) {
                        COVER_CACHE.put(key, bmp);
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (globalBar == null || !key.equals(lastCoverKey)) return;
                            ImageView cv = globalBar.findViewById(R.id.gMiniCover);
                            if (cv != null) cv.setImageBitmap(bmp);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
