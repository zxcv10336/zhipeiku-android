package io.github.zxcv10336.zhipeiku.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.ScenarioEngine;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 搜索覆盖层：一输入框打头，下方按“困境场景 / 法规 / 条文 / 案例 / 在线新增”分组实时出现。 */
public class SearchActivity extends FragmentActivity {
    private LinearLayout groups;
    private Runnable pending;

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = G.col(this);
        G.pad(col, 20, 16, 20, 0);
        G.insetContentTop(col, 78);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // 顶部只留搜索框 + 取消；返回与其他页面一样放底部玻璃圆钮
        LinearLayout top = G.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(top, 16, 8, 16, 8);
        G.insetTop(top);
        EditText input = searchBox();
        input.setBackground(G.glass(this, 1, 18));
        input.setPadding(G.dp(this, 16), 0, G.dp(this, 16), 0);
        input.setTypeface(Th.typeface(false));
        TextView cancel = G.text(this, "取消", 14, true, R.color.ink_2);
        cancel.setOnClickListener(v -> onBackPressed());
        top.addView(input, G.lm(input, 0, 44, 0, 0, 10, 0));
        top.addView(cancel, G.lm(cancel, -1, -1, 0, 0, 0, 0));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        root.addView(G.bottomBack(this, bg), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        ScrollView sc = new ScrollView(this);
        sc.setClipToPadding(false);
        col.addView(sc, new LinearLayout.LayoutParams(-1, -1));
        groups = G.col(this);
        G.pad(groups, 0, 8, 0, 150);
        sc.addView(groups);

        input.requestFocus();
        input.postDelayed(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input, 0), 120);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int x, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int x, int c) {
                if (pending != null) input.removeCallbacks(pending);
                pending = () -> search(input.getText().toString().trim(), false);
                input.postDelayed(pending, 220);
            }
        });
        input.setOnEditorActionListener((v, a, e) -> {
            search(input.getText().toString().trim(), true);
            return true;
        });
        setContentView(root);
        if (getIntent().hasExtra("query")) input.setText(getIntent().getStringExtra("query"));
    }

    private EditText searchBox() {
        EditText e = new EditText(this);
        e.setBackground(G.glass(this, 2, 24));
        e.setHint("法规、条文、案例或你的困境");
        e.setHintTextColor(G.col(this, R.color.ink_3));
        e.setTextColor(G.col(this, R.color.ink));
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        e.setPadding(G.dp(this, 20), 0, G.dp(this, 20), 0);
        return e;
    }

    private void search(String q, boolean online) {
        groups.removeAllViews();
        if (q.isEmpty()) { hint("输入关键字，本地库即时匹配；按搜索键会同时检索在线库与全网公开网页。"); return; }
        LawLibrary lib = LawLibrary.get(this);
        Store st = Store.get(this);

        // 场景
        List<JSONObject> sc = new ArrayList<>();
        for (JSONObject s : ScenarioEngine.get(this).all()) if (s.optString("name").contains(q)) sc.add(s);
        if (!sc.isEmpty()) {
            header("困境场景");
            for (JSONObject s : sc) groups.addView(item(s.optString("name"), s.optString("summary"), v -> AnalysisActivity.start(this, s.optString("name"))));
        }
        // 法规
        List<JSONObject> laws = lib.filter(null, q, null);
        List<JSONObject> cases = new ArrayList<>(), norms = new ArrayList<>();
        for (JSONObject o : laws) ("案例".equals(o.optString("level")) ? cases : norms).add(o);
        if (!norms.isEmpty()) {
            header("法规 · " + norms.size());
            int n = Math.min(norms.size(), 30);
            for (int i = 0; i < n; i++) {
                JSONObject o = norms.get(i);
                groups.addView(item(o.optString("name"), o.optString("level") + " · " + o.optString("publish"), v -> G.openLaw(this, o, -1)));
            }
        }
        // 条文
        JSONArray arts = st.searchArticles(q, 20);
        if (arts.length() > 0) {
            header("条文 · " + arts.length());
            for (int i = 0; i < arts.length(); i++) {
                JSONObject a = arts.optJSONObject(i);
                JSONObject law = lib.item(a.optString("lawId"));
                String name = law == null ? "" : law.optString("name");
                groups.addView(item(name, a.optString("text"), v -> {
                    if (law != null) G.openLaw(this, law, a.optInt("idx"));
                }));
            }
        }
        if (!cases.isEmpty()) {
            header("案例 · " + cases.size());
            for (JSONObject o : cases) groups.addView(item(o.optString("name"), o.optString("category"), v -> G.openLaw(this, o, -1)));
        }
        if (sc.isEmpty() && laws.isEmpty() && arts.length() == 0) hint("本地库没有匹配项" + (online ? "" : "，按搜索键检索在线库与全网"));

        if (online) {
            header("在线库");
            TextView st2 = G.text(this, "检索中…", 14, false, R.color.ink_2);
            G.pad(st2, 4, 10, 4, 4);
            groups.addView(st2);
            final String qq = q;
            new Thread(() -> {
                List<JSONObject> onlineHits = lib.onlineSearchAndCache(qq, 10);
                runOnUiThread(() -> {
                    groups.removeView(st2);
                    if (onlineHits.isEmpty()) {
                        TextView none = G.text(this, "在线库没有新增匹配", 14, false, R.color.ink_2);
                        G.pad(none, 4, 10, 4, 4);
                        groups.addView(none);
                        return;
                    }
                    for (JSONObject o : onlineHits) {
                        groups.addView(item(o.optString("name"), o.optString("level") + " · 在线，打开即自动离线", v -> {
                            lib.ensureOffline(o, () -> {});
                            G.openLaw(this, o, -1);
                        }));
                    }
                    lib.autoOfflineNew(5);
                });
            }).start();
            web(qq);
            videos(qq);
        }
    }

    /** 全网检索：Bing RSS 两页结果，点击用内置阅读器抓正文；底部提供浏览器打开入口。 */
    private void web(String q) {
        header("全网检索");
        TextView st = G.text(this, "正在检索全网公开网页…", 14, false, R.color.ink_2);
        G.pad(st, 4, 10, 4, 4);
        groups.addView(st);
        final int pos = groups.indexOfChild(st);
        new Thread(() -> {
            io.github.zxcv10336.zhipeiku.data.NewsFetcher.webSearch(q, (arr, err) -> runOnUiThread(() -> {
                if (!groups.getChildAt(pos).equals(st)) return;
                groups.removeView(st);
                if (err != null || arr == null || arr.length() == 0) {
                    TextView none = G.text(this, "全网检索没有返回结果，可换关键词重试", 14, false, R.color.ink_2);
                    G.pad(none, 4, 10, 4, 4);
                    groups.addView(none, pos);
                } else {
                    int n = Math.min(arr.length(), 20);
                    for (int i = 0; i < n; i++) {
                        JSONObject o = arr.optJSONObject(i);
                        String date = o.optString("date");
                        String meta = o.optString("source") + (date.isEmpty() ? "" : " · " + date);
                        groups.addView(item(o.optString("title"), meta, v -> LawReaderActivity.startNews(this, o.optString("url"), o.optString("title"))), pos + i);
                    }
                }
                TextView more = G.text(this, "在浏览器中查看更多结果", 14, true, R.color.accent);
                G.pad(more, 14, 12, 14, 12);
                more.setBackground(G.ripple(this, 0));
                try {
                    final String u = "https://cn.bing.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8");
                    more.setOnClickListener(v -> startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))));
                } catch (Exception ignored) {}
                groups.addView(more, Math.min(pos + 1 + (err == null && arr != null ? Math.min(arr.length(), 20) : 0), groups.getChildCount()));
            }));
        }).start();
    }

    /** 视频检索：与网页分开一组，点开用内置播放器。 */
    private void videos(String q) {
        header("法律视频");
        TextView st = G.text(this, "正在检索视频源（B 站 · 央视网 · 公众号）…", 14, false, R.color.ink_2);
        G.pad(st, 4, 10, 4, 4);
        groups.addView(st);
        final int pos = groups.indexOfChild(st);
        new Thread(() -> io.github.zxcv10336.zhipeiku.data.NewsFetcher.videoSearch(q, (arr, err) -> runOnUiThread(() -> {
            if (st.getParent() == null) return;
            int idx = groups.indexOfChild(st);
            groups.removeView(st);
            if (err != null || arr == null || arr.length() == 0) {
                TextView none = G.text(this, "视频源没有返回结果", 14, false, R.color.ink_3);
                G.pad(none, 4, 8, 4, 8);
                groups.addView(none, Math.max(0, idx));
                return;
            }
            int n = Math.min(arr.length(), 8);
            for (int i = 0; i < n; i++) {
                JSONObject o = arr.optJSONObject(i);
                String meta = "视频 · " + o.optString("source") + (o.optString("date").isEmpty() ? "" : " · " + o.optString("date"));
                groups.addView(item(o.optString("title"), meta, v -> VideoActivity.start(this, o.optString("url"), o.optString("title"))), Math.max(0, idx) + i);
            }
        }))).start();
    }

    private void header(String s) {
        TextView h = G.label(this, s);
        groups.addView(h, G.lm(h, -1, -1, 4, 18, 0, 4));
    }

    private LinearLayout item(String title, String meta, android.view.View.OnClickListener l) {
        LinearLayout it = G.row(this);
        it.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(it, 14, 12, 8, 12);
        it.setBackground(G.ripple(this, 0));
        LinearLayout tb = G.col(this);
        it.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView t = G.text(this, title, 15, false, R.color.ink);
        t.setMaxLines(1);
        tb.addView(t, G.lm(t, -1, -1, 0, 0, 0, meta == null ? 0 : 3));
        if (meta != null) {
            TextView m = G.text(this, meta, 12, false, R.color.ink_3);
            m.setMaxLines(2);
            tb.addView(m);
        }
        it.addView(G.icon(this, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
        it.setOnClickListener(l);
        return it;
    }

    private void hint(String s) {
        TextView e = G.text(this, s, 14, false, R.color.ink_2);
        G.pad(e, 4, 16, 4, 16);
        e.setLineSpacing(G.dp(this, 4), 1f);
        groups.addView(e);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
    }
}
