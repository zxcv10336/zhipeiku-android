package io.github.zxcv10336.zhipeiku.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.zxcv10336.zhipeiku.R;

/** 「更新法规目录」可视化面板：底部弹层，实时显示每一步、进度条、逐条新增的法规名称，结束后给出汇总。 */
public final class UpdatePanel {
    private final Activity a;
    private final Dialog dialog;
    private final TextView status, count;
    private final ProgressBar bar;
    private final LinearLayout list;
    private int items;

    public UpdatePanel(Activity a) {
        this.a = a;
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setGravity(Gravity.BOTTOM);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        }
        LinearLayout panel = G.col(a);
        panel.setBackground(G.sheetBg(a));
        G.pad(panel, 20, 14, 20, 30);
        panel.addView(handle(), G.lm(handle(), 44, 4, 0, 0, 0, 12));

        TextView title = G.text(a, "更新法规目录", 17, true, R.color.ink);
        panel.addView(title, G.lm(title, -1, -1, 0, 0, 0, 6));
        status = G.text(a, "准备开始…", 14, false, R.color.ink_2);
        status.setLineSpacing(G.dp(a, 3), 1f);
        panel.addView(status, G.lm(status, 0, -1, 0, 0, 0, 10));

        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(G.col(a, R.color.accent)));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(G.col(a, R.color.stroke)));
        panel.addView(bar, G.lm(bar, 0, 6, 0, 0, 0, 10));

        count = G.text(a, "新增 0 部", 13, true, R.color.accent);
        panel.addView(count, G.lm(count, -1, -1, 0, 0, 0, 6));

        ScrollView sc = new ScrollView(a);
        list = G.col(a);
        sc.addView(list);
        LinearLayout.LayoutParams slp = G.lm(sc, 0, 300, 0, 0, 0, 14);
        panel.addView(sc, slp);

        TextView close = G.text(a, "关闭", 15, true, R.color.ink);
        close.setGravity(Gravity.CENTER);
        close.setBackground(G.glass(a, 2, 18));
        close.setForeground(G.ripple(a, 18));
        close.setOnClickListener(v -> dismiss());
        panel.addView(close, G.lm(close, 0, 46, 0, 0, 0, 0));

        dialog.setContentView(panel);
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dialog.setOnCancelListener(d -> {});
    }

    private View handle() {
        View h = new View(a);
        h.setBackground(G.tinted(a, R.color.ink_3, 2));
        return h;
    }

    public void show() {
        dialog.show();
        dialog.setOnDismissListener(d -> {});
    }

    public void dismiss() { if (dialog.isShowing()) dialog.dismiss(); }

    /** 当前正在做的步骤（后台线程调用也会切到主线程）。 */
    public void step(String s) { a.runOnUiThread(() -> status.setText(s)); }

    /** 进度 0~100。 */
    public void progress(int p) { a.runOnUiThread(() -> bar.setProgress(Math.max(0, Math.min(100, p)))); }

    /** 新写入目录的一部法规，实时追加到列表。 */
    public void item(String title, String meta) {
        a.runOnUiThread(() -> {
            items++;
            count.setText("新增 " + items + " 部");
            TextView t = G.text(a, title, 14, false, R.color.ink);
            t.setLineSpacing(G.dp(a, 2), 1f);
            list.addView(t, G.lm(t, 0, -1, 0, 10, 0, 0));
            TextView m = G.text(a, meta, 12, false, R.color.ink_3);
            list.addView(m, G.lm(m, 0, -1, 0, 2, 0, 0));
            list.post(() -> { View parent = (View) list.getParent(); if (parent instanceof ScrollView) ((ScrollView) parent).fullScroll(View.FOCUS_DOWN); });
        });
    }

    /** 结束：写入汇总并关闭进度条动效。 */
    public void done(String summary) {
        a.runOnUiThread(() -> {
            bar.setProgress(100);
            status.setText(summary);
            count.setText("本次新增 " + items + " 部");
        });
    }
}
