package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 收藏页（Page） */
public class FavoritesPage extends Page implements SongAdapter.Listener {

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;
    private TextView txtEmpty;

    public FavoritesPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_favorites, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        txtEmpty = root.findViewById(R.id.txtFavEmpty);
        ListView lv = root.findViewById(R.id.listFavSongs);
        adapter = new SongAdapter(host, songs, this);
        lv.setAdapter(adapter);
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                Song s = songs.get(position);
                MusicDb.get(host).removeFavorite(s.id);
                reload();
                android.widget.Toast.makeText(host, "已取消收藏", android.widget.Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        reload();
        return root;
    }

    @Override
    public void onShow() {
        reload();
    }

    private void reload() {
        songs.clear();
        songs.addAll(MusicDb.get(host).listFavorites());
        adapter.notifyDataSetChanged();
        txtEmpty.setVisibility(songs.isEmpty() ? View.VISIBLE : View.GONE);
        if (songs.isEmpty()) txtEmpty.setText("还没有收藏，去搜索页点爱心");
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
