package io.github.zxcv10336.zhipeiku.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.NewsFetcher;

/** 资讯：来源胶囊 + 日期气泡时间线，下拉刷新。 */
public class NewsSheet extends Sheet {
    private int source = 0;
    private ScrollView scroller;
    private LinearLayout list;
    private SwipeRefreshLayout refresh;
    private FrameLayout pillRow;

    @Override protected String title() { return "资讯"; }

    @Override
    protected void build(LinearLayout content) {
        List<String> names = new ArrayList<>();
        for (String[] s : NewsFetcher.SOURCES) names.add(s[0]);
        names.add("RSS 聚合");
        pillRow = new FrameLayout(c);
        content.addView(pillRow, G.lm(pillRow, 0, -1, -20, 6, 0, 0));
        pillRow.addView(pills(c, names, 0, i -> { source = i; load(); }), new FrameLayout.LayoutParams(-1, -2));

        refresh = new SwipeRefreshLayout(c);
        refresh.setColorSchemeColors(G.col(c, R.color.accent), G.col(c, R.color.accent_2));
        refresh.setOnRefreshListener(this::load);
        content.addView(refresh, fill());
        scroller = new ScrollView(c);
        scroller.setClipToPadding(false);
        refresh.addView(scroller);
        list = G.col(c);
        G.pad(list, 0, 10, 0, 110);
        scroller.addView(list);
        load();
    }

    private void load() {
        refresh.setRefreshing(true);
        Net_news(source, (arr, err) -> {
            if (!isAdded()) return;
            refresh.setRefreshing(false);
            list.removeAllViews();
            if (err != null) {
                TextView e = G.text(c, "获取失败：" + err.getMessage() + "\n下拉可重试", 14, false, R.color.ink_2);
                G.pad(e, 16, 24, 16, 24);
                list.addView(e);
                return;
            }
            TextView meta = G.label(c, arr.length() + " 条最新动态");
            G.pad(meta, 4, 4, 0, 10);
            list.addView(meta);
            for (int i = 0; i < arr.length(); i++) addRow(arr.optJSONObject(i), i);
        });
    }

    private void Net_news(int idx, io.github.zxcv10336.zhipeiku.data.Net.Callback<JSONArray> cb) {
        if (idx < NewsFetcher.SOURCES.length) NewsFetcher.fetchSource(idx, cb);
        else NewsFetcher.fetchRss("https://www.chinacourt.org/article/rss.shtml", cb);
    }

    private void addRow(JSONObject o, int i) {
        LinearLayout item = G.row(c);
        G.pad(item, 4, 14, 4, 14);
        item.setBackground(G.ripple(c, 0));

        String date = o.optString("date");
        String d = date.length() >= 10 ? date.substring(5, 10).replace("-", " / ") : "今 日";
        TextView day = G.text(c, d, 12, true, R.color.accent);
        day.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        day.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = G.lm(day, 56, -1, 0, 0, 12, 0);
        item.addView(day, dlp);

        LinearLayout tb = G.col(c);
        item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView t = G.text(c, o.optString("title"), 15, false, R.color.ink);
        t.setMaxLines(2);
        tb.addView(t, G.lm(t, -1, -1, 0, 0, 0, 5));
        tb.addView(G.text(c, o.optString("source"), 12, false, R.color.ink_3));

        final String url = o.optString("url"), title = o.optString("title");
        item.setOnClickListener(v -> LawReaderActivity.startNews(c, url, title));
        list.addView(item, new LinearLayout.LayoutParams(-1, -2));
        if (i < 60) {
            android.view.View div = new android.view.View(c);
            div.setBackground(G.line(c));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, G.dp(c, 0.6f)));
            lp.setMargins(G.dp(c, 68), 0, 0, 0);
            list.addView(div, lp);
        }
    }
}
