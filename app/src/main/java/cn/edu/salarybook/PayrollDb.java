// PayrollDb.java  定义工资库、账户权限和离职状态流转，供各界面共用。
package cn.edu.salarybook;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

final class PayrollDb extends SQLiteOpenHelper {
    static final String EMP = "普通员工", FIN = "财务人员", ADMIN = "管理员";
    static final String OPEN = "待审核", PASS = "已批准", DENY = "已驳回";
    static final String DENIAL = "财务账单不合法，不予离职";
    static final String[] SEX = {"女", "男"};
    static final String[] DEPTS = {"研发部", "市场部", "人事部", "运营部", "财务部"};
    static final String[] EDU = {"本科", "硕士", "博士", "大专", "高中及以下"};
    static final String[][] DEMOS = {
            {"alice", "123456", EMP}, {"lily", "123456", FIN},
            {"jack", "123456", FIN}, {"admin", "admin", ADMIN}
    };

    record Person(long id, String name, String role, String sex, String dept, String edu,
                  String username) {
        @Override public String toString() { return name + "  ·  " + dept; }
    }
    record Pay(YearMonth month, long cents) {}
    record Exit(Person person, String state, String reason, String requested, String reviewed) {}
    static final class Rule extends RuntimeException {
        Rule(String message) { super(message); }
    }

    private static PayrollDb instance;
    private Person signedIn;

    static synchronized PayrollDb get(Context context) {
        if (instance == null) instance = new PayrollDb(context, "salary.db");
        return instance;
    }

