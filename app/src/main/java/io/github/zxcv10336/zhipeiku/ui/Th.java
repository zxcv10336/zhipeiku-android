package io.github.zxcv10336.zhipeiku.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.HashMap;

import io.github.zxcv10336.zhipeiku.R;

/**
 * 主题与日间 / 夜间：所有颜色都从这里出（G.col 统一转发）。
 * 每套主题整层换皮：底雾三色、柔光三色、墨色三级、主色、玻璃三层、描边、Sheet 底色。
 * 纯白 / 纯黑 / 暮紫夜自带明暗，不跟随系统；其余主题按「跟随系统 / 日间 / 夜间」取对应的一套。
 */
public final class Th {
    public static final String PREFS = "theme";
    public static final String K_THEME = "theme", K_MODE = "mode";

    /** 跟随系统 / 日间 / 夜间 */
    public static final int MODE_SYSTEM = 0, MODE_LIGHT = 1, MODE_DARK = 2;

    /** 调色板字段顺序，与 {@link #KEYS} 一一对应。 */
    private static final String[] KEYS = {"bg_start", "bg_mid", "bg_end", "blob_a", "blob_b", "blob_c",
            "ink", "ink_2", "ink_3", "accent", "accent_2", "ok", "warn", "danger",
            "glass1", "glass2", "glass3", "stroke", "sheet_bg"};
    private static final HashMap<String, Integer> KEY_INDEX = new HashMap<>();
    static { for (int i = 0; i < KEYS.length; i++) KEY_INDEX.put(KEYS[i], i); }

    /** 主题名、说明、是否固定明暗（-1 不固定，0 固定日间，1 固定夜间）。 */
    public static final String[] NAMES = {"暖纸", "纯白", "纯黑", "樱粉", "海盐青", "暮紫夜"};
    public static final String[] NOTES = {"默认 · 米纸底 + 紫珊瑚薄荷柔光", "固定日间 · 纯白底极简", "固定夜间 · 真黑底护眼",
            "粉雾底 + 樱桃主色", "青盐底 + 海绿主色", "固定夜间 · 紫夜底 + 薰衣草主色"};
    private static final int[] FIXED = {-1, 0, 1, -1, -1, 1};

