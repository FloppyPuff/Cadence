# Cadence 项目状态

> 更新：2026-12-18 · 分支 `main` · 工作区干净 · 本地与远端同步

## 交接快照

- **仓库**：https://github.com/FloppyPuff/Cadence（Public，默认 `main`）。
- **分支状态**：
  - `main` / `origin/main`：`203ebfe`（当前所在分支，已同步；已包含连体卡片重构、上下文菜单与动效刷新、课程详情精修、字体切换、零描边与交互收口）。
  - `origin/feat/ui-polish`：`203ebfe`（与 `main` 一致；本地分支已清理，可从远端恢复）。
  - `feat/ui-design-optimization`（本地）：`203ebfe`，关联 worktree `C:/Users/fjh28/orca/workspaces/Schedule/archerfish`；工作区干净，尚未设置上游远端。
  - worktree：`D:/DesktopFolder/Code/Schedule`（`main`）、`C:/Users/fjh28/orca/workspaces/Schedule/archerfish`（`feat/ui-design-optimization`）。
- **当前分支新增**：课程详情页精修与收口、主题切换退出容器残影修复、三 Tab `PagerSnap` 统一、Space Grotesk / Google Sans Flex 运行时字体切换、今日页双版式精修、暗色 Chronos Hero 零描边重构、课程详情删除圆钮去描边；**最新收口**：新建课程全量去描边（色板选中态改柔和底色、周次格去边、卡片预览去边）、课表课程块零描边 + 顶部柔光 + 引导条随圆角自适应、课表滚动顶部柔和渐隐、长按聚光选中态右下角圆头白色角标、时空折叠已完成时段独立胶囊行重排。
- **技术矩阵**：AGP `9.1.1` · Kotlin `2.4.10` · Compose BOM `2026.09.00`（`compose.ui 1.12.1` / `material3 1.4.0`）· `minSdk 26` / `targetSdk 35` / `compileSdk 37` · Java 17。
- **最新验证**：`compileDebugKotlin` **BUILD SUCCESSFUL**；`testDebugUnitTest` **35 个测试类 / 227 tests / 0 failures / 0 errors**；`assembleRelease`（含 `lintVital`）**BUILD SUCCESSFUL**。
- **APK**：`app/build/outputs/apk/release/app-release.apk`（11,318,889 bytes / 10.79 MiB；`versionName = 1.6.6`、`versionCode = 61`）。
- **局域网分享**：`http://10.33.3.248:8080/hlutnrn3qi/`（当前版本 **1.6.6** / versionCode **61**；服务目录 `%TEMP%\opencode\cadence-lan-share`，监听 `0.0.0.0:8080`，token `hlutnrn3qi`）；直链 `http://10.33.3.248:8080/hlutnrn3qi/Cadence-1.6.6-release.apk`；SHA-256 `43D75C6561053558688C9ED52D87F10322D9A1AAFB0C6C66C6CF2CCA3CBD4D6A`。
- **真机状态**：PMW110 无线 ADB 当前离线；最新改动尚未真机回归（重点：时空折叠已完成时段独立胶囊行、长按选中态右下角圆头白色角标、新建课程无描边组件、课表零描边课程卡与大圆角引导条、课表滚动顶部柔和渐隐；既有字体切换/暗色 Hero/删除圆钮；`gfxinfo`）。验收重点见下方「下一步」。

### 关键资源

- 字体：`res/font/google_sans_flex.ttf`、`licenses/OFL-GoogleSansFlex.txt`（Google Sans Flex v5.000，SIL OFL 1.1）；原有 `space_grotesk*.ttf` 与 `licenses/OFL-SpaceGrotesk.txt` 保留。
- 组件 / 资源：`LinenDatePickerDialog`、`LinenGlassSurface`、`CourseContextGlassSurface`、`WindowBlurBackdrop`、`CourseGlassActionMenu`、`ContinuousRoundedCornerShape`、`widget_inner_card_*.xml`、`widget_edge_auto.xml`。
- 测试：`LinenDatePickerDialogTest`、`TransitionRefactorMathTest`、`CourseGlassActionMenuGeometryTest`、`ContinuousRoundedCornerShapeTest`、`TypographyFontSystemTest`、`FocusWidgetTextFormatterTest`。

