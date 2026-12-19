# Cadence 项目状态

> 更新：2026-12-19 · 分支 `feat/blur-ui-redesign`（基于 `main` `9289c8e`）· 当前版本 **1.10.1 / versionCode 88**（2×2 专注小组件短课名自适应放大：单行宽度上限内充分利用留白，未推送、未合并）

## 1. 当前快照

| 项 | 状态 |
| :--- | :--- |
| 仓库 | https://github.com/FloppyPuff/Cadence（Public，默认 `main`） |
| `main` | `9289c8e`（与 `origin/main` 同步，含 `1.6.7 → 1.7.5`） |
| `feat/blur-ui-redesign`（当前） | 基于 `9289c8e`；P1–P3 背景模糊重构 + 1.9.1 修复 + 1.9.2 加固 + 1.9.3/1.9.4 性能优化均已本地提交，**待真机验收后经确认合并/推送** |
| `feat/ui-design-optimization`（本地） | 关联 worktree `C:/Users/fjh28/orca/workspaces/Schedule/archerfish`，工作区干净，未设置上游 |
| 工作区 | `D:/DesktopFolder/Code/Schedule`（当前分支）与上述 archerfish worktree |
| 技术矩阵 | AGP `9.1.1` · Kotlin `2.4.10` · Compose BOM `2026.09.00`（`compose.ui 1.12.1` / `material3 1.4.0`）· `minSdk 26` / `targetSdk 35` / `compileSdk 37` · Java 17 |
| 最新验证 | `testDebugUnitTest` **41 类 / 264 tests / 0 failures / 0 errors**；`assembleRelease`（含 `lintVitalRelease` + R8）**BUILD SUCCESSFUL**，零新增告警 |
| APK | `app/build/outputs/apk/release/app-release.apk`（11,297,521 bytes / 10.77 MiB；`1.10.1` / `88`） |
| 真机状态 | 1.9.2–1.9.4 已在 PMW110 部分验收：浅/深模式毛玻璃、滑块边界、今日页/回到今日、长按上下文菜单、周次底部抽屉、新建课程容器进出、移除动画降级、字体切换通过；Perfetto 系统轨迹确认 1.9.3 仅 1 帧 App Deadline Missed；小组件/其余交互动效待验收（见「下一步」） |

### 局域网分享

- 下载页：http://10.33.3.248:8080/hlutnrn3qi/ （当前 **1.10.1** / `88`）
- 直链：http://10.33.3.248:8080/hlutnrn3qi/Cadence-1.10.1-release.apk
- SHA-256：`7366D4073BDC3D15882ED1B16062ECDA2ED9CF937773AA18C5539B520B655A8B`
- 服务目录：`%TEMP%\opencode\cadence-lan-share`（监听 `0.0.0.0:8080`，token `hlutnrn3qi`，`--public-host 10.33.3.248`，过滤 `198.18.*` fake-ip）

### 交接文档与关键资源

- 交接文档：`C:\Users\fjh28\.gemini\antigravity\brain\09e38761-34a5-410f-8200-55ca799a20c5\cross-agent-handoff.md`
- 字体：`res/font/google_sans_flex.ttf`、`licenses/OFL-GoogleSansFlex.txt`（v5.000，SIL OFL 1.1）；保留 `space_grotesk*.ttf` 与 `licenses/OFL-SpaceGrotesk.txt`
- 组件 / 资源：`CadenceGlassBackdrop`、`LinenGlassScaffold`、`ChristmasSnowOverlay`、`LinenFloatingTabBar`、`LinenSegmentedPillRow`、`LinenSlider`、`LinenDatePickerDialog`、`CourseContextGlassSurface`、`WindowBlurBackdrop`、`CourseGlassActionMenu`、`ContinuousRoundedCornerShape`、`widget_inner_card_*.xml`、`widget_edge_auto.xml`
- 测试：`CadenceGlassBackdropTest`、`LinenSliderMathTest`、`LinenDatePickerDialogTest`、`TransitionRefactorMathTest`、`CourseGlassActionMenuGeometryTest`、`ContinuousRoundedCornerShapeTest`、`TypographyFontSystemTest`、`FocusWidgetTextFormatterTest`

## 2. 当前版本变更（1.7.5 → 1.10.1）

- **1.8.0–1.9.0 · 全局实时背景模糊 P1–P3**
  - **自研零依赖硬件毛玻璃引擎**（`CadenceGlassBackdrop`）：API 31+ 单通 GPU 链式高斯模糊（`24–34dp`）+ Vibrancy 提色（浅色 `1.42×` / 深色 `1.52×`）+ 邻域过采样防黑边 + 左上漫反射与 45° 镜面微描边；`localPositionOf` 坐标换算兼容 `0.95×` 景深缩放；严格兄弟采样 + `isRecordingSource` 防 Vulkan 自引用锁；`0.5×` 半分辨率全屏模态遮罩模糊 `cadenceGlassScrim`；API < 31 / 减弱动态效果 / 关闭开关零开销回退。
  - **全局「背景模糊」开关**：DataStore `glass_blur_enabled`（默认开启）贯通 `MainActivity`、`WidgetConfigActivity`、`LinenCobaltTheme` 与「设置 → 外观与主题 → 主题」。
  - **P1 常驻壳层**：底部悬浮胶囊 Dock、今日页日期/周历栏与「回到今日」、周课表星期栏与「回到本周」（360ms 退场延迟暂停防闪）、设置折叠顶栏。
  - **P2 瞬态浮层与 10 个二级页**：`LinenModalBottomSheet`（全屏 `16dp` + 抽屉 `34dp`）、`LinenModalDialog`（全屏 `22dp` + 卡片 `32dp`，含日期/时间选择器）、`LinenToastOverlay`（根级按需录制源 420ms 退场防闪）、`LinenGlassScaffold` 统一覆盖 10 个二级页顶栏及详情/PDF 吸底栏与页内抽屉/弹窗。
  - **P3 合轨与精修**：长按上下文菜单（`CourseContextGlassSurface` + `requestCourseMenu`）与模糊开关合轨；自定义壁纸与圣诞雪幕下 `WeekScheduleTopBar` 透明/柔透衔接；新增 `CadenceGlassBackdropTest`。
