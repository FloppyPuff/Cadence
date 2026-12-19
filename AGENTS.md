# Cadence (`app.cadence.android`) 项目守则 (`AGENTS.md`)

> Cadence（原名 `素表 / LinenSchedule`）是纯本地离线优先的高校课程表 Android 应用。所有功能迭代、UI 精修、性能优化与缺陷修复都必须遵守以下约束与已验收资产红线。

---

## 1. 项目定位与仓库红线

- **应用标识**：显示名 `Cadence` · `namespace` / `applicationId` = `app.cadence.android` · DeepLink scheme `cadence://`；数据库 `cadence.db`（Room v3），偏好 `cadence_prefs`（DataStore）。
- **纯本地离线优先**：`AndroidManifest.xml` 不声明 `INTERNET`；严禁网络请求、埋点、广告或厂商推送 SDK。
- **仓库纯净**：临时脚本、截图、导出备份、交接草稿统一放 `%TEMP%\opencode` 等仓库外目录；严禁写入仓库源码树或提交 `signing.properties`、`*.jks`、个人课表 JSON/ICS、私有测试 PDF 或分享 token。
- **分支与签名**：未经用户明确同意不得 push、不得重置/强推 `main` 历史、不得更换签名配置或修改数据库 Schema / Preference Key / 路由参数。`release` 当前保留 `signingConfig = signingConfigs.getByName("debug")`，便于真机覆盖安装保留本地数据。

---

## 2. 技术栈、构建与发版

### 2.1 版本矩阵（以 `gradle/libs.versions.toml` 为准）
- AGP `9.1.1` · Kotlin `2.4.10`（**严禁**手动 apply `org.jetbrains.kotlin.android`；Compose 编译器插件版本与 Kotlin 同步）· KSP `2.3.12` · Java 17。
- `compileSdk = 37` · `minSdk = 26` · `targetSdk = 35`。
- Compose BOM `2026.09.00`（`compose.ui 1.12.1` / `material3 1.4.0`）· Hilt `2.60.1` · Room `2.8.5` · DataStore `1.1.7` · Glance `1.1.1` · WorkManager `2.10.1` · `pdfbox-android` · Coil · `kotlinx.serialization`；图标统一走 `CadenceLineIcons`（已移除 `material-icons-extended` 依赖）。
- **D8 规避**：Kotlin 2.4.10 + D8（R8 9.1.31）遇到单方法平铺过多参数（尤其多个 `Long` + 默认值）会在 `:app:dexBuilderDebug` 崩溃，必须收拢为单个 `data class` payload。

### 2.2 构建变体
- **`debug`**：日常调试包，含 `material-icons-extended`（APK 约 34MB，非必要不打）。
- **`release`**：启用 R8 混淆与资源收缩，AOT 满血 120Hz；发版与真机验收只打此包。
- **`harness`**：包名 `app.cadence.android.harness` + 独立数据库，仅编译 `app/src/harness/` 的 `HarnessSeedReceiver`，用于无损测试「正在上课」流体云播种与后台恢复，不触碰真实课表。

### 2.3 分场景构建（Windows PowerShell 7 / `pwsh`）

```powershell
# 每个新终端执行一次：Android Studio 内置 JBR 21
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
```