## 当前能力基线

### 数据与离线

- 纯本地离线优先：`AndroidManifest.xml` 不声明 `INTERNET`，无网络请求、埋点、广告或厂商推送 SDK。
- Room v3（6 表）保持 `courses` / `course_time_nodes` 关系与外键级联；调休只写 `schedule_swaps`，读取时非破坏性重定向；冲突判定过滤已结束 / 非本周课程。

### 视觉与组件

- **Linen Cobalt**：`SOFT_BENTO` / `PURE_MONO` 双配色（浅/深共 4 套）；展示字体支持 `Space Grotesk`（默认）/ `Google Sans Flex` 运行时切换：`LinenDisplayFont` DataStore 偏好 + `LocalLinenTypography` / `LocalDisplayFontFamily` 动态主题排版 + `tnum`；入口在「设置 → 外观与主题 → 外观与配色」并带实时预览；中文正文 `LinenUiFont`、等宽 `LinenMonoFont` 回退；Glance 桌面小组件仍使用系统字体 / Monospace。
- **连续圆角与无横线体系**：`ContinuousRoundedCornerShape`（默认 smoothing `0.6f`，最小平滑半径 `8dp`，32 项 Outline 缓存）；11 个二级/工具页统一 `LinenSecondaryTopBar`（滚动 >6dp 或列表滚动触发 0.65dp hairline 160/110ms 淡入淡出，预览页固定不显线）；卡片内非功能性 `LinenInsetDivider` / `LinenFullDivider` 清零（定义保留并 `@Deprecated`），以 `cardListVerticalPadding 6dp / cardBlockGap 20dp / cardSectionLabelGap 8dp / cardActionGap 16dp / multiLineRowVerticalPadding 13dp` 替代；`LinenListRow` / `LinenSwitchRow` 按压高亮为水平 6dp / 垂直 2dp 内缩的 `ContinuousRoundedCornerShape(18dp)` 同心绘制；`LinenSliderRow` 垂直内边距 12dp；PureMono 浅色中性卡片操作按钮底提亮为纯白。
- **今日页**：`TodayScheduleScreen` 固定单行日期 + 周次胶囊页头、无卡片 7 日周历条（连续移动高亮）、`TodayAmbientGlow` 晨昏微光；「晨昏 Bento」含真实线性时间光谱（默认 08–20，晚于 20:00 扩展至 22:00，带当前时刻胶囊）、语境化标题/KPI、课程主题色卡片、标题同行实验语义胶囊、完成态内容弱化、下个有课日预告；「时空折叠」含过去日归档、已完成折叠条与回顾行、Hero 焦点卡（浅色曜石黑 / 暗色零描边炭灰 + 左侧 4dp 课程色竖条 + 极轻顶光）、无悬空尾线的时间轴；两套空态按今天/过去/未来切换副文案；保留非今日页右下角「回到今日」悬浮胶囊。
- **课程详情页**：`CourseDetailScreen` 课程色 Hero、双列等高 Bento 时间/教室卡（1.18/0.82，教室「点击复制」）、无横线元数据卡 + 动态总周数周次光谱条（当前周刻度动态对齐、防碰撞）、单行底部操作区（宽编辑胶囊 + 54dp 无框中性圆面删除钮 + 危险红图标）；`CadenceRoot` 传入 `totalWeeks` / `actualWeek` 并将详情 Toast 底距调至 92dp。
- **上下文菜单**：`CourseGlassActionMenu` + 独立 `CourseContextGlassSurface`；Z=0 页面内容独立 `GraphicsLayer` 截帧排除底部悬浮胶囊（400px / radius 10 / 3-pass / `FilterQuality.High`，失败回退 `captureBlurredWindowBackdrop`）；菜单采样未压暗底图并做 Vibrancy 增益、中性烟熏/白玻璃渐变、左上 Surface Sheen、45° 对角受光高光描边、洞外柔影；232dp 紧密贴边布局 + 长按落点 `anchorTouchPoint` 对齐 + 动态 `TransformOrigin`；空间/光学双通道动画、锚点按压回弹、一指连贯扫选（`GlassMenuSwipeState` + 根 `PointerEventPass.Initial`）、Pop / Swipe Tick / Click-Reject 分级触感（`hoverTick` 优先线性马达 LOW_TICK/TICK，回退系统 TEXT_HANDLE_MOVE/CLOCK_TICK）；菜单展开后按住直接拖拽加入 `tanh` 橡皮筋跟手（`6dp/105dp`、`8dp/120dp`）、世界锁定毛玻璃底图反向平移与轴向非等比微拉伸（`maxStretch 0.024f`，`scaleX*scaleY≈1`），松手 `damping 0.62 / baseResponse 0.26s` 弹簧回正；长按聚光主体采用 `1.25dp` 主亮边 + 洞外柔光晕。不改变 `LinenGlassSurface` 其他调用方与玻璃静态视觉参数。
- **弹窗与底栏**：`LinenModalBottomSheet` / `LinenModalDialog` 以硬件 `GraphicsLayer` 快照播放退场，退场首帧卸载交互子树，消除触控空窗与坐标跳变；底部 Dock 为无界渐隐悬浮胶囊，选中项墨黑/反色胶囊丸 + 实心图标与标签，未选中仅图标；菜单激活 140ms 独立淡出；拖拽越界采用 `tanh` 渐近橡皮筋（`DRAG_MAX_OVERSCROLL_SLOTS = 0.35f`），外轨跟手位移上限 `7dp`、横向拉伸最大 `2.2%`、纵向 `1/sqrt(s)`，释放 `damping 0.62` 弹簧回正；胶囊按压 `0.97`、拖拽 `1.035`。
- **其他视觉**：顶光卵石材质 `linenPebbleSurface`、顶栏聚合胶囊、分段滑块物理拖拽（按压 `0.97 → 1.035` + `SEGMENT` 触感）、连续移动日期条、统一状态徽标；三 Tab 底栏点击统一走 HorizontalPager `PagerSnap` 空间滑动。

