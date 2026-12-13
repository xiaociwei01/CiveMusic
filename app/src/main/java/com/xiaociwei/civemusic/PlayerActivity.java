package com.xiaociwei.civemusic;

import android.os.Bundle;
import android.view.View;

/**
 * 播放页壳：内容全部由 {@link PlayerPanel} 提供，
 * 主界面里那个可拖拽的播放面板用的是同一个组件。
 */
public class PlayerActivity extends BaseActivity {

    private PlayerPanel panel;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        PlayerManager.ContextHolder.ctx = getApplicationContext();
        if (PlayerManager.get().current() == null) {
            finish();
            return;
        }
        applyEdgeToEdge();
        panel = new PlayerPanel(this);
        panel.setOnCloseListener(new PlayerPanel.OnCloseListener() {
            @Override
            public void onClose() {
                finish();
            }
        });
        setContentView(panel);
        View content = panel.findViewById(R.id.playerContent);
        if (content != null) {
            int sb;
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            sb = id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
            content.setPadding(content.getPaddingLeft(), dp(14) + sb,
                    content.getPaddingRight(), content.getPaddingBottom() + dp(14));
        }
        panel.setAlpha(0f);
        panel.setTranslationY(24f);
        panel.animate().alpha(1f).translationY(0f).setDuration(260).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void applyEdgeToEdge() {
        try {
            getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
            getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
            }
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        finish();
    }

    @Override
    protected boolean showsGlobalBar() {
        return false;
    }
}
