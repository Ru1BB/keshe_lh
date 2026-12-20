// LoginActivity.java  处理员工注册、登录和演示账户选择。
package cn.edu.salarybook;

import android.app.Dialog;
import android.text.method.PasswordTransformationMethod;
import android.widget.ImageView;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import static cn.edu.salarybook.PayrollDb.*;

public class LoginActivity extends Screen {
    private boolean registering;
    private EditText username, pwd;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null && saved.getBoolean("registering")) register();
        else loginPage("");
    }

    private void loginPage(String prefill) {
        boolean returning = registering;
        registering = false;
        layout(R.layout.login);
        LinearLayout card = findViewById(R.id.card), links = findViewById(R.id.links);
        card.setBackground(fill(PANEL, 20));
        if (returning) Motion.enter(findViewById(R.id.root), -24, 0);
        else Motion.enter(findViewById(R.id.art), 0, 18);
        username = findViewById(R.id.username);
        pwd = findViewById(R.id.password);
        TextView error = findViewById(R.id.error);
        username.setText(prefill);
        ImageView visibility = findViewById(R.id.visibility);
        click(visibility, 0, 24, () -> {
            boolean hidden = pwd.getTransformationMethod() instanceof PasswordTransformationMethod;
            pwd.setTransformationMethod(hidden ? null : PasswordTransformationMethod.getInstance());
            pwd.setSelection(pwd.length());
            visibility.setImageResource(hidden ? R.drawable.ic_hide : R.drawable.ic_eye);
            visibility.setContentDescription(hidden ? "隐藏密码" : "显示密码");
            Motion.appear(visibility);
        });
        TextView submit = button(links, "登录", PRIMARY, 20, () -> {});
        submit.setOnClickListener(v -> {
            String n = username.getText().toString(), p = pwd.getText().toString();
            background(submit, error, () -> db.login(n, p), () -> {
                pwd.setText("");
                startActivity(new Intent(this, HomeActivity.class)
                        .putExtra("account", db.session().id()));
                finish();
                crossfade();
            });
        });
        pwd.setOnEditorActionListener((v, action, event) ->
                action == EditorInfo.IME_ACTION_DONE && submit.performClick());
        LinearLayout more = box(links, true, 6);
        TextView reg = text(more, "新员工注册", 15, BLUE, false, 0);
        reg.setMinHeight(dp(48));
        reg.setGravity(Gravity.CENTER);
        click(reg, 0, 14, this::register);
        stretch(put(more, new View(this), 1, 0));
        TextView demos = text(more, "选择演示账户  ›", 15, BLUE, false, 0);
        demos.setGravity(Gravity.CENTER);
        demos.setMinHeight(dp(48));
        click(demos, 0, 14, this::demo);
    }

    private void demo() {
        hideKeyboard();
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(20), dp(12), dp(20), dp(18));
        sheet.setBackground(fill(PANEL, 28));
        View handle = put(sheet, new View(this), 4, 0);
        handle.setBackground(fill(LINE, 4));
        ((LinearLayout.LayoutParams) handle.getLayoutParams()).gravity = Gravity.CENTER;
        handle.getLayoutParams().width = dp(36);
        text(sheet, "演示账户", 23, INK, true, 19);
        hint(sheet, "选择身份，自动填写英文账号和密码。", 6);
        Dialog dialog = present(sheet, true);
        for (String[] data : DEMOS) {
            LinearLayout row = box(sheet, true, 4);
            row.setMinimumHeight(dp(62));
            char initial = Character.toUpperCase(data[0].charAt(0));
            TextView letter = text(row, String.valueOf(initial), 18, BLUE, true, 0);
            letter.setGravity(Gravity.CENTER);
            letter.setBackground(fill(TINT, 22));
            letter.getLayoutParams().width = letter.getLayoutParams().height = dp(40);
            stretch(text(row, data[0], 18, INK, true, 12));
            text(row, data[2], 15, MUTED, false, 5);
            icon(row, R.drawable.ic_arrow, 18, MUTED, 4);
            click(row, 0, 15, () -> {
                username.setText(data[0]);
                pwd.setText(data[1]);
                dialog.dismiss();
                Motion.enter(findViewById(R.id.card), 0, 7);
            });
            divider(sheet);
        }
        button(sheet, "取消", TINT, 12, dialog::dismiss);
    }

    private void register() {
        hideKeyboard();
        registering = true;
        layout(R.layout.home);
        nav.setVisibility(View.GONE);
        LinearLayout link = box(top, true, 0);
        link.setMinimumHeight(dp(48));
        icon(link, R.drawable.ic_back, 21, BLUE, 0);
        text(link, "返回登录", 15, INK, false, 6);
        click(link, 0, 10, () -> loginPage(""));
        Motion.enter(body, 32, 0);
        accountForm(false, n -> {
            loginPage(n);
            notice("注册成功，已填入英文账号，请输入密码");
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("registering", registering);
        super.onSaveInstanceState(out);
    }

    @Override public void onBackPressed() {
        if (busy) return;
        if (registering) loginPage("");
        else super.onBackPressed();
    }
}