### 动效体系

- `CadenceMotion` 双轨：空间弹簧 `response + damping`，特效 Tween；三档速度 `SNAPPY 0.78 / SMOOTH 1.00 / ELEGANT 1.18`，系统「移除动画」由 `ReducedMotion` 单独降级。
- 空间 Token：`Interactive(.18, .88)`、`Micro(.24, .84)`、`Compact(.31, .86)`、`PagerSnap(.33, .98)`、`Surface(.36, .95)`、`ContainerEnter(.285, 1.00)`、`ContainerExit(.335, 1.00)`；按压下沉 `0.15s / .95`，`motionPressScale` 默认 `0.965f` + 轻度 3D 压感倾斜（`maxTiltDeg 2.2°`、`cameraDistance = 14 * density`），`PointerEventPass.Final` 检测 MOVE 被消费立即取消按压。
- **果冻跟手物理**（`JellyPhysics` / `JellyTouch`）：`Circular 4dp/84dp/0.030/1.025`、`TopBarCapsule 4.5dp/95dp/0.024/1.02`、`WideButton 3dp/72dp/0.016/0.98`、`CardAction 3.5dp/75dp/0.020/0.98`；位移合为单通道绘制态读取（零每帧协程），释放速度由 `rubberBandDerivative` 导数映射并钳制 `±maxOffsetPx * 12 px/s`；释放弹簧 `damping 0.68 / baseResponse 0.24s`；支持多指 / `CANCEL(change.isConsumed)` 取消回弹与 `scrollSafe` 纵向让位；周视图三键胶囊使用 `LinenTopBarActionCluster` 单 `JellyTouchState` 整体跟手；独立实体按钮统一补齐 Jelly。
- **容器变换**：双控制器 `primary(Z=1)` / `editor(Z=2)`，多 Session 并行（收尾上限 3）；场景 A 目标 1:1 不缩放 + 源/目标错峰淡变，场景 B 底板混色不透明 + 目标 `0.84→1.0`；景深缩放 `0.945f`、预测性返回 `0.88f`、关闭阈值 `0.003f`、拖拽期关闭飞行投影；保留 `isClosing` 立即放行触摸与预测性返回提交速度钳制 `[-1.6f, 0f]`；浮层打开期间切换主题时锚点元数据刷新并重录源快照，修复收起落位旧主题残影。

