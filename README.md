# 薪册 · Android 员工薪金管理软件

理学院 23 级《智能信息系统应用综合课程设计》。使用 Java、Android 原生界面和 SQLite。适合在一台手机或一台模拟器上切换角色进行验收。所有演示数据均为虚构数据。

## 第一次运行

### 已有 VS Code 和 Android SDK

1.1.1 版使用 JDK 17、Gradle 8.7、Android Gradle Plugin 8.5.2、Android SDK Platform 34 和 Build-Tools 34.0.0。编译与目标 API 均为 34，手机最低支持 Android 8.0（API 26）。用现有 VS Code 和 ADB 就能开发和演示，无需另装 Android Studio、模拟器或数据库服务。

1. 解压项目或克隆仓库，用 VS Code 打开包含 `settings.gradle` 和 `gradlew.bat` 的目录。Windows 可使用 `D:\Course\SalaryBook`。如果通过 Git 更新，请在自己的仓库目录执行 `git pull --ff-only`，先保留好本地修改。
2. 在 VS Code 的终端执行 `gradle --version`，确认显示 Gradle 8.7 和 JVM 17。若版本不对，检查 `JAVA_HOME` 是否指向 JDK 17 的根目录。确认 `ANDROID_HOME` 指向包含 `platforms/android-34`、`build-tools/34.0.0` 和 `platform-tools` 的 SDK 根目录。若未设置该变量，可在项目根目录的 `local.properties` 中写一行 `sdk.dir=D:/Android/Sdk`，路径换成实际位置。此文件仅供本机使用。
3. 连接一台已开启 USB 调试的安卓手机并确认授权，或启动已有模拟器。运行 `adb devices`，设备右侧应显示 `device`。如果找不到命令，请将 SDK 的 `platform-tools` 目录加入 PATH 并重启 VS Code。
4. 打开 **终端 → 运行任务 → 薪册 · 构建并运行**，自动编译、覆盖安装并打开登录页。也可以按 **Ctrl+Shift+B** 只构建 APK。任务使用 PATH 中的 `gradle` 和 `adb`，以下命令可在终端逐行执行。

```sh
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n cn.edu.salarybook/.LoginActivity
```

本机已有 Gradle 8.7 时，直接使用 `gradle` 可复用本机安装。首次构建仍需联网获取缺少的 Android 插件和依赖。若只有 Gradle Wrapper，Windows PowerShell 可将第一行换成 `.\gradlew.bat assembleDebug`，macOS 或 Linux 可用 `./gradlew assembleDebug`。Wrapper 固定为 8.7，在其缓存为空时会下载一份同版本的发行包。如果只想生成 APK，只执行第一行即可。

### 在手机上直接演示

下载交付包里的 `SalaryBook.apk`，在 Android 8.0 或更高版本的设备上打开并安装。进入“选择演示账户”，选择普通员工 `alice`，再点“登录”。右上角“退出”可切换角色。数据保存在本机，请在同一台设备验收。

