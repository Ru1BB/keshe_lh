// PayrollDbTest.java  通过独立的应用内 SQLite 库测试权限、金额、持久化及离职流程。
package cn.edu.salarybook;

import static cn.edu.salarybook.PayrollDb.*;
import static org.junit.Assert.*;

import android.content.Context;
import android.database.DatabaseUtils;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.time.YearMonth;

public class PayrollDbTest {
    private static void barred(Runnable action) {
        try {
            action.run();
            fail("预期操作被拒绝");
        } catch (Rule expected) {
            assertFalse(expected.getMessage().isEmpty());
        }
    }

    @Test public void fullCycle() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String file = "test-salary-" + System.nanoTime() + ".db";
        try (PayrollDb db = new PayrollDb(ctx, file)) {
            YearMonth next = YearMonth.now().plusMonths(1);
            barred(() -> db.login("admin", "bad"));
            barred(() -> db.create(" ADMIN ", "新人", "1", "1", "男", "研发部", "本科", false));
            barred(() -> db.create("newbie", "新人", "a", "b", "男", "研发部", "本科", false));
            barred(() -> db.create("newbie", "新人", "a", "a", "男", "财务部", "本科", true));
            barred(() -> db.create("newbie", " ", "a", "a", "男", "研发部", "本科", false));
            barred(() -> db.login("陈晨", "123456"));
            for (String bad : new String[]{"", "中文", "x宁", "a2", "a_b", "h i", "abcdefghijklmnopqrstuvwxy"})
                barred(() -> db.create(bad, "新人", "a", "a", "女", "运营部", "硕士", false));
            barred(() -> db.create("ALiCe", "新人", "a", "a", "女", "运营部", "硕士", false));
            barred(() -> db.create("newbie", "陈晨", "a", "a", "女", "运营部", "硕士", false));
            long id = db.create(" Emma ", " 夏宁 ", "测试abc", "测试abc", "女", "运营部", "硕士", false);
            assertEquals(EMP, db.login("emma", "测试abc").role());
            assertEquals("夏宁", db.session().name());
            assertEquals("Emma", db.session().username());
            assertTrue(db.history(id).isEmpty());
            barred(() -> db.search("", "", ""));
            barred(() -> db.savePay(id, next, "80"));
            barred(() -> db.review(id, true));
            db.submit("异地发展");
            barred(() -> db.submit("重复"));
            long chen = db.login("alice", "123456").id();
            assertEquals(6, db.history(chen).size());
            assertEquals(888500, db.history(chen).get(0).cents());
            assertTrue(db.requests().isEmpty());
            barred(() -> db.history(id));
            db.login("admin", "admin");
            assertEquals(1, db.search("EMMA", "运营部", "女").size());
            assertEquals(1, db.search("夏", "运营部", "女").size());
            assertTrue(db.search("%", "", "").isEmpty());
            assertTrue(db.search("夏", "", "男").isEmpty());
            assertTrue(db.search("", "财务部", "").isEmpty());
            barred(() -> db.remove(id));
            barred(() -> db.review(id, true));
            barred(() -> db.savePay(id, next, "100"));
            barred(() -> db.create("新财务", "张一", "a", "a", "男", "财务部", "本科", true));
            db.create("oliver", "新财务", "abc", "abc", "男", "研发部", "本科", true);
            assertEquals("财务部", db.login("oliver", "abc").dept());
            long lin = db.login("lily", "123456").id();
            assertEquals(6, db.history(lin).size());
            for (Person p : db.targets()) assertNotEquals(lin, p.id());
            assertEquals(1, db.requests().size());
            barred(() -> db.savePay(lin, next, "5000"));
            barred(() -> db.savePay(id, next.minusMonths(1), "5000"));
            barred(() -> db.savePay(id, next.plusMonths(1), "5000"));
            barred(() -> db.savePay(id, next.minusMonths(2), "5000"));
            barred(() -> db.submit(""));
            db.savePay(id, next, "8060.10");
            db.savePay(id, next, "8060.29");
            assertEquals(1, db.history(id).size());
            assertEquals(806029, db.history(id).get(0).cents());
            db.review(id, false);
            barred(() -> db.review(id, true));
            db.login("admin", "admin");
            barred(() -> db.remove(id));
            db.login("emma", "测试abc");
            assertEquals(DENY, db.requests().get(0).state());
            db.submit("重新核对");
            long zhou = db.login("jack", "123456").id();
            db.savePay(lin, next, "9000.5");
            db.review(id, true);
            barred(() -> db.remove(id));
            db.login("lily", "123456");
            assertEquals(900050, db.history(lin).get(0).cents());
            db.savePay(zhou, next, "9750");
            db.logout();
            barred(() -> db.history(id));
        }
        try (PayrollDb db = new PayrollDb(ctx, file)) {
            db.login("admin", "admin");
            long id = db.requests().get(0).person().id();
            assertEquals(806029, db.history(id).get(0).cents());
            db.remove(id);
            assertTrue(db.requests().isEmpty());
            assertTrue(db.search("夏宁", "", "").isEmpty());
            assertEquals(0, DatabaseUtils.queryNumEntries(db.getReadableDatabase(),
                    "payroll", "staff_id=?", new String[]{Long.toString(id)}));
            barred(() -> db.login("emma", "测试abc"));
        } finally {
            ctx.deleteDatabase(file);
        }
    }

    @Test public void migrateV1() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String file = "v1-salary-" + System.nanoTime() + ".db";
        try (var legacy = ctx.openOrCreateDatabase(file, 0, null)) {
            legacy.execSQL("CREATE TABLE staff (_id INTEGER PRIMARY KEY, name TEXT, password TEXT, " +
                    "role TEXT, Sex TEXT, Department TEXT, Education TEXT, Salary FLOAT)");
            legacy.execSQL("CREATE VIEW users AS SELECT _id,name,password,role FROM staff");
            legacy.execSQL("CREATE TABLE payroll (staff_id INTEGER, month TEXT, cents INTEGER)");
            legacy.execSQL("INSERT INTO payroll VALUES(4,'2025-01',800050)");
            legacy.execSQL("CREATE TABLE resignations(staff_id INTEGER,state TEXT, reason TEXT," +
                    "requested_at TEXT,reviewed_at TEXT)");
            legacy.execSQL("INSERT INTO resignations VALUES(4,'待审核','核对','2025-02-01',NULL)");
            String[] names = {"admin", "林晓", "周远", "陈晨", "顾言", "赵悦", "晓月", "Alice", "MEMBERA", "Ryan"};
            String hash = "OvBgYU5pVWWhokK/nWvLqQ==.MdcDX56AI35BRkyXFrXfUUC1EEQXX8jT8EJ6ZQY2s1A=";
            for (int i = 0; i < names.length; i++)
                legacy.execSQL("INSERT INTO staff VALUES(?,?,?,?,'女','研发部','本科',8000.50)",
                        new Object[]{i+1,names[i],hash,i==0 ? ADMIN : i<3 ? FIN : EMP});
            legacy.setVersion(1);
        }
        try (PayrollDb db = new PayrollDb(ctx, file)) {
            assertEquals(4, db.login("ALICE", "123456").id());
            assertEquals(800050, db.history(4).get(0).cents());
            assertEquals(OPEN, db.requests().get(0).state());
            String[] usernames = {"admin","lily","jack","alice","ben","zoe","memberb","memberc","MEMBERA","Ryan"};
            try (var c = db.getReadableDatabase().rawQuery("SELECT username FROM users ORDER BY _id", null)) {
                for (String u : usernames) {
                    assertTrue(c.moveToNext());
                    assertEquals(u, c.getString(0));
                }
                assertFalse(c.moveToNext());
            }
        } finally {
            ctx.deleteDatabase(file);
        }
    }

    @Test public void decimalBoundaries() {
        for (String bad : new String[]{"", "-1", "1.009", "NaN", "9e2", "100000000", "12."})
            barred(() -> parseCents(bad));
        assertEquals(0, parseCents("0"));
        assertEquals(1, parseCents("0.01"));
        assertEquals(9999999999L, parseCents("99999999.99"));
    }
}
