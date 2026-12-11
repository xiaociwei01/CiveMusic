package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 收藏：单曲 / 专辑 两个 Tab */
public class FavoritesActivity extends Activity
        implements SongAdapter.Listener, AlbumRowAdapter.Listener {

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter songAdapter;
    private TextView txtEmpty;
    private ListView listFavSongs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_favorites);

        PlayerManager.ContextHolder.ctx = getApplicationContext();
        txtEmpty = findViewById(R.id.txtFavEmpty);
        listFavSongs = findViewById(R.id.listFavSongs);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        songAdapter = new SongAdapter(this, songs, this);
        listFavSongs.setAdapter(songAdapter);
        listFavSongs.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                Song s = songs.get(position);
                MusicDb.get(FavoritesActivity.this).removeFavorite(s.id);
                reload();
                Toast.makeText(FavoritesActivity.this, "已取消收藏：" + s.name, Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        reload();
    }

    private void reload() {
        songs.clear();
        songs.addAll(MusicDb.get(this).listFavorites());
        songAdapter.notifyDataSetChanged();
        txtEmpty.setVisibility(songs.isEmpty() ? View.VISIBLE : View.GONE);
        if (songs.isEmpty()) txtEmpty.setText("还没有收藏的歌曲");
    }

    @Override
    public void onPlay(int position) {
        PlayerManager.get().play(songs.get(position), songs, position);
    }

    @Override
    public void onLongPress(int position) {
        PlaylistPicker.show(this, songs.get(position));
    }

    public void onDownload(int position) {
        final Song s = songs.get(position);
        Toast.makeText(this, "开始下载：" + s.name, Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final String url = Api.getPlayUrl(FavoritesActivity.this, s, 320);
                    android.app.DownloadManager.Request req =
                            new android.app.DownloadManager.Request(android.net.Uri.parse(url))
                                    .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 Chrome/125.0.0.0 Mobile Safari/537.36")
                                    .addRequestHeader("Referer", "https://music.163.com/")
                                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_MUSIC,
                                            "CiveMusic/《" + s.name + "》-" + s.artist + ".mp3");
                    android.app.DownloadManager dm =
                            (android.app.DownloadManager) getSystemService(android.content.Context.DOWNLOAD_SERVICE);
                    dm.enqueue(req);
                    OfflineQueue.add(FavoritesActivity.this, s,
                            "CiveMusic/《" + s.name + "》-" + s.artist + ".mp3");
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(FavoritesActivity.this, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    @Override
    public void onAlbumClick(final MusicDb.Album album) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Song> list = Api.albumSongs(FavoritesActivity.this, album.id);
                    final String[] names = new String[list.size()];
                    for (int i = 0; i < list.size(); i++) names[i] = (i + 1) + ". " + list.get(i).name;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (list.isEmpty()) {
                                Toast.makeText(FavoritesActivity.this, "专辑里没有歌曲", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            new AlertDialog.Builder(FavoritesActivity.this)
                                    .setTitle(album.name + "（" + list.size() + " 首）")
                                    .setItems(names, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            PlayerManager.get().play(list.get(which), list, which);
                                            startActivity(new Intent(FavoritesActivity.this, PlayerActivity.class));
                                        }
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(FavoritesActivity.this, "获取曲目失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    @Override
    public void onAlbumFavToggle(MusicDb.Album album) {
        MusicDb db = MusicDb.get(this);
        if (db.isAlbumFavorite(album.id)) db.removeAlbum(album.id);
        else db.addAlbum(album);
        reload();
    }
}
