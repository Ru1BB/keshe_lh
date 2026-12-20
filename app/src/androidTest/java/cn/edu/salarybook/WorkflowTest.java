// WorkflowTest.java  在独立测试库上实际操作表单、导航和确认框，可选保存模拟器截图。
package cn.edu.salarybook;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public class WorkflowTest {
    private final Instrumentation test = InstrumentationRegistry.getInstrumentation();
    private final Context ctx = test.getTargetContext();
    private final boolean capture = "true".equals(InstrumentationRegistry.getArguments().getString("capture"));
    private Activity current;

    private View locate(View root, String name) {
        if (name.equals(root.getContentDescription()) || name.equals(root.getTag())
                || (root instanceof TextView && name.contentEquals(((TextView) root).getText()))) {
            return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) root;
            for (int i = 0; i < parent.getChildCount(); i++) {
                View result = locate(parent.getChildAt(i), name);
                if (result != null) return result;
            }
        }
        return null;
    }

    private void await(String marker) {
        long end = SystemClock.elapsedRealtime() + 180_000;
        while (SystemClock.elapsedRealtime() < end) {
            AtomicReference<Activity> found = new AtomicReference<>();
            test.runOnMainSync(() -> {
                Collection<Activity> all = ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED);
                for (Activity a : all) {
                    if (locate(a.getWindow().getDecorView(), marker) != null) found.set(a);
                }
            });
            if ((current = found.get()) != null) {
                test.waitForIdleSync();
                return;
            }
            SystemClock.sleep(250);
        }
        fail("未看到 " + marker);
    }

    private void tap(String label) {
        await(label);
        test.runOnMainSync(() -> {
            View view = locate(current.getWindow().getDecorView(), label);
            while (view != null && !view.isClickable()) view = (View) view.getParent();
            assertNotNull(label, view);
            view.performClick();
        });
        test.waitForIdleSync();
    }

    private void type(String tag, String value) {
        test.runOnMainSync(() -> ((EditText) current.findViewById(R.id.root)
                .findViewWithTag(tag)).setText(value));
    }

    private void select(String tag, String value) {
        test.runOnMainSync(() -> {
            Spinner field = current.findViewById(R.id.root).findViewWithTag(tag);
            for (int i = 0; i < field.getCount(); i++) {
                if (field.getItemAtPosition(i).toString().startsWith(value)) {
                    field.setSelection(i);
                    return;
                }
            }
            fail("未找到下拉项 " + value);
        });
        test.waitForIdleSync();
        SystemClock.sleep(350);
    }

    private void accept(String label) {
        for (int i = 0; i < 180; i++) {
            AccessibilityNodeInfo root = test.getUiAutomation().getRootInActiveWindow();
            if (root != null) {
                for (AccessibilityNodeInfo v : root.findAccessibilityNodeInfosByText(label)) {
                    if (label.contentEquals(v.getText()) && "android.widget.Button".equals(v.getClassName())
                            && v.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        SystemClock.sleep(600);
                        test.waitForIdleSync();
                        return;
                    }
                }
            }
            SystemClock.sleep(350);
        }
        fail("未找到确认按钮 " + label);
    }

    private void shot(String file) throws Exception {
        android.util.Log.i("Workflow", file);
        if (!capture) return;
        test.waitForIdleSync();
        SystemClock.sleep(2100);
        Bitmap image = test.getUiAutomation().takeScreenshot();
        assertNotNull(image);
        try (FileOutputStream out = new FileOutputStream(new File(ctx.getCacheDir(), file + ".png"))) {
            image.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        image.recycle();
    }

    private void login(String name, String pwd, String marker) {
        await("账号登录");
        test.runOnMainSync(() -> {
            ((EditText) current.findViewById(R.id.username)).setText(name);
            ((EditText) current.findViewById(R.id.password)).setText(pwd);
        });
        tap("登录");
        await(marker);
    }

    private void logout() {
        tap("退出");
        accept("退出");
        await("账号登录");
    }

    private void fill(String username, String name, String password) {
        type("英文账号", username);
        type("姓名", name);
        type("密码", password);
        type("确认密码", password);
    }

    @Test public void walkthrough() throws Exception {
        String file = "walk-" + System.nanoTime() + ".db";
        Field instance = PayrollDb.class.getDeclaredField("instance");
        instance.setAccessible(true);
        Object original = instance.get(null);
        try (PayrollDb db = new PayrollDb(ctx, file)) {
            instance.set(null, db);
            test.startActivitySync(new Intent(ctx, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            await("账号登录");
            tap("选择演示账户  ›");
            shot("01a-demo");
            test.getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
            SystemClock.sleep(1100);
            shot("01-login");
            tap("新员工注册");
            select("部门", "运营部");
            select("学历", "硕士");
            fill("emma", "夏宁", "123456");
            shot("02-form");
            type("英文账号", "中文");
            tap("注册");
            await("账号只能包含 1–24 个英文字母");
            fill("emma", "夏宁", "123456");
            tap("注册");
            await("账号登录");
            await("emma");
            shot("02b-account");
            login("emma", "123456", "暂无薪资记录");
            shot("03-empty");
            tap("个人资料");
            await("夏宁");
            shot("04-profile");
            tap("离职申请");
            type("原因", "异地发展，请核对工资。");
            tap("提交申请");
            accept("确认提交");
            await("待审核");
            shot("05-request");
            logout();

            login("alice", "123456", "月度明细");
            await("8,885.00");
            shot("06-history");
            tap("8,605.00");
            await("¥ 8,605.00");
            shot("06b-trend");
            tap("个人资料");
            await("alice");
            tap("我的薪资");
            await("¥ 8,605.00");
            tap("8,885.00");
            await("¥ 8,885.00");
            logout();

            login("lily", "123456", "人员查询");
            tap("离职审核");
            tap("夏宁");
            shot("07-review");
            tap("驳回");
            accept("确认驳回");
            await("暂无待审核申请");
            logout();

            login("emma", "123456", "我的薪资");
            tap("离职申请");
            await(PayrollDb.DENIAL);
            shot("08-refused");
            type("原因", "账单已核对，请复核。");
            tap("重新申请");
            accept("确认提交");
            await("待审核");
            logout();

            login("jack", "123456", "人员查询");
            tap("薪资录入");
            select("选择员工", "夏宁");
            type("金额", "8060.29");
            shot("09-pay");
            tap("保存薪资");
            accept("确认保存");
            await("已保存  ·  夏宁  ¥ 8,060.29");
            shot("10-saved");
            tap("离职审核");
            tap("夏宁");
            await("8,060.29");
            shot("11-approve");
            tap("批准离职");
            accept("确认批准");
            await("暂无待审核申请");
            logout();

            login("admin", "admin", "员工查询");
            type("搜索", "夏");
            select("部门筛选", "运营部");
            select("性别筛选", "女");
            tap("查询");
            await("查询结果  ·  1 人");
            shot("12-query");
            tap("新增财务");
            fill("oliver", "许安", "123456");
            shot("13-finance");
            tap("创建账户");
            accept("知道了");
            shot("13b-created");
            tap("离职处理");
            tap("夏宁");
            shot("14-delete");
            tap("删除离职员工");
            accept("确认删除");
            await("暂无待处理员工");
            shot("15-done");
            assertTrue(db.search("夏宁", "", "").isEmpty());
            logout();
            test.runOnMainSync(() -> current.finish());
        } finally {
            instance.set(null, original);
            ctx.deleteDatabase(file);
        }
    }
}
