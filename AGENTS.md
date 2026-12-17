# Cadence (`app.cadence.android`) 项目守则 (`AGENTS.md`)

> 本文件是 **Cadence**（原名 `素表 / LinenSchedule`）仓库的强制工程守则。所有功能迭代、UI 精修、性能优化与缺陷修复都必须遵守以下架构约束与已验收资产红线。

---

## 1. 项目定位与仓库红线

- **应用定位**：纯本地离线优先（Offline-First）的高校课程表 Android 应用，视觉遵循 **Linen Cobalt**（冷亚麻纸面秩序 + 钴蓝点睛 + 16 色莫兰迪课程卡）设计体系。
- **应用标识**：
  - 工程名 / 显示名：`Cadence`
  - `namespace` / `applicationId`：`app.cadence.android`（DeepLink scheme：`cadence://`）
  - 数据库 / 偏好文件：`cadence.db`（Room v3，含 v2→v3 备注性质清理迁移）/ `cadence_prefs`（DataStore）
- **仓库纯净原则**：
  - 严禁在 `d:\DesktopFolder\Code\Schedule` 根目录或源码树内写入临时脚本、截图、导出备份或交接草稿；临时产物统一放到会话 Artifact 的 `scratch/`。
  - 严禁提交 `signing.properties`、`*.jks`、个人课表 JSON/ICS 导出或私有测试 PDF。
  - 未经用户明确同意，严禁向 `main` 强推或擅自重置分支历史。

---

## 2. 技术栈、构建变体与验证命令

### 2.1 权威版本矩阵（以 `gradle/libs.versions.toml` 为准）
- **构建与语言**：AGP `9.1.1` · 内置 Kotlin `2.4.10`（**严禁**手动 apply `org.jetbrains.kotlin.android`；Compose 编译器插件 `org.jetbrains.kotlin.plugin.compose` 与 Kotlin 同版本）· KSP `2.3.12` · Java 17
- **SDK 范围**：`compileSdk = 37` · `minSdk = 26` · `targetSdk = 35`
- **核心库**：Jetpack Compose BOM `2026.09.00` · Material 3 · Material Icons Extended · Hilt `2.60.1` · Room `2.8.5` · DataStore `1.1.7` · Glance `1.1.1` · WorkManager `2.10.1` · `pdfbox-android` · Coil · `kotlinx.serialization`
- **D8 规避规则**：Kotlin 2.4.10 + D8 (R8 9.1.31) 遇到单方法平铺过多参数（尤其含多个 `Long` 与默认值）会在 `:app:dexBuilderDebug` 崩溃，须收拢为单个 `data class` payload。

### 2.2 构建变体
- **`debug`**：日常开发调试包。
- **`release`**：启用 R8 混淆与资源收缩（AOT 满血 120Hz）；当前保留 `signingConfig = signingConfigs.getByName("debug")`，便于个人真机无缝覆盖安装并保留本地课表数据（变更签名配置前须征得用户确认）。
- **`harness`**：独立包名 `app.cadence.android.harness` 与独立数据库，仅该变体编译 `app/src/harness/` 下的 `HarnessSeedReceiver`，用于无损真机测试「正在上课」流体云实况通知与后台恢复链路，绝不触碰真实课表数据。

### 2.3 分场景构建流程（Windows PowerShell 7 / `pwsh`）

> 统一先设置 JDK；所有命令都保留 Gradle/Kotlin daemon 与 configuration cache。
> 实测基线：纯 Kotlin 增量 `1–2s`（含 KSP 约 `8–11s`）；Release（R8 + lintVital）`1–2 分钟`。
> 本机已对项目根目录、`C:\Users\fjh28\.gradle`、Android SDK、JBR 添加 Windows Defender 排除；新机器需以管理员身份补做，否则全量构建会明显变慢。

```powershell
# 统一使用 Android Studio 内置 JBR 21（每个新终端执行一次）
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
```