### 提醒、小组件与深链

- 链式精准提醒：`USE_EXACT_ALARM`（`maxSdkVersion=32` 保留 `SCHEDULE_EXACT_ALARM`），省电单闹钟触发后再排，禁止 `setAlarmClock`；`BootCompletedReceiver` / `AppUpdateReceiver` / `CadenceApp.reconcileScheduledWork()` 自愈。
- 流体云：`POST_PROMOTED_NOTIFICATIONS` + `Notification.ProgressStyle`，纯函数 `LiveUpdateStateMachine` / `LiveUpdateFormatter` 收口状态与文案；通知删除后通过 `deleteIntent` + 延迟恢复 + 活跃期 `START_STICKY` 服务自愈（ColorOS 需允许自启动）。
- 4 款 Glance 小组件：`FocusNext` / `TodayList` / `DualDay` / `WeekGrid`；`WidgetPalettePair` 日/夜双色票 + `DayNightColorProvider` 自动跟随系统深浅；`TodayList` 今日无课 / 已结束时自动切明日；超过 10 子节点按 `chunked(8)`，支持深链定位日期。
- 深链冷启动：`openImmediate()` 首帧全屏落位 + 纸面遮罩；返回走标准收起并绑定今日页锚点。

## 下一步

1. **PMW110 真机验收（优先）**：
   - 字体：设置里切换 Space Grotesk / Google Sans 四套主题实时生效、紧凑卡片与日期/时间等宽对齐、首次切换加载表现；确认桌面小组件维持系统字体。
   - 今日页：Bento 光谱 08–20 / 22 线性刻度、`今日状态 / 已完结` KPI、实验胶囊标题同行暗色对比度、空态跨日期副文案、Chronos 暗色零描边 Hero 与左侧 4dp 色条、其余时段圆点对齐；确认「回到今日」胶囊未变化。
   - 课程详情：无描边删除圆钮浅/暗对比度、主题切换后退出容器无残影、周次光谱动态刻度。
   - 全局：三 Tab PagerSnap 统一、果冻跟手、上下文菜单玻璃拖拽、底栏 Dock、分段滑块、3D 倾斜、四入口容器变换、多 Session 抢占、预测性返回、弹窗退场、4 款小组件浅/深切换；浅/深 + 3 档速度 + 移除动画矩阵；静置后 `gfxinfo` 均值 `<= 8.3ms`、Janky `<= 10%`。
2. 真机通过后把结论追加到本文件，并按需重打 `assembleDebug` / `assembleHarness`。
3. 跨 Agent 协作：先确认各自 worktree / 分支与共同基线；开始前执行 `git fetch origin` 并核对 `git status -sb`，合入前先同步基线；未经确认不 push、不将历史写入 `main`、不重置他人分支。
4. 补 README 截图（今日 / 课表 / 设置 / 课程详情 / 小组件），替换占位说明。
5. 可选优化：用 `CadenceLineIcons` 替换剩余 `material-icons-extended` 图标，降低 Debug dex 与 APK 体积。

## 锁定决策

- 纯本地离线优先：不声明 `INTERNET`，禁止网络请求、埋点、广告与厂商推送 SDK。
- Room v3（6 表）不可扁平化；调休只写 `schedule_swaps`；冲突判定过滤已结束 / 非本周课程。
- 流体云严格使用原生 `POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`；链式单闹钟使用 `setExact`，禁止 `setAlarmClock`。
- 底部 Tab 为「无界渐隐悬浮胶囊 + 墨黑/反色选中胶囊」；三段式 Z 轴容器与 `settledPage` 手势隔离不可破坏；「回到今日」悬浮胶囊不可移动 / 改样式 / 改显隐逻辑。
- 展示字体通过 `LinenDisplayFont` + `LocalLinenTypography` 动态切换，中文 `LinenUiFont` 与等宽 `LinenMonoFont` 不替换；Google Sans Flex 使用官方 OFL 1.1 资源并保留许可文件。
- 日常构建保留 Gradle daemon + configuration cache；不用 `clean` 解决缓存问题；`--no-daemon` 仅用于 CI 或冷启动复现。
- `LinenGlassSurface.kt` 保持既有 Toast / Dialog 行为；上下文菜单玻璃材质单独封装为 `CourseContextGlassSurface`。

