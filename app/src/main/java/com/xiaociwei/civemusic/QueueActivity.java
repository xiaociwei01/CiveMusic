package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

/** 播放列表（队列）：搜索列表同款排版 */
public class QueueActivity extends BaseActivity implements SongAdapter.Listener {

    private final List<Song> songs = new java.util.ArrayList<>();
    private SongAdapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_song_list);

        ((TextView) findViewById(R.id.txtPageTitle)).setText("播放列表");
        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        songs.addAll(PlayerManager.get().getList());
        adapter = new SongAdapter(this, songs, this);
        adapter.setPlayingPos(PlayerManager.get().getIndex());
        ((ListView) findViewById(R.id.listView)).setAdapter(adapter);
        ((ListView) findViewById(R.id.listView)).setEmptyView(findViewById(R.id.txtEmptyPage));
        if (songs.isEmpty()) {
            ((TextView) findViewById(R.id.txtEmptyPage)).setText("播放列表是空的");
            findViewById(R.id.txtEmptyPage).setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter == null) return;
        songs.clear();
        songs.addAll(PlayerManager.get().getList());
        adapter.update(new java.util.ArrayList<>(songs));
        adapter.setPlayingPos(PlayerManager.get().getIndex());
    }

    @Override
    public void onPlay(int position) {
        List<Song> data = new java.util.ArrayList<>(songs);
        PlayerManager.get().play(data.get(position), data, position);
    }

    @Override
    public void onDownload(int position) {
    }

    @Override
    public void onLongPress(int position) {
    }
}