    private static final int[][] LIGHT = {
            {/* 暖纸 */ c("#F6F2EB"), c("#F1F0F6"), c("#FBF6F0"), c("#8E7CFF"), c("#FF8A73"), c("#7FD8C4"),
                    c("#2B2A3F"), c("#6E6D80"), c("#A09FAF"), c("#6C5CE7"), c("#FF8A73"), c("#3BA776"), c("#D98A2B"), c("#D8464F"),
                    c("#8CFFFFFF"), c("#D9FFFFFF"), c("#FAFFFFFF"), c("#1F2B2A3F"), c("#FCFAF7")},
            {/* 纯白 */ c("#FFFFFF"), c("#FFFFFF"), c("#FFFFFF"), c("#E9E4FF"), c("#FFE3DC"), c("#D9F4EC"),
                    c("#15151A"), c("#5F5F6B"), c("#9A9AA6"), c("#5B4BDB"), c("#E8705A"), c("#2E9A6A"), c("#C97E1E"), c("#CC3B44"),
                    c("#F2FFFFFF"), c("#FFFFFF"), c("#FFFFFF"), c("#1F000000"), c("#FFFFFF")},
            {/* 纯黑 */ c("#000000"), c("#000000"), c("#000000"), c("#1C1C2E"), c("#2E1C1C"), c("#1C2E2A"),
                    c("#F4F4F4"), c("#B8B8B8"), c("#7A7A7A"), c("#A79BFF"), c("#FFA593"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#14FFFFFF"), c("#1FFFFFFF"), c("#F70F0F0F"), c("#26FFFFFF"), c("#0A0A0A")},
            {/* 樱粉 */ c("#FFF3F5"), c("#FDEFF3"), c("#FFF7F0"), c("#FF8FB1"), c("#FFB38A"), c("#C9A7FF"),
                    c("#3A1F2B"), c("#7D5A66"), c("#B08E9A"), c("#E0547E"), c("#F08A5D"), c("#2E9A6A"), c("#C97E1E"), c("#C83A50"),
                    c("#8CFFFFFF"), c("#D9FFFFFF"), c("#FAFFFFFF"), c("#1F3A1F2B"), c("#FFFAFB")},
            {/* 海盐青 */ c("#EEF7F6"), c("#E8F3F5"), c("#F2F8F4"), c("#5FC9B8"), c("#7FB5F0"), c("#9EE0C8"),
                    c("#16302E"), c("#4F6E6B"), c("#8FA9A5"), c("#158F80"), c("#2F7FD0"), c("#2E9A6A"), c("#C97E1E"), c("#C83A50"),
                    c("#8CFFFFFF"), c("#D9FFFFFF"), c("#FAFFFFFF"), c("#1F16302E"), c("#F6FBFA")},
            {/* 暮紫夜 */ c("#150F2A"), c("#1A1233"), c("#1E1030"), c("#5B3FB8"), c("#B84A8A"), c("#3F6FC4"),
                    c("#F1ECFF"), c("#B3A8D6"), c("#7A7099"), c("#B79BFF"), c("#FF8FB8"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#66201A3A"), c("#B3201A3A"), c("#E6201A3A"), c("#26FFFFFF"), c("#1A1330")},
    };
    private static final int[][] DARK = {
            {/* 暖纸 */ c("#141419"), c("#1A1922"), c("#1F1A1E"), c("#5B4BD6"), c("#C9574A"), c("#2F8C7C"),
                    c("#F3F1F7"), c("#B5B3C2"), c("#7C7A8A"), c("#A79BFF"), c("#FFA593"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#66232233"), c("#B3232233"), c("#E6232233"), c("#26FFFFFF"), c("#1C1B24")},
            {/* 纯白 */ c("#FFFFFF"), c("#FFFFFF"), c("#FFFFFF"), c("#E9E4FF"), c("#FFE3DC"), c("#D9F4EC"),
                    c("#15151A"), c("#5F5F6B"), c("#9A9AA6"), c("#5B4BDB"), c("#E8705A"), c("#2E9A6A"), c("#C97E1E"), c("#CC3B44"),
                    c("#F2FFFFFF"), c("#FFFFFF"), c("#FFFFFF"), c("#1F000000"), c("#FFFFFF")},
            {/* 纯黑 */ c("#000000"), c("#000000"), c("#000000"), c("#1C1C2E"), c("#2E1C1C"), c("#1C2E2A"),
                    c("#F4F4F4"), c("#B8B8B8"), c("#7A7A7A"), c("#A79BFF"), c("#FFA593"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#14FFFFFF"), c("#1FFFFFFF"), c("#F70F0F0F"), c("#26FFFFFF"), c("#0A0A0A")},
            {/* 樱粉 */ c("#1F1218"), c("#241419"), c("#1F1418"), c("#B23E62"), c("#D8653F"), c("#6C4FC4"),
                    c("#F8ECF0"), c("#C7A5B1"), c("#8A6A77"), c("#FF7FA3"), c("#FFA080"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#662A1A22"), c("#B32A1A22"), c("#E62A1A22"), c("#26FFFFFF"), c("#241619")},
            {/* 海盐青 */ c("#0F1A1A"), c("#101D20"), c("#0F1C18"), c("#1F8C7C"), c("#2F6FA8"), c("#2FA07C"),
                    c("#E6F3F1"), c("#A3BFBB"), c("#6F8E8A"), c("#4FD1BE"), c("#7FB0F5"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#661A2A28"), c("#B31A2A28"), c("#E61A2A28"), c("#26FFFFFF"), c("#122020")},
            {/* 暮紫夜 */ c("#150F2A"), c("#1A1233"), c("#1E1030"), c("#5B3FB8"), c("#B84A8A"), c("#3F6FC4"),
                    c("#F1ECFF"), c("#B3A8D6"), c("#7A7099"), c("#B79BFF"), c("#FF8FB8"), c("#6CCB9C"), c("#F0B060"), c("#FF7B84"),
                    c("#66201A3A"), c("#B3201A3A"), c("#E6201A3A"), c("#26FFFFFF"), c("#1A1330")},
    };

    /** 每套主题自己的字体（衬线 / 细体 / 等宽 / 手写感 / 窄体 / 中黑）。 */
    public static final String[] FONTS = {"serif", "sans-serif-light", "monospace", "casual", "sans-serif-condensed", "sans-serif-medium"};
    /** 每套主题自己的形状倍率：纯白接近直角，樱粉最圆，其余各不相同。 */
    private static final float[] RADIUS = {1.0f, 0.3f, 0.6f, 1.6f, 0.8f, 1.3f};

    /** 当前主题的字体。 */
    public static android.graphics.Typeface typeface(boolean bold) {
        return android.graphics.Typeface.create(FONTS[theme], bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    /** 把设计系统里的基准圆角换算成当前主题的圆角（dp）。 */
    public static float radius(Context c, float baseDp) {
        return G.dp(c, baseDp * RADIUS[theme]);
    }

    /** 当前主题里图标应使用的颜色资源与透明度：不只是换底色，图标本身也随主题变。 */
    public static int iconColorRes(int colorRes) {
        switch (theme) {
            case 1: return colorRes == R.color.ink ? R.color.ink_2 : colorRes;      // 纯白：图标降一级，更轻
            case 2: case 5: return R.color.accent;                                      // 纯黑 / 暮紫夜：图标用主色
            case 3: return colorRes == R.color.ink ? R.color.accent : colorRes;       // 樱粉：图标樱桃色
            default: return colorRes;
        }
    }

    public static float iconAlpha() { return theme == 1 ? 0.85f : 1f; }

    /** 纯白主题的圆钮不要玻璃描边底，只留图标；樱粉的圆钮换成主色柔底。 */
    public static int iconContainer() { return theme == 1 ? 1 : theme == 3 ? 2 : 0; }

    private static int theme = 0, mode = MODE_SYSTEM;
    private static boolean dark = false;
    private static int[] palette = LIGHT[0];
    private static final HashMap<Integer, String> RES_NAME = new HashMap<>();
    /** 主题每改动一次 +1，页面在 onResume 比对后自行 recreate。 */
    public static int revision = 0;

    private Th() {}

    private static int c(String hex) { return Color.parseColor(hex); }

    /** 读取偏好并解析当前明暗；Activity 启动时调用一次。 */
    public static void init(Context ctx) {
        SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        theme = Math.max(0, Math.min(NAMES.length - 1, p.getInt(K_THEME, 0)));
        mode = p.getInt(K_MODE, MODE_SYSTEM);
        boolean sysNight = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean d = mode == MODE_DARK || (mode == MODE_SYSTEM && sysNight);
        if (FIXED[theme] == 0) d = false;
        if (FIXED[theme] == 1) d = true;
        dark = d;
        palette = d ? DARK[theme] : LIGHT[theme];
    }

    public static int theme() { return theme; }
    public static int mode() { return mode; }
    public static boolean isDark() { return dark; }
    public static boolean fixed(int t) { return FIXED[t] != -1; }
    public static boolean isFixedDark(int t) { return FIXED[t] == 1; }

    /** 主题页预览用：按主题取「日间」那套的某个字段（固定夜间的主题取夜间那套）。 */
    public static int color(int theme, int field) {
        return (FIXED[theme] == 1 ? DARK[theme] : LIGHT[theme])[field];
    }

    public static void apply(Context ctx, int newTheme, int newMode) {
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(K_THEME, newTheme).putInt(K_MODE, newMode).apply();
        init(ctx);
        revision++;
    }

    /** 调色板取色（按字段名）。 */
    public static int color(String key) {
        Integer i = KEY_INDEX.get(key);
        return i == null ? 0xFF000000 : palette[i];
    }

    /** 把资源 id 解析成当前主题颜色；不在调色板里的资源原样返回。 */
    public static int color(Context ctx, int resId) {
        String name = RES_NAME.get(resId);
        if (name == null) {
            try { name = ctx.getResources().getResourceEntryName(resId); } catch (Exception e) { name = ""; }
            RES_NAME.put(resId, name);
        }
        Integer i = KEY_INDEX.get(name);
        return i == null ? ContextCompat.getColor(ctx, resId) : palette[i];
    }

    /** 每个页面构建时记下的主题版本号；回到前台时与当前版本比对，不同就重建。 */
    private static final java.util.WeakHashMap<Activity, Integer> BUILT = new java.util.WeakHashMap<>();

    /** 页面 onResume 调用：页面是在旧主题下构建的就重建，让首页、面板和所有页面一起换皮。 */
    public static void syncOnResume(Activity a) {
        Integer built = BUILT.get(a);
        if (built == null || built != revision) { BUILT.put(a, revision); a.recreate(); }
    }

    /** Activity 启动时：解析主题、套 Material 深色覆盖层、窗口底色、状态栏图标明暗。 */
    public static void applyToWindow(Activity a) {
        init(a);
        BUILT.put(a, revision);
        if (dark) a.getTheme().applyStyle(R.style.ThemeOverlay_ZPK_Night, true);
        else a.getTheme().applyStyle(R.style.ThemeOverlay_ZPK_Day, true);
        a.getWindow().setBackgroundDrawable(new ColorDrawable(color("bg_mid")));
        WindowInsetsControllerCompat ctl = WindowCompat.getInsetsController(a.getWindow(), a.getWindow().getDecorView());
        ctl.setAppearanceLightStatusBars(!dark);
        ctl.setAppearanceLightNavigationBars(!dark);
        View decor = a.getWindow().getDecorView();
        decor.setSystemUiVisibility(decor.getSystemUiVisibility()); // 触发刷新
    }
}
