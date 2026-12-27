package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 读取用户选择的本地文件（txt / md / html / docx），统一转成纯文本，供本地法规导入使用。 */
public class DocImporter {

    public static String read(Context c, Uri uri) throws Exception {
        String name = displayName(c, uri);
        String lower = name.toLowerCase();
        byte[] data = readAll(c, uri);
        if (lower.endsWith(".docx")) return fromDocx(data);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return stripHtml(decode(data));
        return decode(data);
    }

    public static String displayName(Context c, Uri uri) {
        try (android.database.Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return cur.getString(i);
            }
        } catch (Exception ignored) {}
        String p = uri.getLastPathSegment();
        return p == null ? "未命名.txt" : p;
    }

    private static byte[] readAll(Context c, Uri uri) throws Exception {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception("无法打开文件");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    /** UTF-8 优先；出现大量替换字符时按 GBK 重解（不少政府网站导出的 txt 是 GBK）。 */
    private static String decode(byte[] d) {
        String s = new String(d, java.nio.charset.StandardCharsets.UTF_8);
        int bad = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\uFFFD') bad++;
        if (bad > Math.max(3, s.length() / 200)) {
            try { return new String(d, "GBK"); } catch (Exception ignored) {}
        }
        return s.replace("\uFEFF", "");
    }

    /** docx：解压 word/document.xml，按段落提取 w:t 文本。 */
    private static String fromDocx(byte[] data) throws Exception {
        StringBuilder out = new StringBuilder();
        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(data))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (!"word/document.xml".equals(e.getName())) continue;
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = zip.read(buf)) > 0) bo.write(buf, 0, n);
                String xml = new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                for (String p : xml.split("</w:p>")) {
                    StringBuilder line = new StringBuilder();
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<w:t[^>]*>([\\s\\S]*?)</w:t>").matcher(p);
                    while (m.find()) line.append(m.group(1));
                    String t = unescape(line.toString()).trim();
                    if (!t.isEmpty()) out.append(t).append('\n');
                }
                break;
            }
        }
        if (out.length() == 0) throw new Exception("这个 docx 里没有可读取的文字，可能是扫描件");
        return out.toString();
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }

    /** html：去脚本样式，块级标签换行，实体解码。 */
    private static String stripHtml(String html) {
        String s = html.replaceAll("(?is)<(script|style)[^>]*>[\\s\\S]*?</\\1>", "")
                .replaceAll("(?is)<!--.*?-->", "");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)</(p|div|tr|li|h[1-6]|table|section)>", "\n")
             .replaceAll("(?i)</t[dh]>", " ")
             .replaceAll("<[^>]+>", "");
        s = unescape(s);
        s = s.replaceAll("[ \t\u00A0]+", " ").replaceAll("\n{3,}", "\n\n");
        return s.trim();
    }
}
