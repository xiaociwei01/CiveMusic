package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 歌单列表：创建 / 打开 / 删除 */
public class PlaylistsActivity extends BaseActivity {

    private final List<MusicDb.Playlist> playlists = new ArrayList<>();
    private PlaylistAdapter adapter;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_playlists);
        PlayerManager.ContextHolder.ctx = getApplicationContext();

        txtEmpty = findViewById(R.id.txtPlaylistsEmpty);
        ListView list = findViewById(R.id.listPlaylists);
        adapter = new PlaylistAdapter();
        list.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.btnNewPlaylist).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreateDialog();
            }
        });

        reload();
    }

    private void reload() {
        playlists.clear();
        playlists.addAll(MusicDb.get(this).listPlaylists());
        adapter.notifyDataSetChanged();
        txtEmpty.setVisibility(playlists.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showCreateDialog() {
        RoundedDialog dlg = new RoundedDialog(this);
        dlg.setTitle("新建歌单");
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_playlist, null);
        final EditText name = v.findViewById(R.id.editPlaylistName);
        final EditText desc = v.findViewById(R.id.editPlaylistDesc);
        dlg.setContentView(v);
        dlg.setButtons("创建", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String n = name.getText().toString().trim();
                if (n.isEmpty()) {
                    Toast.makeText(PlaylistsActivity.this, "名称不能为空", Toast.LENGTH_SHORT).show();
                    return;
                }
                MusicDb.get(PlaylistsActivity.this).createPlaylist(n, desc.getText().toString().trim());
                reload();
                Toast.makeText(PlaylistsActivity.this, "歌单已创建", Toast.LENGTH_SHORT).show();
            }
        }, "取消", null);
        dlg.show();
    }

    private class PlaylistAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return playlists.size();
        }

        @Override
        public Object getItem(int position) {
            return playlists.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) v = LayoutInflater.from(PlaylistsActivity.this)
                    .inflate(R.layout.item_playlist, parent, false);
            final MusicDb.Playlist p = playlists.get(position);
            ((TextView) v.findViewById(R.id.txtPlaylistName)).setText(p.name);
            ((TextView) v.findViewById(R.id.txtPlaylistDesc)).setText(
                    p.description == null || p.description.isEmpty() ? "暂无简介" : p.description);
            ((TextView) v.findViewById(R.id.txtPlaylistCount)).setText(p.count + " 首");
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent i = new Intent(PlaylistsActivity.this, PlaylistDetailActivity.class);
                    i.putExtra("id", p.id);
                    i.putExtra("name", p.name);
                    startActivity(i);
                }
            });
            v.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View view) {
                    RoundedDialog.confirm(PlaylistsActivity.this, "删除歌单",
                            "确定删除《" + p.name + "》吗？", "删除", new Runnable() {
                                @Override
                                public void run() {
                                    MusicDb.get(PlaylistsActivity.this).deletePlaylist(p.id);
                                    reload();
                                }
                            }, "取消");
                    return true;
                }
            });
            return v;
        }
    }
}
