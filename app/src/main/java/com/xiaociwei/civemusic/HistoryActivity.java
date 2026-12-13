package com.xiaociwei.civemusic;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 播放历史：最近 100 首（点一首 → 播放列表切换为该历史列表） */
public class HistoryActivity extends BaseActivity implements SongAdapter.Listener {

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_song_list);

        ((TextView) findViewById(R.id.txtPageTitle)).setText("播放历史");
        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        songs.addAll(MusicDb.get(this).listPlayHistory(100));
        adapter = new SongAdapter(this, songs, this);
        ((ListView) findViewById(R.id.listView)).setAdapter(adapter);
        ((ListView) findViewById(R.id.listView)).setEmptyView(findViewById(R.id.txtEmptyPage));
        if (songs.isEmpty()) {
            ((TextView) findViewById(R.id.txtEmptyPage)).setText("还没有播放记录");
            findViewById(R.id.txtEmptyPage).setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onPlay(int position) {
        // 播放列表切换为历史列表，按当前模式播放
        List<Song> data = new ArrayList<>(songs);
        PlayerManager.get().play(data.get(position), data, position);
    }

    @Override
    public void onDownload(int position) {
    }

    @Override
    public void onLongPress(int position) {
    }
}
