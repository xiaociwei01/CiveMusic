package com.xiaociwei.civemusic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 专辑列表适配器（item_album） */
public class AlbumRowAdapter extends BaseAdapter {

    public interface Listener {
        void onAlbumClick(MusicDb.Album album);

        void onAlbumFavToggle(MusicDb.Album album);
    }

    private final Context ctx;
    private final Listener listener;
    private final List<MusicDb.Album> albums = new ArrayList<>();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    public AlbumRowAdapter(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
    }

    public void setAlbums(List<MusicDb.Album> list) {
        albums.clear();
        albums.addAll(list);
        notifyDataSetChanged();
    }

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
        if (v == null) v = LayoutInflater.from(ctx).inflate(R.layout.item_album, parent, false);
        final MusicDb.Album a = albums.get(position);
        ((TextView) v.findViewById(R.id.txtAlbumName)).setText(a.name);
        String sub = a.artist;
        if (a.size > 0) sub = sub + " · " + a.size + " 首";
        ((TextView) v.findViewById(R.id.txtAlbumArtist)).setText(sub);

        ImageButton fav = v.findViewById(R.id.btnAlbumFav);
        fav.setImageResource(MusicDb.get(ctx).isAlbumFavorite(a.id)
                ? R.drawable.ic_fav_filled : R.drawable.ic_fav_border);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.onAlbumFavToggle(a);
                notifyDataSetChanged();
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.onAlbumClick(a);
            }
        });

        final ImageView cover = v.findViewById(R.id.imgAlbumCover);
        cover.setImageBitmap(null);
        if (a.cover != null && !a.cover.isEmpty()) {
            loadCover(a, cover);
        }
        return v;
    }

    private void loadCover(final MusicDb.Album a, final ImageView iv) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final byte[] data = Api.getBytes(a.cover);
                    final Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (bmp == null) return;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            iv.setImageBitmap(bmp);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }
}