| 场景 | 命令 | 说明 |
| :--- | :--- | :--- |
| UI / 颜色 / 文案内循环 | `.\gradlew.bat compileDebugKotlin` | 默认选择，保留 KSP 正确性 |
| 纯 Compose 迭代且未改注解 | `.\gradlew.bat compileDebugKotlin -x kspDebugKotlin` | 省约 7s；**改过 Room/Hilt 注解后严禁使用** |
| 有逻辑 / 单测改动 | `.\gradlew.bat testDebugUnitTest` | 当前 **41 类 / 264 tests** |
| 核心单测快筛 | `.\gradlew.bat testDebugUnitTest --tests "app.cadence.android.widget.*" --tests "app.cadence.android.ui.navigation.*"` | 小组件 / Tab 导航快速回归 |
| 发版 / 真机验收 / 局域网分发 | `.\gradlew.bat assembleRelease` | **只跑这一个**，不要串 `assembleDebug`；完整 lintVital + R8 |
| 内部快速 Release（日常迭代发版） | `.\gradlew.bat assembleRelease -PskipLintVital` | 仅跳过 lintVital（仍保留 R8 + full mode）；里程碑 / 正式验收必须跑完整 `assembleRelease` |
| 历史兼容跳过写法 | `.\gradlew.bat assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` | 与 `-PskipLintVital` 等效；lint 不改 APK 字节 |
| 断点调试 / Layout Inspector | `.\gradlew.bat assembleDebug` | 非必要不打 |
| 真机流体云播种 | `.\gradlew.bat assembleHarness` 后广播 `app.cadence.harness.SEED` 到 `HarnessSeedReceiver` | 独立包名与数据库 |
| 耗时排查 | `.\gradlew.bat assembleRelease --profile` | 报告在 `build/reports/profile/` |
| 离线 | 任意命令追加 `--offline` | 本轮不新增依赖时使用 |

> 构建纪律：不要加 `--no-daemon`（仅 CI / 冷启动复现临时用）；不要用 `clean` 解决缓存问题（优先 `--rerun-tasks`）；不要关闭 R8 / full mode；单测与发版不得跳过 KSP。实测 profile 中 `minifyReleaseWithR8` 约 43s、`lintVitalAnalyzeRelease` 约 23–41s，是 Release 主要耗时；日常迭代用 `-PskipLintVital`，完整 lint 留给里程碑。

### 2.4 局域网发版（每次构建通过后自动执行）
- 每次代码修改并构建通过后，**自动**递增 `app/build.gradle.kts` 的 `versionName` 与 `versionCode`（至少 +1），重建最新 Release（日常迭代可用 `-PskipLintVital`，里程碑 / 正式验收必须完整 `assembleRelease`），重启 `%TEMP%\opencode\cadence-lan-share` 分享服务（`--host 0.0.0.0 --public-host 10.33.3.248 --port 8080`，沿用目录内现有 token），并回报 **versionName / versionCode / 下载页 / 直链 / SHA-256**。
- 升幅：常规修复升 patch，功能里程碑升 minor，大版本升 major。禁止固定 `1.0.0` 或分享过期 APK。
- 分享脚本、页面与 APK 副本只放临时目录；不写入仓库、不提交个人数据。当前基线：**1.10.2 / versionCode 89**。

---

## 3. 代码结构与导航拓扑

包根：`app/src/main/java/app/cadence/android/`

