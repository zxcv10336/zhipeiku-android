package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 阅读时长：按账号记录每日秒数与每篇内容的累计秒数 / 最近阅读时间。
 * 阅读器在前台且亮屏时每 15 秒记一次；这里只做汇总，供「我的」页展示今日 / 本周 / 累计、近 7 天柱状图与最近阅读。
 */
public final class ReadTime {
    private static final String PREFS = "readtime";
    private static final SimpleDateFormat DAY = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);

    private static ReadTime instance;
    private final SharedPreferences p;

    private ReadTime(Context ctx) { p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public static synchronized ReadTime get(Context ctx) {
        if (instance == null) instance = new ReadTime(ctx.getApplicationContext());
        return instance;
    }

    private String key(String owner) { return "rt_" + owner; }

    private JSONObject load(String owner) {
        try { return new JSONObject(p.getString(key(owner), "{\"days\":{},\"items\":{}}")); } catch (Exception e) { return new JSONObject(); }
    }

    private void save(String owner, JSONObject o) {
        try {
            // 每篇内容只保留最近 200 条
            JSONObject items = o.optJSONObject("items");
            if (items != null && items.length() > 200) {
                List<String[]> all = new ArrayList<>();
                for (java.util.Iterator<String> it = items.keys(); it.hasNext(); ) {
                    String k = it.next();
                    all.add(new String[]{k, String.valueOf(items.optJSONObject(k).optLong("u"))});
                }
                all.sort((a, b) -> b[1].compareTo(a[1]));
                for (int i = 200; i < all.size(); i++) items.remove(all.get(i)[0]);
            }
            p.edit().putString(key(owner), o.toString()).apply();
        } catch (Exception ignored) {}
    }

    public void add(String owner, String itemKey, String title, int seconds) {
        if (seconds <= 0) return;
        try {
            JSONObject o = load(owner);
            String day = DAY.format(new Date());
            JSONObject days = o.optJSONObject("days");
            if (days == null) { days = new JSONObject(); o.put("days", days); }
            days.put(day, days.optLong(day) + seconds);
            JSONObject items = o.optJSONObject("items");
            if (items == null) { items = new JSONObject(); o.put("items", items); }
            JSONObject it = items.optJSONObject(itemKey);
            if (it == null) it = new JSONObject();
            it.put("t", title == null ? "" : title).put("s", it.optLong("s") + seconds).put("u", System.currentTimeMillis());
            items.put(itemKey, it);
            save(owner, o);
        } catch (Exception ignored) {}
    }

    public long today(String owner) { return daySec(owner, 0); }

    public long daySec(String owner, int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return load(owner).optJSONObject("days").optLong(DAY.format(c.getTime()));
    }

    /** 本周：按周一起算。 */
    public long thisWeek(String owner) {
        Calendar c = Calendar.getInstance();
        int dow = c.get(Calendar.DAY_OF_WEEK);
        c.add(Calendar.DAY_OF_YEAR, -(dow == Calendar.SUNDAY ? 6 : dow - Calendar.MONDAY));
        long sum = 0;
        for (int i = 0; i < 7; i++) {
            sum += load(owner).optJSONObject("days").optLong(DAY.format(c.getTime()));
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return sum;
    }

    public long total(String owner) {
        long sum = 0;
        JSONObject days = load(owner).optJSONObject("days");
        if (days != null) for (java.util.Iterator<String> it = days.keys(); it.hasNext(); ) sum += days.optLong(it.next());
        return sum;
    }

    /** 近 7 天（含今天），按日期升序：[{"d":"12-19","s":123,"today":bool}]。 */
    public JSONArray last7(String owner) {
        JSONObject days = load(owner).optJSONObject("days");
        JSONArray arr = new JSONArray();
        for (int i = 6; i >= 0; i--) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -i);
            String full = DAY.format(c.getTime());
            try {
                arr.put(new JSONObject().put("d", full.substring(5)).put("s", days == null ? 0 : days.optLong(full)).put("today", i == 0));
            } catch (Exception ignored) {}
        }
        return arr;
    }

    public long itemSec(String owner, String itemKey) {
        JSONObject it = load(owner).optJSONObject("items").optJSONObject(itemKey);
        return it == null ? 0 : it.optLong("s");
    }

    /** 最近阅读，按最近打开时间倒序：[{"key","t","s","u"}]。 */
    public JSONArray recent(String owner, int limit) {
        JSONObject items = load(owner).optJSONObject("items");
        TreeMap<Long, JSONObject> sorted = new TreeMap<>((a, b) -> Long.compare(b, a));
        if (items != null) {
            for (java.util.Iterator<String> it = items.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject o = items.optJSONObject(k);
                if (o != null) try { sorted.put(o.optLong("u"), new JSONObject(o.toString()).put("key", k)); } catch (Exception ignored) {}
            }
        }
        JSONArray arr = new JSONArray();
        for (Map.Entry<Long, JSONObject> e : sorted.entrySet()) {
            if (arr.length() >= limit) break;
            arr.put(e.getValue());
        }
        return arr;
    }

    public void clear(String owner) { p.edit().remove(key(owner)).apply(); }

    public static String fmt(long sec) {
        if (sec < 60) return sec + " 秒";
        long m = sec / 60;
        if (m < 60) return m + " 分钟";
        return (m / 60) + " 小时 " + (m % 60) + " 分";
    }
}
