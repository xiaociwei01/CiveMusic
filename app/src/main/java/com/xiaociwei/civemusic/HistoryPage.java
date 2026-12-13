package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 播放历史页（Page） */
public class HistoryPage extends Page implements SongAdapter.Listener {

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;

    public HistoryPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_song_list, parent, false);
        ((TextView) root.findViewById(R.id.txtPageTitle)).setText("播放历史");
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());

        songs.addAll(MusicDb.get(host).listPlayHistory(100));
        adapter = new SongAdapter(host, songs, this);
        ListView lv = root.findViewById(R.id.listView);
        lv.setAdapter(adapter);
        lv.setEmptyView(root.findViewById(R.id.txtEmptyPage));
        ((TextView) root.findViewById(R.id.txtEmptyPage)).setText("还没有播放记录");
        return root;
    }

    @Override
    public void onPlay(int position) {
        List<Song> data = new ArrayList<>(songs);
        PlayerManager.get().play(data.get(position), data, position);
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
