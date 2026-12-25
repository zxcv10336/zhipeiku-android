package io.github.zxcv10336.zhipeiku.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import io.github.zxcv10336.zhipeiku.R;
import io.github.zxcv10336.zhipeiku.data.Account;

/** 账号页：未登录时提供 登录 / 注册 两个页签；已登录时显示账号信息、修改密码与退出登录。 */
public class AccountActivity extends FragmentActivity {
    private LinearLayout col;
    private boolean registerMode = false;

    @Override
    protected void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        G.edgeToEdge(this);
        if ("register".equals(getIntent().getStringExtra("mode"))) registerMode = true;

        FrameLayout root = new FrameLayout(this);
        GlassBackground bg = new GlassBackground(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        ScrollView sc = new ScrollView(this);
        sc.setClipToPadding(false);
        col = G.col(this);
        G.pad(col, 22, 16, 22, 150);
        G.insetContentTop(col, 20);
        sc.addView(col);
        root.addView(sc, new FrameLayout.LayoutParams(-1, -1));
        // 返回统一放底部（与阅读器同款玻璃圆钮）
        root.addView(G.bottomBack(this, bg), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
        render();
    }

    private void render() {
        col.removeAllViews();
        Account ac = Account.get(this);
        if (ac.logged()) { renderLogged(ac); return; }

        TextView h = G.text(this, registerMode ? "注册账号" : "登录账号", 26, true, R.color.ink);
        col.addView(h, G.lm(h, -1, -1, 0, 0, 0, 6));
        TextView sub = G.text(this, registerMode ? "账号只保存在本机。注册后收藏、分析历史与阅读时长归到这个账号名下。"
                : "登录后可以接着用这个账号的收藏、分析历史和阅读时长。", 13, false, R.color.ink_2);
        sub.setLineSpacing(G.dp(this, 4), 1f);
        col.addView(sub, G.lm(sub, 0, -1, 0, 0, 0, 18));

        // 页签
        LinearLayout tabs = G.row(this);
        tabs.setBackground(G.glass(this, 1, 22));
        G.pad(tabs, 4, 4, 4, 4);
        col.addView(tabs, G.lm(tabs, 0, 44, 0, 0, 0, 18));
        tab(tabs, "登录", false);
        tab(tabs, "注册", true);

        final EditText name = field("用户名", ac.last(), false);
        col.addView(name, G.lm(name, 0, 50, 0, 0, 0, 10));
        final EditText pwd = field("密码", "", true);
        col.addView(pwd, G.lm(pwd, 0, 50, 0, 0, 0, 10));
        final EditText pwd2 = field("再输一次密码", "", true);
        pwd2.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        col.addView(pwd2, G.lm(pwd2, 0, 50, 0, 0, 0, 10));

        TextView go = G.text(this, registerMode ? "注册并登录" : "登录", 16, true, android.R.color.white);
        go.setGravity(Gravity.CENTER);
        go.setBackground(G.grad(this, R.color.accent, R.color.accent_2, 315, 26));
        go.setForeground(G.ripple(this, 26));
        col.addView(go, G.lm(go, 0, 54, 0, 10, 0, 8));
        TextView msg = G.text(this, "", 13, false, R.color.danger);
        msg.setVisibility(View.GONE);
        col.addView(msg, G.lm(msg, 0, -1, 0, 0, 0, 0));

        View.OnClickListener submit = v -> {
            String n = name.getText().toString().trim(), p = pwd.getText().toString();
            String err;
            if (registerMode) {
                if (!p.equals(pwd2.getText().toString())) err = "两次输入的密码不一致";
                else err = ac.register(n, p);
            } else err = ac.login(n, p);
            if (err != null) { msg.setText(err); msg.setVisibility(View.VISIBLE); return; }
            toast(registerMode ? "注册成功，已登录为 " + n : "欢迎回来，" + n);
            finish();
        };
        go.setOnClickListener(submit);
        pwd.setOnEditorActionListener((tv, a, e) -> { submit.onClick(go); return true; });
        pwd2.setOnEditorActionListener((tv, a, e) -> { submit.onClick(go); return true; });

        TextView note = G.text(this, "忘记密码：本机账号无法找回，可以注册一个新账号；游客期间的数据仍会保留。", 12, false, R.color.ink_3);
        note.setLineSpacing(G.dp(this, 3), 1f);
        col.addView(note, G.lm(note, 0, -1, 0, 18, 0, 0));
    }

    private void tab(LinearLayout tabs, String label, boolean isRegister) {
        boolean sel = registerMode == isRegister;
        TextView t = G.text(this, label, 15, sel, sel ? (io.github.zxcv10336.zhipeiku.data.Account.contrastOn(G.col(this, R.color.accent)) < 0xFF808080 ? R.color.ink : android.R.color.white) : R.color.ink_2);
        t.setGravity(Gravity.CENTER);
        if (sel) t.setBackground(G.tinted(this, R.color.accent, 18));
        t.setForeground(G.ripple(this, 18));
        tabs.addView(t, new LinearLayout.LayoutParams(0, -1, 1f));
        t.setOnClickListener(v -> { registerMode = isRegister; render(); });
    }

    private void renderLogged(Account ac) {
        String name = ac.current();
        LinearLayout card = G.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        G.glassView(card, 2, 26);
        G.pad(card, 18, 18, 18, 18);
        col.addView(card, G.lm(card, 0, -1, 0, 0, 0, 18));
        TextView av = G.text(this, name.substring(0, 1).toUpperCase(), 22, true, R.color.ink);
        av.setTextColor(Account.contrastOn(ac.avatarColor(name)));
        av.setGravity(Gravity.CENTER);
        av.setBackground(G.tinted(this, R.color.accent, 24));
        av.getBackground().setTint(ac.avatarColor(name));
        card.addView(av, G.lm(av, 56, 56, 0, 0, 14, 0));
        LinearLayout tb = G.col(this);
        card.addView(tb, new LinearLayout.LayoutParams(0, -2, 1f));
        tb.addView(G.text(this, name, 20, true, R.color.ink), G.lm(tb, -1, -1, 0, 0, 0, 4));
        tb.addView(G.text(this, "本机账号 · 收藏 / 历史 / 阅读时长已归属此账号", 12, false, R.color.ink_3));

        TextView sec = G.label(this, "修改密码");
        col.addView(sec, G.lm(sec, -1, -1, 0, 22, 0, 8));
        final EditText old = field("当前密码", "", true);
        col.addView(old, G.lm(old, 0, 50, 0, 0, 0, 10));
        final EditText np = field("新密码（至少 6 位）", "", true);
        col.addView(np, G.lm(np, 0, 50, 0, 0, 0, 10));
        final TextView msg = G.text(this, "", 13, false, R.color.danger);
        msg.setVisibility(View.GONE);
        col.addView(msg, G.lm(msg, 0, -1, 0, 0, 0, 0));
        TextView save = G.text(this, "保存新密码", 15, true, android.R.color.white);
        save.setGravity(Gravity.CENTER);
        save.setBackground(G.grad(this, R.color.accent, R.color.accent_2, 315, 26));
        save.setForeground(G.ripple(this, 26));
        col.addView(save, G.lm(save, 0, 52, 0, 8, 0, 0));
        save.setOnClickListener(v -> {
            String err = ac.changePwd(old.getText().toString(), np.getText().toString());
            if (err != null) { msg.setText(err); msg.setVisibility(View.VISIBLE); return; }
            toast("密码已更新");
            old.setText(""); np.setText(""); msg.setVisibility(View.GONE);
        });

        TextView out = G.text(this, "退出登录", 15, true, R.color.danger);
        out.setGravity(Gravity.CENTER);
        out.setBackground(G.glass(this, 2, 26));
        out.setForeground(G.ripple(this, 26));
        col.addView(out, G.lm(out, 0, 52, 0, 26, 0, 0));
        out.setOnClickListener(v -> {
            ac.logout();
            toast("已退出，当前为游客");
            finish();
        });
    }

    private EditText field(String hint, String value, boolean pwd) {
        EditText e = new EditText(this);
        e.setTypeface(Th.typeface(false));
        e.setBackground(G.glass(this, 1, 24));
        e.setHint(hint);
        e.setHintTextColor(G.col(this, R.color.ink_3));
        e.setTextColor(G.col(this, R.color.ink));
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setInputType(pwd ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        e.setText(value);
        e.setPadding(G.dp(this, 18), 0, G.dp(this, 18), 0);
        return e;
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, 0).show(); }

    @Override
    protected void onResume() {
        super.onResume();
        Th.syncOnResume(this);
    }
}
