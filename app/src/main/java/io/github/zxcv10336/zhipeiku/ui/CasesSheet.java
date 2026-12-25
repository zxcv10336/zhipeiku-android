package io.github.zxcv10336.zhipeiku.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.view.View;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;

/** 案例：按裁判领域筛选，每条是一篇裁判要旨，点开即读全文。 */
public class CasesSheet extends Sheet {
    private String cat = "";
    private String q = "";
    private RecyclerView rv;
    private final List<View> rows = new ArrayList<>();
    private FrameLayout pillRow;

    @Override protected String title() { return "案例"; }

    @Override
    protected void build(LinearLayout content) {
        EditText search = searchBox("搜索案例关键词，如：加班费、借贷");
        content.addView(search, G.lm(search, 0, 48, 0, 6, 0, 0));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { q = s.toString().trim(); render(); }
        });
        pillRow = new FrameLayout(c);
        content.addView(pillRow, G.lm(pillRow, 0, -1, -20, 12, 0, 0));
        rv = list();
        content.addView(rv, fill());
        LawLibrary.get(c).whenReady(() -> { if (isAdded()) requireActivity().runOnUiThread(() -> { buildPills(); render(); }); });
    }

    private void buildPills() {
        List<String> cats = new ArrayList<>();
        cats.add("全部");
        cats.addAll(LawLibrary.get(c).caseCategories());
        pillRow.removeAllViews();
        pillRow.addView(pills(c, cats, 0, i -> { cat = i == 0 ? "" : cats.get(i); render(); }), new FrameLayout.LayoutParams(-1, -2));
    }

    private void render() {
        if (rv == null) return;
        rows.clear();
        int n = 0;
        for (JSONObject o : LawLibrary.get(c).catalog()) {
            if (!"案例".equals(o.optString("level"))) continue;
            if (!cat.isEmpty() && !cat.equals(o.optString("category"))) continue;
            if (!q.isEmpty() && !(o.optString("name") + o.optString("title")).contains(q)) continue;
            n++;
            TextView tag = G.tag(c, o.optString("category"), R.color.accent);
            android.widget.LinearLayout item = rowItem(o.optString("name"), null, v -> G.openLaw(c, o, -1));
            item.addView(tag, item.getChildCount() - 1);
            rows.add(item);
        }
        if (n == 0) {
            TextView e = G.text(c, "没有匹配的案例", 14, false, R.color.ink_2);
            G.pad(e, 16, 24, 16, 24);
            rows.add(e);
        }
        rv.setAdapter(new RowsAdapter(rows));
    }
}