| 路径 | 职责 |
| :--- | :--- |
| `data/local/db/` | Room v3（`ScheduleDatabase`）、6 张核心表（`ScheduleEntities`）、DAO、`ScheduleTypeConverters`、`DefaultScheduleSeeder` |
| `data/local/prefs/` | `UserPreferencesDataStore`：`activeScheduleId`、`themeMode`、`colorScheme`、`displayFont`、`hapticsEnabled`、`motionSpeed`、`todayLayoutStyle`、`notificationGuideCompleted`、`christmasSnowEnabled`、`glassBlurEnabled` |
| `data/parser/` | PDF 坐标级提取（`PdfScheduleExtractor`）、启发式文本/周次解析、JSON 备份、`.ics` 导出 |
| `data/repository/` | `ScheduleRepository` / `ScheduleRepositoryImpl` |
| `domain/` | 纯函数 UseCase（周次、单日课表与调休、冲突分组、周网格）与格式化工具 |
| `reminder/` | `ReminderScheduler`、`LiveUpdateStateMachine`、`LiveUpdateFormatter`、开机/覆盖安装自愈广播 |
| `widget/` | 4 款 Glance 小组件（`FocusNext` / `TodayList` / `DualDay` / `WeekGrid`）、`WidgetDataMapper`、`WidgetCardShell`、`WidgetTheme`、`WidgetDataLoader`、`WidgetConfigActivity`、`WidgetUpdateScheduler` |
| `ui/navigation/` | `CadenceRoot`（3-Tab 主壳 + 悬浮底栏 + 三层 Z 轴容器 + DeepLink），`TapSwitchDriveGate`、`TabPagerProgressMapping` |
| `ui/motion/` | `MotionTokens`、`MotionAnchorRegistry`、`ContainerTransformHost`、`DepthBackgroundModifier`、`SharedMotionKeys` |
| `ui/theme/` & `ui/haptics/` | Linen Cobalt 令牌（`LinenCobaltTokens`）、6 套明暗色票、16 色莫兰迪课卡色板（`CoursePalette`）、`LinenCobaltTheme`、四档触感（`LinenHaptics`） |
| `ui/components/` | 通用组件与自研玻璃引擎：`CadenceLineIcons`（统一线性图标集）、`CadenceGlassBackdrop`、`LinenGlassScaffold`、`CourseContextGlassSurface`、`LinenFloatingTabBar`、`LinenModalBottomSheet/Dialog`、`LinenToastOverlay`、`LinenSlider`、`ChristmasSnowOverlay`、折叠顶栏、分组卡片、`jellyTouch` 等 |
| `ui/{schedule,editor,swap,appearance,importexport,reminder,widget}/` | 业务页面与 ViewModel |

### 3.1 信息架构与三层 Z 轴
- 一级导航：底部常驻 3 Tab 悬浮胶囊 —— **`今日` / `课表`（默认冷启动页）/ `设置`**；多课表、作息、调休、导入导出、外观、提醒与小组件统一在「设置」页 4 组 `LinenGroupedCard` 中，不新增「管理」Tab。
- `CadenceRoot.kt` 三层栈：
  1. `Z=0 MainSpaceLayer`：3-Tab `HorizontalPager`（`beyondViewportPageCount = 2` 常驻）+ `CadenceFloatingTabOverlay`（底栏随退场景深缩放与模糊）。
  2. `Z=1 PrimaryContainerHost`：设置二级页 + 同窗口全屏 `CourseDetailScreen`。
  3. `Z=2 EditorContainerHost`：全屏 `CourseEditorScreen`（驱动 `Z=1` 详情页同步景深退场）。

---

## 4. 数据、提醒与流体云不变量

- **Room 6 表关系不可扁平化**：严格区分 `courses` 与 `course_time_nodes`，保留外键 `ON DELETE CASCADE` 与 `updatedAt`；升级数据库必须提供无损 `Migration`。
- **调休非破坏性覆盖**：放假与调课只写 `schedule_swaps`，由 `GetDayCoursesUseCase` 读取时重定向或标记放假，严禁改写原始课表。
- **冲突判定准确**：`ResolveCourseConflictsUseCase` 必须过滤已结束非本周课程及周次无交集课程，严禁误报 `+1`。
- **链式精准提醒与自愈**：`USE_EXACT_ALARM`（`maxSdkVersion="32"` 保留 `SCHEDULE_EXACT_ALARM`），仅注册最近一次提醒，触发后再排下一次；`BootCompletedReceiver`、`AppUpdateReceiver`（`MY_PACKAGE_REPLACED`）与 `CadenceApp.reconcileScheduledWork()` 负责重启/覆盖安装/强杀后自愈。禁止 `setAlarmClock`。
- **原生 Live Updates / ColorOS 流体云**：严格使用 `POST_PROMOTED_NOTIFICATIONS` + `Notification.ProgressStyle`（零轮询、禁用 `RemoteViews` 与 `setColorized(true)`、显式 `setProgressTrackerIcon`）；状态裁决收口在 `LiveUpdateStateMachine`（含紧邻课程下课前 5min 提前交棒），文案清洗与短名兜底在 `LiveUpdateFormatter`；阶段切换复用 `WidgetTickReceiver`，下课由 `setTimeoutAfter` 收回。