- **1.9.1 · 修复**
  - 玻璃层先铺不透明画布色托底 + `0.5×` 半分辨率 + `clip`，修复下方锐利内容穿透；滚动/翻页在绘制期同步失效重录；顶/底栏去白色对角高光与顶边白线，未滚动时保持纯纸色。
  - `LinenSlider` 拖拽改增量累加逐帧钳位，拇指放大 `1.12f` + 临界阻尼 spring，位置钳制在控件宽度内。
- **1.9.2 · 代码复查加固（待真机确认）**
  - 抽取 `sliderFractionOf` / `sliderAdvanceValue` / `sliderHapticBucketOf` / `sliderThumbLeftPx` 与 `computeGlassBlurLayerGeometry` / `glassHalfResBlurRadiusPx` 纯函数。
  - 修复滑块 `NaN` 输入与非法桶数为 0 的边界、抬手末帧位移补算、取消/中断拖拽时补发 `onValueChangeFinished`；新增 `LinenSliderMathTest` 与玻璃几何/半径用例（+12 tests）。
  - 已知非阻塞告警：`ReminderScheduler.kt` 三处 `Notification.Builder` 弃用、`CadenceApp.kt` `TRIM_MEMORY_RUNNING_LOW` 弃用。
- **1.9.3 · 性能优化（真机已验证无回归）**
  - **关闭模糊 / 移除动画 / 全屏二级页不再全屏离屏录制**：移除 `mainGlassBackdrop` 的 `alwaysRecord` 强制录制路径，`cadenceGlassSource` 仅在模糊真正可用时录制并尊重 `isPaused`；关闭模糊时滚动 GPU 开销显著下降（模糊关实测 120Hz 滑动手势 legacy Janky 由 31.14% 降至 1.79%–8.04%，达到 `<= 10%` 基线）。
  - **滚动期源层录制节流**：新增 `MainGlassScrollTracker.isScrolling`、`CadenceGlassBackdropState.activeScrollProvider` 与纯函数 `shouldThrottleGlassSourceRecord`，滚动期间全屏源层重录由 120Hz 降至约 60Hz（跳过隔帧），静止/滚动结束立刻强制刷新最终帧；覆盖主壳 Dock、周课表星期栏/课表页、「回到今天」、设置顶栏。长按上下文菜单截帧仍与滚动后最终画面一致。
  - **玻璃面模糊层降采样**：`GLASS_SURFACE_RECORD_DOWNSCALE` 由 `0.5×` 调至 `0.25×`（按比例缩放模糊半径，等效视觉半径不变），单面 RenderEffect 模糊像素量降约 75%；真机滑动手势 `gfxinfo` 模糊开 GPU `issueDraw→swapBuffers` 中位数约 `3.29ms`（优化前 `3.73ms`），整帧中位数 `~10.8ms`，p90 `~12.6ms`，modern Janky 0%–0.9%。
  - 新增 `shouldThrottleGlassSourceRecord` 单测；`testDebugUnitTest` 37 类 / 243 tests。
- **1.9.4 · Android CLI / Perfetto 性能验证与飘雪微调**
  - 使用 `android profiler systemtrace`（graphics + cpu 预设）抓取 PMW110 8 秒系统轨迹并用 PerfettoSQL 分析（app 进程 783 帧，平均 9.49ms，最大 16.1ms）：`Compose:recompose` 仅 8 次（8 秒内），主线程 `traversal` 平均 1.44ms、`Record View#draw()` 平均 0.57ms；瓶颈集中在 RenderThread `Drawing` 平均 4.87ms。FrameTimeline 判定 **仅 1 帧 `App Deadline Missed`**（0.13%），244 帧 `Buffer Stuffing` 与 SurfaceFlinger 在 `NextFrameInterval 120Hz/60Hz` 间切换有关；其余 532 帧为正常。`gfxinfo` 的 legacy Janky 高比例不能等同于应用掉帧。
  - `ChristmasSnowOverlay` 循环内 `.dp.toPx()` 全部换成预计算 `pxPerDp` 乘法，降低每帧飘雪算力开销；尝试给飘雪加独立 `graphicsLayer` 隔离，但 Perfetto 复测发现帧均耗时由 9.49ms 退化到 12.25ms、Buffer Stuffing 增至 676 帧且新增每帧 `149x314` Mask 纹理上传，已回退该方案。
  - 另用 `android analyze --analysis optimization` 校验 Release APK：R8 Full Mode 开启、85.04% 混淆、未压缩 Dex 5.47MB。
