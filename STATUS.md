# Current Status

## 交接快照（2026-12-12 · 分支 `feat/ui-polish`）

- 分支：`feat/ui-polish`（基线 `48a25e9`、STATUS 精简 `daa8133`）；最新系统级精修已随本次提交进入分支，未 push。
- 验证：`compileDebugKotlin` / `assembleDebug`（D8）通过；`testDebugUnitTest` **169 tests / 0 failures**；`assembleRelease`（R8）通过，APK `2026-12-12 23:43`。
- **尚未真机验收**：`adb devices` 无设备，APK 未安装到 PMW110。
- 局域网：`http://10.33.3.248:8080/hlutnrn3qi/`；APK SHA-256 `A599FAED4603C74C226F1CD29991067EBAC9EFC7DC582DD866996F6AE5235D0E`。

## 已落地

- **CadenceMotion**：统一 `response + damping` 物理 Token；`SNAPPY / SMOOTH / ELEGANT` 为 `0.76 / 1.00 / 1.24`，默认 `SMOOTH = ContainerEnter .44s / .95、ContainerExit .38s / .97`；初速度 `1.95 / 1.65 / 1.15`，关闭阈 `0.002`。
- **共享容器变换**：几何比例映射、源/目标无重叠 Fade-Through、PD 合成 alpha `>= 0.99`、普通返回/预测性返回景深锚点、详情底栏曲线、液态非对称圆角、深色单层 Rim、浅色四层弥散阴影均已接入。
- **景深与按压**：模糊上限 `26dp`、缩放 `1.0 → 0.93`、浅色遮罩 `.13`；收起曲线端 `.028 → .94, ^.85`；低色差源收起 Fade-Through `目标 .90→.34 / 源 .42→.14`，高反差源保持 `.90→.44 / .32→.12`；底栏浅色轻跟随 / 深色强退让；`motionPressScale(0.965f, response .14s, damping .88)` 全部挂在 `motionAnchor` 内层。
- **零命中重构**：移除保活外层 `fillMaxSize()`，使用 loose 约束 + `Constraints.fixed(maxW,maxH)` 测量内层；`layout(0,0)` 不再产生 `(+W/2,+H/2)` 首帧瞬移。
- **已迁移场景**：今日 `+` / 空态胶囊、课程卡 ↔ 详情、设置行 ↔ 二级页、共享 BottomSheet、跨周折跃、`0↔2` 切页、作息页 Opaque Push、底栏/分段/开关/按压。
- **UI**：主 CTA 48dp、次级 44dp、今日/周视图排版、深色对比度、小组件与吸顶渐隐等既有收口保留。

## 待办

1. **PMW110 真机验收（优先）**：浅/深四主题 + 四档速度 + 系统「移除动画」；重点 0.2x 复核容器首尾帧、预测性返回、底栏/景深、今日/课程/设置链路；静置 `gfxinfo` 均值 `<= 8.3ms`、Janky `<= 10%`。
2. 真机通过后 `assembleRelease` 覆盖安装 PMW110，并追加验收结论。
3. 每轮构建通过后按 `AGENTS.md` 2.4 刷新局域网分享并回报下载页/直链/SHA-256。

## 锁定决策

- 纯本地离线优先：不声明 `INTERNET`，禁止网络请求、埋点、广告与厂商推送 SDK。
- Room v3（6 表）不可扁平化；调休只写 `schedule_swaps`，冲突判定过滤已结束/非本周课程。
- 流体云：`POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`；链式单闹钟用 `setExact`，禁止 `setAlarmClock`。
- 底部 Tab 使用墨黑/反色胶囊；三段式 Z 轴容器与 `settledPage` 手势隔离不可破坏。
- 日常构建保留 Gradle daemon + configuration cache；`--no-daemon` 仅用于 CI/冷启动复现。

## 验证命令

```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

## 交接红线

- 先读 `AGENTS.md` 全文；不改数据库 Schema / Preference Key / 路由参数。
- 未经用户确认不 push、不重置分支历史、不更换签名配置。
- 仓库不写临时脚本 / 截图 / 交接草稿。
- 用户固定要求：每轮构建通过后自动刷新局域网分享。

## 简史

- **2026-12-09**：流体云最小前台服务验收；零常驻 Alarm 路线标记 NO-GO。
- **2026-12-10**：今日 B/C 双版式、课程详情改版、底栏 C、2×2 小组件、DB v3。
- **2026-12-11**：CTA/顶栏/底栏统一；周视图折跃与白屏收口；容器变换、Shared Axis、BottomSheet、微观残影收口。
- **2026-12-12**：`CadenceMotion` 全站收口；容器交接、景深、底栏退让与零命中布局修复；提交 `48a25e9`。