---

## 5. 视觉、主题与动效规范

- **Linen Cobalt 色彩**：三套配色（雾紫 `SOFT_BENTO` / 黑白 `PURE_MONO` / 圣诞 `CHRISTMAS`）× 明暗 = 6 套色票；背景 `paper`、卡片 `card`、品牌高亮 `cobalt` / `cobaltFill`；课程卡经 `LinenCoursePalette.resolveCardStyle()` 完成 16 色莫兰迪浅/暗与非本周灰化。
- **字体**：所有数字（周次、日期、时间、节次、倒计时、学分）使用当前展示字体（`Space Grotesk` 默认 / `Google Sans Flex` 可在「设置 → 外观与主题」切换）+ 等宽数字 `tnum`；中文正文 `LinenUiFont`，HEX/路径 `LinenMonoFont`；Google Sans Flex / Space Grotesk 的 OFL 1.1 许可文件必须保留。
- **按钮对比度**：浅色 `paper` 顶栏禁用 `well` 作圆形按钮底色；顶栏返回/图标按钮统一 `LinenBackButton` / `LinenTopBarIconButton`（`CircleShape`、浅色白底 + `0.75dp` 描边、无脏阴影）；深色保留景深遮罩 `0.32f`、浮窗 `0.65dp` 冰白顶光描边与提亮危险删除胶囊。
- **实时玻璃（`CadenceGlassBackdrop`）**：
  - 仅 API 31+ 启用 GPU 模糊，关闭开关 / 减弱动态效果 / 低版本零开销回退；全局开关 `glass_blur_enabled` 贯通 `MainActivity`、`WidgetConfigActivity`、`LinenCobaltTheme` 与外观页。
  - 玻璃浮层必须使用独立源容器兄弟节点，严禁嵌套进 `cadenceGlassSource` 子树；严禁 `GraphicsLayer` 在录制回调内直接/间接绘制自身；上下文菜单独立走 `CourseContextGlassSurface`，不要破坏 `LinenGlassSurface.kt` 既有 Toast/Dialog 行为。
  - 保持已验证性能优化：关闭/移除动画/全屏二级页不全屏离屏录制；滚动期源层约 60Hz 节流，静止/结束强制刷新最终帧；玻璃面本地模糊层 `0.25×` 降采样（按比例缩放半径）；禁止恢复主背景 `alwaysRecord` 或引入 Haze/每项滚动实时模糊。
- **四档触感与三档动画**：触感统一 `LocalLinenHaptics.current`（`TICK / CLICK / CONFIRM / REJECT`）；`MotionSpeedPreset`（`ELEGANT / SMOOTH(默认) / SNAPPY`）统一控制速度；系统「移除动画 / 减弱动态效果」降级为纯淡入淡出并跳过撒花，不提供「关闭」档。
- **严禁破坏的已验收 UI 资产**：
  - 7 列课表居中排版、紧凑房号无截断（含外观页 7 天预览卡 `2dp` 列距与 `compactPadding` 零 `3A2...` 截断）、非本周虚线框、冲突 `+1` 角标；课表页底部留白不遮挡晚课。
  - 底部「无界渐隐」悬浮 Tab 栏（无外框、纸色渐隐承托、选中墨黑/反色胶囊丸 + 实心图标与标签、未选中仅图标；3-Tab 平级轻切不做容器变形，保留跟手拖拽）；当前几何：外壳 56dp、内边距 4dp、选中 90×48dp、未选中 54dp、中点呼吸 52dp、图标 21dp、文字 13.5sp SemiBold。
  - Tab 点击/拖动与 Pager 的联动不可回退：点击与页面横滑由 `TapSwitchDriveGate` 单调 token 保护；底栏拖拽通过 `onDragProgressChanged` 单向实时镜像 Pager（`mapContinuousProgressToPager` + `pagerState.requestScrollToPage`），松手末帧对齐后经 `beginPagerSyncedSettlement()` 交接 Pager 吸附，越界橡皮筋仅底栏回弹，减弱动态效果直接落位；不要恢复拖拽中的整数跨档 `navigateToTab(liveDragSwitch)` 旧链路。
  - 「今日」页仅在非今日日期出现的「回到今日」悬浮胶囊（位置/样式/显隐逻辑不可改；今日页不再提供「查看课表」入口）、课表「回到本周」悬浮钮、两步空白格 `+`（含 `↑/↓` 节数步进）、`jellyTouch` 物理回弹；底部 Dock 渐隐遮罩与 `LinenBottomDockContentSpacer` 留白不可回退。
  - 顶光卵石材质、连续圆角（`ContinuousRoundedCornerShape`）、无横线体系、外观页三分栏与字体实时预览、自定义壁纸/圣诞雪幕与顶栏衔接。

