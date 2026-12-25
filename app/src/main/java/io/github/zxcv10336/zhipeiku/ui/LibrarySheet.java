package io.github.zxcv10336.zhipeiku.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;

/** 法规库：搜索 → 层级胶囊 → 列表；整行点开阅读器，在线法规自动下载入离线库。 */
public class LibrarySheet extends Sheet {
    private static final List<String> LEVELS = Arrays.asList("全部", "宪法", "法律", "行政法规", "司法解释", "监察法规", "全网");
    private int level = 0;
    private String q = "";
    private RecyclerView rv;
    private TextView count;
    private final List<View> rows = new ArrayList<>();

    @Override protected String title() { return "法规库"; }

    @Override
    protected void build(LinearLayout content) {
        EditText search = searchBox("搜索法规名称，如：劳动合同法");
        content.addView(search, G.lm(search, 0, 48, 0, 6, 0, 0));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { q = s.toString().trim(); render(); }
        });

        FrameLayout pillRow = new FrameLayout(c);
        View pills = pills(c, LEVELS, 0, i -> { level = i; render(); });
        pillRow.addView(pills, new FrameLayout.LayoutParams(-1, -2));
        content.addView(pillRow, G.lm(pillRow, 0, -1, -20, 12, 0, 0));

        LinearLayout bar = G.row(c);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        content.addView(bar, G.lm(bar, 0, -1, 0, 14, 0, 4));
        count = G.label(c, "");
        bar.addView(count, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView upd = G.text(c, "更新目录", 13, true, R.color.accent);
        upd.setOnClickListener(v -> LawLibrary.get(c).updateCatalog((n, err) -> {
            if (err != null) toast("目录更新失败：" + err.getMessage());
            else toast(n == 0 ? "目录已是最新" : "发现 " + n + " 部新法规，已加入目录");
            render();
        }));
        bar.addView(upd);

        rv = list();
        content.addView(rv, fill());
        LawLibrary.get(c).whenReady(() -> { if (isAdded()) requireActivity().runOnUiThread(this::render); });
    }

    private void render() {
        if (rv == null) return;
        rows.clear();
        String lv = level == 0 ? "" : LEVELS.get(level);
        List<JSONObject> all = LawLibrary.get(c).catalog();
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject o : all) {
            String l = o.optString("level");
            boolean inScope = lv.isEmpty() ? (!"部门规章".equals(l) && !"案例".equals(l) && !"其他".equals(l)) : l.equals(lv);
            if (!inScope) continue;
            if (!q.isEmpty() && !(o.optString("name") + o.optString("title")).contains(q)) continue;
            out.add(o);
        }
        int shown = Math.min(out.size(), 400);
        for (int i = 0; i < shown; i++) {
            JSONObject o = out.get(i);
            String pub = o.optString("publish");
            if (pub.isEmpty() || "null".equals(pub)) pub = "发布日期未知";
            String meta = o.optString("level") + " · " + pub + (o.optBoolean("builtin") || o.optBoolean("cached") ? " · 已离线" : " · 在线");
            rows.add(rowItem(o.optString("name"), meta, v -> G.openLaw(c, o, -1)));
        }
        if (shown == 0) {
            TextView e = G.text(c, q.isEmpty() ? "这一层暂时没有法规" : "没有找到「" + q + "」，试试更短的关键词", 14, false, R.color.ink_2);
            G.pad(e, 16, 24, 16, 24);
            rows.add(e);
        }
        count.setText("共 " + out.size() + " 部" + (out.size() > shown ? "，显示前 " + shown : ""));
        rv.setAdapter(new RowsAdapter(rows));
    }
}
