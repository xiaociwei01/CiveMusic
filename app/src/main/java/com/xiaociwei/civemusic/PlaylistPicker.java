package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import java.util.List;

/** 加入歌单弹窗（单击收藏 / 长按选歌单 共用） */
public class PlaylistPicker {

    public static void show(final Activity act, final Song song) {
        final List<MusicDb.Playlist> playlists = MusicDb.get(act).listPlaylists();
        final String[] names = new String[playlists.size() + 1];
        for (int i = 0; i < playlists.size(); i++) {
            names[i] = playlists.get(i).name + "（" + playlists.get(i).count + " 首）";
        }
        names[playlists.size()] = "＋ 新建歌单并加入";
        new AlertDialog.Builder(act)
                .setTitle("收藏到歌单")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == playlists.size()) {
                            createAndAdd(act, song);
                            return;
                        }
                        MusicDb.get(act).addToPlaylist(playlists.get(which).id, song);
                        Toast.makeText(act, "已加入《" + playlists.get(which).name + "》",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private static void createAndAdd(final Activity act, final Song song) {
        AlertDialog.Builder b = new AlertDialog.Builder(act);
        b.setTitle("新建歌单并加入");
        View v = android.view.LayoutInflater.from(act).inflate(R.layout.dialog_playlist, null);
        final EditText name = v.findViewById(R.id.editPlaylistName);
        final EditText desc = v.findViewById(R.id.editPlaylistDesc);
        b.setView(v);
        b.setPositiveButton("创建", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String n = name.getText().toString().trim();
                if (n.isEmpty()) {
                    Toast.makeText(act, "名称不能为空", Toast.LENGTH_SHORT).show();
                    return;
                }
                long id = MusicDb.get(act).createPlaylist(n, desc.getText().toString().trim());
                MusicDb.get(act).addToPlaylist(id, song);
                Toast.makeText(act, "已加入《" + n + "》", Toast.LENGTH_SHORT).show();
            }
        });
        b.setNegativeButton("取消", null);
        b.show();
    }
}
