# Current Status

## 交接快照（2026-12-15 · 分支 `feat/ui-polish` / `main`）

- 仓库：https://github.com/FloppyPuff/Cadence（Public，默认 `main`，SHA-1）；`main` 与 `feat/ui-polish` 同步，工作区干净，交接提交为 `git log` 最新一条。
- 关键提交：`48a25e9` 动效重构 → `c058384` 景深/按压精修 → `addb991` 卵石材质与方案 A Dock → `c4b6e35` AGENTS 分场景构建 → `f7e5a97` README + GPL-3.0 + OFL → `2c1e75e` 交接快照 → 本次合入 Antigravity 刷新与 2×2 小组件修复。
- 验证：`testDebugUnitTest` **29 个测试类 / 185 tests / 0 failures**；`compileDebugKotlin` / `assembleRelease`（R8）通过。
- APK：`2026-12-15 09:05`，9,638,441 bytes；局域网已刷新并回读校验。
- 局域网：`http://10.33.3.248:8080/hlutnrn3qi/`；APK SHA-256 `6A2B2F7A3879BA5B537298F3D584D108552867253939E815C38EB7C40D9E5DE9`。
- **尚未真机验收**：`adb devices` 无设备，APK 未安装到 PMW110；Debug / harness APK 已被 `clean` 删除，需要时重建。

## 已落地

- **CadenceMotion**：统一 `response + damping` 物理 Token；`SNAPPY / SMOOTH / ELEGANT` 为 `0.76 / 1.00 / 1.24`，默认 `SMOOTH = ContainerEnter .44s / .95、ContainerExit .38s / .97`；初速度 `1.95 / 1.65 / 1.15`，关闭阈 `0.002`。
- **共享容器变换**：几何比例映射、源/目标无重叠 Fade-Through、PD 合成 alpha `>= 0.99`、普通返回/预测性返回景深锚点、详情底栏曲线、液态非对称圆角、深色单层 Rim、浅色四层弥散阴影均已接入。
- **景深与按压**：模糊上限 `26dp`、缩放 `1.0 → 0.93`、浅色遮罩 `.13`；收起曲线端 `.028 → .94, ^.85`；低色差源收起 Fade-Through `目标 .90→.34 / 源 .42→.14`，高反差源保持 `.90→.44 / .32→.12`；底栏浅色轻跟随 / 深色强退让；`motionPressScale(0.965f, response .14s, damping .88)` 全部挂在 `motionAnchor` 内层。
- **零命中重构**：移除保活外层 `fillMaxSize()`，使用 loose 约束 + `Constraints.fixed(maxW,maxH)` 测量内层；`layout(0,0)` 不再产生 `(+W/2,+H/2)` 首帧瞬移。
- **已迁移场景**：今日 `+` / 空态胶囊、课程卡 ↔ 详情、设置行 ↔ 二级页、共享 BottomSheet、跨周折跃、`0↔2` 切页、作息页 Opaque Push、底栏/分段/开关/按压。
- **UI**：主 CTA 48dp、次级 44dp、今日/周视图排版、深色对比度、小组件与吸顶渐隐等既有收口保留。
- **顶光实体卵石材质（2026-12-13）**：新增 `Modifier.linenPebbleSurface(shape, tone)`，底色由 `card` / `tabBarSurfaceTop` / `cobalt` / `danger` / `invertedBg` 派生（三套主题零写死），描边统一 `0.75dp` 顶亮底隐纵向渐变；覆盖顶栏圆钮、聚合胶囊、次级/危险按钮、卡片操作按钮、分段轨道与滑块、悬浮返回胶囊。
- **课表顶栏聚合胶囊**：3 个 38dp 子槽位收进 `42dp` 单枚胶囊（内边距 `4×2dp`），仅中间 `+` 挂 `motionAnchor(cornerRadiusDp = 19f)`，`surfaceColor = linenPebbleAnchorColor(SECONDARY)`。
- **方案 A 悬浮 Dock**：`bottomNavHeight 54 → 60dp`，外层 `ELEVATED` 卵石胶囊 + 三层柔和投影；选中胶囊改为 Dock 底色抬升磨砂渐变（`White@10% → @3.5%`），选中字 `#F4F4F6`、未选中 `#8C8C92`；深色景深退让收敛为 `translationY 12dp × depth`、`alpha = (1 - depth × .55).coerceIn(.45f, 1f)`。
- **高反差主视觉**：`+ 添加课程` 改 `HIGH_CONTRAST` 卵石（深色由 `invertedBg` 派生近白 `#F0F0F3 → #E1E1E4`；浅色保持品牌实心 CTA 并补极轻顶亮渐变），日历今日高亮方块使用同一深色顶亮底柔渐变；两者 `motionAnchor.surfaceColor` 均取 `linenPebbleAnchorColor(...)`。
- **明暗细节收口（2026-12-13 末轮，零动效改动）**：浅色 Dock 选中胶囊 `#EFEFF3 → #E7E7EC` + `Black 4% → 8%` 描边；新增 `CARD_SECONDARY` 卵石（仅浅色 `#F4F4F7 → #ECECF0` + `Black 4% → 10%` 边，深色同 `SECONDARY`）用于纯白卡内 `编辑` / `样式 · 100%` / `添加`；配色风格选中卡改 1dp 顶深底浅渐变边（深 `White 45% → 16%` / 浅 `Black 35% → 14%`）+ 轻微抬升底色；深色近白强调色（极简墨灰）下 Switch 开启轨道降亮至约 `#DCDCE0`。
- **工程化（2026-12-13）**：GitHub 发布（`main` 默认分支）；`README.md` 含功能/架构/构建/隐私/许可证；采用 **GPL-3.0** 并附 Space Grotesk OFL 全文；`AGENTS.md` 2.3 改为分场景构建流程。
- **构建基线**：增量 `compileDebugKotlin` 1–2s（含 KSP 8–11s），Debug 全量 47.7s，Release 全量 79.8s；Defender 已排除项目、`.gradle`、SDK、JBR。
- **跨 Agent 刷新合入（2026-12-15）**：配色体系收敛为 `SOFT_BENTO / PURE_MONO` 两套精调配色（移除动态取色路径）；动效 Token 双轨重构、非对称按压、预测性返回速度追踪器与物理校验测试；组件/弹窗/滑块/课表页面视觉刷新；2×2 小组件移除底部光谱、左上角显示「星期X」、课名升级为 15sp 自适应第二视觉层并重整 Hero 留白。

