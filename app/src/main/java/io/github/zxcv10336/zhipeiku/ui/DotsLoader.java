package io.github.zxcv10336.zhipeiku.ui;

import io.github.zxcv10336.zhipeiku.R;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

import androidx.annotation.Nullable;

/** Uiverse 风格弹跳三点加载指示器。 */
public class DotsLoader extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float t = 0f;
    private final Interpolator ease = new DecelerateInterpolator();
    private final int[] res = {R.color.accent, R.color.blob_a, R.color.accent_2};

    public DotsLoader(Context c) { this(c, null); }

    public DotsLoader(Context c, @Nullable AttributeSet attrs) {
        super(c, attrs);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1200);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        animator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float r = Math.min(w, h) / 7f;
        float gap = r * 1.2f;
        float total = r * 6 + gap * 2;
        float x0 = (w - total) / 2 + r;
        for (int i = 0; i < 3; i++) {
            // 每个点错相 0.2
            float phase = (t - i * 0.2f) % 1f;
            if (phase < 0) phase += 1f;
            float lift = phase < 0.5f ? ease.getInterpolation(phase * 2f) : ease.getInterpolation((1f - phase) * 2f);
            float cy = h / 2f - lift * r * 1.6f;
            float cx = x0 + i * (r * 2 + gap);
            paint.setColor(G.col(getContext(), res[i % res.length]));
            paint.setAlpha((int) (140 + 115 * lift));
            canvas.drawCircle(cx, cy, r * (0.8f + 0.25f * lift), paint);
        }
    }
}