- **1.9.5 · 底部悬浮 Tab 栏路线 B「极简深墨锚点」重构**
  - 体量：外壳 `56.dp`（原 `62.dp`）、内边距统一 `4.dp`、选中胶囊 `48.dp` 同心圆角；选中宽 `90.dp`（原 `114.dp`）、未选中 `54.dp`；默认外宽约 `206.dp`；图标盒 `21.dp`、间距 `6.dp`、`13.5sp SemiBold`；未选中热区宽度 ≥54dp、高 56dp。
  - Token：新增 Tab Dock 专属 `tabDockBorder / tabDockSelectedTop / tabDockSelectedBottom / tabDockSelectedRim`，更新 `tabSelectedFg / tabUnselectedFg`，不修改共享 `anchorGrad*`（保护 CTA / Hero 珍珠白锚点）。浅色选中为带主题色温深墨（雾紫 `#272235→#1D1929`、黑白 `#20283A→#161E28`、圣诞 `#204235→#142F25`）；深色选中为克制暗浮层（雾紫 `#312B42→#272236`、黑白 `#273346→#1D2532`、圣诞 `#2A3C35→#202C27`）。
  - 外框：浅色 `0.9dp` 主题色温浅灰描边（雾紫 `#E7E3F3` / 黑白 `#E2E8F0` / 圣诞 `#E5E0D6`），深色 `0.65dp` White 9%；阴影收紧至 `10.dp`、浅色 `6–8%`、深色更克制；`FLOATING_DOCK` 玻璃预设去白色镜面 rim 改由主题描边收口；关闭模糊浅色底 `0.97`、深色底 `0.94`。
  - 遮罩：`LinenBottomDockScrim` 在 104dp 内从 Transparent 过渡到纸色 `92%`（玻璃开启）/ `100%`（关闭或减弱动态效果），导航栏条带 `95%–100%` 纸色收口，不可点击不拦截触摸；三页继续共用 `LinenBottomDockContentSpacer`（nav + `132dp`，覆盖新公式 `56+12+24=92dp`）。
  - 图标：`CadenceNavIcons` 线宽 `1.5 → 2.1` 视口单位（21dp 盒约 `1.84dp`），放大课表 2×2 宫格光学包围盒，设置齿轮 `iconScale 0.95`；新增 `TabDockPaletteTest` 校验 6 套色票选中/未选中对比度与共享锚点不被误伤（38 类 / 244 tests）。
  - 真机 PMW110 已截图复核 圣诞/雾紫/黑白 × 浅/深共 6 套；容器过渡深色特判下沉淡出统一为与浅色一致的轻微景深跟随。
- **1.9.6 · 底部 Tab 栏动效几何同步与细节精修**
  - **单一连续几何源**：新增 `FloatingTabBarMath.computeGeometry` / `iconOverlapRatio` / `labelRevealProgress`；删除独立直跳 `jumpProgress` 状态机，三槽位宽度/位置与选中胶囊边界由同一进度在单次自定义 `Layout` 绘制阶段同步解析；任意进度总宽恒定、整数进度胶囊与选中槽位边界严格重合。
  - **重叠着色 + 居中动态排版**：新 `TabBarContentLayer` 先画胶囊、图标/文字始终画在其上方不裁剪；图标按真实包围盒与胶囊实时区间重叠比例做 `lerp(inactive, selected, overlap)` 前景插值，并用矢量 Painter 交叉变形；文字占位与透明度绑定 `expandProgress` 后半段曲线（`(expand-0.55)/0.45`），未展开时占位归零且图标在槽位内水平居中，消除空胶囊与残字折行。
  - **快速连点与跨页同步**：`CadenceRoot` 点击切页单一可取消 `tabSwitchJob` 立即取消旧 `animateScrollToPage` 并从当前位置直投新目标；新增 `isTapPagerDriven` 让点击切页期间底栏由 Pager 连续进度驱动（与 `PagerSnap` 完全同步），保留页面手滑跟手、底栏拖拽、3 档速度与移除动画。
  - **视觉细节**：深色选中胶囊描边改 `White 15% → 4% → Transparent` 顶亮底隐渐变；`LinenBottomDockScrim` 高度 `104dp → 120dp` + 多段缓动停靠点（玻璃开底部 95%/回退 100%）；黑白浅色外层表面 `#F3F3F7 → #FFFFFF`。
  - 新增 `TabDockGeometrySyncTest`（5 用例）+ 更新 `TabDockPaletteTest`；`testDebugUnitTest` 39 类 / 249 tests；PMW110 真机已验证深/浅渲染、连续快点 Today→Settings→Today 最终落位正确、跨页中间态胶囊与页面对应同步。
- **1.9.7 · Tab 栏连续快点竞态修复 + 中点胶囊呼吸收缩**
  - **点击跟手序号闸门**：新增 `ui/navigation/TapSwitchDriveGate.kt`（单调 `token` + `isDriven`），`CadenceRoot` 每次点击切页自增 `tapSwitchToken` 并捕获局部 `token`，`finally` 仅 `isCurrent(token)` 时释放 `isTapPagerDriven`，取消旧协程无法误清新任务标志；用户横向拖动 Pager（`settledPage == SETTINGS` 可介入区）与底栏拖拽介入时统一取消 `tabSwitchJob`、递增令牌并交还手势；拖拽松手/非点击切页统一走 `beginNonTapDriven` 清标志。
  - **呼吸收缩几何**：`computeGeometry` 新增 `compactPillWidthPx` 与 `breathFactor`，`breath = 4 t (1-t)`（`t = smoothStep(frac)`，C¹ 连续），`pillWidth = lerp(selectedWidth, compactPillWidth, breath)`（`compact = 52dp` > 48dp 胶囊高度），中心按同一 `t` 在相邻整页静止中心插值；中点胶囊 52dp 居中落在两枚 21dp 图标之间，图标重叠比由 ~93% 降至 ~2.4%；速度拉伸按 `1 - breathFactor` 克制避免中点再次拉宽。
  - 新增 `TapSwitchDriveGateTest`（3 用例）+ 更新 `TabDockGeometrySyncTest`（中点宽度/对称/低重叠、C¹ 边界、全区间边界合法）；`testDebugUnitTest` 40 类 / 253 tests；PMW110 真机验证快速连点落位正确、深浅渲染正常。
