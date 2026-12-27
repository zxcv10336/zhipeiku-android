package io.github.zxcv10336.zhipeiku.data;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地数据：收藏、分析历史、在线法规缓存、条文索引、在线目录。 */
public class Store extends SQLiteOpenHelper {
    private static final String NAME = "zhipeiku.db";
    private static final int VERSION = 3;
    public static final int INDEX_VERSION = 3;   // 条文索引结构变化时递增，触发重建

    private static Store instance;
    public final SharedPreferences prefs;
    private final Context ctx;

    private Store(Context ctx) {
        super(ctx.getApplicationContext(), NAME, null, VERSION);
        this.ctx = ctx.getApplicationContext();
        prefs = this.ctx.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static synchronized Store get(Context ctx) {
        if (instance == null) instance = new Store(ctx.getApplicationContext());
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE fav(type TEXT, id TEXT, title TEXT, time INTEGER, owner TEXT DEFAULT '', PRIMARY KEY(type,id,owner))");
        db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER, text TEXT, result TEXT, mode TEXT, owner TEXT DEFAULT '')");
        db.execSQL("CREATE TABLE online_law(id TEXT PRIMARY KEY, json TEXT, time INTEGER)");
        db.execSQL("CREATE TABLE article(law_id TEXT, idx INTEGER, text TEXT)");
        db.execSQL("CREATE TABLE catalog_new(id TEXT PRIMARY KEY, level TEXT, name TEXT, publish TEXT, path TEXT, added INTEGER)");
        db.execSQL("CREATE TABLE kv(k TEXT PRIMARY KEY, v TEXT)");
        db.execSQL(LOCAL_DDL);
    }

