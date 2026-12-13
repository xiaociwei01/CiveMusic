package com.xiaociwei.civemusic;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 本地音乐扫描：自动（全量）/ 手动选择文件或文件夹 */
public class ScanActivity extends BaseActivity implements SongAdapter.Listener {

    private static final int REQ_FILES = 1001;
    private static final int REQ_FOLDER = 1002;

    private final List<Song> songs = new ArrayList<>();
    private SongAdapter adapter;
    private TextView hint;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_scan);

        PlayerManager.ContextHolder.ctx = getApplicationContext();
        hint = findViewById(R.id.txtScanHint);
        ListView list = findViewById(R.id.listSongs);
        adapter = new SongAdapter(this, songs, this);
        list.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.btnAutoScan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                autoScan();
            }
        });
        findViewById(R.id.btnPickFiles).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("audio/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                startActivityForResult(i, REQ_FILES);
            }
        });
        findViewById(R.id.btnPickFolder).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                startActivityForResult(i, REQ_FOLDER);
            }
        });
    }

    private void autoScan() {
        hint.setText("扫描中（系统媒体库）...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<LocalScanner.LocalTrack> list = LocalScanner.scanMediaStore(ScanActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        applyTracks(list, "自动扫描");
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_FILES) {
            final List<LocalScanner.LocalTrack> out = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    out.add(LocalScanner.fromUri(this, data.getClipData().getItemAt(i).getUri()));
                }
            } else if (data.getData() != null) {
                out.add(LocalScanner.fromUri(this, data.getData()));
            }
            applyTracks(out, "手动选择文件");
        } else if (requestCode == REQ_FOLDER) {
            final Uri treeUri = data.getData();
            if (treeUri == null) return;
            hint.setText("扫描文件夹中...");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final List<LocalScanner.LocalTrack> out = new ArrayList<>();
                    try {
                        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                        walkTree(treeUri, rootId, out, 0);
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(ScanActivity.this, "读取失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            applyTracks(out, "手动选择文件夹");
                        }
                    });
                }
            }).start();
        }
    }

    private void walkTree(Uri treeUri, String dirDocId, List<LocalScanner.LocalTrack> out, int depth) {
        if (depth > 10) return;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId);
        Cursor c = null;
        try {
            c = getContentResolver().query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
            }, null, null, null);
            if (c == null) return;
            while (c.moveToNext()) {
                String id = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walkTree(treeUri, id, out, depth + 1);
                } else if ((mime != null && mime.startsWith("audio/")) || LocalScanner.isAudio(name)) {
                    LocalScanner.LocalTrack t = new LocalScanner.LocalTrack();
                    t.uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id).toString();
                    String title = name == null ? "未知歌曲" : name;
                    int dot = title.lastIndexOf('.');
                    t.title = dot > 0 ? title.substring(0, dot) : title;
                    out.add(t);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
    }

    private void applyTracks(List<LocalScanner.LocalTrack> list, String source) {
        songs.clear();
        for (LocalScanner.LocalTrack t : list) songs.add(t.toSong());
        adapter.notifyDataSetChanged();
        hint.setText(source + "：" + songs.size() + " 首");
        if (songs.isEmpty()) hint.setText(source + "：没有找到音频文件");
    }

    @Override
    public void onPlay(int position) {
        PlayerManager.get().play(songs.get(position), songs, position);
        startActivity(new android.content.Intent(this, PlayerActivity.class));
    }

    @Override
    public void onLongPress(int position) {
        android.widget.Toast.makeText(this, "本地歌曲暂不支持歌单", android.widget.Toast.LENGTH_SHORT).show();
    }

    public void onDownload(int position) {
        Toast.makeText(this, "本地歌曲无需下载", Toast.LENGTH_SHORT).show();
    }
}