- **1.9.8 · 底栏横向拖拽实时齿轮咬合联动 Pager**
  - 拖拽期间底栏 `dragProgress` 为唯一数据源（保留越界橡皮筋 / 跨槽触感），通过新回调 `onDragProgressChanged` 单向实时镜像到 `HorizontalPager`；采用 Compose Foundation 1.12.1 同步 API `pagerState.requestScrollToPage(page, offsetFraction)` 逐帧同步，无协程风暴；移除拖拽中的整数跨档 `navigateToTab(liveDragSwitch)` 旧链路。
  - 新增纯函数 `mapContinuousProgressToPager(progress, pageCount)`（`ui/navigation/TabPagerProgressMapping.kt`）：钳制进度、最近整页 + `offsetFraction ∈ [-0.5, 0.5]`，还原 `page + offset ∈ clampedProgress`。
  - 松手交接：`TapSwitchDriveGate.beginPagerSyncedSettlement()`（新受控驱动态）；底栏在松手前把末帧连续进度镜像至 Pager；非越界且需吸附时底栏交出自身弹簧，由 `navigateToTab(fromDragRelease = true)` 以 Pager 同步吸附驱动（`isTapPagerDriven` 跟手，零回跳干等）；越界橡皮筋区或恰好整页落位时 Pager 已在边界，底栏仅执行自身回弹；减弱动态效果直接无过冲落位；`pagerExactAtTarget` 静默对齐 `activeTabIndex` 不启多余动画；点击/拖动/页面横滑介入继续通过 `TapSwitchDriveGate` 令牌抢占。
  - 新增 `TabPagerProgressMappingTest`（4 用例）+ 扩展 `TapSwitchDriveGateTest`（+2 用例：松手吸附被点击/二次拖拽/页面手滑介入打断防误清）；`testDebugUnitTest` 41 类 / 259 tests；PMW110 真机验证底栏拖拽时页面实时跟手滑动、松手落位到设置/越界回弹停留正常、无异常。
- **1.9.9 · 2×2 专注小组件空态/下节预告重排**
  - `FocusEmptyCard` 在「已上完 / 今日无课 / 放假」空态有下节预告时重新分配 2×2 内卡空间：顶部改为「课程色标 + 下节 · 星期」并右对齐开始时间（宽度 ≥ 200dp 才展示起止区间，2×2 下避免「下节 · 周二」被挤成省略号）；课名按长度自适应放大（最长 17sp）并补显教师；底行左「楼栋前缀 + 大号等宽教室」胶囊、右「节次范围」胶囊，两侧撑满不再留大片空白。
  - `NextUpcomingSummary` 补充 `endTimeText` / `teacher` 字段并在 `WidgetDataMapper.findNextUpcomingCourse` 填充；教室拆分为小号楼栋前缀与大号房号主体（`splitRoom`）；新增 `nextUpcomingSummary` 单测字段断言。
  - 保留托盘/同心圆角内卡、描边、12h 兜底刷新与 4 款小组件配色体系不变；PMW110 真机验证 2×2 小组件下节预告排版完整无截断；`testDebugUnitTest` 41 类 / 259 tests；`assembleRelease` 通过。
- **1.9.10 · 2×2 专注小组件浅/深灰底胶囊右侧裁切修复**
  - `FocusEmptyCard` 新增窄卡判定（`width < 170dp`）与内边距收紧，底行改为教室胶囊 `defaultWeight()` 吃满剩余宽度 + 固定 4dp 间距 + 节次胶囊，节次灰底/暗底圆角完整落在内卡片安全区内，不再顶出右边界被裁切。
  - 窄卡下同步收紧教室/节次胶囊字号、水平内边距与房号截断预算；PMW110 真机浅色/深色双模式截图验收底行双胶囊圆角完整、右边距一致；`testDebugUnitTest` 41 类 / 259 tests；`assembleRelease` 通过。
- **1.10.0 · 2×2 专注小组件 v2 降噪重构**
  - **顶栏简化**：日期去掉圆角胶囊改为纯文字（13sp 等宽粗体 + 9.5sp 星期，左缩进 4dp），并新增 `WidgetFocusProjection.todayDate` 始终锚定今天（自动切明日时不再把顶栏日期跳成明天）；仅 `IN_PROGRESS` 保留强调色胶囊，`UPCOMING` 改主色纯文字，自动切明日改「明日首节」，`ENDED` 顶栏留空避免与内卡重复。
  - **去重复微标与教师行**：删除 `FocusTypeBadge`（理论/实验文字徽标）与 Hero/预告教师行；实验课改用顶行 4.5dp 绿点 + 绿色楼栋前缀标识；Hero 节次上移顶行右侧，预告卡统一用 `nodeRangeText`（`1-2节` / `9节`，新增 `NextUpcomingSummary.nodeRangeText` 与 `sectionRangeToNodeText` 兜底）。
  - **统一三段式骨架**：Hero 与下节预告共用「顶行元信息 → 课名 1–2 行 → 底部教室行」；删除预告卡双胶囊与「下节 ·」前缀，课名基准字号按长度 13–16.5sp 自适应；新增 `FocusV2RoomRow` 底对齐教室行（无胶囊外壳，长楼栋名完整保留并按前缀宽度收字号，前缀 pill 底部对齐），彻底消除两行长课名 + 有教室的底行溢出及长楼栋名截断。
  - **特殊空态精简**：`NOT_STARTED` 改大号等宽数字「9 天」+「距开学」；`DAY_OFF` 主标题直写节日/事件名（`resolveDayOffFallbackCopy` 从 `swapReason` 提取主段并去「放假/停课」尾缀，仅调休补副标「调休」）；`ENDED` 仅内卡「本学期已结课」；未创建课表文案加重至 Bold。
  - 扩充 `FocusWidgetTextFormatterTest`（状态文案 / 放假文案解析 / 节次文案 +3 用例）并补充 `WidgetDataMapperTest` 的 `todayDate`、`nodeRangeText` 断言；`testDebugUnitTest` 41 类 / 262 tests；PMW110 真机浅/深色验证新三段式预告卡排版；`assembleRelease` 通过。