## 验证与发版

```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin     # 内循环；纯 UI 可追加 -x kspDebugKotlin（未改注解时）
.\gradlew.bat testDebugUnitTest      # 35 个测试类 / 227 tests
.\gradlew.bat assembleRelease        # 发版唯一命令（含 lintVital），约 1–2 分钟
adb install -r app\build\outputs\apk\release\app-release.apk
```

> 全量基准仅用于测量：`.\gradlew.bat clean assembleRelease --no-build-cache`。日常不要用 `clean`；更多分场景命令见 `AGENTS.md` 2.3。

## 交接红线

- 先读 `AGENTS.md` 全文；不改数据库 Schema / Preference Key / 路由参数 / 签名配置。
- 未经用户确认不 push、不重置分支历史、不更换签名。
- 仓库不写临时脚本 / 截图 / 交接草稿；临时产物统一放 `%TEMP%\opencode` 等仓库外目录。
- **每轮构建通过后自动刷新局域网分享，且版本号必须单调递增**：每次发版前必须同时递增 `app/build.gradle.kts` 的 `versionName` 与 `versionCode`（至少 +1），并向分享服务传相同的 `--version` / `--version-code`；升幅由执行者按改动决定；回报 `versionName`、`versionCode`、下载页、直链与 SHA-256，不分享过期 APK。
- PMW110 真机 `adb shell input tap/swipe` 使用物理像素坐标。

## 简史

- **2026-12-09**：流体云最小前台服务验收；零常驻 Alarm 路线标记 NO-GO。
- **2026-12-10**：今日 B/C 双版式、课程详情改版、底栏 C、2×2 小组件、DB v3。
- **2026-12-11**：CTA / 顶栏 / 底栏统一；周视图折跃与白屏收口；容器变换、Shared Axis、BottomSheet、微观残影收口。
- **2026-12-12**：`CadenceMotion` 全站收口；容器交接、景深、底栏退让与零命中布局修复；提交 `48a25e9`。
- **2026-12-13**：顶光卵石材质、顶栏聚合胶囊、方案 A Dock、高反差主视觉与明暗细节收口；GitHub 仓库发布、README / GPL-3.0 / OFL、AGENTS 分场景构建流程。
- **2026-12-15**：跨 Agent 主题 / 动效 / 2×2 小组件刷新合入 `9ebdf51`；深链冷启动直达与返程收起对齐；流体云自愈验收通过。
- **2026-12-16**：连续圆角 / 日期选择器 / 2×2 小组件重做；Space Grotesk、分段滑块物理与 `SEGMENT` 触感；作息模板列表与编辑弹窗对齐；弹窗退场快照化修复触控空窗；Release v34。
- **2026-12-17**：容器变换多 Session 并行、临界阻尼弹簧（Enter `0.285s` / Exit `0.335s`，ELEGANT `1.18x`）、预测性返回边缘重影修复；4 款小组件日/夜双色；上下文菜单无底栏截帧 + `CourseContextGlassSurface`；Jelly / 跟手物理与 `motionPressScale` 重构；三阶段连体卡片 / 无横线 / 滚动触发顶栏边界重构；长按聚光双层描边；上述改动合入 `d50f2f4` 并推送 `main`；课程详情页精修、像素收口与主题切换容器残影修复；三 Tab `PagerSnap` 统一；Space Grotesk / Google Sans Flex 字体切换；今日页双版式精修与暗色 Chronos Hero 零描边重构；课程详情删除圆钮去描边；新建课程去描边、课表课程块零描边重设计、大圆角引导条适配与滚动顶部柔和渐隐；长按选中态右下角圆头白色角标；时空折叠已完成时段独立胶囊行重排；Release **1.6.6 / versionCode 61**，`227 tests / 35 classes` / 0 failures。
