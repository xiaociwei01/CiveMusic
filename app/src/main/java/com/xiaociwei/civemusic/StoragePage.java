package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.File;

/** 存储空间页（网易云风格：总占用 + 数据缓存 + 音乐缓存 + 必要文件） */
public class StoragePage extends Page {

    private TextView txtTotal, txtData, txtMusic, txtApp;

    public StoragePage(MainActivity host) {
        super(host);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent) {
        root = inflater.inflate(R.layout.activity_storage, parent, false);
        root.findViewById(R.id.btnBack).setOnClickListener(v -> host.pop());

        txtTotal = root.findViewById(R.id.txtTotalSize);
        txtData = root.findViewById(R.id.txtDataSize);
        txtMusic = root.findViewById(R.id.txtMusicSize);
        txtApp = root.findViewById(R.id.txtAppSize);

        root.findViewById(R.id.btnClearData).setOnClickListener(v -> {
            RoundedDialog.confirm(host, "清理数据缓存", "确定清除数据缓存吗？", "清理", new Runnable() {
                @Override
                public void run() {
                    deleteDir(host.getCacheDir());
                    refresh();
                    android.widget.Toast.makeText(host, "数据缓存已清理",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }, "取消");
        });
        root.findViewById(R.id.btnClearMusic).setOnClickListener(v -> {
            RoundedDialog.confirm(host, "清理音乐缓存", "确定清除本地音乐缓存吗？", "清理", new Runnable() {
                @Override
                public void run() {
                    deleteDir(new File(host.getFilesDir(), "audio"));
                    refresh();
                    android.widget.Toast.makeText(host, "音乐缓存已清理",
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }, "取消");
        });

        refresh();
        return root;
    }

    private void refresh() {
        long data = dirSize(host.getCacheDir());
        long music = dirSize(new File(host.getFilesDir(), "audio"));
        long app = 0;
        try {
            app = new File(host.getPackageCodePath()).length();
        } catch (Exception ignored) {
        }
        txtData.setText(fmt(data));
        txtMusic.setText(fmt(music));
        txtApp.setText(fmt(app));
        txtTotal.setText(fmt(data + music + app));
    }

    private String fmt(long bytes) {
        if (bytes <= 0) return "0 MB";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.0f KB", bytes / 1024f);
        if (bytes < 1024L * 1024 * 1024)
            return String.format(java.util.Locale.US, "%.1f MB", bytes / 1024f / 1024f);
        return String.format(java.util.Locale.US, "%.2f GB", bytes / 1024f / 1024f / 1024f);
    }

    private long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long sum = 0;
        File[] list = f.listFiles();
        if (list != null) for (File x : list) sum += dirSize(x);
        return sum;
    }

    private void deleteDir(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list != null) for (File x : list) deleteDir(x);
        }
        f.delete();
    }

    @Override
    public boolean onBack() {
        return host.pop();
    }
}