- **1.10.1 · 2×2 专注小组件短课名自适应放大**
  - 新增纯函数 `nextUpcomingTitleFontSize` / `heroTitleFontSize`：按组件实测内容宽度与课名视觉字宽，在**不换行、不产生孤字**的前提下把 ≤7 个全角字宽的短课名放大到单行上限——4–5 字最高 `21sp`（吃满纵向留白）、6 字约 `17.5sp`（如「人工智能导论」填满 107dp 单行）、7 字自动回落 `15sp`；`fontDelta` 正值同样被宽度上限钳制，不会溢出。
  - 长课名保持原两行安全字号（Hero 13–16.5sp / 预告 13.5–14.5sp），无教室与 compact 模式继续走各自安全分支；同步替换 v2 Hero 短标题字号规则。
  - 扩充 `FocusWidgetTextFormatterTest`（+2 用例）；`testDebugUnitTest` 41 类 / 264 tests；PMW110 真机浅/深色验证「人工智能导论」标题放大后单行贴合卡片宽度、无裁切；`assembleRelease` 通过。

## 3. 当前能力基线

### 数据与离线

- 纯本地离线优先：`AndroidManifest.xml` 不声明 `INTERNET`，无网络请求、埋点、广告或厂商推送 SDK。
- Room v3（6 表）保持 `courses` / `course_time_nodes` 关系与外键级联；调休只写 `schedule_swaps`，读取时非破坏性重定向；冲突判定过滤已结束 / 非本周课程。

### 视觉与组件

- **Linen Cobalt**：`SOFT_BENTO`（雾紫）/ `PURE_MONO`（黑白）/ `CHRISTMAS`（圣诞北欧冬日）三套明暗配色（6 套色票）+ 圣诞 120Hz 双层夹心预烘焙柔光飘雪层（独立 `christmas_snow_enabled`）；展示字体支持 `Space Grotesk`（默认）/ `Google Sans Flex` 运行时切换（`LinenDisplayFont` DataStore + `LocalLinenTypography` / `LocalDisplayFontFamily` + `tnum`，入口「设置 → 外观与主题 → 主题」带实时预览）；中文正文 `LinenUiFont`、等宽 `LinenMonoFont`；Glance 小组件支持 `CHRISTMAS` 材质并随系统联动。
- **连续圆角与无横线体系**：`ContinuousRoundedCornerShape`（smoothing `0.6f`、最小平滑半径 `8dp`、32 项 Outline 缓存）；11 个二级/工具页统一 `LinenSecondaryTopBar`（滚动 >6dp 触发 0.65dp hairline 160/110ms，预览页固定不显线）；`LinenInsetDivider` / `LinenFullDivider` 清零（保留并 `@Deprecated`），改用 `cardListVerticalPadding 6dp / cardBlockGap 20dp / cardSectionLabelGap 8dp / cardActionGap 16dp / multiLineRowVerticalPadding 13dp`；`LinenListRow` / `LinenSwitchRow` 按压高亮水平 6dp / 垂直 2dp 内缩 `ContinuousRoundedCornerShape(18dp)`；`LinenSliderRow` 垂直内边距 12dp；PureMono 浅色中性卡片操作按钮底为纯白。
- **今日页**：`TodayScheduleScreen` 固定单行日期 + 周次胶囊页头、无卡片 7 日周历条、`TodayAmbientGlow` 晨昏微光；「晨昏 Bento」线性时间光谱（08–20，晚于 20:00 扩至 22:00）、语境化标题/KPI、课程色卡片、实验语义胶囊、完成态弱化、下个有课日预告；「时空折叠」过去日归档、已完成折叠条与回顾行、Hero 焦点卡（浅色曜石黑 / 暗色零描边炭灰 + 左侧 4dp 色条 + 极轻顶光）、无悬空尾线时间轴；空态按今天/过去/未来切换副文案；非今日页保留「回到今日」悬浮胶囊。
- **课程详情页**：`CourseDetailScreen` 课程色 Hero、双列等高 Bento 时间/教室卡（1.18/0.82，教室点击复制）、无横线元数据卡 + 动态周次光谱条（当前周刻度对齐、防碰撞）、单行底部操作区（编辑胶囊 + 54dp 无框中性删除圆钮 + 危险红图标）；Toast 底距 92dp。
- **上下文菜单**：`CourseGlassActionMenu` + `CourseContextGlassSurface`；Z=0 页面截帧排除底栏（400px / radius 10 / 3-pass / `FilterQuality.High`，失败回退 `captureBlurredWindowBackdrop`）；烟熏/白玻璃渐变 + 左上 Sheen + 45° 高光描边 + 洞外柔影；232dp 紧贴布局 + `anchorTouchPoint` 对齐 + 动态 `TransformOrigin`；双通道动画、锚点回弹、一指扫选（`GlassMenuSwipeState` + 根 `PointerEventPass.Initial`）、分级触感；按住拖拽 `tanh` 橡皮筋（`6dp/105dp`、`8dp/120dp`）+ 底图反向平移与微拉伸（`maxStretch 0.024f`），松手 `damping 0.62 / baseResponse 0.26s` 回正；聚光主体 `1.25dp` 主亮边 + 洞外柔光晕。
- **弹窗与底栏**：`LinenModalBottomSheet` / `LinenModalDialog` 以硬件 `GraphicsLayer` 快照退场，首帧卸载交互子树消除触控空窗；底部 Dock 为无界渐隐悬浮胶囊（选中墨黑/反色胶囊丸 + 实心图标与标签，未选中仅图标）；菜单激活 140ms 独立淡出；拖拽越界 `tanh` 橡皮筋（`DRAG_MAX_OVERSCROLL_SLOTS = 0.35f`）、外轨位移上限 `7dp`、横向拉伸 ≤ `2.2%`、纵向 `1/sqrt(s)`，释放 `damping 0.62`；胶囊按压 `0.97`、拖拽 `1.035`。
- **其他视觉**：顶光卵石材质 `linenPebbleSurface`、顶栏聚合胶囊、分段滑块物理拖拽（`0.97 → 1.035` + `SEGMENT` 触感）、连续移动日期条、统一状态徽标；三 Tab 底栏点击统一走 HorizontalPager `PagerSnap`。

