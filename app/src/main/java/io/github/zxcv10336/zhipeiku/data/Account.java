package io.github.zxcv10336.zhipeiku.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 账号：注册 / 登录 / 退出 / 当前用户。本机实现，账号与密码校验值只存在本机私有目录，
 * 密码加盐后 SHA-256 迭代 1000 次存储，不保存明文。收藏、分析历史、阅读时长按账号隔离；
 * 未登录时为游客（owner = ""），登录前的数据游客可见，登录后的数据归该账号。
 */
public final class Account {
    private static final String PREFS = "account";
    private static final String K_USERS = "users", K_CUR = "cur", K_LAST = "last";
    private static final int ROUNDS = 1000;

    private static Account instance;
    private final SharedPreferences p;

    private Account(Context ctx) {
        p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized Account get(Context ctx) {
        if (instance == null) instance = new Account(ctx.getApplicationContext());
        return instance;
    }

    /** 当前用户名；空串 = 游客。 */
    public String current() {
        String cur = p.getString(K_CUR, "");
        if (!cur.isEmpty() && !exists(cur)) { p.edit().remove(K_CUR).apply(); return ""; }
        return cur;
    }

    /** 数据归属标识：登录后为用户名，游客为空串。 */
    public static String owner(Context c) { return get(c).current(); }

    public String displayName() {
        String cur = current();
        return cur.isEmpty() ? "游客" : cur;
    }

    public boolean logged() { return !current().isEmpty(); }

    public boolean exists(String name) {
        try { return users().optJSONObject(name) != null; } catch (Exception e) { return false; }
    }

    /** 登录成功后自动登录的账号（用于「上次登录」提示）。 */
    public String last() { return p.getString(K_LAST, ""); }

    public List<String> names() {
        List<String> out = new ArrayList<>();
        try {
            JSONObject u = users();
            Iterator<String> it = u.keys();
            while (it.hasNext()) out.add(it.next());
        } catch (Exception ignored) {}
        return out;
    }

    /** 头像底色：按用户名哈希在几组主色里取一个，保证同一账号颜色稳定。 */
    public int avatarColor(String name) {
        int[] palette = {0xFF6C5CE7, 0xFFE0547E, 0xFF158F80, 0xFF2F7FD0, 0xFFD98A2B, 0xFF8E4FC4};
        int h = 0;
        for (int i = 0; i < name.length(); i++) h = h * 31 + name.charAt(i);
        return palette[Math.abs(h) % palette.length];
    }

    public String register(String name, String pwd) {
        String err = check(name, pwd);
        if (err != null) return err;
        if (exists(name)) return "这个用户名已经注册过了";
        String salt = salt();
        try {
            JSONObject all = users();
            all.put(name, new JSONObject().put("salt", salt).put("hash", hash(salt, pwd)).put("created", System.currentTimeMillis()));
            p.edit().putString(K_USERS, all.toString()).apply();
            return login(name, pwd);
        } catch (Exception e) { return "保存失败：" + e.getMessage(); }
    }

    /** 返回 null 表示登录成功，否则为错误提示。 */
    public String login(String name, String pwd) {
        if (name == null || name.trim().isEmpty() || pwd == null || pwd.isEmpty()) return "请输入用户名和密码";
        String n = name.trim();
        JSONObject u = users().optJSONObject(n);
        if (u == null) return "账号不存在，请先注册";
        if (!u.optString("hash").equals(hash(u.optString("salt"), pwd))) return "密码不正确";
        p.edit().putString(K_CUR, n).putString(K_LAST, n).apply();
        return null;
    }

    public void logout() {
        p.edit().remove(K_CUR).apply();
    }

    public String changePwd(String old, String pwd) {
        if (pwd == null || pwd.length() < 6) return "新密码至少 6 位";
        String n = current();
        JSONObject u = users().optJSONObject(n);
        if (u == null) return "请先登录";
        if (!u.optString("hash").equals(hash(u.optString("salt"), old))) return "原密码不正确";
        try {
            String salt = salt();
            u.put("salt", salt).put("hash", hash(salt, pwd));
            JSONObject all = users();
            all.put(n, u);
            p.edit().putString(K_USERS, all.toString()).apply();
            return null;
        } catch (Exception e) { return "保存失败"; }
    }

    private String check(String name, String pwd) {
        if (name == null || name.trim().length() < 2) return "用户名至少 2 个字";
        if (name.trim().length() > 20) return "用户名最多 20 个字";
        if (!name.trim().matches("[\\w\\u4e00-\\u9fa5·\\-]+")) return "用户名只能包含中文、字母、数字、下划线、· 和 -";
        if (pwd == null || pwd.length() < 6) return "密码至少 6 位";
        if (pwd.length() > 32) return "密码最多 32 位";
        return null;
    }

    private JSONObject users() {
        try { return new JSONObject(p.getString(K_USERS, "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    private static String salt() {
        byte[] b = new byte[12];
        new java.security.SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    private static String hash(String salt, String pwd) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = (salt + ":" + pwd).getBytes(StandardCharsets.UTF_8);
            for (int i = 0; i < ROUNDS; i++) {
                md.reset();
                d = md.digest(d);
            }
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    /** 把颜色压暗 / 提亮，用于头像文字对比。 */
    public static int contrastOn(int bg) {
        double l = (0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg)) / 255.0;
        return l > 0.72 ? 0xFF1C1C28 : 0xFFFFFFFF;
    }
}