| 场景 | 命令 | 说明 |
| :--- | :--- | :--- |
| 改 UI / 颜色 / 文案（内循环） | `.\gradlew.bat compileDebugKotlin` | 默认选择，保留 KSP 正确性 |
| 纯 Compose 迭代且本轮未碰注解 | `.\gradlew.bat compileDebugKotlin -x kspDebugKotlin` | 复用上次生成代码，省约 7s；**改过 Room/Hilt 注解后严禁使用** |
| 本轮有逻辑 / 单测改动 | `.\gradlew.bat testDebugUnitTest` | 27 个测试类 / 169 tests |
| 只跑核心单测 | `.\gradlew.bat testDebugUnitTest --tests "app.cadence.android.ui.motion.*" --tests "app.cadence.android.reminder.*" --tests "app.cadence.android.widget.*"` | 动效 / 提醒 / 小组件快速回归 |
| 发版 / 真机验收 / 局域网分发 | `.\gradlew.bat assembleRelease` | **只跑这一个**，不要再串 `assembleDebug` |
| 内部快速 Release（赶时间） | `.\gradlew.bat assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` | lint 不改变 APK 字节；里程碑 / 正式验收必须跑完整版 |
| 需要断点调试 / Layout Inspector | `.\gradlew.bat assembleDebug` | Debug 含 `material-icons-extended`，dex 约 13s、APK 约 34MB，非必要不打 |
| 真机流体云播种 | `.\gradlew.bat assembleHarness` 后执行下方 broadcast | 独立包名与数据库，不触碰真实课表 |
| 排查任务耗时 | `.\gradlew.bat assembleRelease --profile` | 报告在 `build/reports/profile/`，仅在 Release 输入有变化时跑一次 |
| 依赖离线（可选） | 任意命令追加 `--offline` | 本轮不新增依赖时使用，避免镜像抖动 |

```powershell
# 构建 harness 测试包并现场播种「正在上课」流体云数据
.\gradlew.bat assembleHarness
adb shell am broadcast -a app.cadence.harness.SEED -n app.cadence.android.harness/app.cadence.android.harness.HarnessSeedReceiver
```

> 构建纪律（禁止项）：
> - 不要加 `--no-daemon`：该参数会为每次构建 fork 一次性 daemon，配置/启动开销显著。仅在 CI 或需要完全冷启动复现时临时追加。
> - 不要用 `clean` 解决缓存问题，优先 `--rerun-tasks` 精确定位。
> - 不要为提速关闭 R8 / full mode。
> - `-x kspDebugKotlin` 仅限「本轮未改任何 Room/Hilt 注解」的纯 UI 迭代；单测与发版不得跳过 KSP。

### 2.4 局域网发版（用户固定要求）
- **每次完成代码修改并构建通过后，自动将最新 Release APK 重新发布到局域网**，无需用户再次提醒。
- 发版只跑 `.\gradlew.bat assembleRelease`，不要串跑 `assembleDebug`；若本轮只运行了 `compileDebugKotlin` / `testDebugUnitTest` 而未重建 release，先补 `assembleRelease`，再分发；不要分享过期 APK。
- 平时可用 `-x lintVitalAnalyzeRelease -x lintVitalRelease` 缩短内部 Release；但每个里程碑 / 正式验收轮次必须跑一次完整 `assembleRelease`（含 lintVital）后再分发。
- 复用现有临时分享服务：`%TEMP%\opencode\cadence-lan-share`（端口 `8080`，页面 token `hlutnrn3qi`，绑定 `0.0.0.0`）。重启服务以加载新 APK，并回报下载页、直链和 SHA-256。
- **版本号必须递增（持久规则）**：每次发版到局域网前，必须同时递增 `app/build.gradle.kts` 中的用户可见语义版本 `versionName`（严禁继续固定为 `1.0.0`）与 `versionCode`（至少 +1），并在重启分享服务时传入相同的 `--version` / `--version-code`，确保 APK 清单、下载页标题、APK 文件名与回报完全一致。升幅由执行者按改动幅度决定：常规修复升 patch（如 `1.1.0 → 1.1.1`），功能里程碑升 minor（如 `1.1.0 → 1.2.0`），大版本升 major。回报时写明 `versionName`、`versionCode`、下载页、直链与 SHA-256。
- 分享脚本、页面与 APK 副本只放临时目录，不写入仓库；不得提交 token、临时产物或个人课表导出。

---

## 3. 代码结构与导航拓扑

包根路径：`app/src/main/java/app/cadence/android/`

