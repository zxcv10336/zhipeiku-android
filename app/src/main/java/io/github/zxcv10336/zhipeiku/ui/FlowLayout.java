package io.github.zxcv10336.zhipeiku.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** 自动换行的标签容器。 */
public class FlowLayout extends ViewGroup {
    private final List<View> line = new ArrayList<>();

    public FlowLayout(Context c) { super(c); }

    @Override
    protected void onMeasure(int ws, int hs) {
        int width = MeasureSpec.getSize(ws), padL = getPaddingLeft(), padR = getPaddingRight(), padT = getPaddingTop(), padB = getPaddingBottom();
        int x = padL, y = padT, lineH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            measureChild(v, ws, hs);
            ViewGroup.MarginLayoutParams m = (MarginLayoutParams) v.getLayoutParams();
            int w = v.getMeasuredWidth() + m.leftMargin + m.rightMargin;
            int h = v.getMeasuredHeight() + m.topMargin + m.bottomMargin;
            if (x + w > width - padR && x > padL) { x = padL; y += lineH; lineH = 0; }
            x += w;
            lineH = Math.max(lineH, h);
        }
        setMeasuredDimension(width, resolveSize(y + lineH + padB, hs));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l, padL = getPaddingLeft(), padR = getPaddingRight();
        int x = padL, y = getPaddingTop(), lineH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            MarginLayoutParams m = (MarginLayoutParams) v.getLayoutParams();
            int w = v.getMeasuredWidth() + m.leftMargin + m.rightMargin;
            int h = v.getMeasuredHeight() + m.topMargin + m.bottomMargin;
            if (x + w > width - padR && x > padL) { x = padL; y += lineH; lineH = 0; }
            v.layout(x + m.leftMargin, y + m.topMargin, x + m.leftMargin + v.getMeasuredWidth(), y + m.topMargin + v.getMeasuredHeight());
            x += w;
            lineH = Math.max(lineH, h);
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new MarginLayoutParams(getContext(), attrs); }

    @Override
    protected boolean checkLayoutParams(LayoutParams p) { return p instanceof MarginLayoutParams; }
}
