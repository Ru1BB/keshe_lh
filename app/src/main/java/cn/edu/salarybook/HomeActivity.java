// HomeActivity.java  根据登录身份分配导航、查询范围、薪资录入和离职办理页面。
package cn.edu.salarybook;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.graphics.Typeface;
import android.widget.Spinner;
import android.widget.TextView;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static cn.edu.salarybook.PayrollDb.*;

public class HomeActivity extends Screen {
    private Person me;
    private boolean employee, finance;
    private int tab;
    private String[] tabs;
    private final ImageView[] glyphs = new ImageView[3];
    private final TextView[] labels = new TextView[3];
    private final LinearLayout[] readOnly = new LinearLayout[2];
    private LinearLayout stage;
    private boolean detail;
    private String keyword = "";
    private int filterDept, filterSex;
    private static final DateTimeFormatter MONTH =
            DateTimeFormatter.ofPattern("yyyy 年 M 月", Locale.CHINA);

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        me = db.session();
        if (me == null || me.id() != getIntent().getLongExtra("account", -1)) {
            logout();
            return;
        }
        employee = EMP.equals(me.role());
        finance = FIN.equals(me.role());
        tabs = employee ? new String[]{"我的薪资", "个人资料", "离职申请"} :
                finance ? new String[]{"人员查询", "薪资录入", "离职审核"} :
                        new String[]{"员工查询", "新增财务", "离职处理"};
        int[] icons = {employee ? R.drawable.ic_list : R.drawable.ic_search,
                employee ? R.drawable.ic_person : finance ? R.drawable.ic_money : R.drawable.ic_add,
                R.drawable.ic_audit};
        layout(R.layout.home);
        stage = body;
        buildNavigation(icons);
        if (saved != null) {
            keyword = saved.getString("keyword", "");
            filterDept = saved.getInt("dept");
            filterSex = saved.getInt("sex");
        }
        showTab(saved == null ? 0 : saved.getInt("tab"));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab", tab);
        out.putString("keyword", keyword);
        out.putInt("dept", filterDept);
        out.putInt("sex", filterSex);
        super.onSaveInstanceState(out);
    }

    private void logout() {
        db.logout();
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
        crossfade();
    }

    private void header() {
        top.removeAllViews();
        if (detail) {
            LinearLayout back = box(top, true, 0);
            back.setMinimumHeight(dp(48));
            icon(back, R.drawable.ic_back, 22, BLUE, 0);
            text(back, "返回", 16, BLUE, false, 1);
            click(back, 0, 12, () -> showTab(tab));
        } else {
            icon(top, R.drawable.mark, 29, 0, 0);
            TextView user = text(top, me.name(), 17, INK, true, 9);
            user.setMaxWidth(dp(104));
            user.setSingleLine();
            user.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        text(top, me.role(), 13, MUTED, false, 8);
        stretch(put(top, new View(this), 1, 0));
        LinearLayout exit = box(top, true, 0);
        exit.setMinimumHeight(dp(48));
        exit.setPadding(dp(8), 0, dp(8), 0);
        icon(exit, R.drawable.ic_logout, 18, BLUE, 0);
        text(exit, "退出", 15, BLUE, false, 5);
        click(exit, 0, 10, () -> confirm("退出登录", "退出后需重新输入密码。", "退出", this::logout));
    }

    private void clear(boolean subpage) {
        if (getCurrentFocus() instanceof EditText) hideKeyboard();
        if (detail != subpage || top.getChildCount() == 0) {
            detail = subpage;
            header();
        }
        body = stage;
        stage.removeAllViews();
        scroll.scrollTo(0, 0);
        body.requestFocus();
        nav.setVisibility(detail ? View.GONE : View.VISIBLE);
        if (detail) Motion.enter(body, 36, 0);
    }

    // 导航只创建一次。切换时只更新发生改变的标签。
    private void buildNavigation(int[] icons) {
        for (int i = 0; i < tabs.length; i++) {
            int j = i;
            LinearLayout link = stretch(box(nav, false, 0));
            link.setGravity(Gravity.CENTER);
            link.setMinimumHeight(dp(54));
            glyphs[i] = icon(link, icons[i], 23, MUTED, 0);
            labels[i] = text(link, tabs[i], 12, MUTED, false, 3);
            labels[i].setGravity(Gravity.CENTER);
            link.setContentDescription(tabs[i]);
            click(link, 0, 26, () -> { if (tab != j) showTab(j); });
        }
    }

    private void showTab(int index) {
        boolean returning = detail;
        int direction = Integer.compare(index, tab);
        tab = index;
        clear(false);
        Motion.enter(stage, returning ? -28 : direction * 16, direction == 0 ? 9 : 0);
        nav.select(index, !returning);
        for (int i = 0; i < tabs.length; i++) {
            boolean on = tab == i;
            View link = nav.getChildAt(i);
            if (link.isSelected() == on) continue;
            link.setSelected(on);
            glyphs[i].setColorFilter(on ? BLUE : MUTED);
            labels[i].setTextColor(on ? BLUE : MUTED);
            labels[i].setTypeface(on ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    : Typeface.DEFAULT);
            if (on && direction != 0) Motion.appear(glyphs[i]);
        }
        // 普通员工在本次登录中不能修改本人工资或资料。复用页面以保留选中月份。
        if (employee && index < readOnly.length) {
            if (readOnly[index] != null) {
                body = readOnly[index];
                stage.addView(body);
                return;
            }
            body = readOnly[index] = box(stage, false, 0);
        }
        if (index == 2) departures();
        else if (index == 0 && employee) salaries(me);
        else if (index == 0) directory();
        else if (employee) {
            heading("个人资料", null);
            profile(me);
        } else if (finance) payForm();
        else accountForm(true, n -> {
            showTab(1);
            new android.app.AlertDialog.Builder(this).setTitle("财务账户已创建")
                    .setMessage("英文账号为 " + n + "，请使用分配的密码登录。")
                    .setPositiveButton("知道了", null).show();
        });
    }

    @Override public void onBackPressed() {
        if (busy) return;
        if (detail) showTab(tab);
        else if (tab != 0) showTab(0);
        else confirm("退出登录", "退出后需重新输入密码。", "退出", this::logout);
    }

    private void pair(LinearLayout p, String label, String value, int icon, int color) {
        if (p.getChildCount() > 0) divider(p);
        LinearLayout row = box(p, true, 0);
        row.setMinimumHeight(dp(55));
        View glyph = icon(row, icon, 30, Color.WHITE, 0);
        glyph.setPadding(dp(5), dp(5), dp(5), dp(5));
        glyph.setBackground(fill(color, 8));
        text(row, label, 16, INK, false, 12);
        stretch(text(row, value, 16, MUTED, false, 12)).setGravity(Gravity.END);
    }

    private void profile(Person person) {
        LinearLayout summary = card(body, 15);
        personRow(summary, person, false);
        LinearLayout info = group(body, 16);
        pair(info, "性别", person.sex(), R.drawable.ic_person, 0xff2776ee);
        pair(info, "所在部门", person.dept(), R.drawable.ic_building, 0xff7359db);
        pair(info, "学历", person.edu(), R.drawable.ic_degree, 0xff128673);
        pair(info, "账户类型", person.role(), R.drawable.ic_badge, 0xffe58912);
    }

    private static String money(long cents) {
        return String.format(Locale.CHINA, "%,.2f", BigDecimal.valueOf(cents, 2));
    }

    private String comparison(List<Pay> history, int index) {
        if (index + 1 >= history.size()) return "";
        Pay item = history.get(index), prev = history.get(index + 1);
        if (prev.cents() == 0 || !prev.month().plusMonths(1).equals(item.month())) return "";
        double rate = 100.0 * (item.cents() - prev.cents()) / prev.cents();
        return String.format(Locale.CHINA, "环比 %+.2f%%", rate);
    }

    private void salaries(Person person) {
        List<Pay> history = db.history(person.id());
        if (employee) heading("我的薪资", null);
        if (history.isEmpty()) {
            empty(body, "暂无薪资记录", "财务录入后，可在这里查看月度明细。");
            return;
        }
        List<Pay> recent = history.subList(0, Math.min(6, history.size()));
        LinearLayout banner = card(body, 14);
        GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff103481, 0xff1757cf, 0xff3375ed});
        gradient.setCornerRadius(dp(23));
        banner.setBackground(gradient);
        banner.setPadding(dp(19), dp(15), dp(19), dp(13));
        LinearLayout head = box(banner, true, 0);
        TextView period = stretch(text(head, "", 14, 0xffeef5ff, true, 0));
        TextView change = text(head, "", 13, Color.WHITE, true, 0);
        TextView value = text(banner, "", 34, Color.WHITE, true, 3);
        value.setSingleLine();
        value.setAutoSizeTextTypeUniformWithConfiguration(18, 34, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        value.setHeight(dp(45));

        TextView[] dates = new TextView[recent.size()];
        TextView[] amounts = new TextView[recent.size()];
        // 拖动时只切换已格式化的文本，避免在触摸事件内解析日期、金额和环比。
        String[] captions = new String[recent.size()], totals = new String[recent.size()];
        String[] changes = new String[recent.size()];
        YearMonth today = YearMonth.now();
        java.util.function.IntConsumer update = new java.util.function.IntConsumer() {
            int selected = -1;

            private void mark(int i, boolean on) {
                dates[i].setTextColor(on ? BLUE : MUTED);
                amounts[i].setTextColor(on ? BLUE : INK);
                ((View) dates[i].getParent()).setSelected(on);
            }

            @Override public void accept(int index) {
                if (selected == index) return;
                if (selected >= 0) mark(selected, false);
                mark(index, true);
                selected = index;
                period.setText(captions[index]);
                value.setText(totals[index]);
                change.setText(changes[index]);
                Motion.enter(value, 0, 5);
            }
        };
        Trend chart = recent.size() > 1 ? put(banner, new Trend(this, recent, update), 61, 5) : null;
        if (chart != null) {
            LinearLayout datesLine = box(banner, true, 3);
            stretch(text(datesLine, recent.get(recent.size()-1).month().toString(),
                    12, 0xffe2edff, false, 0));
            text(datesLine, recent.get(0).month().toString(), 12, 0xffe2edff, false, 0);
        }
        LinearLayout title = box(body, true, 17);
        stretch(text(title, "月度明细", 20, INK, true, 0));
        text(title, "共 " + history.size() + " 条  ·  元", 13, MUTED, false, 0);
        LinearLayout rows = group(body, 10);
        for (int i = 0; i < history.size(); i++) {
            Pay pay = history.get(i);
            if (i > 0) divider(rows);
            LinearLayout row = box(rows, true, 0);
            row.setMinimumHeight(dp(44));
            TextView date = stretch(text(row, pay.month().format(MONTH), 15, MUTED, false, 0));
            boolean future = pay.month().isAfter(today);
            if (future) chip(row, "预录", 0);
            TextView amount = text(row, money(pay.cents()), 16, INK, true, 6);
            amount.setFontFeatureSettings("tnum");
            if (i < recent.size()) {
                dates[i] = date;
                amounts[i] = amount;
                captions[i] = date.getText() + (future ? "  ·  下月预录" : "");
                totals[i] = "¥ " + amount.getText();
                changes[i] = comparison(history, i);
                int index = i;
                if (chart != null) click(row, 0, 10, () -> {
                    chart.highlight(index);
                    update.accept(index);
                });
            }
        }
        update.accept(0);
    }

    private void empty(LinearLayout parent, String title, String message) {
        LinearLayout card = card(parent, 16);
        card.setPadding(dp(18), dp(28), dp(18), dp(28));
        View glyph = icon(card, title.contains("薪资") ? R.drawable.ic_list :
                title.contains("匹配") ? R.drawable.ic_search : R.drawable.ic_audit, 58, BLUE, 0);
        glyph.setPadding(dp(13), dp(13), dp(13), dp(13));
        glyph.setBackground(fill(TINT, 29));
        ((LinearLayout.LayoutParams) glyph.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
        text(card, title, 18, INK, true, 16).setGravity(Gravity.CENTER);
        hint(card, message, 9).setGravity(Gravity.CENTER);
    }

    private static String[] all(String first, String[] options) {
        String[] values = new String[options.length + 1];
        values[0] = first;
        System.arraycopy(options, 0, values, 1, options.length);
        return values;
    }

    private void directory() {
        heading(tabs[0], finance ? "查询员工和财务人员的资料与薪资。" : "查看普通员工的资料与薪资。");
        LinearLayout filter = box(body, false, 16);
        LinearLayout first = box(filter, true, 0);
        EditText name = stretch(field(first, "搜索", "按姓名或英文账号搜索", TEXT, 24));
        name.setBackground(fill(PANEL, 16));
        name.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        name.setCompoundDrawablePadding(dp(7));
        name.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(MUTED));
        name.setTextSize(15);
        name.setText(keyword);
        name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        TextView search = button(first, "查询", PRIMARY, 10, () -> {});
        search.setMinWidth(dp(65));
        LinearLayout pair = box(filter, true, 6);
        Spinner dept = picker(stretch(box(pair, false, 0)), "部门筛选", all("全部部门", DEPTS));
        Spinner sex = picker(stretch(box(pair, false, 10)), "性别筛选", all("全部性别", SEX));
        ((View) dept.getParent()).setBackground(fill(PANEL, 15));
        ((View) sex.getParent()).setBackground(fill(PANEL, 15));
        dept.setSelection(filterDept);
        sex.setSelection(filterSex);
        LinearLayout result = box(body, false, 0);
        Runnable apply = () -> {
            keyword = name.getText().toString();
            filterDept = dept.getSelectedItemPosition();
            filterSex = sex.getSelectedItemPosition();
            refreshPeople(result);
        };
        search.setOnClickListener(v -> { hideKeyboard(); apply.run(); });
        name.setOnEditorActionListener((v, action, e) -> search.performClick());
        AdapterView.OnItemSelectedListener change = new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> p) {}
            @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) {
                if (filterDept != dept.getSelectedItemPosition() || filterSex != sex.getSelectedItemPosition())
                    apply.run();
            }
        };
        dept.setOnItemSelectedListener(change);
        sex.setOnItemSelectedListener(change);
        apply.run();
    }

    private void refreshPeople(LinearLayout result) {
        result.removeAllViews();
        List<Person> list = db.search(keyword, filterDept == 0 ? "" : DEPTS[filterDept-1],
                filterSex == 0 ? "" : SEX[filterSex-1]);
        LinearLayout head = box(result, true, 14);
        stretch(text(head, "查询结果  ·  " + list.size() + " 人", 16, INK, true, 0));
        TextView reset = text(head, "重置筛选", 14, BLUE, false, 0);
        reset.setGravity(Gravity.CENTER);
        reset.setMinHeight(dp(46));
        click(reset, 0, 10, () -> {
            keyword = "";
            filterDept = filterSex = 0;
            showTab(0);
        });
        if (list.isEmpty()) {
            empty(result, "未找到匹配人员", "请更改姓名、部门或性别后重试。");
            return;
        }
        LinearLayout section = group(result, 6);
        Motion.enter(section, 0, 9);
        for (Person p : list) {
            if (section.getChildCount() > 0) divider(section);
            LinearLayout item = box(section, false, 0);
            item.setPadding(0, dp(12), 0, dp(12));
            personRow(item, p, true);
            click(item, 0, 14, () -> inspect(p, null));
        }
    }

    private void personRow(LinearLayout parent, Person p, boolean arrow) {
        LinearLayout line = box(parent, true, 0);
        TextView avatar = text(line, p.name().substring(0, p.name().offsetByCodePoints(0, 1)),
                18, Color.WHITE, true, 0);
        avatar.setGravity(Gravity.CENTER);
        int[] palette = {0xff2e69dc, 0xff7253cf, 0xff1c8582, 0xffb55b33};
        int tone = palette[(int)(p.id() % palette.length)];
        GradientDrawable portrait = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{tone + 0x00201a11, tone});
        portrait.setShape(GradientDrawable.OVAL);
        avatar.setBackground(portrait);
        avatar.getLayoutParams().width = dp(44);
        avatar.getLayoutParams().height = dp(44);
        LinearLayout info = stretch(box(line, false, 13));
        text(info, p.name(), 17, INK, true, 0);
        hint(info, p.username() + (arrow ? "  ·  " + p.dept() : ""), 4);
        if (!arrow && detail) hint(info, p.dept() + "  ·  " + p.sex() + "  ·  " + p.edu(), 4);
        if (p.role().equals(FIN)) chip(line, "财务", 4);
        if (arrow) icon(line, R.drawable.ic_arrow, 20, MUTED, 6);
    }

    private void inspect(Person p, Exit request) {
        clear(true);
        personRow(card(body, 8), p, false);
        if (request != null) {
            LinearLayout section = card(body, 12);
            requestInfo(section, request);
            if (finance) {
                hint(section, "请核对下方工资明细后作出决定。", 10);
                LinearLayout buttons = box(section, true, 16);
                stretch(button(buttons, "驳回", TINT, 0, () -> review(p, false)));
                stretch(button(buttons, "批准离职", PRIMARY, 10, () -> review(p, true)));
            } else {
                button(section, "删除离职员工", RED, 16, () -> confirm("确认删除 " + p.name() + "？",
                        "该员工的账户、工资和申请将一并删除，无法恢复。", "确认删除", () -> {
                            db.remove(p.id());
                            showTab(2);
                            notice("已删除该员工");
                        }));
            }
        }
        salaries(p);
    }

    private void payForm() {
        YearMonth next = YearMonth.now().plusMonths(1);
        heading("薪资录入", "只可录入下月工资，本人的工资由其他财务录入。");
        LinearLayout form = card(body, 16);
        text(form, "工资月份", 14, MUTED, false, 0);
        text(form, next.format(MONTH), 24, BLUE, true, 6);
        hint(form, "选择员工", 20);
        Person[] targets = db.targets().toArray(new Person[0]);
        if (targets.length == 0) {
            empty(body, "暂无可选员工", "请管理员先创建其他账户。");
            return;
        }
        Spinner picker = picker(form, "选择员工", targets);
        hint(form, "工资金额（元）", 16);
        EditText amount = field(form, "金额", "0.00", InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL, 11);
        TextView message = hint(form, "", 9);
        picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> p) {}
            @Override public void onItemSelected(AdapterView<?> p, View v, int position, long id) {
                List<Pay> list = db.history(targets[position].id());
                boolean exists = !list.isEmpty() && list.get(0).month().equals(next);
                amount.setText(exists ? BigDecimal.valueOf(list.get(0).cents(), 2).toPlainString() : "");
                message.setText(exists ? "下月工资已录入，再次保存将更新金额。" : "最多保留两位小数。");
                message.setTextColor(MUTED);
            }
        });
        button(form, "保存薪资", PRIMARY, 22, () -> {
            hideKeyboard();
            Person p = (Person) picker.getSelectedItem();
            String input = amount.getText().toString();
            try {
                String summary = p.name() + "  ·  " + next.format(MONTH) + "\n¥ " + money(parseCents(input));
                confirm("确认保存薪资", summary, "确认保存", () -> {
                    db.savePay(p.id(), next, input);
                    message.setText("已保存  ·  " + p.name() + "  ¥ " + money(parseCents(input)));
                    message.setTextColor(SUCCESS);
                    Motion.enter(message, 0, 6);
                });
            } catch (Rule e) {
                message.setText(e.getMessage());
                message.setTextColor(RED);
            }
        });
    }

    private void requestInfo(LinearLayout p, Exit item) {
        LinearLayout line = box(p, true, 0);
        stretch(text(line, "离职申请", 17, INK, true, 0));
        chip(line, item.state(), 8);
        hint(p, "提交于 " + item.requested(), 10);
        if (!item.reason().isEmpty()) text(p, item.reason(), 15, INK, false, 10);
        if (item.reviewed() != null) hint(p, "审核于 " + item.reviewed(), 10);
        if (DENY.equals(item.state())) text(p, DENIAL, 15, RED, true, 12);
        if (PASS.equals(item.state())) hint(p, "财务已批准，等待管理员办理删除。", 10);
    }

    private void departures() {
        List<Exit> requests = db.requests();
        if (employee) {
            heading(tabs[2], "提交后由财务核对账单，批准后由管理员办理离职。");
            if (!requests.isEmpty()) {
                Exit item = requests.get(0);
                requestInfo(card(body, 16), item);
                if (!DENY.equals(item.state())) return;
            }
            LinearLayout form = card(body, 16);
            hint(form, "离职原因（选填，最多 200 字）", 0);
            EditText reason = field(form, "原因", "请输入离职原因", TEXT, 200);
            reason.setSingleLine(false);
            reason.setMinLines(3);
            reason.setGravity(Gravity.START | Gravity.TOP);
            reason.setPadding(dp(12), dp(12), dp(12), dp(12));
            reason.getLayoutParams().height = dp(108);
            button(form, requests.isEmpty() ? "提交申请" : "重新申请", PRIMARY, 16, () -> {
                hideKeyboard();
                confirm("提交离职申请", "财务人员将收到你的申请并核对薪资。", "确认提交", () -> {
                    db.submit(reason.getText().toString());
                    showTab(2);
                });
            });
            return;
        }
        heading(tabs[2], finance ? "选择申请人，核对工资明细后批准或驳回。" : "只显示已获财务批准的普通员工。");
        if (requests.isEmpty()) {
            empty(body, finance ? "暂无待审核申请" : "暂无待处理员工",
                    finance ? "员工提交离职申请后会显示在这里。" : "财务批准后会显示在这里。");
        }
        for (Exit item : requests) {
            LinearLayout section = card(body, 14);
            personRow(section, item.person(), true);
            hint(section, item.state() + "  ·  " + item.requested(), 12);
            click(section, PANEL, 20, () -> inspect(item.person(), item));
        }
    }

    private void review(Person p, boolean approved) {
        confirm(approved ? "批准离职" : "驳回申请", approved ?
                "确认 " + p.name() + " 的财务账单已核对无误？" : "将通知 " + p.name() + "“" + DENIAL + "”。",
                approved ? "确认批准" : "确认驳回", () -> {
                    db.review(p.id(), approved);
                    showTab(2);
                    notice(approved ? "已批准，等待管理员处理" : "已将驳回原因通知员工");
                });
    }
}
