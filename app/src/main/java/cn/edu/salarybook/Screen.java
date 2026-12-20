// Screen.java  复用布局控件、表单、提示框和后台密码校验任务。
package cn.edu.salarybook;

import android.app.Activity;
import android.app.Dialog;
import android.widget.Button;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static android.view.ViewGroup.LayoutParams.*;
import static cn.edu.salarybook.PayrollDb.*;

abstract class Screen extends Activity {
    int INK, MUTED, BLUE, TINT, LINE, PANEL, RED, PRIMARY, SUCCESS, SUBTLE;
    static final int PASSCODE = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    static final int TEXT = InputType.TYPE_CLASS_TEXT;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    PayrollDb db;
    LinearLayout body, top;
    TabBar nav;
    ScrollView scroll;
    boolean busy;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        INK = getColor(R.color.ink);
        MUTED = getColor(R.color.muted);
        BLUE = getColor(R.color.accent);
        TINT = getColor(R.color.tint);
        LINE = getColor(R.color.separator);
        PANEL = getColor(R.color.panel);
        RED = getColor(R.color.danger);
        PRIMARY = getColor(R.color.primary);
        SUBTLE = getColor(R.color.field);
        SUCCESS = getColor(R.color.success);
        if (getResources().getBoolean(R.bool.light_bars)) {
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        db = PayrollDb.get(this);
    }

