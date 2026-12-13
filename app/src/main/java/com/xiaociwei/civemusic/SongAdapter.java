package com.xiaociwei.civemusic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

/** 搜索结果列表适配器：整行可点播放 */
public class SongAdapter extends BaseAdapter {

    public interface Listener {
        void onPlay(int position);

        void onDownload(int position);

        /** 长按爱心：选择收藏到哪个歌单 */
        void onLongPress(int position);
    }

    private final Context ctx;
    private final List<Song> songs;
    private final Listener listener;
    private final LruCache<String, Bitmap> cache = new LruCache<>(60);
    private int playingPos = -1;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    /** 刷新数据（队列页用） */
    public void update(List<Song> newSongs) {
        songs.clear();
        songs.addAll(newSongs);
        notifyDataSetChanged();
    }

    /** 设置当前播放位置（队列页高亮） */
    public void setPlayingPos(int pos) {
        if (playingPos == pos) return;
        playingPos = pos;
        notifyDataSetChanged();
    }

    public SongAdapter(Context ctx, List<Song> songs, Listener listener) {
        this.ctx = ctx;
        this.songs = songs;
        this.listener = listener;
    }

    @Override
    public int getCount() {
        return songs.size();
    }

    @Override
    public Object getItem(int position) {
        return songs.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null) {
            v = LayoutInflater.from(ctx).inflate(R.layout.item_song, parent, false);
        }
        final Song s = songs.get(position);
        ((TextView) v.findViewById(R.id.txtIdx)).setText(String.valueOf(position + 1));
        TextView nameTv = v.findViewById(R.id.txtTitle);
        boolean isPlaying = position == playingPos;
        nameTv.setText(isPlaying ? "▶ " + s.name : s.name);
        android.util.TypedValue tv = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(isPlaying ? R.attr.c_accent : R.attr.c_text, tv, true);
        nameTv.setTextColor(tv.data);
        ((TextView) v.findViewById(R.id.txtSub)).setText(s.subtitle());

        final ImageView cover = v.findViewById(R.id.imgCover);
        // 先显示占位（防止复用行显示上一首的图导致错位），加载完成后替换
        cover.setImageResource(R.drawable.bg_round_small);
        cover.setTag(s.id);
        loadCover(s, cover);

        // 整行可点：点歌曲名/封面/行空白处都直接播放
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.onPlay(position);
            }
        });

        // 爱心收藏（与专辑行一致）
        final ImageButton fav = v.findViewById(R.id.btnRowFav);
        final boolean isFav = MusicDb.get(ctx).isFavorite(s.id);
        fav.setImageResource(isFav ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MusicDb db = MusicDb.get(ctx);
                boolean nowFav = !db.isFavorite(s.id);
                if (nowFav) db.addFavorite(s);
                else db.removeFavorite(s.id);
                fav.setImageResource(nowFav ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
                android.widget.Toast.makeText(ctx, nowFav ? "已收藏" : "已取消收藏",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        // 长按爱心：收藏到指定歌单
        fav.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                listener.onLongPress(position);
                return true;
            }
        });
        return v;
    }

    private void loadCover(final Song s, final ImageView iv) {
        // 统一走 CoverCache：内存在 → 磁盘 → 网络，收藏/歌单反复进出不重下
        CoverCache.load(ctx, s, iv, s.id);
    }
}
