package io.github.zxcv10336.zhipeiku.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.shapes.OvalShape;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import io.github.zxcv10336.zhipeiku.R;

/** 悬浮玻璃背景：渐变底 + 三团缓慢漂移的柔光，API 31+ 自身做模糊，让玻璃卡片有“磨砂”层次。 */
public class GlassBackground extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float t = 0f;
    private ValueAnimator anim;
    private final int[] colors = new int[3];
    private GlassBackground master;
    private final java.util.List<GlassBackground> slaves = new java.util.ArrayList<>();
    private final int[] loc = new int[2], mloc = new int[2];

    public GlassBackground(Context c) { this(c, null); }

    public GlassBackground(Context c, @Nullable AttributeSet attrs) {
        super(c, attrs);
        colors[0] = G.col(c, R.color.blob_a);
        colors[1] = G.col(c, R.color.blob_b);
        colors[2] = G.col(c, R.color.blob_c);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(24000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); for (GlassBackground s : slaves) s.invalidate(); });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(60, 60, Shader.TileMode.CLAMP));
        }
    }

    /** 作为某个主背景的“磨砂副本”：不再自己动画，而是同步绘制主背景同位置的柔光，配合自身模糊形成顶栏毛玻璃。 */
    public void slaveOf(GlassBackground m) {
        if (anim != null) anim.cancel();
        master = m;
        m.slaves.add(this);
        // 顶栏副本不用 RenderEffect（会额外建层、与半透明叠层互相干扰），改用软件 MaskFilter 模糊，所有版本表现一致
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRenderEffect(null);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (master == null) anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        anim.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float tt = t;
        if (master != null) {
            w = master.getWidth(); h = master.getHeight(); tt = master.t;
            getLocationOnScreen(loc); master.getLocationOnScreen(mloc);
            canvas.translate(mloc[0] - loc[0], mloc[1] - loc[1]);
        }
        float r = Math.max(w, h) * 0.38f;
        if (master != null) paint.setMaskFilter(new BlurMaskFilter(r * 0.5f, BlurMaskFilter.Blur.NORMAL));
        else paint.setMaskFilter(null);
        for (int i = 0; i < 3; i++) {
            float phase = tt * 2f * (float) Math.PI + i * 2.1f;
            float cx = w * (0.2f + 0.6f * ((i * 0.37f) % 1f)) + (float) Math.cos(phase) * w * 0.08f;
            float cy = h * (0.12f + 0.3f * i) + (float) Math.sin(phase * 0.8f) * h * 0.06f;
            RadialGradient g = new RadialGradient(cx, cy, r,
                    new int[]{(colors[i] & 0x00FFFFFF) | 0x59000000, (colors[i] & 0x00FFFFFF) | 0x18FFFFFF, 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            paint.setShader(g);
            canvas.drawCircle(cx, cy, r, paint);
        }
    }
}
