package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 歌单列表页（Page） */
public class PlaylistsPage extends Page {

    private final List<MusicDb.Playlist> playlists = new ArrayList<>();
    private PlaylistAdapter adapter;
    private TextView txtEmpty;

    public PlaylistsPage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_playlists, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());
        root.findViewById(R.id.btnNewPlaylist).setOnClickListener(v -> showCreateDialog());

        txtEmpty = root.findViewById(R.id.txtPlaylistsEmpty);
        ListView lv = root.findViewById(R.id.listPlaylists);
        adapter = new PlaylistAdapter();
        lv.setAdapter(adapter);
        reload();
        return root;
    }

    @Override
    public void onShow() {
        reload();
    }

    private void reload() {
        playlists.clear();
        playlists.addAll(MusicDb.get(host).listPlaylists());
        adapter.notifyDataSetChanged();
        txtEmpty.setVisibility(playlists.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showCreateDialog() {
        RoundedDialog dlg = new RoundedDialog(host);
        dlg.setTitle("新建歌单");
        View v = LayoutInflater.from(host).inflate(R.layout.dialog_playlist, null);
        final EditText name = v.findViewById(R.id.editPlaylistName);
        final EditText desc = v.findViewById(R.id.editPlaylistDesc);
        dlg.setContentView(v);
        dlg.setButtons("创建", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String n = name.getText().toString().trim();
                if (n.isEmpty()) {
                    android.widget.Toast.makeText(host, "名称不能为空",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                MusicDb.get(host).createPlaylist(n, desc.getText().toString().trim());
                reload();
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
            return playlists.get(position).id;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(host).inflate(R.layout.item_playlist, parent, false);
            }
            final MusicDb.Playlist p = playlists.get(position);
            ((TextView) v.findViewById(R.id.txtPlaylistName)).setText(p.name);
            TextView desc = v.findViewById(R.id.txtPlaylistDesc);
            if (desc != null) desc.setText(p.count + " 首 · " + (p.description == null ? "" : p.description));
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    host.push(new PlaylistDetailPage(host, p.id, p.name));
                }
            });
            v.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View view) {
                    RoundedDialog.confirm(host, "删除歌单",
                            "确定删除《" + p.name + "》吗？", "删除", new Runnable() {
                                @Override
                                public void run() {
                                    MusicDb.get(host).deletePlaylist(p.id);
                                    reload();
                                }
                            }, "取消");
                    return true;
                }
            });
            return v;
        }
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
