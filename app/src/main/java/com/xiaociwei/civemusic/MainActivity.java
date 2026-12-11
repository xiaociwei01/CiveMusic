package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 主界面：搜索（单曲/专辑 Tab）+ 列表 + 迷你条 + 左侧抽屉（主界面右移）。
 */
public class MainActivity extends Activity
        implements SongAdapter.Listener, AlbumRowAdapter.Listener,
        PlayerManager.Listener {

    private View mainContent;
    private View scrim;
    private View sideMenu;

    private EditText editQuery;
    private TextView txtHint;
    private ListView listSongs;
    private TextView txtEmpty;

    private View miniBar;
    private ImageView miniCover;
    private TextView miniTitle;
    private TextView miniArtist;
    private ImageButton miniPlay;

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter songAdapter;
    private boolean menuOpen = false;

    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean lastDark;

    private static String cachedQuery = null;
    private static final List<Song> cachedSongs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        PlayerManager.ContextHolder.ctx = getApplicationContext();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        }
        lastDark = Theme.isDark(this);
        setContentView(R.layout.activity_main);

        mainContent = findViewById(R.id.mainContent);
        scrim = findViewById(R.id.scrim);
        sideMenu = findViewById(R.id.sideMenu);
        // 抽屉半屏对称
        int half = getResources().getDisplayMetrics().widthPixels / 2;
        android.view.ViewGroup.LayoutParams lp = sideMenu.getLayoutParams();
        lp.width = half;
        sideMenu.setLayoutParams(lp);
        sideMenu.setTranslationX(-half);

        editQuery = findViewById(R.id.editQuery);
        txtHint = findViewById(R.id.txtHint);
        listSongs = findViewById(R.id.listSongs);
        txtEmpty = findViewById(R.id.txtEmpty);

        miniBar = findViewById(R.id.miniBar);
        miniCover = findViewById(R.id.miniCover);
        miniTitle = findViewById(R.id.miniTitle);
        miniArtist = findViewById(R.id.miniArtist);
        miniPlay = findViewById(R.id.miniPlay);

        songAdapter = new SongAdapter(this, songs, this);
        listSongs.setAdapter(songAdapter);
        listSongs.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                showAddToPlaylist(songs.get(position));
                return true;
            }
        });

        // 恢复上次搜索
        if (cachedQuery != null) {
            editQuery.setText(cachedQuery);
            songs.addAll(cachedSongs);
            songAdapter.notifyDataSetChanged();
            txtHint.setText(cachedSongs.isEmpty() ? "" : "找到 " + cachedSongs.size() + " 首");
            txtEmpty.setVisibility(cachedSongs.isEmpty() ? View.VISIBLE : View.GONE);
        }

        findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (menuOpen) closeMenu();
                else openMenu();
            }
        });
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
            }
        });
        findViewById(R.id.menuFavorites).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                startActivity(new Intent(MainActivity.this, FavoritesActivity.class));
            }
        });
        findViewById(R.id.menuPlaylists).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                startActivity(new Intent(MainActivity.this, PlaylistsActivity.class));
            }
        });
        findViewById(R.id.menuSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.menuAbout).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });

        findViewById(R.id.btnSearch).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doSearch();
            }
        });
        editQuery.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    doSearch();
                    return true;
                }
                return false;
            }
        });

        miniBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, PlayerActivity.class));
            }
        });
        miniPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerManager.get().toggle();
            }
        });

        PlayerManager.get().restoreState(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                OfflineQueue.sync(MainActivity.this);
            }
        }).start();
        loadConfig();
    }

    // ---------------- 抽屉 ----------------

    private void openMenu() {
        menuOpen = true;
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate().alpha(1f).setDuration(250).start();
        mainContent.animate().translationX(sideMenu.getWidth()).setDuration(280).start();
        sideMenu.animate().translationX(0f).setDuration(280).start();
    }

    private void closeMenu() {
        if (!menuOpen) return;
        menuOpen = false;
        mainContent.animate().translationX(0f).setDuration(240).start();
        sideMenu.animate().translationX(-sideMenu.getWidth()).setDuration(240).start();
        scrim.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
            @Override
            public void run() {
                scrim.setVisibility(View.GONE);
            }
        }).start();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---------------- Tab 与搜索 ----------------

    private int getThemeAttrColor(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    private void doSearch() {
        final String q = editQuery.getText().toString().trim();
        if (q.isEmpty()) return;
        txtHint.setText("搜索中...");
        txtEmpty.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Song> list = Api.search(MainActivity.this, q);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            songs.clear();
                            songs.addAll(list);
                            songAdapter.notifyDataSetChanged();
                            cachedQuery = q;
                            cachedSongs.clear();
                            cachedSongs.addAll(list);
                            txtHint.setText(list.isEmpty() ? "" : "找到 " + list.size() + " 首");
                            txtEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                            if (list.isEmpty()) txtEmpty.setText("没搜到，换个关键词试试");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            txtHint.setText("搜索失败：" + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    @Override
    public void onPlay(int position) {
        // 直接播放，不跳歌词页（页面由迷你条进入）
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
                    final String url = Api.getPlayUrl(MainActivity.this, s, 320);
                    if (url.isEmpty()) throw new Exception("直链获取失败");
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url))
                            .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 Chrome/125.0.0.0 Mobile Safari/537.36")
                            .addRequestHeader("Referer", "https://music.163.com/")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC,
                                    "CiveMusic/《" + s.name + "》-" + s.artist + ".mp3");
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    dm.enqueue(req);
                    OfflineQueue.add(MainActivity.this, s,
                            "CiveMusic/《" + s.name + "》-" + s.artist + ".mp3");
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    /** 长按歌曲：加入歌单（无歌单则新建） */
    private void showAddToPlaylist(final Song s) {
        final List<MusicDb.Playlist> playlists = MusicDb.get(this).listPlaylists();
        if (playlists.isEmpty()) {
            showCreatePlaylistAndAdd(s);
            return;
        }
        final String[] names = new String[playlists.size() + 1];
        for (int i = 0; i < playlists.size(); i++) {
            names[i] = playlists.get(i).name + "（" + playlists.get(i).count + " 首）";
        }
        names[playlists.size()] = "＋ 新建歌单并加入";
        new AlertDialog.Builder(this)
                .setTitle("加入歌单")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == playlists.size()) {
                            showCreatePlaylistAndAdd(s);
                            return;
                        }
                        MusicDb.get(MainActivity.this).addToPlaylist(playlists.get(which).id, s);
                        Toast.makeText(MainActivity.this, "已加入《" + playlists.get(which).name + "》", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showCreatePlaylistAndAdd(final Song s) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("新建歌单并加入");
        View v = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_playlist, null);
        final EditText name = v.findViewById(R.id.editPlaylistName);
        final EditText desc = v.findViewById(R.id.editPlaylistDesc);
        b.setView(v);
        b.setPositiveButton("创建", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String n = name.getText().toString().trim();
                if (n.isEmpty()) {
                    Toast.makeText(MainActivity.this, "名称不能为空", Toast.LENGTH_SHORT).show();
                    return;
                }
                long id = MusicDb.get(MainActivity.this).createPlaylist(n, desc.getText().toString().trim());
                MusicDb.get(MainActivity.this).addToPlaylist(id, s);
                Toast.makeText(MainActivity.this, "已加入《" + n + "》", Toast.LENGTH_SHORT).show();
            }
        });
        b.setNegativeButton("取消", null);
        b.show();
    }

    // ---------------- 专辑 ----------------

    @Override
    public void onAlbumClick(final MusicDb.Album album) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Song> list = Api.albumSongs(MainActivity.this, album.id);
                    final String[] names = new String[list.size()];
                    for (int i = 0; i < list.size(); i++) names[i] = (i + 1) + ". " + list.get(i).name;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (list.isEmpty()) {
                                Toast.makeText(MainActivity.this, "专辑里没有歌曲", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle(album.name + "（" + list.size() + " 首）")
                                    .setItems(names, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            PlayerManager.get().play(list.get(which), list, which);
                                            startActivity(new Intent(MainActivity.this, PlayerActivity.class));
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
                            Toast.makeText(MainActivity.this, "获取曲目失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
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
    }

    // ---------------- 迷你条 / 状态 ----------------

    @Override
    public void onStateChanged() {
        Song cur = PlayerManager.get().current();
        if (cur == null) {
            miniBar.setVisibility(View.GONE);
            return;
        }
        boolean wasHidden = miniBar.getVisibility() != View.VISIBLE;
        miniBar.setVisibility(View.VISIBLE);
        if (wasHidden) {
            miniBar.setTranslationY(80f);
            miniBar.setAlpha(0f);
            miniBar.animate().translationY(0f).alpha(1f).setDuration(320).start();
        }
        miniTitle.setText(cur.name);
        miniArtist.setText(cur.artist);
        // 加载中也显示暂停图标（表示即将播放），避免 ▶→❚❚ 跳变
        boolean playingNow = PlayerManager.get().isPlaying();
        boolean loading = !playingNow && !PlayerManager.get().isPrepared();
        miniPlay.setImageResource(playingNow || loading ? R.drawable.ic_pause : R.drawable.ic_play);
        loadMiniCover(cur);
    }

    @Override
    public void onProgress(int position, int duration) {
    }

    private void loadMiniCover(final Song s) {
        if (s == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = Api.getPicUrl(MainActivity.this, s);
                    final byte[] data = Api.getBytes(url);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                miniCover.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length));
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    // ---------------- 配置 / 主题 / 生命周期 ----------------

    private void loadConfig() {
        applyConfig(Config.loadCached(this), false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Config cfg = Config.load(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        applyConfig(cfg, true);
                    }
                });
            }
        }).start();
    }

    private void applyConfig(Config cfg, boolean overwriteWelcome) {
        try {
            if (cfg.accent != 0) {
                findViewById(R.id.btnSearch).setBackgroundTintList(
                        android.content.res.ColorStateList.valueOf(cfg.accent));
            }
        } catch (Exception ignored) {
        }
        if (cfg.searchHint != null && !cfg.searchHint.isEmpty()) {
            editQuery.setHint(cfg.searchHint);
        }
        if (cfg.welcome != null && !cfg.welcome.isEmpty()
                && (overwriteWelcome || cachedQuery == null)) {
            if (txtEmpty.getVisibility() == View.VISIBLE) {
                txtEmpty.setText(cfg.welcome);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Theme.isDark(this) != lastDark) {
            lastDark = Theme.isDark(this);
            recreate();
            return;
        }
        PlayerManager.get().setListener(this);
    }

    @Override
    public void onBackPressed() {
        if (menuOpen) {
            closeMenu();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        PlayerManager.get().setListener(null);
        super.onDestroy();
    }
}