### 动效体系

- `CadenceMotion` 双轨：空间弹簧 `response + damping`，特效 Tween；三档速度 `SNAPPY 0.78 / SMOOTH 1.00 / ELEGANT 1.18`，系统「移除动画」由 `ReducedMotion` 单独降级。
- 空间 Token：`Interactive(.18,.88)`、`Micro(.24,.84)`、`Compact(.31,.86)`、`PagerSnap(.33,.98)`、`Surface(.36,.95)`、`ContainerEnter(.285,1.00)`、`ContainerExit(.335,1.00)`；按压下沉 `0.15s / .95`、`motionPressScale 0.965f` + 3D 压感倾斜（`maxTiltDeg 2.2°`、`cameraDistance = 14 × density`），`PointerEventPass.Final` 检测 MOVE 被消费即取消。
- **果冻跟手物理**（`JellyPhysics` / `JellyTouch`）：`Circular 4dp/84dp/0.030/1.025`、`TopBarCapsule 4.5dp/95dp/0.024/1.02`、`WideButton 3dp/72dp/0.016/0.98`、`CardAction 3.5dp/75dp/0.020/0.98`；位移单通道绘制态读取（零每帧协程），释放速度 `±maxOffsetPx × 12 px/s`，弹簧 `damping 0.68 / baseResponse 0.24s`；支持多指 / `CANCEL` 取消回弹与 `scrollSafe` 让位；周视图三键胶囊使用单 `JellyTouchState` 整体跟手。
- **容器变换**：双控制器 `primary(Z=1)` / `editor(Z=2)`，多 Session 并行（收尾上限 3）；场景 A 目标 1:1 不缩放 + 错峰淡变，场景 B 不透明底板混色 + 目标 `0.84→1.0`；景深缩放 `0.945f`、预测性返回 `0.88f`、关闭阈值 `0.003f`；`isClosing` 立即放行触摸、预测性返回速度钳制 `[-1.6f, 0f]`；主题切换时刷新锚点并重录源快照。

### 提醒、小组件与深链

- 链式精准提醒：`USE_EXACT_ALARM`（`maxSdkVersion=32` 保留 `SCHEDULE_EXACT_ALARM`），省电单闹钟触发后再排，禁止 `setAlarmClock`；`BootCompletedReceiver` / `AppUpdateReceiver` / `CadenceApp.reconcileScheduledWork()` 自愈。
- 流体云：`POST_PROMOTED_NOTIFICATIONS` + `Notification.ProgressStyle`；`LiveUpdateStateMachine` / `LiveUpdateFormatter` 收口状态与文案；`deleteIntent` + 延迟恢复 + 活跃期 `START_STICKY` 自愈（ColorOS 需允许自启动）。
- 4 款 Glance 小组件：`FocusNext` / `TodayList` / `DualDay` / `WeekGrid`；日/夜双色票自动跟随系统；`TodayList` 今日无课或结束自动切明日；超过 10 子节点按 `chunked(8)`；支持深链定位日期。
- 深链冷启动：`openImmediate()` 首帧全屏落位 + 纸面遮罩；返回走标准收起并绑定今日页锚点。

## 4. 下一步

1. **PMW110 真机验收（优先）**
   - 已通过（1.9.2，2026-12-19）：周课表星期栏滚动时下方课程虚化为柔和色雾（浅/深）；设置顶栏毛玻璃；课程详情底栏无白线/左上白晕；Dock 浅/深玻璃；外观滑块拖过右端点后反向立刻下降（100% → 88%，无越界欠账，拇指不出卡片，已恢复 100%）；今日页日期栏与「回到今日」胶囊玻璃；长按课程上下文菜单（底图整屏虚化 + 玻璃菜单卡）；周次选择底部抽屉（整屏虚化 + 玻璃抽屉）；新建课程容器变换打开/返回无残影；系统 `animator_duration_scale=0` 时正常回退纯色顶栏（已恢复 1）；`Google Sans` / `Space Grotesk` 切换实时生效（已恢复 Space Grotesk）；深浅模式、字体、模糊开关均已恢复原状。
   - 1.9.3/1.9.4 性能结论：`gfxinfo` 模糊关 3 轮 legacy Janky 1.8%–8.0%（达标）；模糊开 3 轮 50th 10–11ms / 90th 13ms / legacy 34.8%–48.2% / modern 0%–0.9%。Perfetto 系统轨迹证明应用真正迟到帧仅 1 帧（其余 `Buffer Stuffing` 来自 SurfaceFlinger 刷新率切换），无需再为 legacy 口径牺牲毛玻璃观感；如需进一步省电可评估飘雪在静止/低电量时降低帧率。
   - 待验收：4 款 Glance 小组件（本次桌面页未定位到已添加实例）浅/深切换、三 Tab `PagerSnap`、果冻跟手、上下文菜单按住拖拽橡皮筋、分段滑块、3D 倾斜、多 Session 抢占、预测性返回手势、弹窗退场、1.9.3 浅/深毛玻璃视觉抽查（已抽查浅色课表/上下文菜单，待抽查今日页与二级页）。
