package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import io.github.zxcv10336.zhipeiku.data.Account;
import io.github.zxcv10336.zhipeiku.data.ReadTime;

/** 阅读计时：页面在前台时每 15 秒把经过的秒数记入阅读时长，退到后台时结算不足 15 秒的尾数（满 5 秒才算）。 */
public final class ReadTimer {
    private static final long STEP = 15000;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final String key, title;
    private final Runnable onUpdate;
    private long last = 0;
    private String owner = "";
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            flush(ctx);
            last = System.currentTimeMillis();
            h.postDelayed(this, STEP);
        }
    };

    public ReadTimer(String key, String title, Runnable onUpdate) {
        this.key = key; this.title = title; this.onUpdate = onUpdate;
    }

    private Context ctx;

    private void flush(Context c) {
        if (last == 0) return;
        int sec = (int) ((System.currentTimeMillis() - last) / 1000);
        if (sec >= 5) { ReadTime.get(c).add(owner, key, title, sec); if (onUpdate != null) onUpdate.run(); }
        last = 0;
    }

    public void resume(Context c) {
        ctx = c.getApplicationContext();
        owner = Account.owner(c);
        last = System.currentTimeMillis();
        h.removeCallbacks(tick);
        h.postDelayed(tick, STEP);
    }

    public void pause() {
        h.removeCallbacks(tick);
        if (ctx != null) flush(ctx);
    }

    public long total(Context c) { return ReadTime.get(c).itemSec(Account.owner(c), key); }
}
