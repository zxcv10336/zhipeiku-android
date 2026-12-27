package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.ScenarioEngine;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 首页画布：大标题 → 提问气泡 → 常见困境 → 四宫格入口 → 最近分析。 */
public class HomeView extends ScrollView {
    public HomeView(Context c) {
        super(c);
        setFillViewport(true);
        setClipToPadding(false);
        LinearLayout col = G.col(c);
        G.pad(col, 20, topInset(c) + 10, 20, 110);
        addView(col, new ViewGroup.LayoutParams(-1, -2));

        // 顶部品牌行
        LinearLayout head = G.row(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(head, G.lm(head, 0, -1, 0, 0, 0, 0));
        TextView avatar = G.text(c, "?", 17, true, R.color.ink);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(G.grad(c, R.color.accent, R.color.blob_c, 315, 22));
        avatar.setTag("avatar");
        head.addView(avatar, G.lm(avatar, 44, 44, 0, 0, 12, 0));
        avatar.setOnClickListener(v -> c.startActivity(new android.content.Intent(c, AccountActivity.class)));
        LinearLayout brand = G.col(c);
        head.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));
        brand.addView(G.text(c, "法灵", 17, true, R.color.ink), G.lm(brand, -1, -1, 0, 0, 0, 2));
        FrameLayout search = G.circleBtn(c, R.drawable.ic_s_search, 42, R.color.ink_2, () ->
                c.startActivity(new Intent(c, SearchActivity.class)));
        head.addView(search, new LinearLayout.LayoutParams(G.dp(c, 42), G.dp(c, 42)));
        FrameLayout settings = G.circleBtn(c, R.drawable.ic_s_settings, 42, R.color.ink_2, () ->
                c.startActivity(new Intent(c, SettingsActivity.class)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(G.dp(c, 42), G.dp(c, 42));
        slp.setMargins(G.dp(c, 8), 0, 0, 0);
        head.addView(settings, slp);

        // 大标题
        TextView h1 = G.text(c, "遇到什么情况，\n把现场说清楚就行。", 30, true, R.color.ink);
        h1.setLineSpacing(G.dp(c, 6), 1f);
        col.addView(h1, G.lm(h1, -1, -1, 0, 30, 0, 0));

        // 说明小气泡（可关闭，关闭后不再出现）
        final SharedPreferences prefs = c.getSharedPreferences("ui", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("tip_home_dismissed", false)) {
            LinearLayout tip = G.row(c);
            tip.setGravity(Gravity.CENTER_VERTICAL);
            G.pad(tip, 14, 8, 6, 8);
            tip.setBackground(G.glass(c, 1, 20));
            tip.setElevation(G.dp(c, 4));
            TextView tt = G.text(c, "描述现场情况，我会从事件定性、涉及的法律问题、现场处置、报告与证据几个方面分析，还能继续追问。", 12, false, R.color.ink_2);
            tt.setLineSpacing(G.dp(c, 2), 1f);
            tip.addView(tt, new LinearLayout.LayoutParams(0, -2, 1f));
            FrameLayout tipClose = G.circleBtn(c, R.drawable.ic_s_close, 32, R.color.ink_3, () -> {
                prefs.edit().putBoolean("tip_home_dismissed", true).apply();
                col.removeView(tip);
            });
            tip.addView(tipClose, new LinearLayout.LayoutParams(G.dp(c, 32), G.dp(c, 32)));
            col.addView(tip, G.lm(tip, 0, -1, 4, 14, 4, 0));
        }

        // 提问气泡
        FrameLayout bubble = new FrameLayout(c);
        G.glassView(bubble, 2, 32);
        bubble.setElevation(G.dp(c, 8));
        col.addView(bubble, G.lm(bubble, 0, -1, 0, 22, 0, 0));
        EditText input = new EditText(c);
        input.setTypeface(Th.typeface(false));
        input.setBackground(null);
        input.setHint("例如：罪犯在劳动现场与他人发生冲突…");
        input.setHintTextColor(G.col(c, R.color.ink_3));
        input.setTextColor(G.col(c, R.color.ink));
        input.setTextSize(16);
        input.setGravity(Gravity.TOP);
        input.setMinLines(3);
        input.setMaxLines(6);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setPadding(G.dp(c, 18), G.dp(c, 16), G.dp(c, 64), G.dp(c, 16));
        bubble.addView(input, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout send = new FrameLayout(c);
        send.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, G.grad(c, R.color.accent, R.color.accent_2, 315, 28)));
        send.setForeground(G.ripple(c, 24));
        send.addView(G.icon(c, R.drawable.ic_s_send, G.ICON_MD, R.color.glass3), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        FrameLayout.LayoutParams selp = new FrameLayout.LayoutParams(G.dp(c, 48), G.dp(c, 48), Gravity.BOTTOM | Gravity.END);
        selp.setMargins(0, 0, G.dp(c, 10), G.dp(c, 10));
        bubble.addView(send, selp);
        View.OnClickListener go = v -> {
            String t = input.getText().toString().trim();
            if (t.isEmpty()) { input.setError("先说说发生了什么"); return; }
            AnalysisActivity.start(c, t);
        };
        send.setOnClickListener(go);
        input.setOnEditorActionListener((v, a, e) -> { go.onClick(v); return true; });

        // 常见困境
        addSection(c, col, "常见困境", null, null);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        col.addView(hs, G.lm(hs, 0, -1, -20, 12, 0, 0));
        LinearLayout chips = G.row(c);
        G.pad(chips, 20, 0, 20, 0);
        hs.addView(chips, new ViewGroup.LayoutParams(-2, -2));
        for (JSONObject s : ScenarioEngine.get(c).all()) {
            TextView chip = G.text(c, s.optString("name"), 14, false, R.color.ink);
            chip.setPadding(G.dp(c, 14), G.dp(c, 9), G.dp(c, 14), G.dp(c, 9));
            chip.setBackground(G.glass(c, 1, 20));
            chip.setForeground(G.ripple(c, 20));
            chips.addView(chip, G.lm(chip, -1, -1, 0, 0, 8, 0));
            chip.setOnClickListener(v -> AnalysisActivity.start(c, s.optString("name")));
        }

        // 四宫格入口
        addSection(c, col, "资料库", null, null);
        LawLibrary lib = LawLibrary.get(c);
        int lawCount = 0, caseCount = 0;
        boolean ready = lib.isReady();
        for (JSONObject o : lib.catalog()) {
            if ("案例".equals(o.optString("level"))) caseCount++;
            else lawCount++;
        }
        if (!ready) { lawCount = 1973; caseCount = 52; }
        String[][] tiles = {
                {"法规库", lawCount + " 部现行有效", "book"},
                {"案例", caseCount + " 篇裁判要旨", "gavel"},
                {"资讯", "法院 · 检察院 · 国务院", "news"},
                {"我的", "收藏 · 历史 · 设置", "user"},
        };
        LinearLayout grid = G.col(c);
        col.addView(grid, G.lm(grid, 0, -1, 0, 12, 0, 0));
        for (int r = 0; r < 2; r++) {
            LinearLayout line = G.row(c);
            grid.addView(line, G.lm(line, 0, -1, 0, 0, 0, r == 0 ? 12 : 0));
            for (int k = 0; k < 2; k++) {
                String[] t = tiles[r * 2 + k];
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, G.dp(c, 118), 1f);
                tlp.setMargins(k == 0 ? 0 : G.dp(c, 6), 0, k == 0 ? G.dp(c, 6) : 0, 0);
                line.addView(tile(c, t[0], t[1], iconFor(t[2]), r * 2 + k), tlp);
            }
        }

        // 狱警工具
        addSection(c, col, "狱警工具", null, null);
        String[][] tools = {
                {"刑期与释放日", "羁押折抵 · 减刑", "gavel"},
                {"减刑假释校验", "最低实际执行期限", "scale"},
                {"办案期限计算", "办案 · 监管执行", "clock"},
                {"执法文书要点", "记录 · 提请 · 自查", "doc"},
                {"办案助手", "案情 → 条款 · 证据", "shield"},
                {"监管法规速查", "监狱法 · 民警执法", "book"},
                {"罪名与红线", "罪犯狱内 · 民警自身", "gavel"},
                {"监狱工作要点", "刑罚执行 · 教育 · 侦查 · 生产", "user"},
                {"数罪并罚计算", "漏罪 · 又犯罪", "scale"},
                {"现场急救", "出血 · 骨折 · 窒息", "heart"},
                {"法律视频", "普法 · 急救演示", "news"},
        };
        for (int r = 0; r < 4; r++) {
            LinearLayout line = G.row(c);
            grid.addView(line, G.lm(line, 0, -1, 0, 0, 0, r == 3 ? 0 : 12));
            for (int k = 0; k < 3; k++) {
                int idx = r * 3 + k;
                if (idx >= tools.length) { line.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f)); continue; }
                String[] t = tools[idx];
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, G.dp(c, 104), 1f);
                tlp.setMargins(k == 0 ? 0 : G.dp(c, 4), 0, k == 2 ? 0 : G.dp(c, 4), 0);
                line.addView(tile(c, t[0], t[1], iconFor(t[2]), 4 + idx), tlp);
            }
        }

        if (!ready) lib.whenReady(() -> post(() -> { if (getContext() != null && ((MainActivity) getContext()).getSupportFragmentManager().getBackStackEntryCount() == 0) swapHome(); }));

        // 最近分析
        addSection(c, col, "最近分析", "全部记录", () -> ((MainActivity) c).openSheet(new MineSheet()));
        JSONArray hist = Store.get(c).history();
        LinearLayout histBox = G.col(c);
        G.glassView(histBox, 1, 24);
        col.addView(histBox, G.lm(histBox, 0, -1, 0, 12, 0, 0));
        int n = Math.min(hist.length(), 4);
        if (n == 0) {
            TextView empty = G.text(c, "还没有分析记录。在上方描述你的情况，或从「常见困境」里选一个开始。", 14, false, R.color.ink_2);
            G.pad(empty, 16, 16, 16, 16);
            histBox.addView(empty);
        }
        for (int i = 0; i < n; i++) {
            JSONObject h = hist.optJSONObject(i);
            LinearLayout item = G.row(c);
            item.setGravity(Gravity.CENTER_VERTICAL);
            G.pad(item, 16, 13, 16, 13);
            if (i > 0) {
                View div = new View(c);
                div.setBackground(G.line(c));
                histBox.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, G.dp(c, 0.6f))) {{ setMargins(G.dp(c, 16), 0, G.dp(c, 16), 0); }});
            }
            LinearLayout tb = G.col(c);
            tb.addView(G.text(c, h.optString("text"), 15, false, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 4));
            String when = h.has("time") ? DateUtils.getRelativeTimeSpanString(h.optLong("time")).toString() : "";
            String mode = "ai".equals(h.optString("mode")) ? "AI 分析" : "规则分析";
            tb.addView(G.text(c, when + " · " + mode, 12, false, R.color.ink_3), G.lm(tb, -1, -1, 0, 0, 0, 0));
            item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
            item.addView(G.icon(c, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
            final String text = h.optString("text");
            item.setBackground(G.ripple(c, 0));
            item.setOnClickListener(v -> AnalysisActivity.start(c, text));
            histBox.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** 目录加载完成后，用真实统计替换整张首页。 */
    private void swapHome() {
        ViewGroup parent = (ViewGroup) getParent();
        if (parent instanceof FrameLayout) {
            MainActivity a = (MainActivity) getContext();
            FrameLayout content = (FrameLayout) parent;
            content.removeAllViews();
            HomeView fresh = new HomeView(a);
            a.setHome(fresh);
            content.addView(fresh, new FrameLayout.LayoutParams(-1, -1));
        }
    }

    private static int iconFor(String key) {
        switch (key) {
            case "book": return R.drawable.ic_s_book;
            case "gavel": return R.drawable.ic_s_gavel;
            case "news": return R.drawable.ic_s_news;
            case "scale": return R.drawable.ic_s_scale;
            case "doc": return R.drawable.ic_s_doc;
            case "shield": return R.drawable.ic_s_shield;
            case "clock": return R.drawable.ic_s_history;
            case "heart": return R.drawable.ic_s_heart;
            default: return R.drawable.ic_s_user;
        }
    }

    private View tile(Context c, String title, String meta, int icon, int which) {
        FrameLayout t = new FrameLayout(c);
        G.glassView(t, 2, 28);
        t.setElevation(G.dp(c, 6));
        t.setForeground(G.ripple(c, 28));
        FrameLayout ic = new FrameLayout(c);
        ic.setBackground(G.glass(c, 1, 20));
        ImageViewWrap.apply(ic, G.icon(c, icon, G.ICON_MD, R.color.accent));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(G.dp(c, 40), G.dp(c, 40), Gravity.TOP | Gravity.START);
        ilp.setMargins(G.dp(c, 16), G.dp(c, 16), 0, 0);
        t.addView(ic, ilp);
        LinearLayout tb = G.col(c);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        tlp.setMargins(G.dp(c, 16), 0, 0, G.dp(c, 14));
        t.addView(tb, tlp);
        boolean small = which >= 4;
        tb.addView(G.text(c, title, small ? 15 : 17, true, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 3));
        TextView mt = G.text(c, meta, small ? 11 : 12, false, R.color.ink_2);
        if (small) mt.setSingleLine(true);
        tb.addView(mt);
        t.setOnClickListener(v -> {
            MainActivity a = (MainActivity) c;
            switch (which) {
                case 1: a.openSheet(new CasesSheet()); break;
                case 2: a.openSheet(new NewsSheet()); break;
                case 3: a.openSheet(new MineSheet()); break;
                case 4: a.openSheet(new ToolsSheet(1)); break;
                case 5: a.openSheet(new ToolsSheet(4)); break;
                case 6: a.openSheet(new ToolsSheet(0)); break;
                case 7: a.openSheet(new ToolsSheet(2)); break;
                case 8: a.openSheet(new ToolsSheet(3)); break;
                case 9: a.openSheet(new LibrarySheet(1)); break;
                case 10: a.openSheet(new ToolsSheet(5)); break;
                case 11: a.openSheet(new ToolsSheet(6)); break;
                case 12: a.openSheet(new ToolsSheet(7)); break;
                case 13: a.openSheet(new ToolsSheet(8)); break;
                case 14: a.openSheet(new VideoSheet()); break;
                default: a.openSheet(new LibrarySheet()); break;
            }
        });
        return t;
    }

    private static final class ImageViewWrap {
        static void apply(FrameLayout parent, View child) {
            parent.addView(child, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
    }

    private static void addSection(Context c, LinearLayout col, String title, String action, Runnable onAction) {
        LinearLayout line = G.row(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(line, G.lm(line, 0, -1, 0, 28, 0, 0));
        line.addView(G.label(c, title), new LinearLayout.LayoutParams(0, -2, 1f));
        if (action != null && onAction == null) {
            TextView h = G.text(c, action, 12, false, R.color.ink_3);
            line.addView(h);
        } else if (action != null) {
            TextView a = G.text(c, action, 13, true, R.color.accent);
            a.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            a.setOnClickListener(v -> onAction.run());
            line.addView(a);
        }
    }

    static int topInset(Context c) {
        return G.dp(c, 36);
    }

    /** 头像显示当前账号首字（游客为 ?），登录 / 退出后由 MainActivity.onResume 调用刷新。 */
    public void refreshAccount() {
        TextView av = findViewWithTag("avatar");
        if (av == null) return;
        io.github.zxcv10336.zhipeiku.data.Account ac = io.github.zxcv10336.zhipeiku.data.Account.get(getContext());
        String name = ac.displayName();
        av.setText(ac.logged() ? name.substring(0, 1).toUpperCase() : "?");
        av.setTextColor(io.github.zxcv10336.zhipeiku.data.Account.contrastOn(ac.logged() ? ac.avatarColor(name) : G.col(getContext(), R.color.accent)));
        // 游客不染色（恢复头像默认渐变），登录后用账号专属色
        av.getBackground().setTintList(ac.logged() ? android.content.res.ColorStateList.valueOf(ac.avatarColor(name)) : null);
    }
}
