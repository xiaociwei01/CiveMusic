package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 专辑：搜索 / 收藏 / 下载 */
public class AlbumActivity extends Activity {

    private final List<MusicDb.Album> albums = new ArrayList<>();
    private AlbumAdapter adapter;
    private TextView hint;
    private boolean showingFavorites = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_album);

        PlayerManager.ContextHolder.ctx = getApplicationContext();
        hint = findViewById(R.id.txtAlbumHint);
        ListView list = findViewById(R.id.listAlbums);
        adapter = new AlbumAdapter();
        list.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.btnSearchAlbum).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch();
            }
        });
        findViewById(R.id.btnFavAlbums).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showingFavorites = !showingFavorites;
                if (showingFavorites) {
                    albums.clear();
                    albums.addAll(MusicDb.get(AlbumActivity.this).listAlbums());
                    adapter.notifyDataSetChanged();
                    hint.setText("我的收藏专辑：" + albums.size() + " 张");
                } else {
                    albums.clear();
                    adapter.notifyDataSetChanged();
                    hint.setText("");
                }
            }
        });
    }

    private void doSearch() {
        final String q = ((EditText) findViewById(R.id.editAlbum)).getText().toString().trim();
        if (q.isEmpty()) return;
        hint.setText("搜索中...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<MusicDb.Album> list = Api.searchAlbum(AlbumActivity.this, q);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            albums.clear();
                            albums.addAll(list);
                            adapter.notifyDataSetChanged();
                            hint.setText(list.isEmpty() ? "没搜到专辑" : "找到 " + list.size() + " 张专辑");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            hint.setText("搜索失败：" + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void showAlbumOptions(final MusicDb.Album a) {
        final String[] items = {"查看曲目", "下载整张专辑", "收藏 / 取消收藏"};
        new AlertDialog.Builder(this)
                .setTitle(a.name)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) viewSongs(a);
                        else if (which == 1) downloadAlbum(a);
                        else toggleFavorite(a);
                    }
                })
                .show();
    }

    private void viewSongs(final MusicDb.Album a) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Song> songs = Api.albumSongs(AlbumActivity.this, a.id);
                    final String[] names = new String[songs.size()];
                    for (int i = 0; i < songs.size(); i++) names[i] = (i + 1) + ". " + songs.get(i).name;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            new AlertDialog.Builder(AlbumActivity.this)
                                    .setTitle(a.name + "（" + songs.size() + " 首）")
                                    .setItems(names, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            PlayerManager.get().play(songs.get(which), songs, which);
                                            startActivity(new android.content.Intent(AlbumActivity.this, PlayerActivity.class));
                                        }
                                    })
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(AlbumActivity.this, "获取曲目失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void downloadAlbum(final MusicDb.Album a) {
        Toast.makeText(this, "开始下载专辑：" + a.name, Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Song> songs = Api.albumSongs(AlbumActivity.this, a.id);
                    int ok = 0;
                    for (int i = 0; i < songs.size(); i++) {
                        Song s = songs.get(i);
                        String url = Api.getPlayUrl(AlbumActivity.this, s, 320);
                        if (url == null || url.isEmpty()) continue;
                        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url))
                                .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 Chrome/125.0.0.0 Mobile Safari/537.36")
                                .addRequestHeader("Referer", "https://music.163.com/")
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC,
                                        "CiveMusic/" + a.name + "/" + (i + 1) + " " + s.name + ".mp3");
                        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                        dm.enqueue(req);
                        ok++;
                    }
                    final int done = ok;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(AlbumActivity.this,
                                    "已加入下载队列：" + done + " 首（保存到 Music/CiveMusic/" + a.name + "/）",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(AlbumActivity.this, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void toggleFavorite(MusicDb.Album a) {
        MusicDb db = MusicDb.get(this);
        if (db.isAlbumFavorite(a.id)) {
            db.removeAlbum(a.id);
            Toast.makeText(this, "已取消收藏专辑", Toast.LENGTH_SHORT).show();
        } else {
            db.addAlbum(a);
            Toast.makeText(this, "已收藏专辑：" + a.name, Toast.LENGTH_SHORT).show();
        }
        adapter.notifyDataSetChanged();
    }

    private class AlbumAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return albums.size();
        }

        @Override
        public Object getItem(int position) {
            return albums.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) v = LayoutInflater.from(AlbumActivity.this)
                    .inflate(R.layout.item_album, parent, false);
            final MusicDb.Album a = albums.get(position);
            ((TextView) v.findViewById(R.id.txtAlbumName)).setText(a.name);
            String sub = a.artist;
            if (a.size > 0) sub += " · " + a.size + " 首";
            ((TextView) v.findViewById(R.id.txtAlbumArtist)).setText(sub);
            ImageButton fav = v.findViewById(R.id.btnAlbumFav);
            boolean isFav = MusicDb.get(AlbumActivity.this).isAlbumFavorite(a.id);
            fav.setImageResource(isFav ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showAlbumOptions(a);
                }
            });
            fav.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    toggleFavorite(a);
                }
            });
            return v;
        }
    }
}