    // 测试用独立数据库，避免覆盖应用数据。
    PayrollDb(Context context, String filename) {
        super(context.getApplicationContext(), filename, null, 2);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    private static final String USERNAME = "username TEXT NOT NULL COLLATE NOCASE " +
            "CHECK(length(username) BETWEEN 1 AND 24 AND username NOT GLOB '*[^a-zA-Z]*')";

    private static void accountIndex(SQLiteDatabase db) {
        db.execSQL("CREATE UNIQUE INDEX staff_username ON staff(username)");
        db.execSQL("CREATE VIEW users AS SELECT _id,username,password,role FROM staff");
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE staff (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," + USERNAME + "," +
                "name TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(length(trim(name))>0)," +
                "password TEXT NOT NULL CHECK(length(password)>0)," +
                "role TEXT NOT NULL CHECK(role IN ('普通员工','财务人员','管理员'))," +
                "Sex TEXT NOT NULL, Department TEXT NOT NULL, Education TEXT NOT NULL," +
                "Salary FLOAT CHECK(Salary>=0))");
        accountIndex(db);
        db.execSQL("CREATE TABLE payroll (" +
                "staff_id INTEGER NOT NULL REFERENCES staff(_id) ON DELETE CASCADE," +
                "month TEXT NOT NULL CHECK(month GLOB '[0-9][0-9][0-9][0-9]-[0-1][0-9]' " +
                "AND substr(month,6,2) BETWEEN '01' AND '12')," +
                "cents INTEGER NOT NULL CHECK(cents BETWEEN 0 AND 9999999999)," +
                "entered_by INTEGER NOT NULL REFERENCES staff(_id) CHECK(entered_by<>staff_id)," +
                "PRIMARY KEY(staff_id,month))");
        db.execSQL("CREATE TABLE resignations (" +
                "staff_id INTEGER PRIMARY KEY REFERENCES staff(_id) ON DELETE CASCADE," +
                "state TEXT NOT NULL CHECK(state IN ('待审核','已批准','已驳回'))," +
                "reason TEXT NOT NULL, requested_at TEXT NOT NULL," +
                "reviewer_id INTEGER REFERENCES staff(_id), reviewed_at TEXT," +
                "CHECK((state='待审核' AND reviewer_id IS NULL AND reviewed_at IS NULL) OR " +
                "(state<>'待审核' AND reviewer_id IS NOT NULL AND reviewed_at IS NOT NULL)))");
        // Salary 是最新录入月份的元值。月度明细用整数分，避免浮点舍入误差。
        for (String action : new String[]{"INSERT", "UPDATE"}) {
            db.execSQL("CREATE TRIGGER sync_" + action + " AFTER " + action + " ON payroll " +
                    "BEGIN UPDATE staff SET Salary=(SELECT cents/100.0 FROM payroll " +
                    "WHERE staff_id=NEW.staff_id ORDER BY month DESC LIMIT 1) " +
                    "WHERE _id=NEW.staff_id; END");
        }
        seed(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion != 1 || newVersion != 2) throw new IllegalStateException("找不到数据库迁移方案");
        // 旧库以姓名登录。按原主键补齐英文账号，不改变工资、密码和审批记录。
        db.execSQL("DROP VIEW users");
        db.execSQL("ALTER TABLE staff ADD COLUMN " + USERNAME + " DEFAULT 'member'");
        String[] seeds = {"", "admin", "lily", "jack", "alice", "ben", "zoe"};
        Set<String> used = new HashSet<>(Arrays.asList(seeds));
        List<Long> pending = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT _id,name FROM staff ORDER BY _id", null)) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                if (id > 0 && id < seeds.length) {
                    assign(db, id, seeds[(int) id]);
                } else if (name.matches("[A-Za-z]{1,24}") && used.add(name.toLowerCase(Locale.ROOT))) {
                    assign(db, id, name);
                } else pending.add(id);
            }
        }
        int serial = 0;
        for (long id : pending) {
            String user;
            do {
                int n = ++serial;
                String suffix = "";
                while (n > 0) {
                    n--;
                    suffix = (char) ('a' + n % 26) + suffix;
                    n /= 26;
                }
                user = "member" + suffix;
            } while (!used.add(user));
            assign(db, id, user);
        }
        accountIndex(db);
    }

    private static void assign(SQLiteDatabase db, long id, String user) {
        db.execSQL("UPDATE staff SET username=? WHERE _id=?", new Object[]{user, id});
    }

    private long add(SQLiteDatabase db, String username, String name, String passwordHash,
                     String role, String sex, String dept, String edu) {
        ContentValues row = new ContentValues();
        row.put("username", username);
        row.put("name", name);
        row.put("password", passwordHash);
        row.put("role", role);
        row.put("Sex", sex);
        row.put("Department", dept);
        row.put("Education", edu);
        return db.insertOrThrow("staff", null, row);
    }

    // 演示账户已分别生成随机盐和派生值，首次建库无须在手机上重复计算。
    private void seed(SQLiteDatabase db) {
        add(db, "admin", "admin",
                "5ZM9wB8nY/ZoMn226RInmQ==.VTHK4JWwm9b0OYceYbe/v8qAtEETUcTX7cRG0nbezGE=",
                ADMIN, "", "", "");
        long lin = add(db, "lily", "林晓",
                "U5VSKxqo1D6bI/JBBaBUHg==.QBdGs61aQvCz7j4y6cekMiSNTy/Z6cm1dhGJcRzEqnM=",
                FIN, "女", "财务部", "本科");
        long zhou = add(db, "jack", "周远",
                "21WEI/eAIkzjmY7wEv6mQg==.eF2j6pzRCKv69f/NrTlTVBhZ3Tued7vHREuJVAE75FI=",
                FIN, "男", "财务部", "硕士");
        long chen = add(db, "alice", "陈晨",
                "OvBgYU5pVWWhokK/nWvLqQ==.MdcDX56AI35BRkyXFrXfUUC1EEQXX8jT8EJ6ZQY2s1A=",
                EMP, "女", "研发部", "本科");
        long gu = add(db, "ben", "顾言",
                "RAFycMMtZyS0heAnS6jDag==.tvMEXULw77yW8UpYZbgEgpbX6+d13Nyj7Fz7LMIyDpY=",
                EMP, "男", "市场部", "硕士");
        long zhao = add(db, "zoe", "赵悦",
                "0u/V9o24SkpjfUS8hOvXhw==.YPLnJHCwuFlZo4qrapefvJx4BalUzkYFpM/HyTKyJC0=",
                EMP, "女", "人事部", "本科");
        long[] ids = {chen, gu, zhao, lin, zhou};
        int[] base = {820000, 765000, 711000, 918000, 957000};
        int[] bonus = {0, 32050, 12000, 54000, 40500, 68500};
        YearMonth today = YearMonth.now();
        for (int i = 0; i < ids.length; i++) {
            for (int j = 0; j < 6; j++) {
                db.execSQL("INSERT INTO payroll VALUES(?,?,?,?)", new Object[]{
                        ids[i], today.minusMonths(5 - j).toString(), base[i] + bonus[j],
                        ids[i] == lin ? zhou : lin});
            }
        }
    }

    private static Person readPerson(Cursor c) {
        return new Person(c.getLong(0), c.getString(1), c.getString(2),
                c.getString(3), c.getString(4), c.getString(5), c.getString(6));
    }

    private static final String PERSON = "s._id,s.name,s.role,s.Sex,s.Department,s.Education,s.username";

    private Person find(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + PERSON + " FROM staff s WHERE s._id=?", args(id))) {
            if (!c.moveToFirst()) throw new Rule("该账户已不存在");
            return readPerson(c);
        }
    }

    private static String[] args(long id) { return new String[]{Long.toString(id)}; }

    private static void require(boolean ok, String error) {
        if (!ok) throw new Rule(error);
    }

    private Person authorize(String... roles) {
        require(signedIn != null && Arrays.asList(roles).contains(signedIn.role()), "无此操作权限");
        return signedIn;
    }

    synchronized Person session() { return signedIn; }
    synchronized void logout() { signedIn = null; }

    private static String checkedUsername(String input) {
        String value = input.trim();
        require(value.matches("[A-Za-z]{1,24}"), "账号只能包含 1–24 个英文字母");
        return value;
    }

    synchronized Person login(String username, String password) {
        signedIn = null;
        username = checkedUsername(username);
        require(!password.trim().isEmpty(), "请填写密码");
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,password FROM users WHERE username=?", new String[]{username})) {
            require(c.moveToFirst() && Passwords.matches(password, c.getString(1)), "账号或密码不正确");
            signedIn = find(c.getLong(0));
            return signedIn;
        }
    }

    synchronized long create(String username, String name, String password, String confirm,
                             String sex, String dept, String edu, boolean finance) {
        if (finance) authorize(ADMIN);
        else require(signedIn == null, "请退出后注册");
        require(password.equals(confirm), "两次输入的密码不一致");
        username = checkedUsername(username);
        name = name.trim();
        require(!name.isEmpty() && !password.trim().isEmpty(), "姓名和密码不能为空");
        require(name.length() <= 24 && password.length() <= 64, "姓名最多 24 字，密码最多 64 位");
        if (finance) dept = "财务部";
        require(Arrays.asList(SEX).contains(sex) && Arrays.asList(DEPTS).contains(dept)
                && Arrays.asList(EDU).contains(edu), "请选择有效的基本信息");
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT 1 FROM users WHERE username=?", new String[]{username})) {
            require(!c.moveToFirst(), "该英文账号已被使用");
        }
        try (Cursor c = db.rawQuery("SELECT 1 FROM staff WHERE name=?", new String[]{name})) {
            require(!c.moveToFirst(), "该姓名已被使用");
        }
        return add(db, username, name, Passwords.hash(password), finance ? FIN : EMP, sex, dept, edu);
    }

    synchronized List<Person> search(String name, String dept, String sex) {
        Person actor = authorize(ADMIN, FIN);
        String sql = "SELECT " + PERSON + " FROM staff s WHERE role<>? " +
                "AND (instr(lower(name),lower(?))>0 OR instr(lower(username),lower(?))>0) " +
                "AND (?='' OR Department=?) " +
                "AND (?='' OR Sex=?) " + (actor.role().equals(ADMIN) ? "AND role='普通员工' " : "") +
                "ORDER BY s._id";
        List<Person> people = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql,
                new String[]{ADMIN, name.trim(), name.trim(), dept, dept, sex, sex})) {
            while (c.moveToNext()) people.add(readPerson(c));
        }
        return people;
    }

    synchronized List<Person> targets() {
        long me = authorize(FIN).id();
        List<Person> people = search("", "", "");
        people.removeIf(person -> person.id() == me);
        return people;
    }

    synchronized List<Pay> history(long id) {
        Person actor = authorize(EMP, FIN, ADMIN);
        Person target = find(id);
        require(actor.id() == id || actor.role().equals(FIN) || (actor.role().equals(ADMIN)
                && target.role().equals(EMP)), "无权查看他人薪资");
        require(!target.role().equals(ADMIN), "管理员没有工资记录");
        List<Pay> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT month,cents FROM payroll WHERE staff_id=? ORDER BY month DESC", args(id))) {
            while (c.moveToNext()) result.add(new Pay(YearMonth.parse(c.getString(0)), c.getLong(1)));
        }
        return result;
    }

    static long parseCents(String amount) {
        require(amount.trim().matches("[0-9]{1,8}([.][0-9]{1,2})?"),
                "请输入非负金额，整数最多 8 位，小数最多 2 位");
        return new BigDecimal(amount.trim()).movePointRight(2).longValueExact();
    }

    synchronized void savePay(long id, YearMonth month, String amount) {
        long actor = authorize(FIN).id();
        require(actor != id, "不能录入自己的工资");
        require(!find(id).role().equals(ADMIN), "管理员没有工资记录");
        require(YearMonth.now().plusMonths(1).equals(month), "只能录入下个月的工资，请刷新后重试");
        long cents = parseCents(amount);
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO payroll VALUES(?,?,?,?)",
                new Object[]{id, month.toString(), cents, actor});
    }

    private static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA));
    }

    synchronized List<Exit> requests() {
        Person actor = authorize(EMP, FIN, ADMIN);
        String where = actor.role().equals(EMP) ? "WHERE s._id=?" :
                actor.role().equals(ADMIN) ? "WHERE state='已批准'" : "WHERE state='待审核'";
        String sql = "SELECT " + PERSON + ",r.state,r.reason,r.requested_at,r.reviewed_at " +
                "FROM resignations r JOIN staff s ON r.staff_id=s._id " + where +
                " ORDER BY r.requested_at,s._id";
        List<Exit> list = new ArrayList<>();
        String[] params = actor.role().equals(EMP) ? args(actor.id()) : null;
        try (Cursor c = getReadableDatabase().rawQuery(sql, params)) {
            while (c.moveToNext()) list.add(new Exit(readPerson(c), c.getString(7),
                    c.getString(8), c.getString(9), c.getString(10)));
        }
        return list;
    }

    synchronized void submit(String reason) {
        long id = authorize(EMP).id();
        List<Exit> list = requests();
        require(list.isEmpty() || list.get(0).state().equals(DENY), "已有申请，不能重复提交");
        require(reason.trim().length() <= 200, "原因最多 200 字");
        getWritableDatabase().execSQL(
                "INSERT OR REPLACE INTO resignations(staff_id,state,reason,requested_at) VALUES(?,?,?,?)",
                new Object[]{id, OPEN, reason.trim(), now()});
    }

    synchronized void review(long id, boolean approved) {
        long actor = authorize(FIN).id();
        ContentValues values = new ContentValues();
        values.put("state", approved ? PASS : DENY);
        values.put("reviewer_id", actor);
        values.put("reviewed_at", now());
        int count = getWritableDatabase().update("resignations", values,
                "staff_id=? AND state='待审核'", args(id));
        require(count == 1, "没有待审核的申请");
    }

    synchronized void remove(long id) {
        authorize(ADMIN);
        int count = getWritableDatabase().delete("staff",
                "_id=? AND role='普通员工' AND EXISTS (SELECT 1 FROM resignations r " +
                "WHERE r.staff_id=staff._id AND r.state='已批准')", args(id));
        require(count == 1, "只能删除财务已批准离职的普通员工");
    }
}