---

## 6. 120Hz 性能、容器动效与手势红线

- **滚动与渲染**：连续动画/滚动状态必须在 `graphicsLayer` / `drawBehind` / `derivedStateOf` 延后读取；保持 `WeekGridPage` 无 `BoxWithConstraints` 子组合、`TimeAxisDrawCache` 单叶预测量、`CadencePressScaleIndication` 零空闲分配与 3-Tab `beyondViewportPageCount = 2`；`LinenCobaltTheme` 默认注入 `LocalOverscrollFactory provides null`，严禁恢复系统 Stretch FBO；滚动网格课卡禁用 `dropShadow` / `shadow()`，以 `1.dp` 细边框区分层次；自定义课表背景图/模糊必须置于滑动容器外底层并缓存降采样位图。
- **容器变形与预测性返回（`ui/motion/`）**：
  - `ContainerTransformHost` 空载时不得挂载 `blockUnderlyingTouches`；收起飞行卸载 Z=1 交互子树改绘零命中区 `targetSnapshotLayer`；严禁 `GraphicsLayer` 自引用录制（Android 17 / Vulkan 禁忌）；窄卡源快照缩放上限 `<= 1.0f`；飞行实体底板在 `progress >= 0.06f` 或内容可见时 `alpha = 1f`；`computeContainerBoundsProgress` 仅用于展开方向。
  - `MotionAnchorRegistry` 过渡期冻结锚点 `boundsInRoot`、滚动视口 `viewportClipRect` 与底栏上沿 `bottomOccludingTopPx`；`BOTTOM_BAR_SHADOW_SAFETY_DP` 仅在 `clipAnchorToVisibleBounds` 扣减一次；托管二级页须先判断 `if (!LocalContainerHandlesBack.current)` 再注册 `BackHandler`；`<application>` 与 `MainActivity` 保留 `android:enableOnBackInvokedCallback="true"`。
- **手势与缓存**：外层 3 页 `HorizontalPager.userScrollEnabled` 必须基于 **`settledPage`**：仅在 `!hasFullOverlay && !isDraggingTabBar && settledPage == TAB_SETTINGS` 时允许横滑回「课表」（「今日」页内置翻日手势、「课表」页横向手势全给翻周 Pager）；严禁将 `MutableMap` 直接作 `remember(key)` 键，必须保留 `DayResultCache` / `WeekGridCache` 引用相等封装壳。
- **性能自检**：PMW110 静置后 `adb shell dumpsys gfxinfo app.cadence.android framestats`，模糊关基线每帧均值 `<= 8.3ms`、legacy Janky `<= 10%`；纯 Compose 迭代优先保持零新增 recomposition / 分配。

---

## 7. Glance 桌面小组件规范