| 包路径 | 职责 |
| :--- | :--- |
| `data/local/db/` | Room v3 数据库（`ScheduleDatabase`）、6 张核心表（`ScheduleEntities`）、DAO、`ScheduleTypeConverters`、`DefaultScheduleSeeder` |
| `data/local/prefs/` | `UserPreferencesDataStore`（`activeScheduleId`、`themeMode`、`useDynamicColor`、`hapticsEnabled`、`motionSpeed`、`notificationGuideCompleted`） |
| `data/parser/` | PDF 坐标级提取（`PdfScheduleExtractor`）、启发式文本/周次解析、JSON 备份序列化、标准 `.ics` 导出 |
| `data/repository/` | `ScheduleRepository` / `ScheduleRepositoryImpl` 统一数据门面 |
| `domain/` | 纯函数 UseCase（周次计算、单日课表与调休解析、冲突分组、周网格构建）与格式化工具 |
| `reminder/` | 链式精准提醒调度（`ReminderScheduler`）、`LiveUpdateStateMachine`、`LiveUpdateFormatter`、开机/覆盖安装自愈广播接收器 |
| `widget/` | 4 款 Glance 小组件（`FocusNext` / `TodayList` / `DualDay` / `WeekGrid`）、`WidgetDataMapper`、`WidgetCardShell`、`WidgetConfigActivity`、`WidgetUpdateScheduler` |
| `ui/navigation/` | `CadenceRoot`（3-Tab 主壳 + 悬浮底栏 + 三层 Z 轴容器承载 + DeepLink 分发） |
| `ui/motion/` | ColorOS 级容器变形引擎：`MotionTokens`、`MotionAnchorRegistry`、`ContainerTransformHost`、`DepthBackgroundModifier`、`SharedMotionKeys` |
| `ui/theme/` & `ui/haptics/` | Linen Cobalt 令牌（`LinenCobaltTokens`）、16 色莫兰迪课卡色板（`CoursePalette`）、主题容器（`LinenCobaltTheme`）、四档触感（`LinenHaptics`） |
| `ui/components/` | 通用 Linen 组件（折叠顶栏、分组卡片、顶栏圆形按钮、悬浮底栏、弹窗、Toast、彩带撒花、`jellyTouch` 等） |
| `ui/{schedule,editor,swap,appearance,importexport,reminder,widget}/` | 各业务页面与 ViewModel |

### 3.1 信息架构与三层 Z 轴容器
- **一级导航**：底部常驻 3 Tab 悬浮胶囊 —— **`今日` / `课表`（默认冷启动页）/ `设置`**（所有多课表、作息、调休、导入导出、外观、提醒与小组件入口统一整合在「设置」页 4 组 `LinenGroupedCard` 中，不另拆「管理」Tab）。
- **根级三层 Z 轴栈（`CadenceRoot.kt`）**：
  1. `Z=0 MainSpaceLayer`：3-Tab `HorizontalPager` + `CadenceFloatingTabOverlay`（含底栏一起参与退场景深缩放 `1.0 -> 0.95` 与实时模糊）。
  2. `Z=1 PrimaryContainerHost`：7 个设置二级页 + 同窗口全屏 `CourseDetailScreen`。
  3. `Z=2 EditorContainerHost`：全屏 `CourseEditorScreen`（弹出时驱动 `Z=1` 详情页同步景深退场）。

---

## 4. 数据模型、提醒与流体云不变量

- **Offline-First 零网络**：`AndroidManifest.xml` 不声明 `INTERNET` 权限；严禁引入任何网络请求、埋点、广告或厂商推送 SDK。
- **Room 6 表关系不可扁平化**：必须严格区分 `courses`（课程本体）与 `course_time_nodes`（上课时段节点），保持外键 `ON DELETE CASCADE` 与 `updatedAt` 预留字段；后续升级数据库版本必须提供无损 `Migration`（参照 `MIGRATION_1_2`）。
- **调休非破坏性覆盖**：法定节假日放假与调课仅写入 `schedule_swaps`，由 `GetDayCoursesUseCase` 在读取时动态重定向或标记放假，严禁直接改写原始课表。
- **冲突判定准确**：`ResolveCourseConflictsUseCase` 必须过滤已结束非本周课程与周次无交集课程，严禁误报 `+1` 冲突角标。
- **链式精准提醒与自愈**：
  - 使用 `USE_EXACT_ALARM`（并在 `maxSdkVersion="32"` 保留 `SCHEDULE_EXACT_ALARM`），采用省电链式单闹钟策略，仅注册最近一次提醒，触发后再调度下一次。
  - `BootCompletedReceiver`、`AppUpdateReceiver`（监听 `MY_PACKAGE_REPLACED`）与 `CadenceApp.reconcileScheduledWork()` 共同保障重启、覆盖安装或被强杀后自动补排提醒与小组件唤醒。
