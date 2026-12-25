package io.github.zxcv10336.zhipeiku.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.Gravity;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LLMClient;

/** 设置：主题与日间 / 夜间 → 大模型接口（开关 → 服务商 → 接口 / 密钥 / 模型 → 连接测试）。 */
public class SettingsActivity extends FragmentActivity {
    private final SharedPreferences.OnSharedPreferenceChangeListener saveAll = (p, k) -> { };

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        LLMClient llm = LLMClient.get(this);
        SharedPreferences p = llm.prefs();

        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        ScrollView sc = new ScrollView(this);
        sc.setClipToPadding(false);
        LinearLayout col = G.col(this);
        G.pad(col, 20, 16, 20, 150);
        G.insetContentTop(col, 20);
        sc.addView(col);
        root.addView(sc, new FrameLayout.LayoutParams(-1, -1));
        // 返回统一放底部（与阅读器同款玻璃圆钮）
        root.addView(G.bottomBack(this, bg), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        TextView t = G.text(this, "设置", 24, true, R.color.ink);
        col.addView(t, G.lm(t, -1, -1, 0, 0, 0, 18));

        themeSection(col);
        TextView llmTitle = G.text(this, "大模型接口", 20, true, R.color.ink);
        col.addView(llmTitle, G.lm(llmTitle, -1, -1, 0, 10, 0, 8));

        TextView intro = G.text(this, "不配置也能用：本地规则引擎 + 全库条文检索已经能给出结论、法条、步骤与证据。配置后会在本地结果之上再做大模型推理。", 14, false, R.color.ink_2);
        intro.setLineSpacing(G.dp(this, 4), 1f);
        col.addView(intro, G.lm(intro, 0, -1, 0, 0, 0, 18));

        // 启用
        LinearLayout sw = G.row(this);
        sw.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(sw, 16, 8, 10, 8);
        sw.setBackground(G.glass(this, 2, 20));
        col.addView(sw, G.lm(sw, 0, -1, 0, 0, 0, 14));
        TextView lt = G.text(this, "启用大模型分析", 15, false, R.color.ink);
        sw.addView(lt, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch s = new Switch(this);
        s.setChecked(p.getBoolean("ai_enabled", false));
        sw.addView(s);
        s.setOnCheckedChangeListener((CompoundButton bv, boolean on) -> p.edit().putBoolean("ai_enabled", on).apply());

        // 服务商
        col.addView(G.label(this, "服务商"), G.lm(col, -1, -1, 0, 6, 0, 0));
        FrameLayout pills = new FrameLayout(this);
        col.addView(pills, G.lm(pills, 0, -1, 0, 8, 0, 0));
        String[] names = new String[LLMClient.PRESETS.length];
        for (int i = 0; i < names.length; i++) names[i] = LLMClient.PRESETS[i][0];
        int sel = 0;
        for (int i = 0; i < names.length; i++) if (names[i].equals(llm.provider())) sel = i;
        java.util.List<String> list = java.util.Arrays.asList(names);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        pills.addView(hs, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout row = G.row(this);
        hs.addView(row, new FrameLayout.LayoutParams(-2, -2));
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView pv = G.text(this, names[i], 14, i == sel, i == sel ? onAccent() : R.color.ink);
            pv.setPadding(G.dp(this, 16), G.dp(this, 8), G.dp(this, 16), G.dp(this, 8));
            pv.setBackground(i == sel ? G.tinted(this, R.color.accent, 20) : G.glass(this, 1, 20));
            pv.setForeground(G.ripple(this, 20));
            row.addView(pv, G.lm(pv, -1, -1, 0, 0, 8, 0));
            pv.setOnClickListener(v -> {
                p.edit().putString("ai_provider", LLMClient.PRESETS[idx][0]).putString("ai_base", LLMClient.PRESETS[idx][1]).putString("ai_model", LLMClient.PRESETS[idx][2]).apply();
                recreate();
            });
        }

        EditText base = field("接口地址", llm.base(), InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(base, G.lm(base, 0, 48, 0, 14, 0, 0));
        base.setOnFocusChangeListener((v, f) -> { if (!f) p.edit().putString("ai_base", base.getText().toString().trim()).apply(); });
        EditText key = field("API 密钥", llm.key(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        col.addView(key, G.lm(key, 0, 48, 0, 10, 0, 0));
        key.setOnFocusChangeListener((v, f) -> { if (!f) p.edit().putString("ai_key", key.getText().toString().trim()).apply(); });
        EditText model = field("模型名称", llm.model(), InputType.TYPE_CLASS_TEXT);
        col.addView(model, G.lm(model, 0, 48, 0, 10, 0, 0));
        model.setOnFocusChangeListener((v, f) -> { if (!f) p.edit().putString("ai_model", model.getText().toString().trim()).apply(); });

        TextView test = G.text(this, "保存并测试连接", 15, true, onAccent());
        test.setGravity(Gravity.CENTER);
        test.setBackground(G.tinted(this, R.color.accent, 26));
        test.setForeground(G.ripple(this, 26));
        col.addView(test, G.lm(test, 0, 52, 0, 18, 0, 0));
        TextView result = G.text(this, "", 13, false, R.color.ink_2);
        col.addView(result, G.lm(result, 0, -1, 0, 0, 0, 0));
        test.setOnClickListener(v -> {
            p.edit().putString("ai_base", base.getText().toString().trim()).putString("ai_key", key.getText().toString().trim()).putString("ai_model", model.getText().toString().trim()).putBoolean("ai_enabled", s.isChecked()).apply();
            result.setText("测试中…");
            llm.test((r, err) -> runOnUiThread(() -> result.setText(err != null ? "失败：" + err.getMessage() : "连接成功：" + r)));
        });

        TextView about = G.text(this, "智配库 " + io.github.zxcv10336.zhipeiku.BuildConfig.VERSION_NAME + " · 法规数据来自 LawRefBook/Laws 开源仓库，仅供参考，不构成法律意见。", 12, false, R.color.ink_3);
        about.setLineSpacing(G.dp(this, 4), 1f);
        col.addView(about, G.lm(about, 0, -1, 0, 26, 0, 0));
        setContentView(root);
    }

    /** 主题：横向卡片（底雾 · 玻璃面 · 主色三色标 + 名称），日间 / 夜间三选一。 */
    private void themeSection(LinearLayout col) {
        TextView h = G.label(this, "主题");
        col.addView(h, G.lm(h, -1, -1, 0, 4, 0, 8));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout row = G.row(this);
        G.pad(row, 0, 0, 8, 0);
        hs.addView(row, new FrameLayout.LayoutParams(-2, -2));
        col.addView(hs, G.lm(hs, 0, -2, 0, 0, 0, 12));
        for (int i = 0; i < Th.NAMES.length; i++) {
            final int idx = i;
            boolean sel = Th.theme() == idx;
            LinearLayout card = G.col(this);
            G.pad(card, 10, 10, 10, 10);
            card.setBackground(sel ? G.tinted(this, R.color.accent, 22) : G.glass(this, 1, 22));
            card.setForeground(G.ripple(this, 22));
            // 三段色标：底雾 / 玻璃面 / 主色
            LinearLayout sw = G.row(this);
            sw.setBackground(G.tinted(this, R.color.stroke, 12));
            G.pad(sw, 2, 2, 2, 2);
            sw.addView(swatch(Th.color(idx, 0)), new LinearLayout.LayoutParams(0, G.dp(this, 30), 2f));
            sw.addView(swatch(Th.color(idx, 16)), new LinearLayout.LayoutParams(0, G.dp(this, 30), 1.2f));
            sw.addView(swatch(Th.color(idx, 9)), new LinearLayout.LayoutParams(0, G.dp(this, 30), 1f));
            card.addView(sw, G.lm(sw, 120, -1, 0, 0, 0, 8));
            TextView name = G.text(this, Th.NAMES[i], 14, sel, sel ? onAccent() : R.color.ink);
            name.setGravity(Gravity.CENTER);
            card.addView(name, G.lm(name, 0, -2, 0, 0, 0, 2));
            TextView note = G.text(this, Th.fixed(idx) ? (Th.isFixedDark(idx) ? "固定夜间" : "固定日间") : "跟随明暗", 11, false, R.color.ink_3);
            note.setGravity(Gravity.CENTER);
            card.addView(note);
            row.addView(card, G.lm(card, -2, -2, 0, 0, 10, 0));
            card.setOnClickListener(v -> {
                Th.apply(this, idx, Th.mode());
                recreate();
            });
        }

        TextView mh = G.label(this, "日间 / 夜间");
        col.addView(mh, G.lm(mh, -1, -1, 0, 10, 0, 8));
        LinearLayout seg = G.row(this);
        seg.setBackground(G.glass(this, 1, 22));
        G.pad(seg, 4, 4, 4, 4);
        col.addView(seg, G.lm(seg, 0, 44, 0, 0, 0, 6));
        String[] modes = {"跟随系统", "日间", "夜间"};
        for (int i = 0; i < modes.length; i++) {
            final int m = i;
            boolean sel = Th.mode() == m;
            TextView tv = G.text(this, modes[i], 14, sel, sel ? onAccent() : R.color.ink_2);
            tv.setGravity(Gravity.CENTER);
            if (sel) tv.setBackground(G.tinted(this, R.color.accent, 18));
            tv.setForeground(G.ripple(this, 18));
            seg.addView(tv, new LinearLayout.LayoutParams(0, -1, 1f));
            tv.setOnClickListener(v -> {
                Th.apply(this, Th.theme(), m);
                recreate();
            });
        }
        TextView tip = G.text(this, Th.fixed(Th.theme()) ? "当前主题「" + Th.NAMES[Th.theme()] + "」自带明暗，这里的设置会在切到其他主题时生效。" : "切换明暗会立即重建所有页面。", 12, false, R.color.ink_3);
        tip.setLineSpacing(G.dp(this, 3), 1f);
        col.addView(tip, G.lm(tip, 0, -2, 0, 0, 0, 0));
    }

    /** 主色底上的文字色：按主色亮度自动取白或深色，避免主色字叠在主色底上看不见。 */
    private int onAccent() { return io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(this, R.color.accent)) < 0xFF808080 ? R.color.ink : android.R.color.white; }

    private View swatch(int color) {
        View v = new View(this);
        v.setBackground(G.tinted(this, R.color.accent, 0));
        v.getBackground().setTint(color);
        return v;
    }

    private EditText field(String hint, String value, int type) {
        EditText e = new EditText(this);
        e.setBackground(G.glass(this, 1, 24));
        e.setHint(hint);
        e.setHintTextColor(G.col(this, R.color.ink_3));
        e.setTextColor(G.col(this, R.color.ink));
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setText(value);
        e.setPadding(G.dp(this, 18), 0, G.dp(this, 18), 0);
        e.setTypeface(Th.typeface(false));
        return e;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
    }
}
