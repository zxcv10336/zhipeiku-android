package io.github.zxcv10336.zhipeiku.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import io.github.zxcv10336.zhipeiku.R;

/**
 * 主壳层：首页是一张“画布”，没有底部导航栏。
 * 法规库 / 案例 / 资讯 / 我的 都从首页的入口以整页玻璃 Sheet 形式推上来，返回键收起。
 */
public class MainActivity extends FragmentActivity {
    private FrameLayout sheet;
    private boolean showing = false;
    private HomeView home;

    public void setHome(HomeView h) { home = h; }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        G.edgeToEdge(this);

        FrameLayout root = new FrameLayout(this);
        root.addView(new GlassBackground(this), new FrameLayout.LayoutParams(-1, -1));

        FrameLayout content = new FrameLayout(this);
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        home = new HomeView(this);
        content.addView(home, new FrameLayout.LayoutParams(-1, -1));

        sheet = new FrameLayout(this);
        sheet.setBackground(G.sheetBg(this));
        sheet.setElevation(G.dp(this, 18));
        sheet.setClipToOutline(true);
        sheet.setPadding(0, G.dp(this, 44), 0, 0);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, -1);
        root.addView(sheet, slp);
        sheet.setVisibility(View.GONE);
        sheet.setOnClickListener(v -> { /* 空白区域由 Fragment 内容覆盖 */ });

        setContentView(root);
        home.refreshAccount();
        if (getIntent() != null && getIntent().hasExtra("tool")) openToolFromIntent(getIntent());

        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (getSupportFragmentManager().getBackStackEntryCount() == 0) hideSheet();
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra("tool")) openToolFromIntent(intent);
    }

    /** 从分析页“相关工具”跳转：回到首页并打开对应狱警工具面板。 */
    private void openToolFromIntent(Intent intent) {
        final int t = intent.getIntExtra("tool", 0);
        final boolean video = intent.getBooleanExtra("video", false);
        intent.removeExtra("tool");
        intent.removeExtra("video");
        home.postDelayed(() -> openSheet(video ? new VideoSheet() : new ToolsSheet(t)), 120);
    }

    public void openSheet(Fragment f) {
        if (!showing) {
            showing = true;
            sheet.setVisibility(View.VISIBLE);
            sheet.setTranslationY(sheet.getHeight() == 0 ? G.dp(this, 400) : sheet.getHeight());
            sheet.animate().translationY(0).setDuration(360).setInterpolator(new android.view.animation.OvershootInterpolator(0.9f)).start();
        }
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(getSheetId(), f).addToBackStack(null).commit();
    }

    private int getSheetId() {
        if (sheet.getId() == View.NO_ID) sheet.setId(View.generateViewId());
        return sheet.getId();
    }

    private void hideSheet() {
        if (!showing) return;
        showing = false;
        sheet.animate().translationY(sheet.getHeight()).setDuration(260)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> sheet.setVisibility(View.GONE)).start();
    }

    /** 顶部下拉时页面跟手下降（只允许向下）。 */
    public void dragSheet(float dy) {
        if (showing) sheet.setTranslationY(Math.max(0, dy));
    }

    public float sheetHeight() { return Math.max(1, sheet.getHeight()); }

    /** 未过阈值：弹回原位。 */
    public void settleSheet() {
        sheet.animate().translationY(0).setDuration(220).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** 过阈值：页面缓缓下滑退出，再清掉面板栈。 */
    public void closeSheetByDrag() {
        if (!showing) return;
        showing = false;
        sheet.animate().translationY(sheet.getHeight()).setDuration(320)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> { sheet.setVisibility(View.GONE); sheet.setTranslationY(0); popToRoot(); })
                .start();
    }

    public void popToRoot() {
        FragmentManager fm = getSupportFragmentManager();
        while (fm.getBackStackEntryCount() > 0) fm.popBackStackImmediate();
    }

    @Override
    public void onBackPressed() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) fm.popBackStack();
        else super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
        if (home != null) home.refreshAccount();
    }
}
