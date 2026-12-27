package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * 法规库：内置离线库（assets/data/*.json.gz）+ 联网按需下载 + 条文索引。
 * 目录 catalog.json.gz 中每条带 builtin/file 标记；未内置的条目打开时从 GitHub 仓库下载并缓存。
 */
public class LawLibrary {
    private static LawLibrary instance;
    private final Context ctx;
    private final List<JSONObject> catalog = new ArrayList<>();
    private final Map<String, JSONObject> byId = new HashMap<>();
    private final Map<String, JSONObject> chunks = new HashMap<>();
    private boolean ready = false;
    private final List<Runnable> waiters = new ArrayList<>();
    private static final Pattern ARTICLE = Pattern.compile("^第[一二三四五六七八九十百千零]+条[\\s\\u3000]");

    public static class Block {
        public final int h;
        public final String t;
        public Block(int h, String t) { this.h = h; this.t = t; }
    }

    public static class Doc {
        public JSONObject meta;
        public List<Block> blocks = new ArrayList<>();
        public List<Integer> articles = new ArrayList<>();
        public String source = "builtin";
    }

    private final java.util.concurrent.ExecutorService queue = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.Set<String> queued = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private LawLibrary(Context c) {
        ctx = c.getApplicationContext();
        new Thread(this::loadCatalog, "law-init").start();
    }

    /** 把一部在线法规下载到离线库并建索引（重复调用自动去重）。 */
    public void ensureOffline(JSONObject item, Runnable done) {
        if (item == null || item.optBoolean("builtin")) { if (done != null) done.run(); return; }
        String id = item.optString("id");
        if (!queued.add(id)) { if (done != null) done.run(); return; }
        queue.execute(() -> {
            try {
                if (Store.get(ctx).getOnlineLaw(id) == null) {
                    final String[] holder = new String[1];
                    final Exception[] err = new Exception[1];
                    Object lock = new Object();
                    Net.getStringAny(item.optString("path"), (body, e) -> {
                        holder[0] = body;
                        err[0] = e;
                        synchronized (lock) { lock.notify(); }
                    });
                    synchronized (lock) { lock.wait(60_000); }
                    if (err[0] != null || holder[0] == null) throw err[0] == null ? new Exception("下载失败") : err[0];
                    String json = blocksJson(holder[0]);
                    Store.get(ctx).putOnlineLaw(id, json);
                    JSONArray blocks = new JSONObject(json).optJSONArray("blocks");
                    if (blocks != null) Store.get(ctx).indexLawArticles(id, blocks);
                    item.put("cached", true);
                }
            } catch (Exception ignored) {
            } finally {
                queued.remove(id);
                if (done != null) Net.ui(done);
            }
        });
    }

    public boolean isOffline(JSONObject item) {
        return item.optBoolean("builtin") || Store.get(ctx).getOnlineLaw(item.optString("id")) != null;
    }

    /** 在线目录检索命中后自动离线：返回命中的法规列表（已排入下载队列）。 */
    public List<JSONObject> onlineSearchAndCache(String query, int max) {
        List<JSONObject> hits = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return hits;
        String q = query.trim();
        for (JSONObject o : catalog) {
            if (o.optBoolean("builtin") || o.optString("path").isEmpty()) continue;
            if ((o.optString("name") + " " + o.optString("title")).contains(q)) hits.add(o);
        }
        java.util.Collections.sort(hits, (a, b) -> Long.compare(b.optLong("publishSort", 0), a.optLong("publishSort", 0)));
        for (int i = 0; i < hits.size() && i < max; i++) ensureOffline(hits.get(i), null);
        return hits;
    }

    /** 目录更新后自动把新法规下载到离线库。 */
    public void autoOfflineNew(int max) {
        int n = 0;
        for (JSONObject o : catalog) {
            if ("在线更新".equals(o.optString("category")) && !isOffline(o)) {
                ensureOffline(o, null);
                if (++n >= max) break;
            }
        }
    }

    public static LawLibrary get(Context c) {
        if (instance == null) synchronized (LawLibrary.class) {
            if (instance == null) instance = new LawLibrary(c);
        }
        return instance;
    }

    public boolean isReady() { return ready; }

    public void whenReady(Runnable r) {
        if (ready) r.run();
        else synchronized (waiters) { waiters.add(r); }
    }