## 待办

1. **PMW110 真机验收（优先）**：安装 Release APK，按浅/深四主题 + 四档速度 + 系统「移除动画」矩阵复核；重点 0.2x 检查容器首尾帧、预测性返回、底栏/景深、聚合胶囊、白卡按钮、分段控件、Switch 与今日/课程/设置链路；静置 `gfxinfo` 均值 `<= 8.3ms`、Janky `<= 10%`。
2. 真机通过后把结论追加到本文件，并按需补 `assembleDebug` / `assembleHarness`（当前已被 `clean` 清空）。
3. 补 README 截图（今日 / 课表 / 设置 / 课程详情 / 小组件），替换占位说明。
4. 可选优化：用 `CadenceLineIcons` 替换 23 个 `material-icons-extended` 图标，可显著降低 Debug dex（13s → ~3s）与 APK 体积（34MB → ~10MB）。
5. 每轮构建通过后按 `AGENTS.md` 2.4 刷新局域网分享并回报下载页/直链/SHA-256。

## 锁定决策

- 纯本地离线优先：不声明 `INTERNET`，禁止网络请求、埋点、广告与厂商推送 SDK。
- Room v3（6 表）不可扁平化；调休只写 `schedule_swaps`，冲突判定过滤已结束/非本周课程。
- 流体云：`POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`；链式单闹钟用 `setExact`，禁止 `setAlarmClock`。
- 底部 Tab 为「全暗玻璃底托 + 抬升磨砂选中胶囊」；三段式 Z 轴容器与 `settledPage` 手势隔离不可破坏。
- 日常构建保留 Gradle daemon + configuration cache；`--no-daemon` 仅用于 CI/冷启动复现。

## 验证命令

```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin      # 内循环 1–2s；有源码改动含 KSP 8–11s
.\gradlew.bat testDebugUnitTest       # 27 个测试类 / 169 tests
.\gradlew.bat assembleRelease         # 发版唯一命令，全量约 80s
adb install -r app\build\outputs\apk\release\app-release.apk
```

> 全量基准仅用于测量：`.\gradlew.bat clean assembleRelease --no-build-cache`。
> 日常不要用 `clean`；更多分场景命令见 `AGENTS.md` 2.3。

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
- **2026-12-13**：顶光实体卵石材质体系、课表顶栏聚合胶囊、分段控制器去框、方案 A 全暗玻璃 Dock 与高反差主视觉统一；末轮浅色 Dock 选中胶囊、白卡中性按钮、配色卡选中边与墨灰 Switch 眩光收口。
- **2026-12-13**：GitHub 仓库发布（`main` + `feat/ui-polish`）、README / GPL-3.0 / Space Grotesk OFL、AGENTS 分场景构建流程；全量构建基准 Debug 47.7s / Release 79.8s。
