package io.github.zxcv10336.zhipeiku.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import io.github.zxcv10336.zhipeiku.R;

/** 内置视频播放器：mp4 直链走系统播放器，网页视频（B 站、央视网、公众号图文）用内嵌浏览器播放，支持全屏。 */
public class VideoActivity extends FragmentActivity {
    private WebView web;
    private FrameLayout fullBox;
    private WebChromeClient.CustomViewCallback fsCallback;
    private String url = "";
    private String title = "";

    public static void start(android.content.Context c, String url, String title) {
        c.startActivity(new Intent(c, VideoActivity.class).putExtra("url", url).putExtra("title", title));
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        url = getIntent().getStringExtra("url");
        title = getIntent().getStringExtra("title");
        if (url == null) url = "";
        if (title == null) title = "视频";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String u) {
                // 站内继续用内置浏览器，外部协议（bilibili://、intent://）交给系统
                if (u.startsWith("http")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) {}
                return true;
            }
        });
        fullBox = new FrameLayout(this);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                fsCallback = cb;
                fullBox.addView(view, new FrameLayout.LayoutParams(-1, -1));
                fullBox.setVisibility(View.VISIBLE);
                web.setVisibility(View.GONE);
            }

            @Override
            public void onHideCustomView() {
                fullBox.removeAllViews();
                fullBox.setVisibility(View.GONE);
                web.setVisibility(View.VISIBLE);
                if (fsCallback != null) { fsCallback.onCustomViewHidden(); fsCallback = null; }
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(bar, new FrameLayout.LayoutParams(-1, G.dp(this, 2), Gravity.TOP));
        root.addView(fullBox, new FrameLayout.LayoutParams(-1, -1));
        fullBox.setVisibility(View.GONE);

        // 顶部玻璃条：返回 + 标题 + 浏览器打开
        LinearLayout top = G.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        G.pad(top, 12, 8, 12, 8);
        G.insetTop(top);
        top.setBackgroundColor(0xCC101014);
        FrameLayout back = G.circleBtn(this, R.drawable.ic_s_back, 40, R.color.glass3, this::onBackPressed);
        top.addView(back, G.lm(back, -2, -2, 0, 0, 10, 0));
        TextView t = G.text(this, title, 14, true, R.color.glass3);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView out = G.text(this, "浏览器打开", 12, true, R.color.glass3);
        G.pad(out, 10, 6, 10, 6);
        out.setForeground(G.ripple(this, 16));
        out.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
        });
        top.addView(out, G.lm(out, -2, -2, 0, 0, 0, 0));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        setContentView(root);

        if (url.matches("(?i).*\\.(mp4|m4v|webm)(\\?.*)?$")) playNative();
        else if (url.isEmpty()) android.widget.Toast.makeText(this, "没有可播放的地址", 0).show();
        else web.loadUrl(url);
    }

    /** 直链视频：系统 VideoView + 控制器。 */
    private void playNative() {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0xFF000000);
        android.widget.VideoView vv = new android.widget.VideoView(this);
        android.widget.MediaController mc = new android.widget.MediaController(this);
        mc.setAnchorView(vv);
        vv.setMediaController(mc);
        vv.setVideoURI(Uri.parse(url));
        vv.setOnPreparedListener(mp -> vv.start());
        vv.setOnErrorListener((mp, what, extra) -> { android.widget.Toast.makeText(this, "这段视频无法直接播放，已改为网页方式打开", 0).show(); web.loadUrl(url); return true; });
        wrap.addView(vv, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        ((ViewGroup) findViewById(android.R.id.content)).addView(wrap, new FrameLayout.LayoutParams(-1, -1));
        vv.postDelayed(vv::start, 300);
    }

    @Override
    public void onBackPressed() {
        if (fullBox.getVisibility() == View.VISIBLE) {
            if (web.getWebChromeClient() != null) web.getWebChromeClient().onHideCustomView();
            return;
        }
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        Th.syncOnResume(this);
    }

    @Override
    protected void onDestroy() {
        if (web != null) { web.loadUrl("about:blank"); web.destroy(); }
        super.onDestroy();
    }
}