已安装此前提供的 1.1 版时，可以直接覆盖安装同签名的 1.1.1 版。自行编译的 APK 会使用本机的调试密钥，签名可能与交付包不同。若安装提示 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`，请改用原签名的 APK 或另一台测试设备。卸载或清除数据会删除本机账户和工资记录。

## 磁盘空间

已有 SDK 和 Gradle 时，建议电脑额外预留 **1–2 GB** 用于编译和依赖缓存。只安装成品时，手机预留 10 MB 即可进行小规模演示。

本次在 Linux 的独立 SDK 目录使用 JDK 17 和 Gradle 8.7 验证。调试 APK 为 78,456 字节（约 76.6 KiB）。构建应用和测试包并执行 Lint 后，`app/build` 约 16 MiB，Gradle 依赖及相关缓存约 443 MiB。另行验证 Wrapper 时，Gradle 8.7 发行包解压后约 143 MiB。SDK 平台、Build-Tools 和 Platform-Tools 合计约 311 MiB。已有的工具无须重复安装，实际增量由本机缓存决定。

## 演示账户

| 身份 | 英文账号 | 密码 | 姓名 | 主要操作 |
| --- | --- | --- | --- | --- |
| 普通员工 | `alice` | `123456` | 陈晨 | 查看本人资料、六个月工资和离职状态 |
| 财务人员 | `lily` | `123456` | 林晓 | 查账、给员工或 jack 录入下月工资、审核离职 |
| 财务人员 | `jack` | `123456` | 周远 | 给 lily 等人员录入工资、审核离职 |
| 管理员 | `admin` | `admin` | admin | 查询普通员工、新增财务、处理获批离职 |

另外两名普通员工为顾言（`ben`）和赵悦（`zoe`），初始密码均为 `123456`。登录时仅输入英文账号和密码。普通员工可以自助注册，管理员可以创建财务人员。英文账号要求 1–24 个英文字母，不区分大小写。姓名可填中文。两者分别查重。人员检索支持姓名或英文账号，部门和性别可同时筛选。

### 从 1.0 升级到 1.1 或更高版本

安装过上次提供的 APK 时，直接覆盖安装同签名的新版。第一次访问数据库时，程序会保留原有人员、密码、工资和审核记录。演示账号改用上表中的英文名。旧版自建账户若原名是符合规则且不与预置账号冲突的英文名，会保留该名称作为登录账号。其他自建账户会依次分配 `membera`、`memberb` 等未使用的账号。可用财务账户登录，在“人员查询”中按原姓名查找，姓名下方会显示新账号。请勿先卸载旧版或清空数据。

### 界面与动效

登录时可点击眼睛图标切换密码显示状态。“我的薪资”默认展示最新记录，点选最近六条明细之一或在曲线上左右滑动，可同步查看月份、金额和环比。上月无记录或金额为零时省略环比。折线按实际月份间距绘制。在同一次登录中切换底部标签后，返回工资页会保留刚选中的月份。应用跟随系统浅色和深色模式。系统关闭动画时，应用直接显示最终状态。

## 验收顺序

1. **注册和登录**　用英文账号 `emma` 注册，姓名填“夏宁”，选女、运营部、硕士，密码和确认密码均填 `123456`。先试一次不一致的密码再改正。注册成功后登录，核对个人资料。新员工没有虚构的历史工资。
2. **工资查询**　退出后用 `alice` 登录，查看最近六个月。月份由首次建库时的设备日期产生。新录入的下月金额会另标“预录”。
3. **交叉录入**　林晓用 `lily` 登录，从“薪资录入”下拉框选择周远，输入 `9750.50` 并确认。名单中没有林晓。再用 `jack` 登录，核对本人工资，给林晓或夏宁录入下月工资。只能更正下月金额，不能写本月、历史或其他未来月份。
4. **筛选和账户**　以管理员登录，按“夏”、运营部、女组合查询。点击结果查看明细。在“新增财务”设置英文账号 `oliver` 并填写未使用的姓名，退出后验证新财务可以登录。
5. **驳回和重提**　夏宁提交离职申请。林晓打开“离职审核”，查看账单并驳回。夏宁可看到“财务账单不合法，不予离职”，补充说明重新提交。
6. **批准和删除**　周远复核后批准。管理员进入“离职处理”，核对姓名和账单，确认删除夏宁。其工资和申请会级联删除，原密码不能再登录。只用新注册的测试账户演示这一操作。

## 工程说明

- `app/src/main/java/cn/edu/salarybook/` 包含登录、角色工作台、SQLite 数据访问、密码校验、导航动效及可交互的趋势图。
- `app/src/main/res/` 存放 XML 布局、主题、图标与数据库备份规则。
- `app/src/androidTest/` 提供数据库权限、金额边界、版本迁移和界面流程测试，使用独立测试库。
- 数据来自应用私有目录中的 `databases/salary.db`。首次注册或登录时由 SQLiteOpenHelper 自动创建。可使用 Android Studio 的 App Inspection → Database Inspector 在 API 26 以上支持的设备上检查调试数据库。
- `staff._id` 是人员主键，`staff.username` 是英文登录账号，`staff.name` 是姓名。`users` 是账户视图，`payroll(staff_id, month)` 为工资联合主键，`resignations.staff_id` 是申请表主键。明细按整数分保存，`staff.Salary` 同步最新月份的元值。SQLite 外键和业务方法共同限制操作。
- 本地版包含 7 项必做和 3 项离职进阶功能。任务书另列的 MySQL、Tomcat、HTTP 同步及在线聊天没有接入。演示账号和调试签名是公开的，仅适用于课程演示，请勿录入真实的员工薪资或个人密码。

### 命令行验证

在工程目录执行以下命令。第一行用于编译应用、测试包并运行 Lint，无需手机。第二行运行设备测试，需要一台已连接的测试设备。Gradle 可能重新安装或卸载应用，请勿使用保存重要数据的设备。

```sh
gradle assembleDebug assembleDebugAndroidTest lintDebug
gradle connectedDebugAndroidTest
```

## 整理提交材料

报告使用通用课程设计版式。请对照老师的正式模板核对排版，填写封面信息，并在本机重现操作。将源工程与最终电子版报告置于同一个压缩包，按任务书用本人的 **11 位学号_姓名.zip** 命名。无需把 SDK、模拟器、构建缓存、签名密钥或个人电脑上的 local.properties 放进压缩包。