- **统一收口**：`FocusNextWidget`（2×2）、`TodayListWidget`（4×2/4×3）、`DualDayWidget`（4×2）、`WeekGridWidget`（4×4）均通过 `WidgetDataMapper` 投影，`WidgetUpdateScheduler` 负责课程边界精准刷新 + 12h WorkManager 兜底。
- **2×2 专注小组件（当前 v2 精简版）**：
  - 顶栏纯文字日期始终锚定今天（`WidgetFocusProjection.todayDate`；`focusDate` 仅供内卡/深链），仅 `IN_PROGRESS` 保留强调色「● 进行中」胶囊；`UPCOMING` 主色纯文字；`TODAY_FINISHED` 自动切明日显示「明日首节」；`ENDED` 顶栏留空。
  - 已移除理论/实验文字徽标（`FocusTypeBadge`）与教师行，勿恢复；实验课以顶行 `4.5dp` 绿点 + 绿色楼栋前缀标识；Hero 与下节预告统一三段式骨架（顶行时间/节次 → 课名 1–2 行 → 底对齐教室行）。
  - 预告卡去掉「下节 ·」前缀与双胶囊，统一用 `nodeRangeText`（`1-2节` / `9节`）；教室行 `FocusV2RoomRow` 无胶囊外壳、底对齐、长楼栋名完整保留并按前缀宽度收字号。
  - 短课名按实测内容宽度自适应放大（`nextUpcomingTitleFontSize` / `heroTitleFontSize`：≤7 全角字单行不溢出，最高 21sp，6 字约 17.5sp，7 字回落 15sp；`fontDelta` 受宽度钳制）；长课名维持两行安全字号，不得造成底行溢出或孤字换行。
  - 特殊空态：`NOT_STARTED` 大号 `天数 + 天` + 「距开学」；`DAY_OFF` 主标题直写节日/事件名（`resolveDayOffFallbackCopy`），仅调休补「调休」；`ENDED` 仅内卡「本学期已结课」；未创建课表居中「点击创建课表」。
- **今日日程小组件**：`TodayListWidget` 今日无课或课程全部结束且明日有课时自动切明日（顶栏高亮明日日期与总节数）；右上角手动 `今日/明日` 按钮已永久移除，勿恢复。
- **Glance 1.1.1 约束**：统一用 `WidgetCardShell` + 透明内芯 `<shape>` 描边（禁止双层半透明 `Box` 外框）；默认材质 `FOLLOW_SYSTEM`，在 `CadenceApp` 监听 `UI_MODE_NIGHT_MASK` 与冷启动对账补刷；动态列表超过 10 项按 `chunked(8)` 嵌套子容器；保留 `WidgetHubScreen` 列出实例并拉起 `WidgetConfigActivity`（ColorOS 常隐藏 `reconfigurable`）。
- 小组件配色/主题改动用 `WidgetThemeResolver` 与 `palette.color/colorHex` 体系，保持浅色/深色/玻璃/圣诞四套材质与文字对比度。

---

## 8. 真机验收与交付清单（PMW110）

- 设备：**PMW110**（Android 17 / ColorOS / Vulkan / 物理分辨率 `1272×2768`）；`adb shell input tap/swipe` 坐标使用物理像素；改完系统主题/字体/模糊等设置后恢复原状。
- 视觉/动效变更：同时检查浅色 / 深色、系统「移除动画」降级、3 档动画速度；玻璃改动额外检查关闭模糊回退与滚动首帧/末帧；真机截图留存在 `%TEMP%\opencode`。
- 小组件改动：检查 2×2 浅/深模式排版、无截断/溢出、通知刷新广播后更新正常；涉及数据映射时补 `WidgetDataMapperTest` / `FocusWidgetTextFormatterTest` 断言。
- 提交前：确认相关单测通过、`assembleRelease` 含完整 `lintVital` 通过、版本号递增并重启局域网分享、回报版本/URL/SHA-256，最后仅按用户授权提交/合并/推送。