2. 真机通过后把结论追加到本文件，并按需重打 `assembleDebug` / `assembleHarness`。
3. 合并 / 推送 `feat/blur-ui-redesign` 前须用户明确同意，先 `git fetch origin` 并核对 `git status -sb`。
4. 补 README 截图（今日 / 课表 / 设置 / 课程详情 / 小组件），替换占位说明。
5. 可选：用 `CadenceLineIcons` 替换剩余 `material-icons-extended` 图标，降低 Debug dex 与 APK 体积。

## 5. 锁定决策与红线

- 纯本地离线优先：不声明 `INTERNET`，禁止网络请求、埋点、广告与厂商推送 SDK。
- Room v3（6 表）不可扁平化；调休只写 `schedule_swaps`；冲突判定过滤已结束 / 非本周课程。
- 流体云严格使用原生 `POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`；链式单闹钟使用 `setExact`，禁止 `setAlarmClock`。
- 底部 Tab 为「无界渐隐悬浮胶囊 + 墨黑/反色选中胶囊」；三段式 Z 轴容器与 `settledPage` 手势隔离不可破坏；「回到今日」悬浮胶囊不可移动 / 改样式 / 改显隐逻辑。
- 展示字体通过 `LinenDisplayFont` + `LocalLinenTypography` 动态切换，中文 `LinenUiFont` 与等宽 `LinenMonoFont` 不替换；Google Sans Flex 使用官方 OFL 1.1 资源并保留许可文件。
- `LinenGlassSurface.kt` 保持既有 Toast / Dialog 行为；上下文菜单玻璃材质单独封装为 `CourseContextGlassSurface`；玻璃浮层必须是源容器的兄弟，不得嵌进 `cadenceGlassSource` 子树。
- 日常构建保留 Gradle daemon + configuration cache；不用 `clean` 解决缓存问题；`--no-daemon` 仅用于 CI 或冷启动复现。
- 未经用户确认不 push、不重置分支历史、不更换签名；不改数据库 Schema / Preference Key / 路由参数 / 签名配置。
- 仓库不写临时脚本 / 截图 / 交接草稿；临时产物统一放 `%TEMP%\opencode` 等仓库外目录。
- **每轮构建通过后自动刷新局域网分享，且版本号必须单调递增**：同步递增 `app/build.gradle.kts` 的 `versionName` 与 `versionCode`（至少 +1），并向分享服务传相同的 `--version` / `--version-code`；回报 `versionName`、`versionCode`、下载页、直链与 SHA-256，不分享过期 APK。
- PMW110 真机 `adb shell input tap/swipe` 使用物理像素坐标。

## 6. 验证与发版

```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin     # 内循环；纯 UI 可追加 -x kspDebugKotlin（未改注解时）
.\gradlew.bat testDebugUnitTest      # 37 个测试类 / 243 tests
.\gradlew.bat assembleRelease        # 发版唯一命令（含 lintVital），约 1–2 分钟
adb install -r app\build\outputs\apk\release\app-release.apk
```

> 全量基准仅用于测量：`.\gradlew.bat clean assembleRelease --no-build-cache`。日常不要用 `clean`；更多分场景命令见 `AGENTS.md` 2.3。

## 7. 简史

