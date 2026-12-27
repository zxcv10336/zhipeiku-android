package io.github.zxcv10336.zhipeiku.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.NewsFetcher;

/** 法律视频：按主题或关键词在 B 站、央视网、公众号等公开视频源检索，点开用内置播放器播放。 */
public class VideoSheet extends Sheet {
    private LinearLayout results;
    private EditText input;
    private boolean loading = false;

    /** 主题词：点一下就搜，覆盖普法、狱内执法、医学急救三条线。 */
    private static final String[][] TOPICS = {
            {"监狱法 普法", "监管法规"},
            {"减刑 假释 司法解释", "刑罚执行"},
            {"刑法 破坏监管秩序罪", "罪名解读"},
            {"袭警罪 案例", "罪名解读"},
            {"罪犯 急救 心肺复苏", "急救演示"},
            {"止血包扎 教学", "急救演示"},
            {"骨折固定 搬运 教学", "急救演示"},
            {"海姆立克 窒息急救", "急救演示"},
            {"烧伤 烫伤 现场处理", "急救演示"},
            {"电击伤 触电急救", "急救演示"},
            {"中暑 热射病 急救", "急救演示"},
            {"职业暴露 针刺伤 处理", "职业防护"},
            {"监狱 警示教育片", "警示教育"},
            {"罪犯心理危机干预", "教育改造"},
            {"刑事诉讼法 执行 程序", "程序讲解"},
    };

    @Override protected String title() { return "法律视频"; }

    @Override
    protected void build(LinearLayout content) {
        TextView tip = G.text(c, "在 B 站、央视网、公众号等公开视频源里检索，点开就在软件内播放，也可以转到浏览器；视频来自第三方，内容以发布方为准。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(c, 3), 1f);
        content.addView(tip, G.lm(tip, 0, -1, 0, 0, 0, 10));

        input = searchBox("搜索视频：监狱法、减刑假释、心肺复苏…");
        content.addView(input, G.lm(input, 0, 48, 0, 0, 0, 10));
        input.setOnEditorActionListener((v, a, e) -> { search(input.getText().toString().trim()); return true; });
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int cc) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int cc) {
                if (s.length() == 0) showTopics();
            }
        });

        ScrollView sc = new ScrollView(c);
        sc.setClipToPadding(false);
        content.addView(sc, fill());
        results = G.col(c);
        G.pad(results, 0, 0, 0, 110);
        sc.addView(results);
        showTopics();
    }

    private void showTopics() {
        if (results == null) return;
        results.removeAllViews();
        TextView h1 = G.label(c, "按主题看");
        results.addView(h1, G.lm(h1, -1, -1, 0, 0, 0, 10));
        FlowLayout fl = new FlowLayout(c);
        for (String[] t : TOPICS) {
            TextView tag = G.text(c, t[0], 13, false, R.color.ink);
            G.pad(tag, 14, 9, 14, 9);
            tag.setBackground(G.glass(c, 1, 20));
            tag.setForeground(G.ripple(c, 20));
            final String key = t[0];
            tag.setOnClickListener(v -> { input.setText(key); search(key); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, 0, G.dp(c, 8), G.dp(c, 8));
            fl.addView(tag, lp);
        }
        results.addView(fl, G.lm(fl, 0, -2, 0, 0, 0, 14));

        TextView h2 = G.label(c, "直接去站内看");
        results.addView(h2, G.lm(h2, -1, -1, 0, 8, 0, 8));
        String[][] sites = {
                {"B 站 · 法律区", "https://search.bilibili.com/all?keyword=普法"},
                {"央视网 · 今日说法", "https://tv.cctv.com/lm/jrsf/"},
                {"中国普法网", "http://www.legalinfo.gov.cn/"},
                {"中国法院网 · 庭审直播", "https://www.chinacourt.org/"},
        };
        for (String[] s : sites) {
            LinearLayout item = rowItem(s[0], s[1], v -> VideoActivity.start(c, s[1], s[0]));
            results.addView(item);
        }
        TextView note = G.text(c, "提示：现场急救类视频建议在平时反复看，真出事时按「狱警工具 → 现场急救」里的步骤走，视频只作辅助。", 12, false, R.color.ink_3);
        note.setLineSpacing(G.dp(c, 3), 1f);
        results.addView(note, G.lm(note, 0, -1, 0, 14, 0, 0));
    }

    private void search(String q) {
        if (q.isEmpty() || loading) return;
        loading = true;
        results.removeAllViews();
        TextView st = G.text(c, "正在检索视频源…", 14, false, R.color.ink_2);
        G.pad(st, 4, 12, 4, 12);
        results.addView(st);
        new Thread(() -> NewsFetcher.videoSearch(q, (arr, err) -> {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                loading = false;
                if (results == null) return;
                results.removeAllViews();
                if (err != null || arr == null || arr.length() == 0) {
                    TextView none = G.text(c, "没有检索到视频，换个关键词，或直接去 B 站/CCTV 搜。", 14, false, R.color.ink_2);
                    G.pad(none, 4, 12, 4, 12);
                    results.addView(none);
                    TextView again = G.text(c, "打开 B 站搜索「" + q + "」", 14, true, R.color.accent);
                    G.pad(again, 4, 12, 4, 12);
                    again.setOnClickListener(v -> VideoActivity.start(c, "https://search.bilibili.com/all?keyword=" + enc(q), "B 站 · " + q));
                    results.addView(again);
                    return;
                }
                TextView hr = G.label(c, "检索结果 · " + arr.length());
                results.addView(hr, G.lm(hr, -1, -1, 0, 0, 0, 8));
                int n = Math.min(arr.length(), 24);
                for (int i = 0; i < n; i++) {
                    JSONObject o = arr.optJSONObject(i);
                    String u = o.optString("url");
                    String date = o.optString("date");
                    String meta = (videoish(u) ? "视频 · " : "") + o.optString("source") + (date.isEmpty() ? "" : " · " + date);
                    results.addView(rowItem(o.optString("title"), meta, v -> VideoActivity.start(c, u, o.optString("title"))));
                }
                TextView open = G.text(c, "在浏览器中看更多「" + q + "」", 14, true, R.color.accent);
                G.pad(open, 4, 14, 4, 8);
                open.setOnClickListener(v -> VideoActivity.start(c, "https://search.bilibili.com/all?keyword=" + enc(q), "B 站 · " + q));
                results.addView(open);
                TextView bili = G.text(c, "B 站站内搜索", 14, false, R.color.ink_2);
                G.pad(bili, 4, 8, 4, 8);
                bili.setOnClickListener(v -> VideoActivity.start(c, "https://search.bilibili.com/all?keyword=" + enc(q), "B 站 · " + q));
                results.addView(bili);
            });
        })).start();
    }

    private static boolean videoish(String u) {
        if (u == null) return false;
        String s = u.toLowerCase();
        return s.contains("bilibili.com/video") || s.contains("b23.tv") || s.contains("tv.cctv.com")
                || s.endsWith(".mp4") || s.contains("youtube.com/watch") || s.contains("ixigua.com");
    }

    private static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }
}