    void layout(int layout) {
        setContentView(layout);
        View root = findViewById(R.id.root);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets pad = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars() |
                        android.view.WindowInsets.Type.displayCutout() |
                        android.view.WindowInsets.Type.ime());
                v.setPadding(pad.left, pad.top, pad.right, pad.bottom);
                return insets;
            });
            root.requestApplyInsets();
        }
        int margin = Math.max(0, (getResources().getConfiguration().screenWidthDp - 540) / 2);
        View content = ((ViewGroup) root).getChildAt(0);
        if (layout == R.layout.home) {
            body = findViewById(R.id.content);
            top = findViewById(R.id.top);
            nav = findViewById(R.id.navigation);
            scroll = findViewById(R.id.scroll);
            content = body;
            if (margin > 0) {
                top.setPadding(dp(20 + margin), 0, dp(16 + margin), 0);
                var lp = (LinearLayout.LayoutParams) nav.getLayoutParams();
                lp.leftMargin = lp.rightMargin = dp(16 + margin);
            }
        }
        if (margin > 0) content.setPadding(dp(20 + margin), content.getPaddingTop(),
                dp(20 + margin), content.getPaddingBottom());
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    GradientDrawable fill(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(radius));
        shape.setColor(color);
        return shape;
    }

    void click(View view, int color, int radius, Runnable action) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1A5996F8),
                fill(color, radius), null));
        view.setOnClickListener(v -> { if (!busy) action.run(); });
        view.setFocusable(true);
        Motion.press(view);
    }

    <T extends View> T put(LinearLayout parent, T view, int height, int gap) {
        boolean row = parent.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                row ? WRAP_CONTENT : MATCH_PARENT, height > 0 ? dp(height) : WRAP_CONTENT);
        if (row) p.setMarginStart(dp(gap));
        else p.topMargin = dp(gap);
        parent.addView(view, p);
        return view;
    }

    <T extends View> T stretch(T view) {
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) view.getLayoutParams();
        p.width = 0;
        p.weight = 1;
        view.setLayoutParams(p);
        return view;
    }

    LinearLayout box(LinearLayout parent, boolean row, int gap) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) b.setGravity(Gravity.CENTER_VERTICAL);
        return put(parent, b, 0, gap);
    }

    LinearLayout card(LinearLayout parent, int gap) {
        LinearLayout b = box(parent, false, gap);
        b.setPadding(dp(17), dp(16), dp(17), dp(16));
        b.setBackground(fill(PANEL, 20));
        return b;
    }

    TextView text(LinearLayout parent, String label, int sp, int color, boolean bold, int gap) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextColor(color);
        v.setTextSize(sp);
        v.setIncludeFontPadding(false);
        if (bold) {
            v.setTypeface(sp >= 19 ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));
            if (sp >= 19) v.setLetterSpacing(-.025f);
        }
        return put(parent, v, 0, gap);
    }

    TextView hint(LinearLayout parent, String label, int gap) {
        TextView t = text(parent, label, 14, MUTED, false, gap);
        t.setLineSpacing(dp(3), 1f);
        return t;
    }

    void heading(String title, String subtitle) {
        text(body, title, 30, INK, true, 4);
        if (subtitle != null) hint(body, subtitle, 6);
    }

    TextView chip(LinearLayout p, String title, int gap) {
        int color = title.equals(DENY) ? RED : title.equals(PASS) ? SUCCESS :
                title.equals(OPEN) ? getColor(R.color.alert) : BLUE;
        TextView v = text(p, title, 13, color, true, gap);
        v.setBackground(fill((color & 0xffffff) | 0x19000000, 20));
        v.setPadding(dp(10), dp(5), dp(10), dp(5));
        return v;
    }

    ImageView icon(LinearLayout p, int res, int size, int tint, int gap) {
        ImageView v = put(p, new ImageView(this), size, gap);
        v.getLayoutParams().width = dp(size);
        v.setImageResource(res);
        if (tint != 0) v.setColorFilter(tint);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    TextView button(LinearLayout p, String label, int color, int gap, Runnable action) {
        TextView v = text(p, label, 17, color == TINT ? BLUE : Color.WHITE, true, gap);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(51));
        click(v, color, 26, action);
        return v;
    }

    void divider(LinearLayout p) {
        View rule = put(p, new View(this), 1, 0);
        rule.getLayoutParams().height = 1;
        rule.setBackgroundColor(LINE);
    }

    EditText field(LinearLayout p, String tag, String placeholder, int type, int max) {
        EditText e = new EditText(this);
        e.setTag(tag);
        e.setHint(placeholder);
        e.setTextSize(16);
        e.setTextColor(INK);
        e.setHintTextColor(getColor(R.color.placeholder));
        e.setContentDescription(tag);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        e.setBackgroundResource(R.drawable.field);
        e.setPadding(dp(12), 0, dp(12), 0);
        return put(p, e, 49, 6);
    }

    <T> Spinner picker(LinearLayout p, String label, T[] options) {
        Spinner s = new Spinner(this, Spinner.MODE_DROPDOWN);
        s.setContentDescription(label);
        s.setTag(label);
        ArrayAdapter<T> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter);
        LinearLayout holder = box(p, false, 6);
        holder.setBackgroundResource(R.drawable.field);
        return put(holder, s, 49, 0);
    }

    void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    void notice(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    void crossfade() {
        if (Motion.enabled()) overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        else overridePendingTransition(0, 0);
    }

    Dialog present(LinearLayout card, boolean sheet) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(card);
        var window = dialog.getWindow();
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.setDimAmount(.34f);
        if (sheet) window.setGravity(Gravity.BOTTOM);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        int width = getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(dp(sheet ? 450 : 320), width - dp(32)), WRAP_CONTENT);
        Motion.enter(card, 0, sheet ? 42 : 8);
        return dialog;
    }

    private Button actionKey(LinearLayout row, String label, int color) {
        Button key = new Button(this);
        key.setAllCaps(false);
        key.setText(label);
        key.setTextColor(color);
        key.setTextSize(16);
        key.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        key.setBackground(fill(SUBTLE, 24));
        key.setPadding(dp(4), 0, dp(4), 0);
        Motion.press(key);
        return stretch(put(row, key, 48, row.getChildCount() == 0 ? 0 : 8));
    }

    void confirm(String title, String message, String ok, Runnable action) {
        LinearLayout pane = new LinearLayout(this);
        pane.setOrientation(LinearLayout.VERTICAL);
        pane.setBackground(fill(PANEL, 28));
        pane.setPadding(dp(16), dp(22), dp(16), dp(15));
        text(pane, title, 18, INK, true, 0).setGravity(Gravity.CENTER);
        TextView copy = text(pane, message, 15, MUTED, false, 9);
        copy.setLineSpacing(dp(3), 1);
        copy.setGravity(Gravity.CENTER);
        LinearLayout actions = box(pane, true, 20);
        Button cancel = actionKey(actions, "取消", INK);
        boolean destructive = ok.contains("删除") || ok.contains("驳回") || ok.equals("退出");
        Button yes = actionKey(actions, ok, destructive ? RED : Color.WHITE);
        if (!destructive) yes.setBackground(fill(PRIMARY, 24));
        Dialog dialog = present(pane, false);
        cancel.setOnClickListener(v -> dialog.dismiss());
        yes.setOnClickListener(v -> {
            dialog.dismiss();
            try { action.run(); } catch (Rule e) { notice(e.getMessage()); }
        });
    }

    void background(TextView button, TextView error, Runnable work, Runnable success) {
        if (busy) return;
        busy = true;
        hideKeyboard();
        error.setVisibility(View.GONE);
        String original = button.getText().toString();
        button.setText("处理中…");
        WORKER.execute(() -> {
            String failure = null;
            try { work.run(); }
            catch (Rule e) { failure = e.getMessage(); }
            catch (RuntimeException e) {
                android.util.Log.e("SalaryBook", "Database operation failed", e);
                failure = "操作失败，请检查本机可用空间后重试";
            }
            String result = failure;
            runOnUiThread(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                button.setText(original);
                if (result == null) success.run();
                else {
                    error.setVisibility(View.VISIBLE);
                    error.setText(result);
                    Motion.enter(error, 0, 6);
                    error.requestRectangleOnScreen(new android.graphics.Rect(
                            0, 0, error.getWidth(), dp(80)));
                }
            });
        });
    }

    LinearLayout group(LinearLayout parent, int gap) {
        LinearLayout section = card(parent, gap);
        section.setPadding(dp(16), dp(3), dp(15), dp(3));
        return section;
    }

    private LinearLayout labeled(LinearLayout parent, String label) {
        if (parent.getChildCount() > 0) divider(parent);
        LinearLayout row = box(parent, true, 0);
        TextView title = text(row, label, 16, INK, false, 0);
        title.setMinWidth(dp(82));
        return row;
    }

    private EditText input(LinearLayout parent, String tag, String hint, int type, int max) {
        LinearLayout row = labeled(parent, tag);
        EditText e = stretch(field(row, tag, hint, type, max));
        e.setPadding(0, 0, 0, 0);
        e.setBackground(null);
        return e;
    }

    private Spinner option(LinearLayout parent, String tag, String[] values) {
        LinearLayout row = labeled(parent, tag);
        LinearLayout holder = stretch(box(row, false, 0));
        Spinner s = picker(holder, tag, values);
        var border = (LinearLayout) s.getParent();
        border.setBackground(null);
        ((LinearLayout.LayoutParams) border.getLayoutParams()).topMargin = 0;
        s.setBackground(null);
        icon(row, R.drawable.ic_down, 19, MUTED, 4);
        row.setOnClickListener(v -> s.performClick());
        return s;
    }

    void accountForm(boolean finance, java.util.function.Consumer<String> success) {
        heading(finance ? "创建财务账户" : "新员工注册", "账号仅限 1–24 个英文字母，不区分大小写。");
        LinearLayout account = group(body, 18);
        EditText username = input(account, "英文账号", "例如 emma",
                TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 24);
        EditText pwd = input(account, "密码", "请设置密码", PASSCODE, 64);
        EditText repeat = input(account, "确认密码", "请再次输入密码", PASSCODE, 64);
        LinearLayout form = group(body, 16);
        EditText name = input(form, "姓名", "请输入姓名", TEXT, 24);
        Spinner sex = option(form, "性别", SEX);
        Spinner edu = option(form, "学历", EDU);
        Spinner dept = option(form, "部门", finance ? new String[]{"财务部"} : DEPTS);
        TextView error = text(body, "", 14, RED, false, 12);
        error.setVisibility(View.GONE);
        TextView save = button(body, finance ? "创建账户" : "注册", PRIMARY, 22, () -> {});
        save.setOnClickListener(v -> {
            String u = username.getText().toString().trim();
            String n = name.getText().toString().trim(), a = pwd.getText().toString();
            String b = repeat.getText().toString(), s = sex.getSelectedItem().toString();
            String d = dept.getSelectedItem().toString(), e = edu.getSelectedItem().toString();
            background(save, error, () -> db.create(u, n, a, b, s, d, e, finance),
                    () -> success.accept(u));
        });
    }
}
