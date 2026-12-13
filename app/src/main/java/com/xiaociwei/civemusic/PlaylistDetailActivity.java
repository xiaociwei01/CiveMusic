package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 歌单详情：歌曲列表 + 播放 */
public class PlaylistDetailActivity extends BaseActivity implements SongAdapter.Listener {

    private long playlistId;
    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_song_list);
        PlayerManager.ContextHolder.ctx = getApplicationContext();

        playlistId = getIntent().getLongExtra("id", -1);
        String name = getIntent().getStringExtra("name");
        ((TextView) findViewById(R.id.txtPageTitle)).setText(name == null ? "歌单" : name);
        txtEmpty = findViewById(R.id.txtEmptyPage);
        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        ListView list = findViewById(R.id.listView);
        adapter = new SongAdapter(this, songs, this);
        list.setAdapter(adapter);
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                android.widget.Toast.makeText(PlaylistDetailActivity.this,
                        "长按删除功能后续加入", android.widget.Toast.LENGTH_SHORT).show();
                return true;
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        songs.clear();
        if (playlistId > 0) {
            songs.addAll(MusicDb.get(this).listPlaylistSongs(playlistId));
        }
        adapter.notifyDataSetChanged();
        txtEmpty.setVisibility(songs.isEmpty() ? View.VISIBLE : View.GONE);
        if (songs.isEmpty()) txtEmpty.setText("歌单还是空的，去搜索页长按歌曲加入");
    }

    @Override
    public void onPlay(int position) {
        PlayerManager.get().play(songs.get(position), songs, position);
    }

    @Override
    public void onLongPress(int position) {
    }

    public void onDownload(int position) {
    }
}
