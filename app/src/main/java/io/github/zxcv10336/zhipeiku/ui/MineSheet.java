package io.github.zxcv10336.zhipeiku.ui;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.Account;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.LLMClient;
import io.github.zxcv10336.zhipeiku.data.ReadTime;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 我的：本地资料库统计 → 功能行 → 收藏 → 分析历史。 */
public class MineSheet extends Sheet {
    private LinearLayout list;

    @Override protected String title() { return "我的"; }

    @Override
    protected void build(LinearLayout content) {
        content.removeAllViews();
        ScrollView sc = new ScrollView(c);
        sc.setClipToPadding(false);
        content.addView(sc, fill());
        list = G.col(c);
        G.pad(list, 0, 6, 0, 110);
        sc.addView(list);

        identity();
        readTime();

        // 资料库统计
        LinearLayout stats = G.row(c);
        G.glassView(stats, 2, 28);
        stats.setElevation(G.dp(c, 6));
        list.addView(stats, G.lm(stats, 0, -1, 0, 6, 0, 18));
        Store st = Store.get(c);
        LawLibrary lib = LawLibrary.get(c);
        if (!lib.isReady()) lib.whenReady(() -> { if (isAdded()) requireActivity().runOnUiThread(() -> build(content)); });
        int builtin = 0;
        for (JSONObject o : lib.catalog()) if (o.optBoolean("builtin")) builtin++;
        stat(stats, builtin + "", "内置法规");
        stat(stats, st.onlineLawCount() + "", "在线已离线");
        stat(stats, st.favs().length() + "", "收藏");

        // 功能行
        list.addView(action(R.drawable.ic_s_settings, "大模型接口", LLMClient.get(c).enabled() ? "已启用 · " + LLMClient.get(c).provider() : "未配置，使用本地规则分析",
                v -> startActivity(new Intent(c, SettingsActivity.class))));
        list.addView(action(R.drawable.ic_s_search, "全网检索", "法规、条文、案例与全网公开网页", v ->
                startActivity(new Intent(c, SearchActivity.class))));
        list.addView(action(R.drawable.ic_s_doc, "本地法规与制度", "导入本省法规、省局文件、本单位操作流程（txt · md · docx · 粘贴）",
                v -> startActivity(new Intent(c, ImportActivity.class))));
        list.addView(action(R.drawable.ic_s_news, "法律视频", "普法、罪名解读、急救演示，站内播放",
                v -> ((MainActivity) requireActivity()).openSheet(new VideoSheet())));
        list.addView(action(R.drawable.ic_s_cloud, "更新法规目录", "比对在线目录，并全网检索新公布的法规", v -> {
            UpdatePanel panel = new UpdatePanel(requireActivity());
            panel.show();
            // 两路并行：全网检索立刻开始；在线目录下载最多等 40 秒，超时就跳过，不再卡住
            LawLibrary lib2 = LawLibrary.get(c);
            final String[] catalogMsg = {"在线目录：等待中"};
            final String[] webMsg = {"全网检索：进行中"};
            final int[] pending = {2};
            Runnable finish = () -> {
                if (--pending[0] > 0) return;
                panel.done(catalogMsg[0] + "；" + webMsg[0] + "。法规库数量已更新，可在「法规库」里查看「全网」层级");
            };
            panel.step("全网检索：开始抓取官方栏目…");
            lib2.webCatalog(new LawLibrary.WebProgress() {
                @Override public void step(String text) { panel.step(text); }
                @Override public void progress(int percent) { panel.progress(percent); }
                @Override public void item(JSONObject law) {
                    String meta = law.optString("source") + (law.optString("publish").isEmpty() ? "" : " · " + law.optString("publish"));
                    panel.item(law.optString("name"), meta);
                }
                @Override public void done(int m, Exception e2) {
                    webMsg[0] = e2 != null ? "全网检索失败：" + e2.getMessage() : "全网检索新增 " + m + " 部，已写入法规库「全网」层级";
                    finish.run();
                }
            });
            final boolean[] catalogDone = {false};
            panel.step("在线目录：下载中（最多等 40 秒）");
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (catalogDone[0]) return;
                catalogDone[0] = true;
                catalogMsg[0] = "在线目录：下载超时，已跳过";
                panel.step(catalogMsg[0]);
                finish.run();
            }, 40_000);
            lib.updateCatalog((n, err) -> {
                if (catalogDone[0]) return;
                catalogDone[0] = true;
                catalogMsg[0] = err != null ? "在线目录比对失败：" + err.getMessage() : (n == 0 ? "在线目录已是最新" : "在线目录新增 " + n + " 部，已加入下载队列");
                panel.step(catalogMsg[0]);
                finish.run();
            });
        }));
        list.addView(action(R.drawable.ic_s_doc, "清理缓存", "清除在线缓存与临时文件，不动收藏与历史", v -> {
            int n = st.clearCache();
            toast("已清理 " + n + " 项");
            build(content);
        }));

        // 收藏
        header("收藏");
        JSONArray favs = st.favs();
        if (favs.length() == 0) empty("在法规阅读页点星标，就会出现在这里。");
        for (int i = 0; i < favs.length(); i++) {
            JSONObject f = favs.optJSONObject(i);
            String type = f.optString("type");
            String id = f.optString("id");
            String meta = "law".equals(type) ? "法规" : "article".equals(type) ? "条文" : "资讯";
            list.addView(rowItem(f.optString("title"), meta, v -> {
                if ("law".equals(type)) {
                    JSONObject item = LawLibrary.get(c).item(id);
                    if (item != null) G.openLaw(c, item, -1); else toast("法规目录中未找到");
                } else if ("article".equals(type)) {
                    String[] p = id.split(":");
                    JSONObject item = LawLibrary.get(c).item(p[0]);
                    if (item != null) G.openLaw(c, item, p.length > 1 ? Integer.parseInt(p[1]) : -1); else toast("法规目录中未找到");
                } else {
                    String[] p = id.split("\\|", 2);
                    LawReaderActivity.startNews(c, p[0], p.length > 1 ? p[1] : f.optString("title"));
                }
            }));
        }

        // 历史
        header("分析历史");
        JSONArray hist = st.history();
        if (hist.length() == 0) empty("还没有分析记录。");
        for (int i = 0; i < hist.length(); i++) {
            JSONObject h = hist.optJSONObject(i);
            String meta = ("ai".equals(h.optString("mode")) ? "AI 分析" : "规则分析");
            list.addView(rowItem(h.optString("text"), meta, v -> AnalysisActivity.start(c, h.optString("text"))));
        }
        TextView clear = G.text(c, "清空分析历史", 13, true, R.color.danger);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(0, G.dp(c, 14), 0, G.dp(c, 6));
        clear.setOnClickListener(v -> { st.clearHistory(); build(content); toast("已清空"); });
        list.addView(clear, G.lm(clear, 0, -1, 0, 6, 0, 0));
    }

    /** 账号卡：头像首字 + 昵称 + 登录状态；点击进入登录 / 注册 / 账号管理。 */
    private void identity() {
        Account ac = Account.get(c);
        String name = ac.displayName();
        LinearLayout card = G.row(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        G.glassView(card, 2, 28);
        G.pad(card, 16, 14, 12, 14);
        card.setForeground(G.ripple(c, 0));
        list.addView(card, G.lm(card, 0, -1, 0, 6, 0, 14));

        TextView av = G.text(c, ac.logged() ? name.substring(0, 1).toUpperCase() : "?", 20, true, R.color.ink);
        av.setGravity(Gravity.CENTER);
        av.setTextColor(Account.contrastOn(ac.logged() ? ac.avatarColor(name) : G.col(c, R.color.accent)));
        av.setBackground(G.tinted(c, R.color.accent, 24));
        if (ac.logged()) av.getBackground().setTint(ac.avatarColor(name));
        card.addView(av, G.lm(av, 54, 54, 0, 0, 14, 0));

        LinearLayout tb = G.col(c);
        card.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        tb.addView(G.text(c, name, 19, true, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 3));
        tb.addView(G.text(c, ac.logged() ? "本机账号 · 收藏、历史、阅读时长按账号保存" : "游客模式 · 点击登录或注册", 12, false, R.color.ink_3));
        card.addView(G.icon(c, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
        card.setOnClickListener(v -> startActivity(new android.content.Intent(c, AccountActivity.class)
                .putExtra("mode", ac.logged() ? "" : "login")));
    }

    /** 阅读时长：今日 / 本周 / 累计 + 近 7 天柱状图 + 最近阅读。 */
    private void readTime() {
        ReadTime rt = ReadTime.get(c);
        String owner = Account.owner(c);
        LinearLayout card = G.col(c);
        G.glassView(card, 2, 28);
        G.pad(card, 18, 16, 18, 12);
        list.addView(card, G.lm(card, 0, -1, 0, 0, 0, 18));

        LinearLayout head = G.row(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(head, G.lm(head, 0, -1, 0, 0, 0, 10));
        head.addView(G.icon(c, R.drawable.ic_s_history, G.ICON_SM, R.color.accent), G.lm(head, -1, -1, 0, 0, 8, 0));
        TextView t = G.text(c, "阅读时长", 16, true, R.color.ink);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(G.text(c, "阅读器前台计时", 11, false, R.color.ink_3));

        LinearLayout nums = G.row(c);
        card.addView(nums, G.lm(nums, 0, -1, 0, 0, 0, 6));
        stat(nums, ReadTime.fmt(rt.today(owner)), "今日");
        stat(nums, ReadTime.fmt(rt.thisWeek(owner)), "本周");
        stat(nums, ReadTime.fmt(rt.total(owner)), "累计");
        for (int i = 0; i < nums.getChildCount(); i++) {
            View v = nums.getChildAt(i);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
            lp.setMargins(0, G.dp(c, 8), 0, G.dp(c, 8));
        }

        JSONArray days = rt.last7(owner);
        BarsView bars = new BarsView(c, days);
        card.addView(bars, G.lm(bars, 0, -1, 0, 0, 0, 6));

        JSONArray recent = rt.recent(owner, 3);
        if (recent.length() == 0) {
            TextView e = G.text(c, "打开任意法规或资讯，阅读时间会自动记录在这里。", 12, false, R.color.ink_3);
            card.addView(e, G.lm(e, 0, -1, 0, 0, 0, 4));
        } else {
            for (int i = 0; i < recent.length(); i++) {
                JSONObject r = recent.optJSONObject(i);
                LinearLayout row = G.row(c);
                row.setGravity(Gravity.CENTER_VERTICAL);
                G.pad(row, 0, 8, 0, 0);
                TextView title = G.text(c, r.optString("t").isEmpty() ? "未命名内容" : r.optString("t"), 13, false, R.color.ink_2);
                title.setSingleLine(true);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
                row.addView(G.text(c, ReadTime.fmt(r.optLong("s")), 12, true, R.color.accent), new LinearLayout.LayoutParams(-2, -2));
                list_recent_open(row, r);
                card.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
        }
    }

    private void list_recent_open(LinearLayout row, JSONObject r) {
        String key = r.optString("key");
        row.setOnClickListener(v -> {
            if (key.startsWith("news:")) LawReaderActivity.startNews(c, key.substring(5), r.optString("t"));
            else {
                JSONObject item = LawLibrary.get(c).item(key.substring(4));
                if (item != null) G.openLaw(c, item, -1); else toast("法规目录中未找到");
            }
        });
    }

    private void stat(LinearLayout row, String num, String name) {
        LinearLayout b = G.col(c);
        b.setGravity(Gravity.CENTER);
        TextView n = G.text(c, num, num.length() > 4 ? 18 : 22, true, R.color.ink);
        n.setGravity(Gravity.CENTER);
        b.addView(n, new LinearLayout.LayoutParams(-1, -2));
        TextView l = G.text(c, name, 12, false, R.color.ink_2);
        l.setGravity(Gravity.CENTER);
        l.setLetterSpacing(0.06f);
        b.addView(l, G.lm(l, -1, -1, 0, 6, 0, 0));
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f) {{ setMargins(0, G.dp(c, 18), 0, G.dp(c, 18)); }});
    }

    private View action(int icon, String title, String meta, View.OnClickListener l) {
        LinearLayout item = G.row(c);
        item.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(item, 16, 12, 12, 12);
        item.setBackground(G.ripple(c, 0));
        FrameLayout ic = new FrameLayout(c);
        ic.setBackground(G.glass(c, 1, 14));
        ic.addView(G.icon(c, icon, G.ICON_SM, R.color.accent), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        item.addView(ic, G.lm(ic, 40, 40, 0, 0, 14, 0));
        LinearLayout tb = G.col(c);
        item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        tb.addView(G.text(c, title, 15, false, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 2));
        tb.addView(G.text(c, meta, 12, false, R.color.ink_3));
        item.addView(G.icon(c, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
        item.setOnClickListener(l);
        return item;
    }

    private void header(String s) {
        TextView h = G.label(c, s);
        list.addView(h, G.lm(h, -1, -1, 4, 22, 0, 6));
    }

    private void empty(String s) {
        TextView e = G.text(c, s, 14, false, R.color.ink_2);
        G.pad(e, 4, 10, 4, 6);
        list.addView(e);
    }

    @Override
    public void onResume() {
        super.onResume();
        // 登录 / 退出或阅读时长变化后，回来时重绘账号卡与统计
        if (content != null && list != null) build(content);
    }
}
