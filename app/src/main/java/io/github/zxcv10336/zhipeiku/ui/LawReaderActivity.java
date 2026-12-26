package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.style.LeadingMarginSpan;
import android.text.style.AlignmentSpan;
import android.text.style.ForegroundColorSpan;
import android.text.Layout;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import io.github.zxcv10336.zhipeiku.data.Net;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.NewsFetcher;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 阅读器：沉浸正文 + 底部悬浮工具栏（目录 / 查找 / 字号 / 离线），滚动时自动隐现。 */
public class LawReaderActivity extends FragmentActivity {
    private LawLibrary.Doc doc;
    private JSONObject item;
    private String url, title;
    private ScrollView sc;
    private TextView content;
    private FrameLayout toolbar, overlay, favBtn, backBtn;
    private LinearLayout rightBar, bottomRow;
    private GlassBackground bgView;
    private float sp = 17;
    /** 阅读偏好：字号与每篇文章的阅读位置（按法规 id / 资讯 url 记）。 */
    private static final String RPREFS = "reader";
    private View progress;
    private String posKey;
    private int restoredPos;
    private boolean positionRestored;
    private List<Integer> positions = new ArrayList<>();
    private int findPos = -1;
    private String findText = "";
    private boolean toolbarHidden = false;
    private TextView titleView, topTitle, retryView;
    private String pendingUrl;
    private LinearLayout attBox;
    private TextView metaView;
    private String baseMeta = "";
    private ReadTimer readTimer;

    public static void startNews(Context c, String url, String title) {
        c.startActivity(new Intent(c, LawReaderActivity.class).putExtra("url", url).putExtra("title", title));
    }

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        sp = getSharedPreferences(RPREFS, MODE_PRIVATE).getFloat("sp", 17);
        String lawIdExtra = getIntent().getStringExtra("lawId");
        posKey = lawIdExtra != null ? "law:" + lawIdExtra : "url:" + getIntent().getStringExtra("url");
        restoredPos = posKey == null ? 0 : getSharedPreferences(RPREFS, MODE_PRIVATE).getInt("pos_" + posKey, 0);
        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = bgView = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        sc = new ScrollView(this);
        sc.setClipToPadding(false);
        LinearLayout col = G.col(this);
        G.pad(col, 22, 20, 22, 130);
        G.insetContentTop(col, 16);
        sc.addView(col);
        root.addView(sc, new FrameLayout.LayoutParams(-1, -1));
        // 阅读进度：屏幕顶边一条 2dp 主色线，宽度随阅读进度增长
        progress = new View(this);
        progress.setBackground(G.tinted(this, R.color.accent, 0));
        root.addView(progress, new FrameLayout.LayoutParams(0, G.dp(this, 2), Gravity.TOP));