- **2026-12-09**：流体云最小前台服务验收；零常驻 Alarm 路线标记 NO-GO。
- **2026-12-10**：今日 B/C 双版式、课程详情改版、底栏 C、2×2 小组件、DB v3。
- **2026-12-11**：CTA / 顶栏 / 底栏统一；周视图折跃与白屏收口；容器变换、Shared Axis、BottomSheet、微观残影收口。
- **2026-12-12**：`CadenceMotion` 全站收口；容器交接、景深、底栏退让与零命中布局修复；提交 `48a25e9`。
- **2026-12-13**：顶光卵石材质、顶栏聚合胶囊、方案 A Dock、高反差主视觉与明暗细节收口；GitHub 仓库发布、README / GPL-3.0 / OFL、AGENTS 分场景构建流程。
- **2026-12-15**：跨 Agent 主题 / 动效 / 2×2 小组件刷新合入 `9ebdf51`；深链冷启动直达与返程收起对齐；流体云自愈验收通过。
- **2026-12-16**：连续圆角 / 日期选择器 / 2×2 小组件重做；Space Grotesk、分段滑块物理与 `SEGMENT` 触感；作息模板列表与编辑弹窗对齐；弹窗退场快照化修复触控空窗；Release v34。
- **2026-12-17**：容器变换多 Session 并行、临界阻尼弹簧（Enter `0.285s` / Exit `0.335s`，ELEGANT `1.18x`）、预测性返回边缘重影修复；4 款小组件日/夜双色；上下文菜单无底栏截帧 + `CourseContextGlassSurface`；Jelly / 跟手物理与 `motionPressScale` 重构；三阶段连体卡片 / 无横线 / 滚动触发顶栏边界重构；长按聚光双层描边；上述改动合入 `d50f2f4` 并推送 `main`；课程详情页精修、像素收口与主题切换容器残影修复；三 Tab `PagerSnap` 统一；Space Grotesk / Google Sans Flex 字体切换；今日页双版式精修与暗色 Chronos Hero 零描边重构；课程详情删除圆钮去描边；新建课程去描边、课表课程块零描边重设计、大圆角引导条适配与滚动顶部柔和渐隐；长按选中态右下角圆头白色角标；时空折叠已完成时段独立胶囊行重排；Release **1.6.6 / versionCode 61**，`227 tests / 35 classes` / 0 failures。
- **2026-12-19（1.9.3/1.9.4）**：性能优化——移除主背景源强制全屏录制、玻璃源滚动期隔帧节流（约 60Hz）、玻璃面本地模糊层降采样至 `0.25×`；PMW110 120Hz 真机模糊关 legacy Janky 降至 1.8%–8.0%，模糊开 GPU 中位耗时降至 ~3.3ms；Android CLI + Perfetto 轨迹确认仅 1 帧 App Deadline Missed；飘雪循环去 Dp 换算（独立 graphicsLayer 实验退化已回退）；`243 tests / 37 classes`，Release **1.9.4 / versionCode 80**。
- **2026-12-19（1.9.5）**：底部悬浮 Tab 栏路线 B「极简深墨锚点」重构——外壳 56dp / 选中 90×48dp / 未选中 54dp；新增 Tab Dock 专属明暗语义 Token 与深色克制暗浮层；主题色温外描边 + 收紧阴影 + 92%–100% 底部渐隐遮罩；图标线宽与光学包围盒校准；`244 tests / 38 classes`，Release **1.9.5 / versionCode 81**。
- **2026-12-19（1.9.6）**：底部 Tab 栏动效几何同步——单一连续几何源 + 总宽守恒 + 重叠比例反色着色 + 文字展开曲线 + 图标动态居中；删除 jump 状态机；点击切页底栏跟随 Pager 连续进度并支持快速连点抢占；深色描边顶亮底隐、120dp 多段缓动遮罩、黑白浅色外层 `#FFFFFF`；`249 tests / 39 classes`，Release **1.9.6 / versionCode 82**。
- **2026-12-19（1.9.7）**：Tab 栏连续快点竞态修复（`TapSwitchDriveGate` 单调序号保护 `isTapPagerDriven`、Pager/底栏拖拽介入统一取消交接）+ 过渡中点胶囊呼吸收缩至 52dp（C¹ `4t(1-t)` 曲线、速度拉伸克制、中点图标重叠仅 ~2.4%）；`253 tests / 40 classes`，Release **1.9.7 / versionCode 83**。
- **2026-12-19（1.9.8）**：底栏拖拽实时齿轮咬合联动——`onDragProgressChanged` + `requestScrollToPage` 逐帧镜像驱动 Pager；新增 `mapContinuousProgressToPager` 与 `beginPagerSyncedSettlement`；松手末帧对齐并无缝交接 Pager 弹性吸附，越界橡皮筋仅底栏回弹；`259 tests / 41 classes`，Release **1.9.8 / versionCode 84**。
- **2026-12-19（1.9.9）**：2×2 专注小组件空态/下节预告重排——色标+星期+开始时间顶行、按长度放大课名 + 教师、楼栋前缀 + 大号教室胶囊与节次胶囊撑满底行；`NextUpcomingSummary` 补 `endTimeText`/`teacher`；`259 tests / 41 classes`，Release **1.9.9 / versionCode 85**。
- **2026-12-19（1.9.10）**：2×2 专注小组件窄卡底行权重分配与字号/内边距收紧，修复浅/深色下 `01-02` 灰底胶囊右侧被内卡片裁切问题；`259 tests / 41 classes`，Release **1.9.10 / versionCode 86**。
- **2026-12-20（1.10.0）**：2×2 专注小组件 v2 降噪重构——顶栏去日期胶囊并锚定今天、仅保留 `● 进行中`；删除理论/实验文字徽标与教师行，改绿点 + 绿色楼栋前缀；Hero 与下节预告统一三段式骨架（时间/节次 → 课名 → 底对齐教室），预告去双胶囊并统一 `nodeRangeText`；未开学改大号 `9 天`、放假直写节日名、已结课顶栏留空；`262 tests / 41 classes`，Release **1.10.0 / versionCode 87**。
- **2026-12-20（1.10.1）**：2×2 专注小组件短课名自适应放大——按实测内容宽度计算单行上限，4–5 字最高 21sp、6 字约 17.5sp、7 字回落 15sp；长课名保持两行安全字号且 `fontDelta` 受宽度钳制；`264 tests / 41 classes`，Release **1.10.1 / versionCode 88**。
- **2026-12-19**：全应用中文去 AI 味精简（`1.6.7`）；全站过渡动效补齐与周选择器迁移（`1.6.8`）；死代码清理与 `LinenCobaltComponents` 拆分减重 1,022 行（`1.6.9`）；`LinenSlider` 防误触横拖 + 步进微调、外观页三分栏与小组件样式页去壁纸重构（`1.6.10`）；顶部日期指示精修与今日页 7 日条指尖跟手拖选（`1.6.11–1.6.12`）；全局圣诞北欧冬日装扮、冬日课卡色族、4 款小组件联动与 120Hz 双层夹心预烘焙柔光飘雪层（含 10s 微风呼吸、切页扫风惯性与浅色课表顶栏轻雪幕，真机录屏验收通过）；Release **1.7.5 / versionCode 73**，`227 tests / 35 classes` / 0 failures；随后全局实时背景模糊 P1–P3（`1.8.0–1.9.0`）；玻璃层不透明托底 + 半分辨率修复锐利穿透与顶/底栏去白晕（`1.9.1`）；滑块增量累加钳位与拇指临界阻尼修复；纯函数抽取 + 边界加固（`1.9.2 / versionCode 78`，`242 tests / 37 classes`）。
