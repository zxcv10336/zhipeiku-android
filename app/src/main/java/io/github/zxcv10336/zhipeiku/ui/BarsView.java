package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import org.json.JSONArray;

import io.github.zxcv10336.zhipeiku.R;

/** 近 7 天阅读时长柱状图：7 根圆角柱，今天用主色渐变，其余用玻璃面；最高一天标数值。 */
public class BarsView extends View {
    private final JSONArray data;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;

    public BarsView(Context c, JSONArray data) {
        super(c);
        this.data = data;
        radius = G.dp(c, 6);
        text.setTextSize(G.dp(c, 11));
        text.setAntiAlias(true);
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), G.dp(getContext(), 92));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int n = data.length();
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float chartH = h - G.dp(getContext(), 18);
        float slot = w / n;
        float barW = Math.min(slot * 0.5f, G.dp(getContext(), 22));
        long max = 1;
        for (int i = 0; i < n; i++) max = Math.max(max, data.optJSONObject(i).optLong("s"));
        int accent = G.col(getContext(), R.color.accent), accent2 = G.col(getContext(), R.color.accent_2);
        int glass = G.col(getContext(), R.color.glass2), ink3 = G.col(getContext(), R.color.ink_3), ink2 = G.col(getContext(), R.color.ink_2);
        for (int i = 0; i < n; i++) {
            long s = data.optJSONObject(i).optLong("s");
            boolean today = data.optJSONObject(i).optBoolean("today");
            float bh = Math.max(s > 0 ? G.dp(getContext(), 4) : G.dp(getContext(), 2), chartH * s / max);
            float cx = slot * i + slot / 2;
            rect.set(cx - barW / 2, chartH - bh, cx + barW / 2, chartH);
            if (today) {
                android.graphics.LinearGradient g = new android.graphics.LinearGradient(0, rect.top, 0, rect.bottom, new int[]{accent2, accent}, null, android.graphics.Shader.TileMode.CLAMP);
                paint.setShader(g);
            } else paint.setShader(null);
            paint.setColor(today ? accent : glass);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(rect, radius, radius, paint);
            text.setColor(today ? ink2 : ink3);
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(data.optJSONObject(i).optString("d"), cx, h - G.dp(getContext(), 2), text);
            if (s == max && s > 0) {
                text.setColor(accent);
                canvas.drawText(String.valueOf(s / 60) + "m", cx, rect.top - G.dp(getContext(), 4), text);
            }
        }
    }
}