        TextView h = titleView = G.text(this, "", 24, true, R.color.ink);
        h.setLineSpacing(G.dp(this, 6), 1f);
        h.setId(View.generateViewId());
        col.addView(h, G.lm(h, 0, -1, 0, 0, 0, 6));
        TextView meta = metaView = G.text(this, "", 12, false, R.color.ink_3);
        meta.setId(View.generateViewId());
        col.addView(meta, G.lm(meta, 0, -1, 0, 0, 0, 26));
        content = G.text(this, "", sp, false, R.color.ink);
        retryView = G.text(this, "加载失败，点此重试", 14, true, R.color.accent);
        retryView.setPadding(0, G.dp(this, 12), 0, 0);
        retryView.setVisibility(View.GONE);
        retryView.setOnClickListener(v -> loadNews());
        // 排版：行高随字号等比、两端对齐、高质量断行，正文可长按选择复制
        content.setLineSpacing(G.dp(this, 3), 1.34f);
        content.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
        content.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) content.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD);
        content.setTextIsSelectable(true);
        col.addView(content, G.lm(content, 0, -1, 0, 0, 0, 0));
        // 附件区固定在正文之后
        attBox = G.col(this);
        attBox.setVisibility(View.GONE);
        col.addView(attBox, G.lm(attBox, 0, -1, 0, 20, 0, 0));
        col.addView(retryView);

        // 统一顶栏：返回 + 标题 + 收藏
        // 顶栏取消：标题由正文展示
        topTitle = h;

        // 底部一整行：左侧玻璃工具栏（占满剩余宽度）+ 右侧两个独立玻璃圆钮，同一行排版天然不会重叠
        bottomRow = G.row(this);
        bottomRow.setGravity(Gravity.BOTTOM);
        root.addView(bottomRow, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        G.pad(bottomRow, 16, 0, 16, G.dp(this, 22));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bottomRow, (v, ins) -> {
            v.setPadding(G.dp(this, 16), 0, G.dp(this, 16), ins.getSystemWindowInsetBottom() + G.dp(this, 22));
            return ins;
        });

        toolbar = G.glassPanel(this, bg, 28);
        bottomRow.addView(toolbar, new LinearLayout.LayoutParams(0, G.dp(this, 56), 1f));
        LinearLayout bar = G.row(this);
        bar.setGravity(Gravity.CENTER);
        toolbar.addView(bar, new FrameLayout.LayoutParams(-1, -1));
        tool(bar, R.drawable.ic_s_toc, v -> showToc());
        tool(bar, R.drawable.ic_s_search, v -> showFind());
        tool(bar, R.drawable.ic_s_aa, v -> {
            sp = sp >= 21 ? 15 : sp + 2;
            getSharedPreferences(RPREFS, MODE_PRIVATE).edit().putFloat("sp", sp).apply();
            renderText(sp);
            toast("字号 " + (int) sp);
        });
        FrameLayout cloud = tool(bar, R.drawable.ic_s_cloud, v -> downloadNow());

        bottomRow.addView(new View(this), new LinearLayout.LayoutParams(G.dp(this, 12), 1));
        LinearLayout right = rightBar = G.row(this);
        bottomRow.addView(right, new LinearLayout.LayoutParams(-2, G.dp(this, 56)));
        backBtn = glassBtn(R.drawable.ic_s_back, this::onBackPressed);
        right.addView(backBtn);
        favBtn = glassBtn(R.drawable.ic_s_star, this::toggleFav);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(G.dp(this, 56), G.dp(this, 56));
        flp.setMargins(G.dp(this, 12), 0, 0, 0);
        right.addView(favBtn, flp);

        // 覆盖层：目录面板 / 查找面板
        overlay = new FrameLayout(this);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> hideOverlay());

        setContentView(root);

        sc.setOnScrollChangeListener((ScrollView.OnScrollChangeListener) (v, x, y, ox, oy) -> {
            updateProgress();
            if (overlay.getVisibility() == View.VISIBLE) return;
            if (y - oy > 12 && !toolbarHidden) { toolbarHidden = true; bottomRow.animate().translationY(G.dp(this, 90)).alpha(0.4f).setDuration(200).start(); }
            else if (oy - y > 12 && toolbarHidden) { toolbarHidden = false; bottomRow.animate().translationY(0).alpha(1f).setDuration(200).start(); }
        });

        String lawId = getIntent().getStringExtra("lawId");
        if (lawId != null) {
            item = LawLibrary.get(this).item(lawId);
            if (item == null) { finish(); return; }
            h.setText(item.optString("name"));
            topTitle.setText(item.optString("name"));
            setMeta(item.optString("level") + " · 发布 " + item.optString("publish") + " · 施行 " + item.optString("validFrom"));
            readTimer = new ReadTimer("law:" + lawId, item.optString("name"), this::showReadTime);
            boolean online = !item.optBoolean("builtin");
            cloud.setVisibility(online && !item.optBoolean("cached") ? View.VISIBLE : View.GONE);
            refreshFav();
            LawLibrary.get(this).loadDoc(item, (d, err) -> runOnUiThread(() -> {
                if (err != null || d == null) { content.setText("加载失败：" + (err == null ? "" : err.getMessage())); return; }
                doc = d;
                renderText(sp);
                int idx = getIntent().getIntExtra("idx", -1);
                if (idx >= 0) sc.postDelayed(() -> scrollToBlock(idx), 300);
                String find = getIntent().getStringExtra("find");
                if (find != null && !find.isEmpty()) sc.postDelayed(() -> { findText = find; findPos = -1; highlight(); nextMatch(); }, 400);
                if (online && !item.optBoolean("cached")) downloadNow();
            }));
        } else {
            url = getIntent().getStringExtra("url");
            title = getIntent().getStringExtra("title");
            titleView.setText(title);
            topTitle.setText(title);
            setMeta("资讯 · 在线加载");
            readTimer = new ReadTimer("news:" + url, title, this::showReadTime);
            refreshFav();
            loadNews();
        }
    }

    /** 加载资讯正文：先显示占位，成功后用页面完整标题替换列表截断标题，失败给出重试。 */
    private void loadNews() {
        if (url == null || url.isEmpty()) return;
        pendingUrl = url;
        retryView.setVisibility(View.GONE);
        // 离线优先：已离线保存过的资讯直接用本地副本
        java.io.File cached = newsCache(url);
        if (cached.exists()) {
            try {
                JSONObject o = new JSONObject(new String(java.nio.file.Files.readAllBytes(cached.toPath()), "UTF-8"));
                applyNews(o, true);
                return;
            } catch (Exception ignored) {}
        }
        content.setText("正在加载正文…");
        content.setAlpha(0.6f);
        NewsFetcher.fetchArticleFull(url, (o, err) -> runOnUiThread(() -> {
            if (!url.equals(pendingUrl)) return;
            content.setAlpha(1f);
            if (err != null || o == null) {
                content.setText("正文获取失败：" + (err == null ? "" : err.getMessage()));
                retryView.setVisibility(View.VISIBLE);
                return;
            }
            applyNews(o, false);
        }));
    }

    private java.io.File newsCache(String u) {
        java.io.File dir = new java.io.File(getFilesDir(), "news");
        if (!dir.exists()) dir.mkdirs();
        try {
            byte[] d = java.security.MessageDigest.getInstance("MD5").digest(u.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return new java.io.File(dir, sb + ".json");
        } catch (Exception e) { return new java.io.File(dir, (u.hashCode()) + ".json"); }
    }

    private void applyNews(JSONObject o, boolean offline) {
        String full = o.optString("title");
        if (!full.isEmpty() && full.length() > title.length()) { title = full; titleView.setText(full); topTitle.setText(full); refreshFav(); }
        doc = new LawLibrary.Doc();
        JSONArray arr = o.optJSONArray("blocks");
        for (int i = 0; i < (arr == null ? 0 : arr.length()); i++) {
            JSONObject b = arr.optJSONObject(i);
            doc.blocks.add(new LawLibrary.Block(b.optInt("h"), b.optString("t")));
        }
        JSONArray atts = o.optJSONArray("attachments");
            // 有附件入口时，去掉正文里“附件N：xxx”这类纯文字行，避免与附件区重复
            if (atts != null && atts.length() > 0) {
                java.util.Iterator<LawLibrary.Block> it = doc.blocks.iterator();
                while (it.hasNext()) {
                    String t = it.next().t;
                    if (t != null && t.length() <= 80 && t.matches("^\\s*附件\\s*[0-9０-９一二三四五六七八九十]*\\s*[：:].*$")) it.remove();
                }
            }
        if (doc.blocks.isEmpty()) { content.setText("页面没有可提取的正文段落，可能需要到浏览器打开。"); return; }
        renderText(sp);
        renderAttachments(atts);
        if (offline) setMeta("资讯 · 离线副本");
    }

    /** 文末附件：点击在应用内下载并直接打开；已下载的直接打开。 */
    private void renderAttachments(JSONArray atts) {
        attBox.removeAllViews();
        if (atts == null || atts.length() == 0) { attBox.setVisibility(View.GONE); return; }
        attBox.setVisibility(View.VISIBLE);
        TextView label = G.text(this, "附件", 13, true, R.color.ink_3);
        attBox.addView(label, G.lm(label, -2, -2, 0, 0, 0, 8));
        for (int i = 0; i < atts.length(); i++) {
            JSONObject a = atts.optJSONObject(i);
            if (a == null) continue;
            String name = a.optString("name"), u = a.optString("url");
            LinearLayout row = G.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(G.glass(this, 1, 16));
            row.setForeground(G.ripple(this, 16));
            G.pad(row, 14, 12, 14, 12);
            row.addView(G.icon(this, a.optBoolean("image") ? R.drawable.ic_s_doc : R.drawable.ic_s_cloud, G.ICON_SM, R.color.accent));
            TextView t = G.text(this, name, 14, false, R.color.ink);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            tlp.setMargins(G.dp(this, 10), 0, G.dp(this, 8), 0);
            row.addView(t, tlp);
            TextView act = G.text(this, attFile(name, u).exists() ? "打开" : "下载", 13, true, R.color.accent);
            row.addView(act, new LinearLayout.LayoutParams(-2, -2));
            row.setTag(a);
            row.setOnClickListener(v -> fetchAttachment(name, u, act));
            attBox.addView(row, G.lm(row, -1, -2, 0, 8, 0, 0));
        }
    }

    private java.io.File attFile(String name, String u) {
        java.io.File dir = getExternalFilesDir("attachments");
        if (dir == null) dir = new java.io.File(getFilesDir(), "attachments");
        if (!dir.exists()) dir.mkdirs();
        String safe = name.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (!safe.matches("(?is).*\\.[a-z0-9]{2,5}")) {
            String ext = "png";
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?is)\\.(png|jpe?g|gif|webp|bmp|pdf|docx?|xlsx?)(\\?|$)").matcher(u);
            if (m.find()) ext = m.group(1);
            safe = safe + "." + ext;
        }
        return new java.io.File(dir, safe);
    }

    private void fetchAttachment(String name, String u, TextView act) {
        java.io.File f = attFile(name, u);
        if (f.exists()) { openAttachment(f); return; }
        act.setText("下载中…");
        toast("正在下载附件…");
        Net.download(u, f, (file, err) -> runOnUiThread(() -> {
            if (err != null || file == null) { act.setText("下载"); toast("附件下载失败：" + (err == null ? "" : err.getMessage())); return; }
            act.setText("打开");
            toast("已下载：" + name);
            openAttachment(file);
        }));
    }

    private void openAttachment(java.io.File f) {
        try {
            String ext = f.getName().contains(".") ? f.getName().substring(f.getName().lastIndexOf('.') + 1).toLowerCase() : "";
            String mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".files", f);
            Intent it = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime == null ? "*/*" : mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(it, "打开附件"));
        } catch (Exception e) {
            toast("已保存到：" + f.getAbsolutePath() + "（未找到可打开它的应用）");
        }
    }

    /** 与底部工具栏同款的玻璃圆钮。 */
    private FrameLayout glassBtn(int icon, Runnable r) {
        FrameLayout b = G.glassPanel(this, bgView, 28);
        b.setLayoutParams(new LinearLayout.LayoutParams(G.dp(this, 56), G.dp(this, 56)));
        android.widget.ImageView iv = G.icon(this, icon, G.ICON_MD, R.color.ink);
        iv.setTag("icon");
        iv.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        b.addView(iv);
        b.setForeground(G.ripple(this, 28));
        b.setOnClickListener(v -> { if (r != null) r.run(); });
        return b;
    }

    private FrameLayout tool(LinearLayout bar, int icon, View.OnClickListener l) {
        FrameLayout b = new FrameLayout(this);
        b.setForeground(G.ripple(this, 22));
        b.addView(G.icon(this, icon, G.ICON_MD, R.color.ink), new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        bar.addView(b, new LinearLayout.LayoutParams(0, G.dp(this, 56), 1f));
        b.setOnClickListener(l);
        return b;
    }

    private static final java.util.regex.Pattern ARTICLE_NO = java.util.regex.Pattern.compile("^(第[一二三四五六七八九十百千零〇0-9]+条)");

    private void updateProgress() {
        if (progress == null) return;
        View inner = sc.getChildAt(0);
        int max = Math.max(1, (inner == null ? 0 : inner.getHeight()) - sc.getHeight());
        int w = (int) ((long) sc.getWidth() * sc.getScrollY() / max);
        if (progress.getLayoutParams().width != w) { progress.getLayoutParams().width = w; progress.requestLayout(); }
    }

    /**
     * 正文排版：标题居中放大、章节标题主色加粗、条文号（第X条）加粗着色、
     * 普通段落首行缩进两字、段间距约半行、标题前留白更大。
     */
    private void renderText(float size) {
        if (doc == null) { content.setText("加载中…"); return; }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        positions.clear();
        int accent = G.col(this, R.color.accent);
        boolean first = true;
        for (LawLibrary.Block bl : doc.blocks) {
            String t = bl.t == null ? "" : bl.t.trim();
            if (t.isEmpty()) continue;
            if (!first) {
                int nl = sb.length();
                sb.append("\n\n");
                // 用缩小的换行做段间距：普通段约半行，标题前约一行多
                sb.setSpan(new RelativeSizeSpan(bl.h > 0 ? 1.15f : 0.5f), nl, nl + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            first = false;
            int start = sb.length();
            sb.append(t);
            int end = start + t.length();
            if (bl.h > 0) {
                sb.setSpan(new RelativeSizeSpan(bl.h <= 1 ? 1.3f : 1.14f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (bl.h <= 1) sb.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else sb.setSpan(new ForegroundColorSpan(accent), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                java.util.regex.Matcher m = ARTICLE_NO.matcher(t);
                if (m.find()) {
                    sb.setSpan(new StyleSpan(Typeface.BOLD), start, start + m.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(accent), start, start + m.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (t.length() > 40) {
                    final int indent = G.dp(this, size * 2);
                    sb.setSpan(new LeadingMarginSpan() {
                        @Override public int getLeadingMargin(boolean firstLine) { return firstLine ? indent : 0; }
                        @Override public void drawLeadingMargin(Canvas c, Paint p, int x, int dir, int top, int baseline, int bottom, CharSequence text, int s, int e, boolean fl, Layout l) {}
                    }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            positions.add(start);
        }
        content.setTextSize(size);
        content.setText(sb);
        if (!findText.isEmpty()) highlight();
        if (!positionRestored && restoredPos > 0 && posKey != null) {
            positionRestored = true;
            sc.post(() -> sc.scrollTo(0, restoredPos));
        }
        sc.post(this::updateProgress);
    }

    private void scrollToBlock(int idx) {
        if (idx < 0 || idx >= positions.size()) return;
        Layout layout = content.getLayout();
        if (layout == null) return;
        int line = layout.getLineForOffset(positions.get(idx));
        int topY = layout.getLineTop(line);
        sc.smoothScrollTo(0, content.getTop() + topY - G.dp(this, 70));
    }

    // ---------- 目录 ----------
    private void showToc() {
        overlay.removeAllViews();
        LinearLayout panel = G.col(this);
        panel.setBackground(G.sheetBg(this));
        panel.setElevation(G.dp(this, 14));
        G.pad(panel, 20, 14, 20, 40);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, G.dp(this, 420), Gravity.BOTTOM);
        overlay.addView(panel, plp);
        panel.addView(G.label(this, "目录 · " + doc.blocks.size() + " 段"), G.lm(panel, -1, -1, 0, 0, 0, 10));
        List<View> rows = new ArrayList<>();
        for (int i = 0; i < doc.blocks.size(); i++) {
            LawLibrary.Block bl = doc.blocks.get(i);
            if (bl.h == 0 && !bl.t.startsWith("第")) continue;
            final int idx = i;
            rows.add(row(bl.h > 0 ? bl.t : bl.t, v -> { scrollToBlock(idx); hideOverlay(); }));
        }
        if (rows.isEmpty()) rows.add(row("（本文没有章节标题，可用底部“查找”定位条文）", null));
        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(new RowsAdapter(rows));
        panel.addView(rv, new LinearLayout.LayoutParams(-1, -1));
        overlay.setVisibility(View.VISIBLE);
        panel.setTranslationY(panel.getHeight() == 0 ? G.dp(this, 400) : panel.getHeight());
        panel.post(() -> panel.animate().translationY(0).setDuration(280).start());
    }

    private LinearLayout row(String s, View.OnClickListener l) {
        TextView t = G.text(this, s, 15, false, R.color.ink);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        G.pad(t, 4, 12, 4, 12);
        if (l != null) { t.setBackground(G.ripple(this, 0)); t.setOnClickListener(l); }
        LinearLayout box = G.row(this);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    // ---------- 查找 ----------
    private void showFind() {
        overlay.removeAllViews();
        LinearLayout panel = G.col(this);
        panel.setBackground(G.sheetBg(this));
        panel.setElevation(G.dp(this, 14));
        G.pad(panel, 20, 14, 20, 40);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        overlay.addView(panel, plp);
        panel.addView(G.label(this, "文内查找"), G.lm(panel, -1, -1, 0, 0, 0, 10));
        LinearLayout bar = G.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(bar, G.lm(bar, 0, -1, 0, 0, 0, 0));
        EditText e = new EditText(this);
        e.setTypeface(Th.typeface(false));
        e.setBackground(G.glass(this, 1, 24));
        e.setHint("输入关键字，如：违约");
        e.setHintTextColor(G.col(this, R.color.ink_3));
        e.setTextColor(G.col(this, R.color.ink));
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        e.setPadding(G.dp(this, 18), 0, G.dp(this, 18), 0);
        bar.addView(e, new LinearLayout.LayoutParams(0, G.dp(this, 46), 1f));
        TextView next = G.text(this, "下一个", 14, true, R.color.accent);
        next.setPadding(G.dp(this, 14), G.dp(this, 14), G.dp(this, 4), G.dp(this, 14));
        bar.addView(next);
        Runnable doFind = () -> {
            String q = e.getText().toString().trim();
            if (q.isEmpty()) return;
            if (!q.equals(findText)) { findText = q; findPos = -1; highlight(); }
            nextMatch();
        };
        next.setOnClickListener(v -> doFind.run());
        e.setOnEditorActionListener((v, a, ev) -> { doFind.run(); return true; });
        e.requestFocus();
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(e, 0);
        overlay.setVisibility(View.VISIBLE);
    }

    private List<Integer> matches = new ArrayList<>();

    private void highlight() {
        CharSequence cs = content.getText();
        if (!(cs instanceof SpannableStringBuilder)) return;
        SpannableStringBuilder sb = (SpannableStringBuilder) cs;
        BackgroundColorSpan[] olds = sb.getSpans(0, sb.length(), BackgroundColorSpan.class);
        for (BackgroundColorSpan s : olds) sb.removeSpan(s);
        matches.clear();
        if (!findText.isEmpty()) {
            int i = 0;
            while ((i = sb.toString().indexOf(findText, i)) >= 0 && matches.size() < 300) { matches.add(i); i += findText.length(); }
            for (int m : matches) sb.setSpan(new BackgroundColorSpan((G.col(this, R.color.accent) & 0x00FFFFFF) | 0x55000000), m, m + findText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        content.setText(sb);
    }

    private void nextMatch() {
        if (matches.isEmpty()) { toast("没有找到“" + findText + "”"); return; }
        findPos = (findPos + 1) % matches.size();
        Layout layout = content.getLayout();
        if (layout == null) return;
        int line = layout.getLineForOffset(matches.get(findPos));
        sc.smoothScrollTo(0, content.getTop() + layout.getLineTop(line) - G.dp(this, 120));
        toast((findPos + 1) + " / " + matches.size());
    }

    private void hideOverlay() {
        overlay.setVisibility(View.GONE);
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(overlay.getWindowToken(), 0);
    }

    // ---------- 离线 / 收藏 ----------
    /** 云朵按钮：法规 → 存入离线库；资讯 → 保存离线副本（正文 + 附件清单），无网时可直接打开。 */
    private void downloadNow() {
        if (item == null) {
            if (url == null || doc == null || doc.blocks.isEmpty()) { toast("正文加载完成后才能离线保存"); return; }
            try {
                JSONArray bl = new JSONArray();
                for (LawLibrary.Block b : doc.blocks) bl.put(new JSONObject().put("h", b.h).put("t", b.t));
                JSONArray atts = new JSONArray();
                if (attBox.getVisibility() == View.VISIBLE) {
                    for (int i = 0; i < attBox.getChildCount(); i++) {
                        View v = attBox.getChildAt(i);
                        Object tag = v.getTag();
                        if (tag instanceof JSONObject) atts.put(tag);
                    }
                }
                JSONObject o = new JSONObject().put("title", title).put("blocks", bl).put("attachments", atts);
                java.nio.file.Files.write(newsCache(url).toPath(), o.toString().getBytes());
                toast("已离线保存，无网时也可直接打开");
            } catch (Exception e) {
                toast("离线保存失败：" + e.getMessage());
            }
            return;
        }
        if (item.optBoolean("builtin")) return;
        toast("正在下载到离线库…");
        LawLibrary.get(this).ensureOffline(item, () -> runOnUiThread(() -> toast("已存入离线库，下次可直接打开")));
    }

    private String favKey() { return item != null ? (item.optBoolean("builtin") ? "builtin:" : "law:") + item.optString("id") : "news:" + url; }

    private void toggleFav() {
        Store st = Store.get(this);
        String type = item == null ? "news" : "law";
        String id = item == null ? url + "|" + title : item.optString("id");
        String t = item == null ? title : item.optString("name");
        st.toggleFav(type, id, t);
        refreshFav();
        toast(st.isFav(type, id) ? "已收藏" : "已取消收藏");
    }

    private void refreshFav() {
        String type = item == null ? "news" : "law";
        String id = item == null ? url + "|" + title : item.optString("id");
        View old = favBtn.findViewWithTag("icon");
        android.widget.ImageView iv = G.icon(this, R.drawable.ic_s_star, G.ICON_MD, Store.get(this).isFav(type, id) ? R.color.accent_2 : R.color.ink_2);
        iv.setTag("icon");
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        if (old != null) { int idx = favBtn.indexOfChild(old); favBtn.removeView(old); favBtn.addView(iv, idx, lp); }
        else favBtn.addView(iv, lp);
    }

    @Override
    public void onBackPressed() {
        if (overlay.getVisibility() == View.VISIBLE) { hideOverlay(); return; }
        super.onBackPressed();
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, 0).show(); }

    /** 元信息 = 基础信息 + 本文已读时长。 */
    private void setMeta(String s) {
        baseMeta = s;
        if (metaView != null) metaView.setText(s + readSuffix());
    }

    private String readSuffix() {
        if (readTimer == null) return "";
        long sec = readTimer.total(this);
        return sec < 60 ? "" : " · 本文已读 " + io.github.zxcv10336.zhipeiku.data.ReadTime.fmt(sec);
    }

    private void showReadTime() { setMeta(baseMeta); }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
        if (readTimer != null) { readTimer.resume(this); showReadTime(); }
    }

    @Override
    protected void onPause() {
        if (posKey != null && sc != null) getSharedPreferences(RPREFS, MODE_PRIVATE).edit().putInt("pos_" + posKey, sc.getScrollY()).apply();
        if (readTimer != null) readTimer.pause();
        super.onPause();
    }
}