    private void loadCatalog() {
        try {
            JSONArray list = new JSONArray(readAsset("catalog.json.dat"));
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.getJSONObject(i);
                catalog.add(o);
                byId.put(o.getString("id"), o);
            }
            for (JSONObject o : Store.get(ctx).catalogNew()) {
                if (!byId.containsKey(o.optString("id"))) {
                    catalog.add(o);
                    byId.put(o.optString("id"), o);
                }
            }
            JSONArray locals = Store.get(ctx).localDocs();
            for (int li = 0; li < locals.length(); li++) {
                JSONObject o = locals.optJSONObject(li);
                if (o == null) continue;
                JSONObject item = localItem(o);
                if (!byId.containsKey(item.optString("id"))) {
                    catalog.add(0, item);
                    byId.put(item.optString("id"), item);
                }
            }
            JSONArray web = webItems();
            for (int i = web.length() - 1; i >= 0; i--) {
                JSONObject o = web.optJSONObject(i);
                if (o != null && !byId.containsKey(o.optString("id"))) {
                    catalog.add(0, o);
                    byId.put(o.optString("id"), o);
                }
            }
            ready = true;
        } catch (Exception e) {
            ready = true;
        }
        synchronized (waiters) {
            for (Runnable r : waiters) r.run();
            waiters.clear();
        }
        if (!Store.get(ctx).indexReady()) buildIndex();
        // 预热常用分块，后续法条跳转无需等待
        new Thread(() -> {
            for (String f : new String[]{"法律_1", "法律_2", "法律_3", "法律_4", "法律_5", "法律_6", "宪法_1", "案例_1"}) chunk(f);
        }, "law-warm").start();
    }

    private String readAsset(String name) throws Exception {
        try (GZIPInputStream gz = new GZIPInputStream(ctx.getAssets().open("data/" + name));
             BufferedReader r = new BufferedReader(new InputStreamReader(gz, "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[16384];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            return sb.toString();
        }
    }

    private synchronized JSONObject chunk(String file) {
        JSONObject c = chunks.get(file);
        if (c != null) return c;
        try {
            c = new JSONObject(readAsset(file + ".json.dat"));
        } catch (Exception e) {
            c = new JSONObject();
        }
        chunks.put(file, c);
        return c;
    }

    /** 本地导入条目 → 目录项（level 固定「本地导入」）。 */
    public static JSONObject localItem(JSONObject row) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", row.optString("id"))
             .put("name", row.optString("name"))
             .put("level", LOCAL_LEVEL)
             .put("publish", row.optString("date"))
             .put("region", row.optString("region"))
             .put("kind", row.optString("kind"))
             .put("local", true)
             .put("builtin", true)
             .put("file", "");
        } catch (Exception ignored) {}
        return o;
    }

    public static final String LOCAL_LEVEL = "本地导入";

    /** 导入一部本地法规政策：切分条文、写库、建索引、刷新目录。 */
    public String importLocal(String name, String region, String kind, String date, String text, String blocksJson) {
        String id = "local:" + System.currentTimeMillis() + "_" + Math.abs(name.hashCode() % 1000);
        String bj = blocksJson;
        if (bj == null) bj = blocksJson(normalize(text));
        Store.get(ctx).addLocalDoc(id, name, region, kind, date, text, bj);
        try {
            Store.get(ctx).indexLawArticles(id, new JSONObject(bj).optJSONArray("blocks"));
        } catch (Exception ignored) {}
        JSONObject row = new JSONObject();
        try {
            row.put("id", id).put("name", name).put("region", region).put("kind", kind).put("date", date);
        } catch (Exception ignored) {}
        JSONObject item = localItem(row);
        if (!byId.containsKey(id)) { catalog.add(0, item); byId.put(id, item); }
        return id;
    }

    /** 删除本地法规并清理索引。 */
    public void removeLocal(String id) {
        Store.get(ctx).deleteLocalDoc(id);
        byId.remove(id);
        for (int i = catalog.size() - 1; i >= 0; i--) if (id.equals(catalog.get(i).optString("id"))) catalog.remove(i);
    }

    /** 把纯文本整理成阅读器可用的 markdown：识别“第X条”另起一行、去除多余空格。 */
    public static String normalize(String raw) {
        if (raw == null) return "";
        String s = raw.replace("\r\n", "\n").replace('\r', '\n').replace('\u3000', ' ');
        s = s.replaceAll("[ \t]+", " ");
        s = s.replaceAll("\n{3,}", "\n\n");
        // “第一条”等条文号前补换行，便于目录与条文索引识别
        s = s.replaceAll("(?<![\n。；;：:])(第[一二三四五六七八九十百千零〇]+条[\s\u3000])", "\n$1");
        return s.trim();
    }

    public List<JSONObject> catalog() { return catalog; }

    public JSONObject item(String id) { return byId.get(id); }

    /** 按层级/关键字筛选目录。 */
    public List<JSONObject> filter(String level, String q, String category) {
        List<JSONObject> out = new ArrayList<>();
        String key = q == null ? "" : q.trim();
        for (JSONObject o : catalog) {
            if (level != null && !level.isEmpty() && !level.equals(o.optString("level"))) continue;
            if (category != null && !category.isEmpty() && !category.equals(o.optString("category"))) continue;
            if (!key.isEmpty()) {
                String s = (o.optString("name") + " " + o.optString("title") + " " + o.optString("category"));
                if (!s.contains(key)) continue;
            }
            out.add(o);
        }
        return out;
    }

    /** 案例分类（按目录 category）。 */
    public List<String> caseCategories() {
        LinkedHashMap<String, Boolean> set = new LinkedHashMap<>();
        for (JSONObject o : catalog) if ("案例".equals(o.optString("level"))) set.put(o.optString("category"), true);
        return new ArrayList<>(set.keySet());
    }

    public interface DocCallback {
        void onResult(Doc doc, Exception error);
    }

    /** 读取法规全文：内置→分块解压；在线→缓存→下载。 */
    public void loadDoc(JSONObject item, DocCallback cb) {
        if (item.optBoolean("web")) { loadWebDoc(item, cb); return; }
        if (item.optBoolean("local") || item.optString("id").startsWith("local:")) {
            new Thread(() -> {
                String bj = Store.get(ctx).localDocBlocks(item.optString("id"));
                if (bj == null) {
                    JSONObject row = Store.get(ctx).localDoc(item.optString("id"));
                    bj = row == null ? null : blocksJson(row.optString("content"));
                }
                if (bj == null) { Net.ui(() -> cb.onResult(null, new Exception("本地文件已删除"))); return; }
                Doc d = parseBlocks(bj);
                d.meta = item;
                d.source = "local";
                Net.ui(() -> cb.onResult(d, null));
            }, "law-local").start();
            return;
        }
        new Thread(() -> {
            try {
                Doc d = readBuiltin(item.optString("id"), item.optString("file"));
                if (d != null) {
                    Net.ui(() -> cb.onResult(d, null));
                    return;
                }
                String cached = Store.get(ctx).getOnlineLaw(item.optString("id"));
                if (cached != null) {
                    Doc d2 = parseBlocks(cached);
                    d2.meta = item;
                    d2.source = "online";
                    Net.ui(() -> cb.onResult(d2, null));
                    return;
                }
                final String[] holder = new String[1];
                final Exception[] err = new Exception[1];
                Object lock = new Object();
                Net.getStringAny(item.optString("path"), (body, e) -> {
                    holder[0] = body;
                    err[0] = e;
                    synchronized (lock) { lock.notify(); }
                });
                synchronized (lock) { lock.wait(60_000); }
                if (err[0] != null) throw err[0];
                if (holder[0] == null) throw new Exception("下载失败");
                String json = blocksJson(holder[0]);
                Store.get(ctx).putOnlineLaw(item.optString("id"), json);
                try { Store.get(ctx).indexLawArticles(item.optString("id"), new JSONObject(json).optJSONArray("blocks")); } catch (Exception ignored) {}
                try { item.put("cached", true); } catch (Exception ignored) {}
                Doc d3 = parseBlocks(json);
                d3.meta = item;
                d3.source = "online";
                Net.ui(() -> cb.onResult(d3, null));
            } catch (Exception e) {
                Net.ui(() -> cb.onResult(null, e));
            }
        }, "law-doc").start();
    }

    private Doc readBuiltin(String id, String file) {
        if (file == null || file.isEmpty() || "null".equals(file)) return null;
        JSONObject c = chunk(file);
        JSONObject o = c.optJSONObject(id);
        if (o == null) return null;
        Doc d = parseBlocks(o.toString());
        d.meta = byId.get(id);
        return d;
    }

    private static Doc parseBlocks(String json) {
        Doc d = new Doc();
        try {
            JSONArray arr = new JSONObject(json).getJSONArray("blocks");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject b = arr.getJSONObject(i);
                Block bl = new Block(b.optInt("h"), b.optString("t"));
                d.blocks.add(bl);
                if (ARTICLE.matcher(bl.t).find()) d.articles.add(i);
            }
        } catch (Exception ignored) {}
        return d;
    }

    /** 把 markdown 正文转为与离线库一致的 blocks JSON。 */
    public static String blocksJson(String md) {
        JSONArray arr = new JSONArray();
        String s = md.replaceAll("(?s)<!--.*?-->", "");
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.equals("---")) continue;
            int h = 0;
            Matcher m = Pattern.compile("^(#{1,6})\\s*(.*)$").matcher(t);
            if (m.find()) {
                h = m.group(1).length();
                t = m.group(2).trim();
            }
            t = t.replaceAll("\\*\\*(.+?)\\*", "$1");
            try {
                arr.put(new JSONObject().put("h", h).put("t", t));
            } catch (Exception ignored) {}
        }
        JSONObject o = new JSONObject();
        try { o.put("blocks", arr); } catch (Exception ignored) {}
        return o.toString();
    }

    /** 构建条文索引（首次启动后台执行）。 */
    private void buildIndex() {
        new Thread(() -> {
            Store st = Store.get(ctx);
            st.beginIndex();
            try {
                for (JSONObject o : catalog) {
                    String file = o.optString("file");
                    if (!o.optBoolean("builtin") || file == null || file.isEmpty()) continue;
                    JSONObject law = chunk(file).optJSONObject(o.optString("id"));
                    if (law == null) continue;
                    JSONArray arr = law.optJSONArray("blocks");
                    if (arr == null) continue;
                    boolean isCase = "案例".equals(o.optString("level"));
                    for (int i = 0; i < arr.length(); i++) {
                        String t = arr.optJSONObject(i).optString("t");
                        if (isCase ? t.length() >= 8 : ARTICLE.matcher(t).find()) {
                            st.indexArticle(o.optString("id"), i, t);
                        }
                    }
                }
                st.endIndex();
            } catch (Exception e) {
                try { st.endIndex(); } catch (Exception ignored) {}
            }
        }, "law-index").start();
    }

    /** 法条引用解析：法规名 + 条号 → 目录项与块索引。 */
    public static class Ref {
        public JSONObject item;
        public int idx = -1;
    }

    public Ref resolve(String lawName, int article) {
        String cn = "第" + chinese(Math.max(article, 1)) + "条";
        List<JSONObject> cands = new ArrayList<>();
        for (JSONObject o : catalog) {
            if (!o.optBoolean("builtin")) continue;
            String n = o.optString("name");
            if (n.equals(lawName)) cands.add(o);
        }
        if (cands.isEmpty()) {
            for (JSONObject o : catalog) {
                if (!o.optBoolean("builtin")) continue;
                String n = o.optString("name");
                if (n.startsWith(lawName)) cands.add(o);
            }
        }
        if (article <= 0 && !cands.isEmpty()) {
            Ref r0 = new Ref();
            r0.item = cands.get(0);
            return r0;
        }
        for (JSONObject o : cands) {
            Doc d = readBuiltin(o.optString("id"), o.optString("file"));
            if (d == null) continue;
            for (int i : d.articles) {
                if (d.blocks.get(i).t.startsWith(cn)) {
                    Ref r = new Ref();
                    r.item = o;
                    r.idx = i;
                    return r;
                }
            }
        }
        if (!cands.isEmpty()) {
            Ref r = new Ref();
            r.item = cands.get(0);
            return r;
        }
        return null;
    }

    /** 在某部法规内查找条文块索引（用于在线法规）。 */
    public static int findArticle(Doc d, int article) {
        String cn = "第" + chinese(article) + "条";
        for (int i : d.articles) if (d.blocks.get(i).t.startsWith(cn)) return i;
        return -1;
    }

    public static String chinese(int n) {
        String[] d = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九"};
        if (n < 10) return d[n];
        if (n < 20) return "十" + (n % 10 == 0 ? "" : d[n % 10]);
        if (n < 100) return d[n / 10] + "十" + (n % 10 == 0 ? "" : d[n % 10]);
        if (n < 1000) {
            int h = n / 100, r = n % 100;
            String s = d[h] + "百";
            if (r == 0) return s;
            if (r < 10) return s + "零" + d[r];
            if (r < 20) return s + "一十" + (r % 10 == 0 ? "" : d[r % 10]);
            return s + chinese(r);
        }
        int h = n / 1000, r = n % 1000;
        String s = d[h] + "千";
        if (r == 0) return s;
        if (r < 100) return s + "零" + chinese(r);
        return s + chinese(r);
    }

    /**
     * 全库检索：从描述中抽取法律关键词（场景词典 + 文本片段），在条文索引中检索，按命中加权排序。
     * 返回 [{lawId, idx, text, lawName, hits}]
     */
    public JSONArray retrieve(String text, int max) {
        List<String> terms = new ArrayList<>();
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (JSONObject sc : ScenarioEngine.get(ctx).all()) {
            JSONArray kws = sc.optJSONArray("keywords");
            if (kws == null) continue;
            for (int i = 0; i < kws.length(); i++) {
                String kw = kws.optJSONArray(i).optString(0);
                if (text.contains(kw)) seen.add(kw);
            }
        }
        for (String seg : text.split("[^\\u4e00-\\u9fa5]+")) {
            if (seg.length() >= 2 && seg.length() <= 6 && seen.size() < 30) seen.add(seg);
            else if (seg.length() > 6) {
                for (int i = 0; i + 2 <= seg.length() && seen.size() < 30; i += 2) seen.add(seg.substring(i, Math.min(i + 2, seg.length())));
            }
        }
        terms.addAll(seen);
        java.util.LinkedHashMap<String, Integer> score = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, JSONObject> rows = new java.util.LinkedHashMap<>();
        Store st = Store.get(ctx);
        for (String term : terms) {
            JSONArray arr = st.searchArticles(term, 40);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject a = arr.optJSONObject(i);
                String key = a.optString("lawId") + ":" + a.optInt("idx");
                int add = term.length() >= 3 ? 3 : 1;
                score.put(key, score.getOrDefault(key, 0) + add);
                rows.put(key, a);
            }
        }
        List<String> keys = new ArrayList<>(score.keySet());
        java.util.Collections.sort(keys, (x, y) -> score.get(y) - score.get(x));
        JSONArray out = new JSONArray();
        int perLaw = 0; String lastLaw = "";
        for (String k : keys) {
            if (out.length() >= max) break;
            JSONObject a = rows.get(k);
            String lawId = a.optString("lawId");
            if (lawId.equals(lastLaw)) { if (++perLaw >= 3) continue; } else { lastLaw = lawId; perLaw = 0; }
            JSONObject item = byId.get(lawId);
            try {
                out.put(new JSONObject().put("lawId", lawId).put("idx", a.optInt("idx")).put("text", a.optString("text"))
                        .put("lawName", item == null ? "" : item.optString("name")).put("hits", score.get(k)));
            } catch (Exception ignored) {}
        }
        return out;
    }

    /** 联网更新目录：下载仓库 db.sqlite3，找出本地没有的新法规。 */
    private static final String[] WEB_QUERIES = {
            "新修订 法律 公布 2026", "最高人民法院 司法解释 发布 2026", "国务院令 公布 2026",
            "行政法规 公布 2026", "部门规章 公布 2026", "最高人民检察院 司法解释 2026"};
    private static final String K_WEB = "web_catalog";

    private static final int[] WEB_SOURCES = {3, 4, 8, 2, 1};

    /**
     * 全网检索更新：同时走「官方发布栏目」（最高法司法解释 / 司法文件、两高司法解释、国务院政策、最高检）
     * 和「全网关键词检索」，把标题像法规的条目去重后写进目录（持久化，重启仍在），数量直接计入法规库。
     */
    /** 全网检索进度回调：每个抓取步骤、每条新增、最终结果。 */
    public interface WebProgress {
        void step(String text);
        default void item(JSONObject law) {}
        default void progress(int percent) {}
        void done(int added, Exception err);
    }

    public void webCatalog(Net.Callback<Integer> cb) {
        webCatalog(new WebProgress() {
            @Override public void step(String text) {}
            @Override public void done(int added, Exception err) { Net.ui(() -> cb.onResult(err == null ? added : null, err)); }
        });
    }

    public void webCatalog(WebProgress prog) {
        new Thread(() -> {
            final java.util.List<JSONObject> found = new java.util.ArrayList<>();
            final java.util.Set<String> seenUrl = new java.util.HashSet<>(), seenName = new java.util.HashSet<>();
            for (JSONObject o : catalog) { seenName.add(o.optString("name")); }
            final int total = WEB_SOURCES.length + WEB_QUERIES.length;
            final int[] pending = {total};
            final Object lock = new Object();
            java.util.function.Consumer<JSONArray> sink = arr -> {
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    int before = found.size();
                    addWebCandidate(arr.optJSONObject(i), seenUrl, seenName, found);
                    if (found.size() > before) prog.item(found.get(found.size() - 1));
                }
                synchronized (lock) {
                    int left = --pending[0];
                    prog.step("已完成 " + (total - left) + " / " + total + " 个来源");
                    prog.progress(15 + 85 * (total - left) / total);
                    if (left == 0) finishWeb(found, prog);
                }
            };
            try {
                int i = 0;
                for (int src : WEB_SOURCES) {
                    prog.step("抓取官方栏目：" + NewsFetcher.SOURCES[src][0]);
                    NewsFetcher.fetchSource(src, (arr, err) -> sink.accept(arr));
                }
                for (String q : WEB_QUERIES) {
                    prog.step("全网检索：" + q);
                    NewsFetcher.webSearch(q, (arr, err) -> sink.accept(arr));
                }
            } catch (Exception e) {
                prog.done(0, e);
            }
        }, "web-catalog").start();
    }

    private static final java.util.regex.Pattern LAW_LIKE = java.util.regex.Pattern.compile(".*(法|条例|解释|规定|办法|决定|公告|意见|细则|规则|通知).*$");

    private void addWebCandidate(JSONObject o, java.util.Set<String> seenUrl, java.util.Set<String> seenName, java.util.List<JSONObject> found) {
        if (o == null) return;
        String url = o.optString("url"), title = o.optString("title").trim();
        if (url.isEmpty() || title.isEmpty() || !LAW_LIKE.matcher(title).matches()) return;
        if (title.length() < 8 || title.startsWith("http")) return;
        if (seenUrl.contains(url) || seenName.contains(title)) return;
        String host;
        try { host = java.net.URI.create(url).getHost(); } catch (Exception e) { host = ""; }
        if (host == null) host = "";
        // 全网检索结果只收官方域名，避免把解读文章、培训广告当法规
        boolean gov = host.endsWith("gov.cn") || host.endsWith("court.gov.cn") || host.endsWith("spp.gov.cn") || host.endsWith("npc.gov.cn") || host.endsWith("chinacourt.org");
        if (!gov) return;
        seenUrl.add(url);
        seenName.add(title);
        String id = "web:" + Integer.toHexString(url.hashCode()) + Integer.toHexString(title.hashCode());
        try {
            found.add(new JSONObject().put("id", id).put("level", "全网").put("name", title).put("title", title)
                    .put("publish", o.optString("date")).put("url", url).put("source", o.optString("source"))
                    .put("builtin", false).put("category", "全网检索").put("web", true));
        } catch (Exception ignored) {}
    }

    private void finishWeb(java.util.List<JSONObject> found, WebProgress cb) {
        int added = 0;
        try {
            JSONArray all = new JSONArray();
            for (int i = 0; i < found.size(); i++) {
                JSONObject o = found.get(i);
                if (byId.containsKey(o.optString("id"))) continue;
                all.put(o);
                catalog.add(0, o);
                byId.put(o.optString("id"), o);
                added++;
            }
            JSONArray old = webItems();
            for (int i = 0; i < old.length(); i++) all.put(old.optJSONObject(i));
            Store.get(ctx).setKv(K_WEB, all.toString());
        } catch (Exception e) {
            Net.ui(() -> cb.done(0, e));
            return;
        }
        final int a = added;
        Net.ui(() -> cb.done(a, null));
    }

    /** 已写入目录的全网条目（持久化在 kv，启动时并入目录）。 */
    public JSONArray webItems() {
        try { return new JSONArray(Store.get(ctx).getKv(K_WEB) == null ? "[]" : Store.get(ctx).getKv(K_WEB)); } catch (Exception e) { return new JSONArray(); }
    }

    /** 全网条目正文：抓网页正文转成与离线库一致的 blocks，并缓存。 */
    private void loadWebDoc(JSONObject item, DocCallback cb) {
        try {
            String cached = Store.get(ctx).getOnlineLaw(item.optString("id"));
            if (cached != null) {
                Doc d = parseBlocks(cached);
                d.meta = item; d.source = "web";
                Net.ui(() -> cb.onResult(d, null));
                return;
            }
            NewsFetcher.fetchArticleFull(item.optString("url"), (o, err) -> {
                if (err != null || o == null) { Net.ui(() -> cb.onResult(null, err == null ? new Exception("正文抓取失败") : err)); return; }
                try {
                    JSONArray arr = new JSONArray();
                    JSONArray ps = o.optJSONArray("blocks");
                    for (int i = 0; i < ps.length(); i++) arr.put(new JSONObject().put("h", 0).put("t", ps.optString(i)));
                    String json = new JSONObject().put("blocks", arr).toString();
                    Store.get(ctx).putOnlineLaw(item.optString("id"), json);
                    try { item.put("cached", true); } catch (Exception ignored) {}
                    Doc d = parseBlocks(json);
                    d.meta = item; d.source = "web";
                    Net.ui(() -> cb.onResult(d, null));
                } catch (Exception e) {
                    Net.ui(() -> cb.onResult(null, e));
                }
            });
        } catch (Exception e) {
            Net.ui(() -> cb.onResult(null, e));
        }
    }

    public void updateCatalog(Net.Callback<Integer> cb) {
        File f = new File(ctx.getCacheDir(), "laws-index.sqlite3");
        Net.downloadAny("db.sqlite3", f, (file, err) -> {
            if (err != null) { cb.onResult(null, err); return; }
            new Thread(() -> {
                int added = 0;
                try {
                    SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
                    Cursor c = db.rawQuery(
                            "SELECT l.id, l.level, l.name, l.publish, l.filename, c.folder FROM law l JOIN category c ON c.id=l.category_id WHERE l.valid_to='2099-12-31'",
                            null);
                    JSONArray fresh = new JSONArray();
                    while (c.moveToNext()) {
                        String id = c.getString(0);
                        if (byId.containsKey(id)) continue;
                        String name = c.getString(2);
                        String publish = c.getString(3);
                        String base = c.getString(4) != null ? c.getString(4) : (publish != null ? name + "(" + publish + ")" : name);
                        StringBuilder path = new StringBuilder();
                        path.append(enc(c.getString(5))).append("/").append(enc(base + ".md"));
                        fresh.put(new JSONObject().put("id", id).put("level", c.getString(1)).put("name", name)
                                .put("publish", publish).put("path", path.toString()));
                    }
                    c.close();
                    db.close();
                    Store.get(ctx).addCatalogNew(fresh);
                    java.util.List<JSONObject> freshList = new ArrayList<>();
                    for (int i = 0; i < fresh.length(); i++) freshList.add(fresh.getJSONObject(i));
                    freshList.sort((x, y) -> y.optString("publish").compareTo(x.optString("publish")));
                    for (int i = 0; i < freshList.size(); i++) {
                        JSONObject o = freshList.get(i);
                        o.put("title", o.optString("name")).put("builtin", false).put("category", "在线更新");
                        catalog.add(0, o);
                        byId.put(o.getString("id"), o);
                        added++;
                    }
                } catch (Exception e) {
                    Net.ui(() -> cb.onResult(null, e));
                    return;
                }
                final int a = added;
                autoOfflineNew(40);
                Net.ui(() -> cb.onResult(a, null));
            }, "law-update").start();
        });
    }

    private static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }
}
