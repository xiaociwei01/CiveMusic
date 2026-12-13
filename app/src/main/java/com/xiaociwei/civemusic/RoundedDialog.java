package com.xiaociwei.civemusic;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** 现代圆角对话框（替代系统的方块 AlertDialog） */
public class RoundedDialog {

    private final Activity act;
    private final Dialog dialog;
    private final TextView title;
    private final FrameLayout content;
    private final TextView positive;
    private final TextView negative;

    public RoundedDialog(Activity act) {
        this.act = act;
        this.dialog = new Dialog(act);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_rounded);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
            lp.copyFrom(w.getAttributes());
            lp.width = (int) (act.getResources().getDisplayMetrics().widthPixels * 0.86f);
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        title = dialog.findViewById(R.id.dlgTitle);
        content = dialog.findViewById(R.id.dlgContent);
        positive = dialog.findViewById(R.id.dlgPositive);
        negative = dialog.findViewById(R.id.dlgNegative);
    }

    public RoundedDialog setTitle(String text) {
        title.setText(text);
        return this;
    }

    public FrameLayout getContent() {
        return content;
    }

    public RoundedDialog setContentView(View v) {
        content.removeAllViews();
        content.addView(v);
        return this;
    }

    public RoundedDialog setButtons(String posText, View.OnClickListener onPos,
                                    String negText, View.OnClickListener onNeg) {
        if (posText != null) {
            positive.setText(posText);
            positive.setVisibility(View.VISIBLE);
            positive.setOnClickListener(v -> {
                if (onPos != null) onPos.onClick(v);
                dismiss();
            });
        }
        if (negText != null) {
            negative.setText(negText);
            negative.setVisibility(View.VISIBLE);
            negative.setOnClickListener(v -> {
                if (onNeg != null) onNeg.onClick(v);
                dismiss();
            });
        }
        return this;
    }

    public void show() {
        dialog.show();
    }

    public void dismiss() {
        try {
            dialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    /** 列表选择对话框 */
    public static RoundedDialog list(Activity act, String title, String[] items,
                                     final android.content.DialogInterface.OnClickListener listener) {
        RoundedDialog d = new RoundedDialog(act);
        d.setTitle(title);
        android.widget.ListView lv = new android.widget.ListView(act);
        lv.setDivider(null);
        lv.setAdapter(new android.widget.ArrayAdapter<>(act,
                R.layout.item_search_history, R.id.txtHistoryItem, items));
        lv.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, android.view.View view,
                                    int position, long id) {
                d.dismiss();
                if (listener != null) listener.onClick(null, position);
            }
        });
        d.setContentView(lv);
        return d;
    }

    /** 确认对话框（标题 + 内容 + 两个按钮） */
    public static void confirm(Activity act, String title, String msg,
                               String posText, final Runnable onPos, String negText) {
        RoundedDialog d = new RoundedDialog(act);
        d.setTitle(title);
        android.widget.TextView tv = new android.widget.TextView(act);
        tv.setText(msg);
        tv.setTextSize(14);
        tv.setLineSpacing(8, 1f);
        android.util.TypedValue t = new android.util.TypedValue();
        act.getTheme().resolveAttribute(R.attr.c_text, t, true);
        tv.setTextColor(t.data);
        d.setContentView(tv);
        d.setButtons(posText, onPos != null ? new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                onPos.run();
            }
        } : null, negText, null);
        d.show();
    }
}