    private static final String LOCAL_DDL = "CREATE TABLE IF NOT EXISTS local_doc(id TEXT PRIMARY KEY, name TEXT, region TEXT, kind TEXT, date TEXT, content TEXT, blocks TEXT, added INTEGER, owner TEXT DEFAULT '')";

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV == 2) {
            // v3：新增本地导入法规政策表，其余数据不动
            db.execSQL(LOCAL_DDL);
            return;
        }
        if (oldV < 2) {
            // v2：收藏与历史按账号隔离；旧数据 owner 为空串，所有账号可见
            db.execSQL("DROP TABLE IF EXISTS fav");
            db.execSQL("DROP TABLE IF EXISTS history");
            db.execSQL("CREATE TABLE fav(type TEXT, id TEXT, title TEXT, time INTEGER, owner TEXT DEFAULT '', PRIMARY KEY(type,id,owner))");
            db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER, text TEXT, result TEXT, mode TEXT, owner TEXT DEFAULT '')");
            return;
        }
        db.execSQL("DROP TABLE IF EXISTS fav");
        db.execSQL("DROP TABLE IF EXISTS history");
        db.execSQL("DROP TABLE IF EXISTS online_law");
        db.execSQL("DROP TABLE IF EXISTS article");
        db.execSQL("DROP TABLE IF EXISTS catalog_new");
        db.execSQL("DROP TABLE IF EXISTS kv");
        onCreate(db);
    }

    /** 当前数据归属：登录后为用户名，游客为空串（登录前的数据所有账号可见）。 */
    private String owner() { return Account.owner(ctx); }

    // ---------- 收藏 ----------
    public boolean isFav(String type, String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM fav WHERE type=? AND id=? AND (owner=? OR owner='')", new String[]{type, id, owner()});
        boolean r = c.moveToFirst();
        c.close();
        return r;
    }

    public void toggleFav(String type, String id, String title) {
        SQLiteDatabase db = getWritableDatabase();
        if (isFav(type, id)) {
            db.delete("fav", "type=? AND id=? AND (owner=? OR owner='')", new String[]{type, id, owner()});
        } else {
            ContentValues v = new ContentValues();
            v.put("owner", owner());
            v.put("type", type);
            v.put("id", id);
            v.put("title", title);
            v.put("time", System.currentTimeMillis());
            db.insert("fav", null, v);
        }
    }

    public JSONArray favs() {
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().rawQuery("SELECT type,id,title FROM fav WHERE owner='' OR owner=? ORDER BY time DESC", new String[]{owner()});
        while (c.moveToNext()) {
            try {
                arr.put(new JSONObject().put("type", c.getString(0)).put("id", c.getString(1)).put("title", c.getString(2)));
            } catch (Exception ignored) {}
        }
        c.close();
        return arr;
    }

    // ---------- 历史 ----------
    public void addHistory(String text, JSONObject result, String mode) {
        ContentValues v = new ContentValues();
        v.put("time", System.currentTimeMillis());
        v.put("text", text);
        v.put("result", result == null ? "" : result.toString());
        v.put("mode", mode);
        v.put("owner", owner());
        getWritableDatabase().insert("history", null, v);
        getWritableDatabase().delete("history", "(owner=? OR owner='') AND id NOT IN (SELECT id FROM history WHERE owner=? OR owner='' ORDER BY id DESC LIMIT 50)", new String[]{owner(), owner()});
    }

    public JSONArray history() {
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().rawQuery("SELECT id,time,text,result,mode FROM history WHERE owner='' OR owner=? ORDER BY id DESC LIMIT 50", new String[]{owner()});
        while (c.moveToNext()) {
            try {
                arr.put(new JSONObject().put("id", c.getLong(0)).put("time", c.getLong(1)).put("text", c.getString(2))
                        .put("result", c.getString(3)).put("mode", c.getString(4)));
            } catch (Exception ignored) {}
        }
        c.close();
        return arr;
    }

    public void clearHistory() {
        getWritableDatabase().delete("history", "owner=? OR owner=''", new String[]{owner()});
    }

    // ---------- 在线法规缓存 ----------
    public String getOnlineLaw(String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT json FROM online_law WHERE id=?", new String[]{id});
        String s = c.moveToFirst() ? c.getString(0) : null;
        c.close();
        return s;
    }

    public void putOnlineLaw(String id, String json) {
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("json", json);
        v.put("time", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("online_law", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ---------- 条文索引 ----------
    public void beginIndex() {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM article");
        db.beginTransaction();
    }

    public void indexArticle(String lawId, int idx, String text) {
        ContentValues v = new ContentValues();
        v.put("law_id", lawId);
        v.put("idx", idx);
        v.put("text", text);
        getWritableDatabase().insert("article", null, v);
    }

    public void endIndex() {
        SQLiteDatabase db = getWritableDatabase();
        db.setTransactionSuccessful();
        db.endTransaction();
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_article_text ON article(law_id, idx)");
        setKv("index_version", String.valueOf(INDEX_VERSION));
    }

    /** 为一部在线下载的法规建立条文索引（独立事务）。 */
    public void indexLawArticles(String lawId, org.json.JSONArray blocks) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("article", "law_id=?", new String[]{lawId});
            java.util.regex.Pattern art = java.util.regex.Pattern.compile("^第[一二三四五六七八九十百千零]+条[\\s\\u3000]");
            for (int i = 0; i < blocks.length(); i++) {
                String t = blocks.optJSONObject(i).optString("t");
                if (art.matcher(t).find()) {
                    ContentValues v = new ContentValues();
                    v.put("law_id", lawId);
                    v.put("idx", i);
                    v.put("text", t);
                    db.insert("article", null, v);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int onlineLawCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT count(*) FROM online_law", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public boolean indexReady() {
        return String.valueOf(INDEX_VERSION).equals(getKv("index_version"));
    }

    public JSONArray searchArticles(String q, int limit) {
        JSONArray arr = new JSONArray();
        String like = "%" + q + "%";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT law_id, idx, text FROM article WHERE text LIKE ? ORDER BY length(text) LIMIT ?",
                new String[]{like, String.valueOf(limit)});
        while (c.moveToNext()) {
            try {
                arr.put(new JSONObject().put("lawId", c.getString(0)).put("idx", c.getInt(1)).put("text", c.getString(2)));
            } catch (Exception ignored) {}
        }
        c.close();
        return arr;
    }

    public int articleCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT count(*) FROM article", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    // ---------- 本地导入法规 / 政策 ----------
    public void addLocalDoc(String id, String name, String region, String kind, String date, String content, String blocks) {
        ContentValues v = new ContentValues();
        v.put("id", id); v.put("name", name); v.put("region", region); v.put("kind", kind);
        v.put("date", date); v.put("content", content); v.put("blocks", blocks);
        v.put("added", System.currentTimeMillis()); v.put("owner", owner());
        getWritableDatabase().insertWithOnConflict("local_doc", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void updateLocalDocMeta(String id, String name, String region, String kind, String date) {
        ContentValues v = new ContentValues();
        v.put("name", name); v.put("region", region); v.put("kind", kind); v.put("date", date);
        getWritableDatabase().update("local_doc", v, "id=?", new String[]{id});
    }

    public JSONArray localDocs() {
        JSONArray arr = new JSONArray();
        Cursor c = getReadableDatabase().rawQuery("SELECT id,name,region,kind,date,added,length(content) FROM local_doc WHERE owner='' OR owner=? ORDER BY added DESC", new String[]{owner()});
        while (c.moveToNext()) {
            try {
                arr.put(new JSONObject().put("id", c.getString(0)).put("name", c.getString(1)).put("region", c.getString(2))
                        .put("kind", c.getString(3)).put("date", c.getString(4)).put("added", c.getLong(5)).put("chars", c.getInt(6)));
            } catch (Exception ignored) {}
        }
        c.close();
        return arr;
    }

    /** 本地法规正文的 blocks JSON（与离线库同结构）。 */
    public String localDocBlocks(String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT blocks FROM local_doc WHERE id=?", new String[]{id});
        String s = c.moveToFirst() ? c.getString(0) : null;
        c.close();
        return s;
    }

    public JSONObject localDoc(String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT id,name,region,kind,date,content,added FROM local_doc WHERE id=?", new String[]{id});
        JSONObject o = null;
        if (c.moveToFirst()) {
            try {
                o = new JSONObject().put("id", c.getString(0)).put("name", c.getString(1)).put("region", c.getString(2))
                        .put("kind", c.getString(3)).put("date", c.getString(4)).put("content", c.getString(5)).put("added", c.getLong(6));
            } catch (Exception ignored) {}
        }
        c.close();
        return o;
    }

    public void deleteLocalDoc(String id) {
        getWritableDatabase().delete("local_doc", "id=?", new String[]{id});
        getWritableDatabase().delete("article", "law_id=?", new String[]{id});
    }

    // ---------- 在线目录 ----------
    public void setKv(String k, String v) {
        ContentValues cv = new ContentValues();
        cv.put("k", k);
        cv.put("v", v);
        getWritableDatabase().insertWithOnConflict("kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public String getKv(String k) {
        Cursor c = getReadableDatabase().rawQuery("SELECT v FROM kv WHERE k=?", new String[]{k});
        String s = c.moveToFirst() ? c.getString(0) : null;
        c.close();
        return s;
    }

    public void addCatalogNew(JSONArray items) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null) continue;
                ContentValues v = new ContentValues();
                v.put("id", o.optString("id"));
                v.put("level", o.optString("level"));
                v.put("name", o.optString("name"));
                v.put("publish", o.optString("publish"));
                v.put("path", o.optString("path"));
                v.put("added", System.currentTimeMillis());
                db.insertWithOnConflict("catalog_new", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<JSONObject> catalogNew() {
        List<JSONObject> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id,level,name,publish,path FROM catalog_new ORDER BY added DESC", null);
        while (c.moveToNext()) {
            try {
                list.add(new JSONObject().put("id", c.getString(0)).put("level", c.getString(1)).put("name", c.getString(2))
                        .put("title", c.getString(2)).put("publish", c.getString(3)).put("path", c.getString(4))
                        .put("builtin", false).put("category", "在线更新"));
            } catch (Exception ignored) {}
        }
        c.close();
        return list;
    }

    public int clearCache() {
        SQLiteDatabase db = getWritableDatabase();
        int a = db.delete("online_law", null, null);
        return a;
    }
}
