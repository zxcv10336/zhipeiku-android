package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.ViewOutlineProvider;
import android.graphics.Outline;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import org.json.JSONObject;

import io.github.zxcv10336.zhipeiku.R;

/** 设计系统：所有尺寸、圆角、玻璃层级、排版都从这里出，页面不直接写颜色与圆角。 */
public final class G {
    public static final float R_XL = 32f, R_L = 24f, R_M = 16f, R_S = 12f;

    private G() {}

    /** 内容延伸到状态栏 / 导航栏之下，由页面自己用顶部留白避让，这样渐变底与柔光才能铺满全屏。 */
    public static void edgeToEdge(android.app.Activity a) {
        Th.applyToWindow(a);
        android.view.Window w = a.getWindow();
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    public static final int BAR_H = 40;

    /**
     * 统一顶栏：窄（内容 40dp，不显示标题，标题由正文自行展示）+ 半透明毛玻璃（同步背景柔光并模糊）+ 细底边。
     * 左：返回圆钮；中：标题；右：可选动作（收藏 / 自定义）。
     */
    public static FrameLayout topBar(Context c, GlassBackground bg, String title, Runnable onBack, View right) {
        FrameLayout bar = new FrameLayout(c);
        // 高度固定 = 状态栏 + 48dp，磨砂底从屏幕最顶端铺满，避免状态栏区域露出窗口底色
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, dp(c, BAR_H), Gravity.TOP);
        bar.setLayoutParams(blp);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bar, (v, ins) -> {
            int top = ins.getSystemWindowInsetTop();
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null && lp.height != top + dp(c, BAR_H)) { lp.height = top + dp(c, BAR_H); v.requestLayout(); }
            return ins;
        });

        if (bg != null) {
            GlassBackground blur = new GlassBackground(c);
            blur.slaveOf(bg);
            bar.addView(blur, new FrameLayout.LayoutParams(-1, -1));
        }
        View scrim = new View(c);
        scrim.setBackground(tinted(c, R.color.glass1, 0));
        bar.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        pad(row, 10, 4, 10, 4);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(-1, -1);
        bar.addView(row, rlp);

        if (onBack != null) {
            FrameLayout back = circleBtn(c, R.drawable.ic_s_back, 32, R.color.ink, onBack);
            back.setForeground(ripple(c, 16));
            row.addView(back, new LinearLayout.LayoutParams(dp(c, 32), dp(c, 32)));
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(dp(c, 10), 1);
            row.addView(new View(c), gap);
        }
        // 标题占位：顶栏不显示文字，仅保留引用给调用方（正文自己展示标题）
        TextView t = text(c, "", 15, false, R.color.ink);
        t.setTag("title");
        t.setVisibility(View.GONE);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        // 中间弹性空位，把右侧动作推到最右
        row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        if (right != null) row.addView(right);
        insetTop(row);
        View line = new View(c);
        line.setBackground(line(c));
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(-1, Math.max(1, dp(c, 0.6f)), Gravity.BOTTOM);
        bar.addView(line, llp);
        bar.setElevation(dp(c, 4));
        return bar;
    }

    /**
     * 真正的毛玻璃面板：底层是与页面背景同步的模糊柔光，上层是半透明磨砂面，整体按圆角裁切。
     * 用于悬浮工具栏 / 圆钮，调用方自行设置 LayoutParams 与子控件。
     */
    public static FrameLayout glassPanel(Context c, GlassBackground bg, float radiusDp) {
        FrameLayout panel = new FrameLayout(c);
        if (bg != null) {
            GlassBackground frost = new GlassBackground(c);
            frost.slaveOf(bg);
            panel.addView(frost, new FrameLayout.LayoutParams(-1, -1));
        }
        View scrim = new View(c);
        // 磨砂面用 98% 不透明的玻璃色，正文基本不透出，仅保留底层柔光的微弱色泽变化
        scrim.setBackground(tinted(c, R.color.glass3, 0));
        panel.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        float r = Th.radius(c, radiusDp);
        panel.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        panel.setClipToOutline(true);
        return panel;
    }

    /** 让一个顶部栏按状态栏高度自动加上内边距（配合 edgeToEdge 使用）。 */
    public static void insetTop(View bar) {
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bar, (v, ins) -> {
            v.setPadding(v.getPaddingLeft(), ins.getSystemWindowInsetTop(), v.getPaddingRight(), v.getPaddingBottom());
            return ins;
        });
    }

    /** 让滚动内容的顶部留白 = 状态栏高度 + extraDp。 */
    public static void insetContentTop(View content, int extraDp) {
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (v, ins) -> {
            v.setPadding(v.getPaddingLeft(), ins.getSystemWindowInsetTop() + dp(v.getContext(), extraDp), v.getPaddingRight(), v.getPaddingBottom());
            return ins;
        });
    }

    public static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }
    /** 全软件取色唯一入口：按当前主题调色板解析，未在调色板中的资源原样返回。 */
    public static int col(Context c, int id) { return Th.color(c, id); }

    /** 细分割线（1dp 高，用于列表）。 */
    public static android.graphics.drawable.Drawable line(Context c) {
        return tinted(c, R.color.stroke, 0);
    }

    /** 整页 Sheet 的顶部圆角底。 */
    public static android.graphics.drawable.GradientDrawable sheetBg(Context c) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(col(c, R.color.sheet_bg));
        float sr = Th.radius(c, 28);
        d.setCornerRadii(new float[]{sr, sr, sr, sr, 0, 0, 0, 0});
        return d;
    }

    /** 两色渐变（主按钮 / 头像）。 */
    public static android.graphics.drawable.GradientDrawable grad(Context c, int from, int to, float angleDeg, float radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{col(c, from), col(c, to)});
        d.setOrientation(orientation(angleDeg));
        d.setCornerRadius(Th.radius(c, radiusDp));
        return d;
    }

    private static android.graphics.drawable.GradientDrawable.Orientation orientation(float deg) {
        android.graphics.drawable.GradientDrawable.Orientation[] o = android.graphics.drawable.GradientDrawable.Orientation.values();
        return o[((int) Math.round(((deg % 360 + 360) % 360) / 45f)) % o.length];
    }

    /** 圆点指示器：实心 / 空心。 */
    public static android.graphics.drawable.GradientDrawable dot(Context c, boolean filled) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(filled ? col(c, R.color.accent) : col(c, R.color.glass3));
        if (!filled) d.setStroke(dp(c, 2), col(c, R.color.accent));
        return d;
    }

    /** 侧线：主色渐变（结论）/ 琥珀（注意事项）。 */
    public static android.graphics.drawable.Drawable rule(Context c, boolean warn) {
        return warn ? tinted(c, R.color.warn, 0) : grad(c, R.color.accent, R.color.accent_2, 270, 0);
    }

    public static GradientDrawable glass(Context c, int level, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        int[] colors = {R.color.glass1, R.color.glass2, R.color.glass3};
        d.setColor(col(c, colors[Math.max(0, Math.min(2, level - 1))]));
        d.setCornerRadius(Th.radius(c, radiusDp));
        d.setStroke(dp(c, 1), col(c, R.color.stroke));
        return d;
    }

    public static View glassView(View v, int level, float radiusDp) {
        v.setBackground(glass(v.getContext(), level, radiusDp));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) v.setClipToOutline(true);
        return v;
    }

    public static GradientDrawable tinted(Context c, int colorRes, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(col(c, colorRes));
        d.setCornerRadius(Th.radius(c, radiusDp));
        return d;
    }

    /** 圆形描边图标按钮（40dp），玻璃底。 */
    public static FrameLayout circleBtn(Context c, int iconRes, float sizeDp, int colorRes, Runnable onClick) {
        FrameLayout b = new FrameLayout(c);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        b.setLayoutParams(lp);
        int box = Th.iconContainer();
        if (box == 1) {
            GradientDrawable none = new GradientDrawable(); none.setColor(0); none.setCornerRadius(Th.radius(c, sizeDp / 2f));
            b.setBackground(none);
        } else if (box == 2) {
            GradientDrawable soft = tinted(c, R.color.accent, sizeDp / 2f); soft.setAlpha(46);
            b.setBackground(soft);
        } else b.setBackground(glass(c, 2, sizeDp / 2f));
        b.setElevation(dp(c, 2));
        b.setForeground(ripple(c, sizeDp / 2f));
        ImageView iv = icon(c, iconRes, sizeDp >= 40 ? ICON_MD : ICON_SM, colorRes);
        iv.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        b.addView(iv);
        b.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return b;
    }

    /**
     * 全软件统一的底部返回：与阅读器 / 分析页同款 56dp 玻璃圆钮，固定右下角（跟随导航栏高度避让）。
     * 页面不再放顶部返回栏，调用方在正文 ScrollView 之后加入，避免被压住。
     */
    public static View bottomBack(android.app.Activity a, GlassBackground bg) {
        LinearLayout row = row(a);
        row.setGravity(Gravity.BOTTOM | Gravity.END);
        pad(row, 16, 0, 16, dp(a, 22));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(row, (v, ins) -> {
            v.setPadding(dp(a, 16), 0, dp(a, 16), ins.getSystemWindowInsetBottom() + dp(a, 22));
            return ins;
        });
        FrameLayout back = glassPanel(a, bg, 28);
        ImageView iv = icon(a, R.drawable.ic_s_back, ICON_MD, R.color.ink);
        iv.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        back.addView(iv);
        back.setForeground(ripple(a, 28));
        back.setOnClickListener(v -> a.onBackPressed());
        row.addView(back, new LinearLayout.LayoutParams(dp(a, 56), dp(a, 56)));
        return row;
    }

    public static RippleDrawable ripple(Context c, float radiusDp) {
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                null, tinted(c, android.R.color.white, radiusDp));
    }

    /** 全软件图标只有两档尺寸：行内 / 列表图标 18dp，按钮内图标 22dp；其他数值自动吸附到最近档位。 */
    public static final float ICON_SM = 18f;
    public static final float ICON_MD = 22f;

    public static ImageView icon(Context c, int res, float sizeDp, int colorRes) {
        sizeDp = sizeDp >= 20f ? ICON_MD : ICON_SM;
        ImageView iv = new ImageView(c);
        int px = dp(c, sizeDp);
        iv.setLayoutParams(new ViewGroup.LayoutParams(px, px));
        iv.setImageResource(res);
        iv.setImageTintList(android.content.res.ColorStateList.valueOf(col(c, Th.iconColorRes(colorRes))));
        iv.setAlpha(Th.iconAlpha());
        return iv;
    }

    public static TextView text(Context c, CharSequence s, float sp, boolean bold, int colorRes) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Th.typeface(bold));
        t.setTextColor(col(c, colorRes));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    /** 小型大写风格标签：字距拉开，用于分节标题。 */
    public static TextView label(Context c, String s) {
        TextView t = text(c, s, 12, true, R.color.ink_2);
        t.setLetterSpacing(0.14f);
        return t;
    }

    public static LinearLayout col(Context c) { return linear(c, LinearLayout.VERTICAL); }
    public static LinearLayout row(Context c) { return linear(c, LinearLayout.HORIZONTAL); }

    private static LinearLayout linear(Context c, int o) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(o);
        return l;
    }

    /** 宽高：负数=包裹内容，0=填满父容器，正数=dp；边距单位 dp。 */
    public static LinearLayout.LayoutParams lm(View v, float w, float h, float ml, float mt, float mr, float mb) {
        Context c = v.getContext();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                w < 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : w == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(c, w),
                h < 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : h == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(c, h));
        p.setMargins(dp(c, ml), dp(c, mt), dp(c, mr), dp(c, mb));
        return p;
    }

    public static void margins(View v, float l, float t, float r, float b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) p).setMargins(dp(v.getContext(), l), dp(v.getContext(), t), dp(v.getContext(), r), dp(v.getContext(), b));
            v.setLayoutParams(p);
        }
    }

    public static void pad(View v, float l, float t, float r, float b) {
        v.setPadding(dp(v.getContext(), l), dp(v.getContext(), t), dp(v.getContext(), r), dp(v.getContext(), b));
    }

    /** 胶囊标签（玻璃一层，12 圆角）。 */
    public static TextView tag(Context c, String s, int colorRes) {
        TextView t = text(c, s, 12, true, colorRes);
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        t.setBackground(glass(c, 1, R_S));
        return t;
    }

    public static void openLaw(Context c, JSONObject item, int idx) {
        Intent i = new Intent(c, LawReaderActivity.class);
        i.putExtra("lawId", item.optString("id"));
        if (idx >= 0) i.putExtra("idx", idx);
        c.startActivity(i);
    }
}
