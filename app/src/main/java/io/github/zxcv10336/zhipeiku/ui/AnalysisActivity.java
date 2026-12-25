package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LLMClient;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.ScenarioEngine;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 分析结果：文档式排版——结论 → 法条引文 → 步骤时间线 → 证据标签 → 提示 → 时效 → 全库检索。 */
public class AnalysisActivity extends FragmentActivity {
    private String text;
    private LinearLayout body;
    private FrameLayout aiBtn;
    private TextView aiState;
    private TextView aiLabel;
    private JSONArray retrieved;

    public static void start(Context c, String text) {
        c.startActivity(new Intent(c, AnalysisActivity.class).putExtra("text", text));
    }

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        text = getIntent().getStringExtra("text");
        if (text == null) text = "";

        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        ScrollView sc = new ScrollView(this);
        sc.setClipToPadding(false);
        LinearLayout col = G.col(this);
        G.pad(col, 20, 16, 20, 110);
        G.insetContentTop(col, 16);
        sc.addView(col);
        root.addView(sc, new FrameLayout.LayoutParams(-1, -1));

        // 无顶栏：返回 + “AI 分析”作为右下角悬浮玻璃按钮，与阅读器底部控件同一套材质
        LinearLayout bottomRow = G.row(this);
        bottomRow.setGravity(Gravity.BOTTOM | Gravity.END);
        root.addView(bottomRow, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        G.pad(bottomRow, 16, 0, 16, G.dp(this, 22));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bottomRow, (v, ins) -> {
            v.setPadding(G.dp(this, 16), 0, G.dp(this, 16), ins.getSystemWindowInsetBottom() + G.dp(this, 22));
            return ins;
        });
        FrameLayout back = G.glassPanel(this, bg, 28);
        android.widget.ImageView biv = G.icon(this, R.drawable.ic_s_back, G.ICON_MD, R.color.ink);
        biv.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        back.addView(biv);
        back.setForeground(G.ripple(this, 28));
        back.setOnClickListener(v -> onBackPressed());
        bottomRow.addView(back, new LinearLayout.LayoutParams(G.dp(this, 56), G.dp(this, 56)));

        aiBtn = G.glassPanel(this, bg, 28);
        TextView aiText = aiLabel = G.text(this, "AI 分析", 14, true, R.color.accent);
        aiText.setGravity(Gravity.CENTER);
        aiBtn.addView(aiText, new FrameLayout.LayoutParams(-1, -1));
        aiBtn.setForeground(G.ripple(this, 28));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(G.dp(this, 112), G.dp(this, 56));
        alp.setMargins(G.dp(this, 12), 0, 0, 0);
        bottomRow.addView(aiBtn, alp);


        TextView query = G.text(this, text, 15, false, R.color.ink_2);
        query.setLineSpacing(G.dp(this, 4), 1f);
        G.pad(query, 16, 12, 16, 12);
        query.setBackground(G.glass(this, 1, 20));
        col.addView(query, G.lm(query, 0, -1, 0, 0, 0, 8));
        // 状态行放在提问气泡下方，不再悬浮遮挡正文
        aiState = G.text(this, LLMClient.get(this).enabled() ? "可点右下角“AI 分析”结合全库条文推理" : "未配置大模型，当前为本地规则结果", 12, false, R.color.ink_2);
        col.addView(aiState, G.lm(aiState, 0, -1, 0, 0, 0, 16));

        body = G.col(this);
        col.addView(body, G.lm(body, 0, -1, 0, 0, 0, 0));
        aiBtn.setOnClickListener(v -> runAI());

        setContentView(root);
        sc.post(() -> sc.fullScroll(View.FOCUS_UP));