- **Android 16+ 原生 Live Updates / ColorOS 17 流体云**：
  - 严格走原生 `POST_PROMOTED_NOTIFICATIONS` + `Notification.ProgressStyle`（零轮询、禁用 `RemoteViews` 与 `setColorized(true)`、必须显式传 `setProgressTrackerIcon` 防止系统塞入默认导航箭头）。
  - 单槽位状态裁决收口在纯函数 `LiveUpdateStateMachine`（负责「即将上课 / 正在上课 / 收回」及紧邻课程在上一节下课前 `5min` 提前无缝交棒）；文案清洗、教室短名剥离冗余前缀、空字段防悬空 `·` 及胶囊安全宽度兜底收口在 `LiveUpdateFormatter`；阶段切换复用 `WidgetTickReceiver` 整点边界，下课由 `setTimeoutAfter` 自动收回。

---

## 5. Linen Cobalt 视觉规范与已验收 UI 资产保护

- **色彩与字体令牌**：
  - 背景 `paper`（浅 `#F2F4F8` / 暗 `#0C0D10`）、卡片 `card`（`#FFFFFF` / `#16181D`）、品牌高亮仅用 `cobalt` / `cobaltFill`。
  - 所有数字（周次、日期、起止时间、节次、倒计时、学分）使用当前展示字体（`Space Grotesk` 默认 / `Google Sans Flex` 可在「设置 → 外观与主题」切换）+ 等宽数字 `tnum`；中文正文使用 `LinenUiFont`；HEX/路径等使用 `LinenMonoFont`。
  - 课程卡通过 `LinenCoursePalette.resolveCardStyle()` 自动完成 16 色莫兰迪浅/暗双模式与非本周灰化适配。
- **按钮与对比度铁律**：
  - 浅色模式 `colors.paper` 顶栏严禁直接使用 `colors.well` 作圆形按钮底色（色差过小易融底）；全应用顶栏返回与图标按钮统一使用 `LinenBackButton` / `LinenTopBarIconButton`（`CircleShape`、浅色白底 + `0.75dp` 描边、去脏阴影）。
  - 深色模式保持已收口对比度：景深压暗遮罩 `0.32f`、飞行/浮窗态 `0.65dp` 冰白顶光微描边、提亮危险「删除」胶囊（`#FFB4BE` / `#2EFB7185`）。
- **四档触感与三档动画速度**：
  - 全应用触感统一经由 `LocalLinenHaptics.current`（`TICK / CLICK / CONFIRM / REJECT`）。
  - 动画速度由 `MotionSpeedPreset`（`ELEGANT / SMOOTH(默认) / SNAPPY`）统一控制，并自动联动系统「移除动画 / 减弱动态效果」降级为纯淡入淡出（跳过撒花）；不再提供用户可选「关闭」档。
- **严禁破坏的已验收 UI 资产**：
  - 7 列课表居中排版、紧凑房号无截断（含「外观与主题」7 天实时预览卡片 `2dp` 列距与 `compactPadding` 零 `3A2...` 截断）、非本周虚线框、冲突 `+1` 角标；
  - 去浊减法无脏阴影按钮体系（`CircleShape` 卡片/顶栏胶囊、收敛渐变 `LinenPrimaryButton`、无框纯色危险胶囊）；
  - 底部「无界渐隐」Tab 栏（无外框、纸色渐隐承托、选中项紧致墨黑/反色胶囊丸 + 实心图标与标签，未选中仅图标；3-Tab 平级轻切、不做容器变形，保留跟手拖拽切页）及课表页底部留白不遮挡晚课；
  - 「今日」页仅在浏览非今日日期时出现的「回到今日」悬浮钮（今日页不再提供「查看课表」入口，底部 Tab 栏已可直达课表）、课表「回到本周」悬浮钮、两步空白格 `+`（含 `↑/↓` 节数步进）、`jellyTouch` 物理回弹。

---

## 6. 120Hz 性能、容器动效与手势红线

- **滚动与背景渲染红线**：
  - 禁止在滚动容器内使用实时模糊（Haze）；吸顶顶栏纯色 `colors.paper`（`.drawBehind` 须置于 `.statusBarsPadding()` 之前防状态栏透字）；悬浮底栏与 Toast 使用高不透明度纯色。
  - 自定义课表背景图及 `backgroundBlurRadius` 必须置于滑动容器外的底层静态层并缓存降采样位图，禁止随 `HorizontalPager` 逐页重算。
  - `LinenCobaltTheme` 默认注入 `LocalOverscrollFactory provides null`，严禁子页面恢复系统 Stretch FBO；滚动网格课卡禁止使用 `dropShadow` / `shadow()`，统一以 `1.dp` 细边框区分层次。
  - 连续动画与滚动状态必须在 `graphicsLayer` / `drawBehind` / `derivedStateOf` 中延后读取；保持 `WeekGridPage` 无 `BoxWithConstraints` 子组合、`TimeAxisDrawCache` 单叶预测量、`CadencePressScaleIndication` 零空闲分配与 3-Tab `beyondViewportPageCount = 2` 常驻。
