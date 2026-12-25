package io.github.zxcv10336.zhipeiku.data;

import android.os.Handler;
import android.os.Looper;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/** 统一的 HTTP 入口（OkHttp），所有网络访问都在后台线程执行。 */
public final class Net {
    public static final String RAW_BASE = "https://raw.githubusercontent.com/LawRefBook/Laws/master/";
    /** GitHub raw 直连失败时依次尝试的镜像前缀（镜像站把原始 URL 整体拼在后面）。 */
    public static final String[] MIRRORS = {
            "",
            "https://ghfast.top/",
            "https://ghproxy.net/",
            "https://mirror.ghproxy.com/",
    };

    private static String withMirror(int i, String path) {
        String m = MIRRORS[i];
        return m.isEmpty() ? RAW_BASE + path : m + RAW_BASE + path;
    }

    /** 带镜像回退的文本下载：任一镜像成功即回调，全部失败回调最后一个错误。 */
    public static void getStringAny(String path, Callback<String> cb) {
        getString(withMirror(0, path), (body, err) -> {
            if (err == null) { cb.onResult(body, null); return; }
            new Thread(() -> {
                Exception last = err;
                for (int i = 1; i < MIRRORS.length; i++) {
                    final Exception[] e2 = new Exception[1];
                    final String[] out = new String[1];
                    Object lock = new Object();
                    getString(withMirror(i, path), (b, e) -> { out[0] = b; e2[0] = e; synchronized (lock) { lock.notify(); } });
                    synchronized (lock) { try { lock.wait(45_000); } catch (InterruptedException ignored) {} }
                    if (e2[0] == null && out[0] != null) { ui(() -> cb.onResult(out[0], null)); return; }
                    last = e2[0] != null ? e2[0] : last;
                }
                final Exception l = last;
                ui(() -> cb.onResult(null, l));
            }, "net-mirror").start();
        });
    }

    /** 带镜像回退的文件下载。 */
    public static void downloadAny(String path, java.io.File target, Callback<java.io.File> cb) {
        download(withMirror(0, path), target, (file, err) -> {
            if (err == null) { cb.onResult(file, null); return; }
            new Thread(() -> {
                Exception last = err;
                for (int i = 1; i < MIRRORS.length; i++) {
                    final Exception[] e2 = new Exception[1];
                    final java.io.File[] out = new java.io.File[1];
                    Object lock = new Object();
                    download(withMirror(i, path), target, (f, e) -> { out[0] = f; e2[0] = e; synchronized (lock) { lock.notify(); } });
                    synchronized (lock) { try { lock.wait(120_000); } catch (InterruptedException ignored) {} }
                    if (e2[0] == null && out[0] != null) { ui(() -> cb.onResult(out[0], null)); return; }
                    last = e2[0] != null ? e2[0] : last;
                }
                final Exception l = last;
                ui(() -> cb.onResult(null, l));
            }, "net-mirror").start();
        });
    }
    private static OkHttpClient client;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private Net() {}

    public static OkHttpClient get() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(40, TimeUnit.SECONDS)
                    .writeTimeout(40, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .build();
        }
        return client;
    }

    public static void ui(Runnable r) {
        UI.post(r);
    }

    public interface Callback<T> {
        void onResult(T result, Exception error);
    }

    /** GET 文本内容。 */
    public static void getString(String url, Callback<String> cb) {
        new Thread(() -> {
            try {
                Request req = new Request.Builder().url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) ZhiPeiKu/1.0")
                        .build();
                try (Response resp = get().newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) {
                        throw new IOException("HTTP " + resp.code());
                    }
                    final String body = resp.body().string();
                    ui(() -> cb.onResult(body, null));
                }
            } catch (Exception e) {
                ui(() -> cb.onResult(null, e));
            }
        }, "net-get").start();
    }

    /** POST JSON（用于大模型接口）。 */
    public static void postJson(String url, String json, Callback<String> cb) {
        new Thread(() -> {
            try {
                Request req = new Request.Builder().url(url)
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .post(RequestBody.create(json, okhttp3.MediaType.parse("application/json; charset=utf-8")))
                        .build();
                try (Response resp = get().newCall(req).execute()) {
                    final String body = resp.body() == null ? "" : resp.body().string();
                    if (!resp.isSuccessful()) {
                        throw new IOException("HTTP " + resp.code() + ": " + shorten(body));
                    }
                    ui(() -> cb.onResult(body, null));
                }
            } catch (Exception e) {
                ui(() -> cb.onResult(null, e));
            }
        }, "net-post").start();
    }

    /** 下载到文件（用于法规目录数据库）。 */
    public static void download(String url, java.io.File target, Callback<java.io.File> cb) {
        new Thread(() -> {
            try {
                Request req = new Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 ZhiPeiKu/1.0").build();
                try (Response resp = get().newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) throw new IOException("HTTP " + resp.code());
                    try (InputStream in = resp.body().byteStream(); java.io.FileOutputStream out = new java.io.FileOutputStream(target)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                    final java.io.File f = target;
                    ui(() -> cb.onResult(f, null));
                }
            } catch (Exception e) {
                ui(() -> cb.onResult(null, e));
            }
        }, "net-dl").start();
    }

    private static String shorten(String s) {
        return s.length() > 200 ? s.substring(0, 200) + "…" : s;
    }
}
