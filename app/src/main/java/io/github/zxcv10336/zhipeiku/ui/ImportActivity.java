package io.github.zxcv10336.zhipeiku.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.DocImporter;
import io.github.zxcv10336.zhipeiku.data.LawLibrary;
import io.github.zxcv10336.zhipeiku.data.Store;

/** 本地法规与制度：导入本省的地方性法规、省局规范性文件、本单位操作流程（文件或粘贴文本），
 *  导入后进入法规库「本地导入」层级，也参与全库条文检索与分析引用。 */
public class ImportActivity extends FragmentActivity {
    private static final int PICK_FILE = 2001;
    private static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);

    private EditText name, region, kind, date, paste;
    private TextView fileState;
    private LinearLayout listBox;
    private String pendingText = null;
    private String pendingName = null;

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        ScrollView sc = new ScrollView(this);
        sc.setClipToPadding(false);
        LinearLayout col = G.col(this);
        G.pad(col, 20, 16, 20, 120);
        G.insetContentTop(col, 24);
        sc.addView(col);
        root.addView(sc, new FrameLayout.LayoutParams(-1, -1));

        TextView title = G.text(this, "本地法规与制度", 26, true, R.color.ink);
        col.addView(title, G.lm(title, -1, -1, 0, 10, 0, 6));
        TextView sub = G.text(this, "各省的地方性法规、省监狱管理局的规范性文件、本单位的操作流程都不一样。把它们导入进来，就能在法规库里查、在条文检索里命中、在分析时作为依据引用。", 13, false, R.color.ink_2);
        sub.setLineSpacing(G.dp(this, 4), 1f);
        col.addView(sub, G.lm(sub, -1, -1, 0, 0, 0, 14));

        // 导入来源
        name = field("文件名称", "如：XX省监狱管理局罪犯考核奖罚办法");
        region = field("地区 / 单位", "如：山西省 · 省监狱管理局");
        kind = field("类别", "地方性法规 / 政策文件 / 操作流程 / 内部制度");
        date = field("发布日期 / 版本", DF.format(new Date()));
        col.addView(name, G.lm(name, 0, 50, 0, 0, 0, 10));
        col.addView(region, G.lm(region, 0, 50, 0, 0, 0, 10));
        col.addView(kind, G.lm(kind, 0, 50, 0, 0, 0, 10));
        col.addView(date, G.lm(date, 0, 50, 0, 0, 0, 10));

        LinearLayout fileRow = G.row(this);
        fileRow.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(fileRow, G.lm(fileRow, 0, -2, 0, 4, 0, 6));
        TextView pick = G.text(this, "选择文件", 14, true, R.color.accent);
        G.pad(pick, 18, 12, 18, 12);
        pick.setBackground(G.glass(this, 1, 18));
        pick.setForeground(G.ripple(this, 18));
        fileRow.addView(pick, G.lm(pick, -2, -2, 0, 0, 10, 0));
        fileState = G.text(this, "支持 txt / md / html / docx", 12, false, R.color.ink_3);
        fileRow.addView(fileState, new LinearLayout.LayoutParams(0, -2, 1f));
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            try {
                startActivityForResult(i, PICK_FILE);
            } catch (Exception e) {
                android.widget.Toast.makeText(this, "这台设备没有可用的文件选择器，可以直接把正文粘贴到下面", 1).show();
            }
        });

        paste = new EditText(this);
        paste.setTypeface(Th.typeface(false));
        paste.setBackground(G.glass(this, 2, 20));
        paste.setHint("…或者直接把正文粘贴到这里（从省局网站复制、从 Word 复制都可以）");
        paste.setHintTextColor(G.col(this, R.color.ink_3));
        paste.setTextColor(G.col(this, R.color.ink));
        paste.setTextSize(14);
        paste.setGravity(Gravity.TOP);
        paste.setMinLines(5);
        paste.setPadding(G.dp(this, 16), G.dp(this, 12), G.dp(this, 16), G.dp(this, 12));
        col.addView(paste, G.lm(paste, 0, -2, 0, 10, 0, 12));

        TextView save = G.text(this, "导入到法规库", 15, true, R.color.glass3);
        save.setGravity(Gravity.CENTER);
        save.setBackground(G.grad(this, R.color.accent, R.color.accent_2, 315, 20));
        save.setForeground(G.ripple(this, 20));
        col.addView(save, G.lm(save, 0, 50, 0, 0, 0, 10));
        save.setOnClickListener(v -> doImport());

        TextView note = G.text(this, "说明：导入的文本会按「第X条」自动分段，进入法规库「本地导入」层级与全文索引；同一部文件可重复导入新版本。文件只存在本机，不上传。", 12, false, R.color.ink_3);
        note.setLineSpacing(G.dp(this, 3), 1f);
        col.addView(note, G.lm(note, 0, -1, 0, 0, 0, 16));

        TextView h = G.label(this, "已导入");
        col.addView(h, G.lm(h, -1, -1, 0, 6, 0, 8));
        listBox = G.col(this);
        col.addView(listBox, G.lm(listBox, 0, -2, 0, 0, 0, 0));
        renderList();

        root.addView(G.bottomBack(this, bg), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
    }

    private EditText field(String hint, String def) {
        EditText e = new EditText(this);
        e.setTypeface(Th.typeface(false));
        e.setBackground(G.glass(this, 1, 18));
        e.setHint(hint);
        e.setHintTextColor(G.col(this, R.color.ink_3));
        e.setTextColor(G.col(this, R.color.ink));
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setPadding(G.dp(this, 16), 0, G.dp(this, 16), 0);
        if (def != null) e.setText(def);
        return e;
    }

    @Override
    protected void onActivityResult(int req, int res, @Nullable Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_FILE || res != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        fileState.setText("读取中…");
        new Thread(() -> {
            try {
                String text = DocImporter.read(this, uri);
                String dn = DocImporter.displayName(this, uri);
                runOnUiThread(() -> {
                    pendingText = text;
                    pendingName = dn.replaceAll("\\.[A-Za-z0-9]+$", "");
                    if (name.getText().toString().trim().isEmpty()) name.setText(pendingName);
                    fileState.setText("已读取 " + text.length() + " 字（" + dn + "）");
                });
            } catch (Exception e) {
                runOnUiThread(() -> fileState.setText("读取失败：" + e.getMessage()));
            }
        }).start();
    }

    private void doImport() {
        String n = name.getText().toString().trim();
        String body = pendingText != null ? pendingText : paste.getText().toString();
        if (n.isEmpty() && pendingName != null) n = pendingName;
        if (n.isEmpty()) { android.widget.Toast.makeText(this, "给这部文件起个名字", 0).show(); return; }
        if (body == null || body.trim().length() < 30) { android.widget.Toast.makeText(this, "正文太短，选文件或粘贴完整内容", 0).show(); return; }
        String norm = LawLibrary.normalize(body);
        String id = LawLibrary.get(this).importLocal(n, region.getText().toString().trim(),
                kind.getText().toString().trim(), date.getText().toString().trim(), norm, LawLibrary.blocksJson(norm));
        android.widget.Toast.makeText(this, "已导入「" + n + "」，可在法规库「本地导入」里查看", 1).show();
        pendingText = null; pendingName = null;
        fileState.setText("支持 txt / md / html / docx");
        paste.setText("");
        renderList();
    }

    private void renderList() {
        listBox.removeAllViews();
        JSONArray arr = Store.get(this).localDocs();
        if (arr.length() == 0) {
            TextView e = G.text(this, "还没有导入本地文件。可以把省局的规范性文件、本监区的处置流程导进来。", 13, false, R.color.ink_2);
            G.pad(e, 4, 8, 4, 8);
            listBox.addView(e);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            LinearLayout row = G.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            G.pad(row, 14, 12, 10, 12);
            row.setBackground(G.ripple(this, 0));
            LinearLayout tb = G.col(this);
            row.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
            tb.addView(G.text(this, o.optString("name"), 15, true, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 3));
            String meta = (o.optString("region").isEmpty() ? "未标注地区" : o.optString("region"))
                    + (o.optString("kind").isEmpty() ? "" : " · " + o.optString("kind"))
                    + (o.optString("date").isEmpty() ? "" : " · " + o.optString("date"))
                    + " · " + o.optInt("chars") + " 字";
            tb.addView(G.text(this, meta, 12, false, R.color.ink_3));
            final String id = o.optString("id");
            final String nm = o.optString("name");
            TextView del = G.text(this, "删除", 13, true, R.color.danger);
            G.pad(del, 12, 8, 12, 8);
            del.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setTitle("删除「" + nm + "」？")
                    .setMessage("会同时从法规库和条文索引里移除，不影响其他文件。")
                    .setPositiveButton("删除", (d, w) -> { LawLibrary.get(this).removeLocal(id); renderList(); })
                    .setNegativeButton("取消", null).show());
            row.addView(del);
            row.setOnClickListener(v -> {
                JSONObject item = LawLibrary.get(this).item(id);
                if (item != null) G.openLaw(this, item, -1);
            });
            listBox.addView(row);
            View div = new View(this);
            div.setBackground(G.line(this));
            listBox.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, G.dp(this, 0.6f))));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
    }
}