- **容器变形与预测性返回红线（`ui/motion/`）**：
  - **禁止空载触摸拦截与自引用录制**：`ContainerTransformHost` 空载时严禁挂载 `blockUnderlyingTouches`（Compose 兄弟节点只要挂 `pointerInput` 就会截断底层命中）；收起飞行卸载 Z=1 交互子树改绘零命中区 `targetSnapshotLayer` 以支持 0ms 高频连点抢占；严禁让 `GraphicsLayer` 在录制回调内直接或间接绘制自身（Android 17 / Vulkan 禁忌）。
  - **过渡期坐标冻结**：`MotionAnchorRegistry` 在过渡期间冻结锚点 `boundsInRoot`、滚动视口 `viewportClipRect` 与底栏上沿 `bottomOccludingTopPx`，防止 `Z=0` 缩放 `0.95x` 引起坐标漂移；底栏外阴影安全距（`BOTTOM_BAR_SHADOW_SAFETY_DP`）仅在 `clipAnchorToVisibleBounds` 中统一扣减一次。
  - **展开/收起视觉完整性**：窄卡源快照缩放上限锁定 `<= 1.0f`；飞行实体底板在 `progress >= 0.06f` 或内容可见时保持 `alpha = 1f` 防底页透字；`computeContainerBoundsProgress` 仅用于展开方向；所有托管二级页须先判断 `if (!LocalContainerHandlesBack.current)` 再注册 `BackHandler`，且 `AndroidManifest.xml` 的 `<application>` 与 `MainActivity` 须保留 `android:enableOnBackInvokedCallback="true"`。
- **手势与状态缓存红线**：
  - **主 Tab 与翻周手势隔离**：外层 3 页 `HorizontalPager` 的 `userScrollEnabled` 必须基于 **`settledPage`**（严禁用 `currentPage`）判定，仅在 `!hasFullOverlay && settledPage != TAB_SCHEDULE` 时允许横滑，防止惯性落位半途卡死，并将「课表」页横向手势 100% 让给翻周 Pager。
  - **空 `MutableMap` 判等陷阱**：严禁将 `MutableMap` 直接作为 `remember(key)` 键，必须保留 `DayResultCache` / `WeekGridCache` 引用相等封装壳（防止冷启动今日页空白）。

---

## 7. Glance 桌面小组件规范

- **4 款小组件统一收口**：`FocusNextWidget` (2×2)、`TodayListWidget` (4×2/4×3)、`DualDayWidget` (4×2)、`WeekGridWidget` (4×4) 均通过 `WidgetDataMapper` 生成投影数据，并由 `WidgetUpdateScheduler` 负责课程边界精准刷新 + 12h WorkManager 兜底。
- **今日日程小组件智能切明日**：`TodayListWidget` 当今日无课或当日课程已全部结束、且明日有课时自动切换展示明日课程（顶栏高亮明日日期与总节数）；已永久移除右上角手动 `今日/明日` 切换按钮，勿恢复。
- **Glance 1.1.1 底层约束**：
  - 4 款小组件统一通过 `WidgetCardShell` 叠加透明内芯 `<shape>` 描边层渲染（禁用双层半透明 `Box` 外框防底板透灰）。
  - 默认材质为 `FOLLOW_SYSTEM`，并在 `CadenceApp` 监听 `UI_MODE_NIGHT_MASK` 变更与冷启动对账补刷。
  - 动态列表超过 10 项（如 12 节课表）必须按 `chunked(8)` 嵌套子容器，绕过 Glance 1.1.1 的 10 子节点静默截断上限。
  - 因 ColorOS 等国产桌面常隐藏 `reconfigurable` 入口，保留 App 内 `WidgetHubScreen` 列出实例并直接拉起 `WidgetConfigActivity`。

---

## 8. 真机验收基线（PMW110）

- 常用真机：**PMW110**（Android 17 / ColorOS / Vulkan / 物理分辨率 `1272×2768`）；`adb shell input tap/swipe` 坐标使用物理像素。
- 120Hz 流畅度验收：静置数秒待 CPU 回落低频后执行 `adb shell dumpsys gfxinfo app.cadence.android framestats`，基线要求每帧均值 `<= 8.3ms`、`Janky frames (legacy)` `<= 10%`。
- 动效与视觉变更须同时检查浅色/深色双模式、系统「移除动画」降级及 3 档动画速度预设。
