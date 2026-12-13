package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 歌单详情页（Page） */
public class PlaylistDetailPage extends Page implements SongAdapter.Listener {

    private final long playlistId;
    private final String name;
    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;
    private TextView txtEmpty;

    public PlaylistDetailPage(MainActivity host, long playlistId, String name) {
        super(host);
        this.playlistId = playlistId;
        this.name = name;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_song_list, parent, false);
        ((TextView) root.findViewById(R.id.txtPageTitle)).setText(name == null ? "歌单" : name);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        txtEmpty = root.findViewById(R.id.txtEmptyPage);
        ListView lv = root.findViewById(R.id.listView);
        adapter = new SongAdapter(host, songs, this);
        lv.setAdapter(adapter);
        reload();
        return root;
    }

    @Override
    public void onShow() {
        reload();
    }

    private void reload() {
        songs.clear();
        if (playlistId > 0) {
            songs.addAll(MusicDb.get(host).listPlaylistSongs(playlistId));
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
    public void onDownload(int position) {
    }

    @Override
    public void onLongPress(int position) {
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
