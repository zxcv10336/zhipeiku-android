package io.github.zxcv10336.zhipeiku.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 法治资讯抓取：解析最高法、最高检、中国政府网的列表页，以及用户自定义 RSS。 */
public class NewsFetcher {
    public static final String[][] SOURCES = {
            {"最高人民法院", "https://www.court.gov.cn/zixun.html", "/zixun/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"最高人民检察院", "https://www.spp.gov.cn/spp/zdgz/index.shtml", "/spp/[\\w/]+/t\\d+_\\d+\\.shtml", "https://www.spp.gov.cn"},
            {"国务院政策", "https://www.gov.cn/zhengce/", "(/zhengce/content/|\\./\\d{6}/content_)\\d+\\.htm", "https://www.gov.cn/zhengce/"},
            {"司法解释", "https://www.court.gov.cn/fabu/gengduo/16.html", "/fabu/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"司法文件", "https://www.court.gov.cn/fabu/gengduo/17.html", "/fabu/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"典型案例", "https://www.court.gov.cn/zixun/gengduo/104.html", "/zixun/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"新闻发布会", "https://www.court.gov.cn/zixun/gengduo/26.html", "/zixun/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"指导性案例", "https://www.court.gov.cn/shenpan/gengduo/77.html", "/shenpan/xiangqing/\\d+\\.html", "https://www.court.gov.cn"},
            {"两高司法解释", "https://www.spp.gov.cn/spp/flfg/sfjs/", "/spp/[\\w/]+/t\\d+_\\d+\\.shtml", "https://www.spp.gov.cn"},
    };

    private static final Pattern A = Pattern.compile("<a[^>]+href=\"([^\"]+)\"[^>]*>([^<]{6,120})</a>", Pattern.DOTALL);
    private static final Pattern TITLE_ATTR = Pattern.compile("<a[^>]+href=\"([^\"]+)\"[^>]+title=\"([^\"]{6,120})\"", Pattern.DOTALL);

    private NewsFetcher() {}

    public static void fetchSource(int index, Net.Callback<JSONArray> cb) {
        String[] s = SOURCES[index];
        Net.getString(s[1], (html, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            cb.onResult(parseHtml(html, s[0], s[2], s[3]), null);
        });
    }

    public static void fetchRss(String url, Net.Callback<JSONArray> cb) {
        Net.getString(url, (xml, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            cb.onResult(parseRss(xml), null);
        });
    }

    static JSONArray parseHtml(String html, String source, String linkRegex, String base) {
        Pattern link = Pattern.compile(linkRegex);
        LinkedHashMap<String, JSONObject> seen = new LinkedHashMap<>();
        List<String[]> pairs = new ArrayList<>();
        Matcher m = TITLE_ATTR.matcher(html);
        while (m.find()) pairs.add(new String[]{m.group(1), m.group(2), dateNear(html, m.start(), m.end())});
        Matcher m2 = A.matcher(html);
        while (m2.find()) pairs.add(new String[]{m2.group(1), m2.group(2), dateNear(html, m2.start(), m2.end())});
        for (String[] p : pairs) {
            String href = p[0].trim();
            String title = p[1].trim().replaceAll("\\s+", " ");
            if (!link.matcher(href).find()) continue;
            if (href.startsWith("./")) href = base.substring(0, base.lastIndexOf('/') + 1) + href.substring(2);
            else if (href.startsWith("/")) href = "https://" + host(base) + href;
            else if (!href.startsWith("http")) href = base + href;
            if (seen.containsKey(href)) continue;
            try {
                JSONObject o = new JSONObject().put("title", title).put("url", href).put("source", source);
                if (!p[2].isEmpty()) o.put("date", p[2]);
                seen.put(href, o);
            } catch (Exception ignored) {}
            if (seen.size() >= 40) break;
        }
        return new JSONArray(seen.values());
    }

    private static final Pattern DATE = Pattern.compile("(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})");

    /** 列表页里链接附近 ±300 字符内出现的日期，用于给无 pubDate 的列表项补日期。 */
    private static String dateNear(String html, int start, int end) {
        String win = html.substring(Math.max(0, start - 300), Math.min(html.length(), end + 300));
        Matcher d = DATE.matcher(win);
        if (!d.find()) return "";
        return d.group(1) + "-" + (d.group(2).length() == 2 ? "" : "0") + d.group(2) + "-" + (d.group(3).length() == 2 ? "" : "0") + d.group(3);
    }

    /** 视频检索：在已知视频/普法站点范围内检索，返回 title/url/source/date 并标记 kind=video。
     *  两路并行（通用“视频”关键词 + B 站站内），合并去重；结果交给内置播放器打开。 */
    public static void videoSearch(String q, Net.Callback<JSONArray> cb) {
        if (q == null || q.trim().isEmpty()) { cb.onResult(new JSONArray(), null); return; }
        String enc;
        try { enc = java.net.URLEncoder.encode(q.trim(), "UTF-8"); } catch (Exception e) { enc = q.trim(); }
        String bing = "https://cn.bing.com/search?format=rss&setlang=zh-cn&cc=CN&mkt=zh-CN&q=";
        String[] queries = {
                enc + "+%E8%A7%86%E9%A2%91",                       // q 视频
                enc + "+site%3Abilibili.com",                       // B 站
                enc + "+site%3Atv.cctv.com",                        // 央视网视频
                enc + "+site%3Amp.weixin.qq.com",                   // 公众号视频图文
        };
        final JSONArray out = new JSONArray();
        final int[] left = {queries.length};
        for (String one : queries) {
            Net.getString(bing + one, (body, err) -> {
                if (err == null && body != null) {
                    JSONArray arr = parseRss(body);
                    synchronized (out) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) continue;
                            boolean dup = false;
                            for (int j = 0; j < out.length(); j++) if (out.optJSONObject(j).optString("url").equals(o.optString("url"))) dup = true;
                            if (dup) continue;
                            try { o.put("kind", "video"); } catch (Exception ignored) {}
                            out.put(o);
                        }
                    }
                }
                synchronized (left) {
                    if (--left[0] > 0) return;
                    cb.onResult(out, out.length() == 0 ? new Exception("视频检索没有返回结果") : null);
                }
            });
        }
    }

    /** 全网检索：Bing RSS 两页合并去重，返回 title/url/source(站点)/date。 */
    public static void webSearch(String q, Net.Callback<JSONArray> cb) {
        if (q == null || q.trim().isEmpty()) { cb.onResult(new JSONArray(), null); return; }
        String enc0;
        try { enc0 = java.net.URLEncoder.encode(q.trim(), "UTF-8"); } catch (Exception e) { enc0 = q.trim(); }
        final String enc = enc0;
        String base = "https://cn.bing.com/search?format=rss&setlang=zh-cn&cc=CN&mkt=zh-CN&q=" + enc;
        Net.getString(base, (x1, e1) -> {
            JSONArray out = e1 == null ? parseRss(x1) : new JSONArray();
            Net.getString(base + "&first=11", (x2, e2) -> {
                if (e2 == null) {
                    JSONArray more = parseRss(x2);
                    for (int i = 0; i < more.length(); i++) {
                        JSONObject o = more.optJSONObject(i);
                        boolean dup = false;
                        for (int j = 0; j < out.length(); j++) if (out.optJSONObject(j).optString("url").equals(o.optString("url"))) dup = true;
                        if (!dup) out.put(o);
                    }
                }
                cb.onResult(out, out.length() == 0 ? new Exception("全网检索没有返回结果") : null);
            });
        });
    }

    static JSONArray parseRss(String xml) {
        JSONArray arr = new JSONArray();
        Matcher item = Pattern.compile("<item>([\\s\\S]*?)</item>").matcher(xml);
        while (item.find() && arr.length() < 40) {
            String it = item.group(1);
            String title = cleanText(tag(it, "title"));
            String link = tag(it, "link").trim();
            String date = normDate(tag(it, "pubDate"));
            if (title.isEmpty() || link.isEmpty()) continue;
            try {
                arr.put(new JSONObject().put("title", title).put("url", link).put("source", host(link).replaceAll("^www\\.", "")).put("date", date));
            } catch (Exception ignored) {}
        }
        return arr;
    }

    /** 把 RSS 的 pubDate（如 "Thu, 24 Dec 2026 13:16:00 GMT" 或中文月份）统一成 yyyy-MM-dd。 */
    static String normDate(String s) {
        if (s == null) return "";
        Matcher d = DATE.matcher(s);
        if (d.find()) return d.group(1) + "-" + d.group(2) + "-" + d.group(3);
        Matcher m = Pattern.compile("(\\d{1,2})\\s*([A-Za-z]{3}|\\d{1,2}月)\\s*(20\\d{2})").matcher(s);
        if (!m.find()) return "";
        String mon = m.group(2);
        String[] names = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        int mi = 0;
        if (mon.endsWith("月")) mi = Integer.parseInt(mon.replace("月", ""));
        else for (int i = 0; i < 12; i++) if (names[i].equalsIgnoreCase(mon)) mi = i + 1;
        String day = m.group(1).length() == 2 ? m.group(1) : "0" + m.group(1);
        return m.group(3) + "-" + (mi < 10 ? "0" + mi : mi) + "-" + day;
    }

    private static String tag(String s, String t) {
        Matcher m = Pattern.compile("<" + t + "[^>]*>([\\s\\S]*?)</" + t + ">").matcher(s);
        return m.find() ? m.group(1).trim() : "";
    }

    private static String host(String url) {
        try {
            return new java.net.URL(url).getHost();
        } catch (Exception e) {
            return "";
        }
    }

    /** 抓取资讯正文，同时取页面 <title> 作为完整标题（列表页标题常被截断）。 */
    public static void fetchArticleFull(String url, Net.Callback<JSONObject> cb) {
        Net.getString(url, (html, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            try {
                cb.onResult(new JSONObject().put("title", extractTitle(html)).put("blocks", extractParagraphs(html))
                        .put("attachments", extractAttachments(html, url)), null);
            } catch (Exception e) { cb.onResult(null, e); }
        });
    }

    static String extractTitle(String html) {
        Matcher t = Pattern.compile("(?is)<title>([\\s\\S]*?)</title>").matcher(html);
        String s = t.find() ? t.group(1).replaceAll("\\s+", " ").trim() : "";
        if (s.isEmpty()) {
            Matcher h = Pattern.compile("(?is)<h1[^>]*>([\\s\\S]*?)</h1>").matcher(html);
            if (h.find()) s = h.group(1).replaceAll("<[^>]+>", "").replaceAll("\\s+", " ").trim();
        }
        // 去掉站点后缀，如“ - 中华人民共和国最高人民法院”
        String[] parts = s.split("\\s+[-_|–—]\\s+");
        return parts.length > 1 ? parts[0].trim() : s;
    }

    /** 抓取资讯正文：提取 <p> 段落。 */
    public static void fetchArticle(String url, Net.Callback<JSONArray> cb) {
        Net.getString(url, (html, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            cb.onResult(extractParagraphs(html), null);
        });
    }

    static JSONArray extractParagraphs(String html) {
        String h = html.replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "");
        // 1) 优先取站点正文容器（最高法 id="zoom" / class="txt_txt"，以及通用 class 含 article|content|detail 的 div）
        String[] containerPatterns = {
                "(?is)<div[^>]+id=\"zoom\"[^>]*>([\\s\\S]*?)</div>\\s*(?:<div[^>]+class=\"[^\"]*(?:share|bottom|page|foot)|<div class=\"txt_)",
                "(?is)<div[^>]+class=\"txt_txt\"[^>]*>([\\s\\S]*?)</div>\\s*<div",
                "(?is)<div[^>]+class=\"[^\"]*(?:article|content|detail)[^\"]*\"[^>]*>([\\s\\S]*?)</div>\\s*<div",
        };
        for (String cp : containerPatterns) {
            Matcher m = Pattern.compile(cp).matcher(h);
            if (m.find()) {
                JSONArray arr = htmlToParagraphs(m.group(1));
                if (arr.length() >= 2) return arr;
            }
        }
        // 2) 兜底：提取 <p> 段落
        JSONArray arr = new JSONArray();
        Matcher p = Pattern.compile("(?is)<p[^>]*>([\\s\\S]*?)</p>").matcher(h);
        int empty = 0;
        while (p.find()) {
            String t = cleanText(p.group(1));
            if (t.isEmpty()) { if (++empty > 80) break; continue; }
            try {
                arr.put(new JSONObject().put("h", 0).put("t", t));
            } catch (Exception ignored) {}
        }
        return arr;
    }

    /** 把一段正文 HTML 转成段落数组：<br>/块级标签视为换行；整段加粗的视为小标题（h=1）。 */
    static JSONArray htmlToParagraphs(String inner) {
        JSONArray arr = new JSONArray();
        String h = inner.replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "");
        h = h.replaceAll("(?is)<br\\s*/?>", "\n")
             .replaceAll("(?is)</?(?:p|div|li|tr|h[1-6]|section|article|blockquote)[^>]*>", "\n");
        String[] lines = h.split("\n");
        int empty = 0;
        for (String line : lines) {
            boolean heading = Pattern.compile("(?is)^\\s*<(strong|b|h[1-6])[^>]*>[\\s\\S]*</(strong|b|h[1-6])>\\s*$").matcher(line).find()
                    || Pattern.compile("(?is)^\\s*<(strong|b)[^>]*>[\\s\\S]*</(strong|b)>\\s*\\u00a0*\\s*$").matcher(line).find();
            String t = cleanText(line);
            if (t.isEmpty()) { if (++empty > 80) break; continue; }
            try {
                arr.put(new JSONObject().put("h", heading && t.length() <= 120 ? 1 : 0).put("t", t));
            } catch (Exception ignored) {}
        }
        return arr;
    }

    /** 提取文内附件链接：href 为文档扩展名，或链接文字以“附件”开头；相对路径按文章地址补全。 */
    static JSONArray extractAttachments(String html, String baseUrl) {
        JSONArray arr = new JSONArray();
        java.util.Set<String> seen = new java.util.HashSet<>();
        Matcher a = Pattern.compile("(?is)<a[^>]+href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>").matcher(html);
        while (a.find()) {
            String href = a.group(1).trim();
            String name = cleanText(a.group(2));
            String lower = href.toLowerCase();
            boolean fileExt = lower.matches(".*/[^/]+\\.(docx?|xlsx?|pdf|zip|rar|7z|wps|et|pptx?)(\\?[^/]*)?$");
            boolean label = name.startsWith("附件");
            if (href.startsWith("javascript") || href.startsWith("#") || href.isEmpty()) continue;
            if (!fileExt && !(label && href.contains("/"))) continue;
            try {
                String abs = new java.net.URL(new java.net.URL(baseUrl), href).toString();
                if (!seen.add(abs)) continue;
                if (name.isEmpty()) name = href.substring(href.lastIndexOf('/') + 1);
                arr.put(new JSONObject().put("name", name).put("url", abs));
            } catch (Exception ignored) {}
        }
        // 正文内嵌图片型附件（最高法公告的附件表常以图片形式放在文末），按最近的“附件N：”文字命名
        Matcher img = Pattern.compile("(?is)<img[^>]+src=\"([^\"]+)\"").matcher(html);
        int n = 0;
        while (img.find()) {
            String src = img.group(1).trim();
            String lower = src.toLowerCase();
            if (lower.contains("/style/") || lower.contains("logo") || lower.contains("icon") || lower.startsWith("data:")) continue;
            try {
                String abs = new java.net.URL(new java.net.URL(baseUrl), src).toString();
                if (!seen.add(abs)) continue;
                String before = html.substring(Math.max(0, img.start() - 400), img.start());
                Matcher lab = Pattern.compile("附件\\s*\\d+\\s*[：:]\\s*([^<]{1,60})").matcher(before);
                String name = null;
                while (lab.find()) name = lab.group(1).trim();
                if (name == null || name.isEmpty()) name = "附图" + (++n);
                else name = "附件图：" + name;
                arr.put(new JSONObject().put("name", name).put("url", abs).put("image", true));
            } catch (Exception ignored) {}
        }
        return arr;
    }

    static String cleanText(String s) {
        return s.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").replace("&amp;", "&")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&mdash;", "—")
                .replace("\u00a0", " ").replaceAll("[\\s\u3000]+", " ").trim();
    }
}
