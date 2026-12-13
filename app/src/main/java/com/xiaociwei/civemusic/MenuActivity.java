package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

/** 左侧抽屉菜单：收藏 / 专辑 / 扫描本地音乐 / 设置 / 关于 */
public class MenuActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.applyMenu(this);
        setContentView(R.layout.activity_menu);

        findViewById(R.id.menuPanel);
        findViewById(R.id.menuFavorites).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MenuActivity.this, FavoritesActivity.class));
                finish();
            }
        });
        findViewById(R.id.menuAlbums).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MenuActivity.this, AlbumActivity.class));
                finish();
            }
        });
        findViewById(R.id.menuScan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MenuActivity.this, ScanActivity.class));
                finish();
            }
        });
        findViewById(R.id.menuSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MenuActivity.this, SettingsActivity.class));
                finish();
            }
        });
        findViewById(R.id.menuAbout).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MenuActivity.this, AboutActivity.class));
                finish();
            }
        });
        // 点空白关闭
        findViewById(android.R.id.content).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }
}