        // 流程：本地规则 → 全库检索 → 大模型
        JSONObject local = ScenarioEngine.get(this).analyzeToResult(text);
        render(local, false);
        new Thread(() -> {
            JSONArray r = LawLibrary.get(this).retrieve(text, 14);
            runOnUiThread(() -> { retrieved = r; renderRetrieved(r); });
            Store.get(this).addHistory(text, local, "local");
            if (LLMClient.get(this).enabled()) runAI();
        }).start();
    }

    private void runAI() {
        if (!LLMClient.get(this).enabled()) {
            aiState.setText("先在「我的 → 大模型接口」里配置密钥");
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        aiBtn.setEnabled(false);
        aiBtn.setAlpha(0.6f);
        aiState.setText("正在结合全库条文分析…");
        JSONObject local = ScenarioEngine.get(this).analyzeToResult(text);
        StringBuilder ctx = new StringBuilder();
        if (retrieved != null) for (int i = 0; i < retrieved.length(); i++) {
            JSONObject a = retrieved.optJSONObject(i);
            ctx.append("《").append(a.optString("lawName")).append("》").append(a.optString("text")).append('\n');
        }
        LLMClient.get(this).analyze(text, local, ctx.toString(), (res, err) -> runOnUiThread(() -> {
            aiBtn.setEnabled(true);
            aiBtn.setAlpha(1f);
            if (err != null || res == null) { aiState.setText("大模型调用失败，已保留本地结果：" + (err == null ? "" : err.getMessage())); return; }
            if ("ai_text".equals(res.optString("mode"))) {
                body.removeAllViews();
                section("AI 分析");
                addPara(res.optString("text"), 17);
                aiState.setText("AI 分析 · 自由文本");
                return;
            }
            render(res, true);
            Store.get(this).addHistory(text, res, "ai");
            aiState.setText("AI 分析 · 已结合全库条文");
        }));
    }

    // ---------- 排版 ----------

    private void render(JSONObject r, boolean ai) {
        body.removeAllViews();
        body.addView(G.label(this, ai ? "结论 · AI 分析" : "结论 · 本地规则"), sectionLp(true));
        TextView sum = G.text(this, r.optString("summary"), 19, false, R.color.ink);
        sum.setLineSpacing(G.dp(this, 7), 1f);
        body.addView(sum, G.lm(sum, 0, -1, 0, 10, 0, 8));

        // 风险 + 时效
        FlowLayout meta = new FlowLayout(this);
        int risk = r.optInt("riskLevel", 2);
        String[] rn = {"", "可自行处理", "建议咨询专业人士", "紧急 / 可能涉刑"};
        int[] rc = {0, R.color.ok, R.color.warn, R.color.danger};
        meta.addView(G.tag(this, "风险 " + rn[Math.max(1, Math.min(3, risk))], rc[Math.max(1, Math.min(3, risk))]), tagLp());
        if (!r.optString("limitation").isEmpty()) meta.addView(G.tag(this, "时效 " + r.optString("limitation"), R.color.ink_2), tagLp());
        body.addView(meta, G.lm(meta, 0, -1, 0, 0, 0, 6));

        JSONArray matched = r.optJSONArray("matched");
        if (matched != null && matched.length() > 0) {
            StringBuilder mj = new StringBuilder();
            for (int i = 0; i < matched.length(); i++) mj.append(i > 0 ? "、" : "").append(matched.optString(i));
            TextView m = G.text(this, "识别依据：" + mj, 12, false, R.color.ink_3);
            body.addView(m, G.lm(m, 0, -1, 0, 0, 0, 0));
        }

        // 法条
        JSONArray laws = r.optJSONArray("laws");
        if (laws != null && laws.length() > 0) {
            body.addView(G.label(this, "适用法条"), sectionLp(false));
            for (int i = 0; i < laws.length(); i++) {
                JSONObject l = laws.optJSONObject(i);
                if (l == null) continue;
                LinearLayout item = G.row(this);
                G.pad(item, 0, 2, 0, 2);
                View rule = new View(this);
                rule.setBackground(G.rule(this, false));
                item.addView(rule, G.lm(rule, 3, -1, 0, 2, 12, 2));
                LinearLayout tb = G.col(this);
                item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
                int art = l.optInt("art", l.optInt("article", 0));
                TextView t = G.text(this, "《" + l.optString("law") + "》" + (art > 0 ? "第" + LawLibrary.chinese(art) + "条" : ""), 15, true, R.color.ink);
                tb.addView(t, G.lm(t, -1, -1, 0, 0, 0, 3));
                tb.addView(G.text(this, l.optString("note"), 14, false, R.color.ink_2));
                item.addView(G.icon(this, R.drawable.ic_s_chevron, G.ICON_SM, R.color.ink_3));
                item.setPadding(G.dp(this, 0), G.dp(this, 8), G.dp(this, 0), G.dp(this, 8));
                item.setBackground(G.ripple(this, 0));
                final int artF = art;
                item.setOnClickListener(v -> {
                    LawLibrary.Ref ref = LawLibrary.get(this).resolve(l.optString("law"), artF);
                    if (ref != null) G.openLaw(this, ref.item, ref.idx);
                    else {
                        JSONObject it = LawLibrary.get(this).item(l.optString("law"));
                        if (it == null) {
                            for (JSONObject o : LawLibrary.get(this).catalog()) if (o.optString("name").contains(l.optString("law")) && !"案例".equals(o.optString("level"))) { it = o; break; }
                        }
                        if (it != null) G.openLaw(this, it, -1); else android.widget.Toast.makeText(this, "离线库中未找到该法规，可在搜索页在线检索", 0).show();
                    }
                });
                body.addView(item, G.lm(item, 0, -1, 0, 10, 0, 0));
            }
        }

        // 步骤时间线
        JSONArray steps = r.optJSONArray("steps");
        if (steps != null && steps.length() > 0) {
            body.addView(G.label(this, "处理步骤"), sectionLp(false));
            LinearLayout tl = G.row(this);
            body.addView(tl, G.lm(tl, 0, -1, 0, 12, 0, 0));
            LinearLayout dots = G.col(this);
            tl.addView(dots, G.lm(dots, 24, -1, 0, 0, 8, 0));
            LinearLayout texts = G.col(this);
            tl.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            for (int i = 0; i < steps.length(); i++) {
                boolean last = i == steps.length() - 1;
                View d = new View(this);
                d.setBackground(G.dot(this, i == 0));
                dots.addView(d, G.lm(d, 12, 12, 6, 6, 0, 0));
                if (!last) {
                    View ln = new View(this);
                    ln.setBackground(G.line(this));
                    dots.addView(ln, new LinearLayout.LayoutParams(Math.max(1, G.dp(this, 1)), 0, 1f) {{ setMargins(G.dp(AnalysisActivity.this, 11), 0, 0, 0); }});
                }
                TextView s = G.text(this, steps.optString(i), 15, false, R.color.ink);
                s.setLineSpacing(G.dp(this, 3), 1f);
                texts.addView(s, G.lm(s, 0, -1, 0, 2, 0, last ? 0 : 16));
            }
        }

        // 证据
        JSONArray ev = r.optJSONArray("evidence");
        if (ev != null && ev.length() > 0) {
            body.addView(G.label(this, "需要准备的证据"), sectionLp(false));
            FlowLayout fl = new FlowLayout(this);
            body.addView(fl, G.lm(fl, 0, -1, 0, 12, 0, 0));
            for (int i = 0; i < ev.length(); i++) fl.addView(G.tag(this, ev.optString(i), R.color.ink), tagLp());
        }

        // 注意
        JSONArray wa = r.optJSONArray("warnings");
        if (wa != null && wa.length() > 0) {
            body.addView(G.label(this, "注意事项"), sectionLp(false));
            LinearLayout box = G.col(this);
            G.glassView(box, 1, 20);
            G.pad(box, 14, 10, 14, 10);
            body.addView(box, G.lm(box, 0, -1, 0, 10, 0, 0));
            for (int i = 0; i < wa.length(); i++) {
                LinearLayout w = G.row(this);
                G.pad(w, 0, 6, 0, 6);
                View rule = new View(this);
                rule.setBackground(G.rule(this, true));
                w.addView(rule, G.lm(rule, 3, -1, 0, 3, 12, 3));
                TextView t = G.text(this, wa.optString(i), 14, false, R.color.ink_2);
                t.setLineSpacing(G.dp(this, 3), 1f);
                w.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
                box.addView(w);
            }
        }

        // 候选场景
        JSONArray cand = r.optJSONArray("candidates");
        if (cand != null && cand.length() > 0 && !ai) {
            body.addView(G.label(this, "也可能是"), sectionLp(false));
            FlowLayout fl = new FlowLayout(this);
            body.addView(fl, G.lm(fl, 0, -1, 0, 12, 0, 0));
            for (int i = 0; i < cand.length(); i++) {
                String name = cand.optJSONObject(i).optString("name");
                TextView tag = G.tag(this, name, R.color.accent);
                tag.setOnClickListener(v -> AnalysisActivity.start(this, name));
                fl.addView(tag, tagLp());
            }
        }

        // 检索容器
        LinearLayout retBox = G.col(this);
        retBox.setTag("retrieved");
        body.addView(retBox);
        if (retrieved != null) renderRetrieved(retrieved);
    }

    private void renderRetrieved(JSONArray r) {
        View box = body.findViewWithTag("retrieved");
        if (!(box instanceof LinearLayout) || r == null || r.length() == 0) return;
        LinearLayout ret = (LinearLayout) box;
        ret.removeAllViews();
        ret.addView(G.label(this, "全库检索到的相关条文 · " + r.length()), sectionLp(false));
        LinearLayout card = G.col(this);
        G.glassView(card, 1, 20);
        G.pad(card, 14, 4, 14, 4);
        ret.addView(card, G.lm(card, 0, -1, 0, 12, 0, 0));
        for (int i = 0; i < r.length(); i++) {
            JSONObject a = r.optJSONObject(i);
            LinearLayout item = G.row(this);
            G.pad(item, 0, 10, 0, 10);
            LinearLayout tb = G.col(this);
            item.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
            tb.addView(G.text(this, "《" + a.optString("lawName") + "》", 13, true, R.color.accent), G.lm(tb, -1, -1, 0, 0, 0, 3));
            TextView t = G.text(this, a.optString("text"), 13, false, R.color.ink_2);
            t.setMaxLines(3);
            tb.addView(t);
            item.setBackground(G.ripple(this, 0));
            final String lawId = a.optString("lawId");
            final int idx = a.optInt("idx");
            item.setOnClickListener(v -> {
                JSONObject it = LawLibrary.get(this).item(lawId);
                if (it != null) G.openLaw(this, it, idx);
            });
            card.addView(item);
        }
    }

    private void section(String s) { body.addView(G.label(this, s), sectionLp(false)); }

    private void addPara(String s, float sp) {
        TextView t = G.text(this, s, sp, false, R.color.ink);
        t.setLineSpacing(G.dp(this, 6), 1f);
        body.addView(t, G.lm(t, 0, -1, 0, 10, 0, 10));
    }

    private LinearLayout.LayoutParams sectionLp(boolean first) {
        TextView probe = G.label(this, "");
        LinearLayout.LayoutParams lp = G.lm(probe, -1, -1, 0, first ? 0 : 26, 0, 10);
        return lp;
    }

    private ViewGroup.MarginLayoutParams tagLp() {
        TextView probe = G.tag(this, "", R.color.ink);
        return new ViewGroup.MarginLayoutParams(-2, -2) {{ setMargins(0, 0, G.dp(AnalysisActivity.this, 8), G.dp(AnalysisActivity.this, 8)); }};
    }

    @Override
    public void onBackPressed() { super.onBackPressed(); }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
    }
}
