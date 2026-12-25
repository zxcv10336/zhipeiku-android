package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.graphics.Typeface;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.List;

import io.github.zxcv10336.zhipeiku.R;

/** 整页玻璃 Sheet 的基类：拖拽柄 + 大标题 + 关闭圆钮 + 内容区。 */
public abstract class Sheet extends Fragment {
    protected LinearLayout root;
    protected LinearLayout content;
    protected Context c;

    protected abstract String title();
    protected abstract void build(LinearLayout content);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        c = requireContext();
        root = G.col(c);
        G.pad(root, 20, 10, 20, 0);

        // 顶部下滑关闭：把手 + 标题行整块为拖拽区，页面跟手下降，过阈值松手即收起并播放下滑动画
        LinearLayout top = G.col(c);
        root.addView(top, G.lm(top, 0, -2, 0, 0, 0, 0));
        View handle = new View(c);
        handle.setBackground(G.tinted(c, R.color.ink_3, 2));
        handle.setAlpha(0.5f);
        top.addView(handle, G.lm(handle, 36, 4, 0, 0, 0, 14));
        ((LinearLayout.LayoutParams) handle.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;

        LinearLayout head = G.row(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(head, G.lm(head, 0, -2, 0, 4, 0, 14));
        TextView t = G.text(c, title(), 28, true, R.color.ink);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));

        final float[] down = new float[2];
        final boolean[] dragging = new boolean[1];
        top.setOnTouchListener((v, ev) -> {
            MainActivity a = getActivity() instanceof MainActivity ? (MainActivity) getActivity() : null;
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    down[0] = ev.getRawX(); down[1] = ev.getRawY(); dragging[0] = false; return true;
                case android.view.MotionEvent.ACTION_MOVE: {
                    float dy = ev.getRawY() - down[1], dx = ev.getRawX() - down[0];
                    if (!dragging[0] && dy > G.dp(c, 12) && dy > Math.abs(dx)) {
                        dragging[0] = true;
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging[0] && a != null) a.dragSheet(dy);
                    return true;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    if (dragging[0] && a != null) {
                        float dy = ev.getRawY() - down[1];
                        if (dy > G.dp(c, 120) || dy > a.sheetHeight() * 0.25f) {
                            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                            a.closeSheetByDrag();
                        } else a.settleSheet();
                        return true;
                    }
                    return false;
                }
                default: return false;
            }
        });

        content = G.col(c);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        build(content);
        return root;
    }

    /** 横向胶囊筛选条。 */
    protected HorizontalScrollView pills(Context c, List<String> items, int selected, java.util.function.IntConsumer onPick) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout row = G.row(c);
        G.pad(row, 20, 0, 20, 0);
        hs.addView(row, new ViewGroup.LayoutParams(-2, -2));
        final TextView[] tabs = new TextView[items.size()];
        final int[] sel = {selected};
        final java.util.function.IntConsumer pick = onPick;
        final Runnable restyle = () -> {
            int onSel = io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(c, R.color.accent));
            for (int k = 0; k < tabs.length; k++) {
                boolean on = k == sel[0];
                tabs[k].setTextColor(on ? onSel : G.col(c, R.color.ink));
                tabs[k].setTypeface(Typeface.create("sans-serif", on ? Typeface.BOLD : Typeface.NORMAL));
                tabs[k].setBackground(on ? G.tinted(c, R.color.accent, 20) : G.glass(c, 1, 20));
            }
        };
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            TextView p = G.text(c, items.get(i), 14, idx == selected, idx == selected ? (io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(c, R.color.accent)) < 0xFF808080 ? R.color.ink : android.R.color.white) : R.color.ink);
            p.setPadding(G.dp(c, 16), G.dp(c, 8), G.dp(c, 16), G.dp(c, 8));
            p.setForeground(G.ripple(c, 20));
            tabs[i] = p;
            row.addView(p, G.lm(p, -1, -1, 0, 0, 8, 0));
            p.setOnClickListener(v -> { sel[0] = idx; restyle.run(); pick.accept(idx); });
        }
        restyle.run();
        return hs;
    }

    /** 让子视图填满剩余高度。 */
    protected LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(-1, 0, 1f);
    }

    /** 列表壳：RecyclerView + 底部留白。 */
    protected RecyclerView list() {
        RecyclerView rv = new RecyclerView(c);
        rv.setLayoutManager(new LinearLayoutManager(c));
        rv.setClipToPadding(false);
        G.pad(rv, 0, 0, 0, 110);
        return rv;
    }

    /** 单行条目：主标题 + 元信息 + 右侧箭头。 */
    protected LinearLayout rowItem(String title, String meta, View.OnClickListener l) {
        LinearLayout item = G.row(c);
        item.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(item, 16, 13, 12, 13);
        item.setBackground(G.ripple(c, 0));
        item.setLayoutParams(new android.view.ViewGroup.MarginLayoutParams(-1, -2));
        LinearLayout tb = G.col(c);
        item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView t = G.text(c, title, 15, false, R.color.ink);
        t.setMaxLines(2);
        tb.addView(t, G.lm(t, -1, -1, 0, 0, 0, meta == null ? 0 : 3));
        if (meta != null) tb.addView(G.text(c, meta, 12, false, R.color.ink_3));
        item.addView(G.icon(c, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
        if (l != null) item.setOnClickListener(l);
        return item;
    }

    protected EditText searchBox(String hint) {
        EditText e = new EditText(c);
        e.setTypeface(Th.typeface(false));
        e.setBackground(G.glass(c, 1, 24));
        e.setHint(hint);
        e.setHintTextColor(G.col(c, R.color.ink_3));
        e.setTextColor(G.col(c, R.color.ink));
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setPadding(G.dp(c, 18), 0, G.dp(c, 18), 0);
        return e;
    }

    protected void toast(String s) { android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_SHORT).show(); }
}
