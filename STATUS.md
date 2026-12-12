# Current Status

## 交接快照（2026-12-11 · 分支 `feat/ui-polish`）

### 仓库
- HEAD：`feat/ui-polish` 分支本轮动效 Token 重构与容器交接修复提交，未 push。
- 工作区干净；本轮包含 `CadenceMotion` 物理 Token 体系、预测性返回与容器尾段收口。
- 验证：`compileDebugKotlin` / `assembleDebug`（D8）通过；`testDebugUnitTest` **169 tests / 0 failures**；`assembleRelease`（R8）通过，APK `2026-12-12 23:14`。
- **尚未真机验收**：`adb devices` 无设备，改动未安装到 PMW110。
- 局域网分享服务运行中：`http://10.33.3.248:8080/hlutnrn3qi/`（最新 APK SHA-256 `D9C1FD7233EDC7B9B302F67260802CE3E66F3676368BAC88DF5C12A481DE7DF5`）。

### 当前已落地
- **UI 统一**：主 CTA 48dp 胶囊；通栏次级按钮 44dp 胶囊；顶栏两级化（实心主操作 / 浅灰次级）；浮动底栏留白与 104dp 渐隐遮罩共享化。
- **今日 / 周视图**：今日页顶栏 `+` 统一为 38dp 圆形按钮，BENTO 两行标题与按钮垂直居中；课卡 Balanced 换行；教室号 ≤6 字符单行自适应；左侧色条间距 +0.5dp。
- **深色修复**：小组件壁纸切换胶囊跟随壁纸明暗；色板对勾固定白色；顶栏分割线统一；1–16 周选中块柔和炭灰底 + 主题描边；分段控件提亮；吸顶预览下方柔和渐隐。
- **底部 Tab**：液态弹簧 + 双层蒙版反色；中段收至 88dp、速度拉伸 11%、标签 `0.76 → 0.96` 出现；`0↔1` / `1↔2` 保留 `animateScrollToPage` 横向切页，`0↔2` 改为 50ms EffectsExit 快速淡出 → 静默切页 → 120ms EffectsEnter 淡入 + `0.988 → 1`，不再扫过中间课表；高频连点保留当前淡出进度，避免重新 snap 到 1 闪白。底栏跨格胶囊保留 jump 光斑并抑制中间标签；相邻切换与手动滑页不变。
- **周视图跨周跳转**：FAB「回到本周」、顶栏日历快捷（浏览其他周时上下文变为回到本周）、周次选择器及选择器内一键回本周统一走 `WeekJumpAnimator`；相邻周与跨周入场改用 `CadenceMotion.Spatial.Surface` 物理弹簧（随四档周期缩放），跨多周「旧周 EffectsExit 95ms 轻退（alpha 压至 0.05）→ 近乎透明静默切页 → 目标周 alpha 0.18 起步、EffectsEnter 110ms 拉满，位移/缩放走 Surface 弹簧」；OFF 档直接瞬时切页。所有逐帧属性在 `graphicsLayer` 绘制层读取，拖拽 / 再点击即时取消并复位。顶栏数字垂直滚轮与 ` · 非本周` 水平收放同步阶段 2；回到当前周时今日徽章在入场 67% 处微呼吸 + tick；FAB 点击即进入 `returningToCurrentWeek` 乐观隐藏（可见性改为 `currentPage != currentWeekPage && !returning`），完成或拖拽打断复位；FAB 与「回到今日」共享 `LinenFloatingReturnCapsule`（卡片面 + 细描边 + 6dp 轻阴影，0.92 缩放 + 8dp 右下出入场）。
- **今日容器变换**：页头 `+`（38dp 正圆 / 19f）、空态 `+ 添加课程` 胶囊（42dp / 21f）接入 `motionAnchor`，与 Chronos Hero、待上 Rail、已完成折叠行 / 全完成回顾行及 Bento 全部课程卡统一复用 `ContainerTransformHost` 与共享源坐标采集；`SharedMotionKeys.todayTopbarAdd(date)` / `todayEmptyAdd(date)` 日期级唯一 Key，避免日 Pager 预加载邻页覆盖；空态保存成功主动 `invalidateAnchor()`，删除 / 改期沿用 `CourseDetailScreen` 与锚点缺失兜底，回程不再飞向 `(0,0)`。同时修复新锚点在冻结期首次挂载不入表的问题，切日后首次点击也能精准起飞。
- **设置二级页与共享 BottomSheet**：作息时间编辑器改为下方的 Opaque Shared-Axis Push。新增应用内 `LinenModalBottomSheet`：保留最后内容快照至退场结束、统一遮罩 / 下拉 / 保存 / 系统返回通道、预测性返回下沉 24dp + 0.97 微缩、36×4 顶把手、Surface 弹簧入场 / ContainerExit 弹簧退场、0.34/0.52 遮罩与 0.968 背景景深；已迁移课表管理、调休、快捷课表切换与 PDF 修正 Sheets。打开课表编辑器时主动清除旧 Toast；弹窗通栏 CTA 全部确认为 `LinenPrimaryButton` WIDE（CircleShape / 48dp）。

- **容器几何比例映射**：`computeContainerRect` 使用 `computeGeometricAxisProgress(srcSize, dstSize, p)` 分别计算宽/高进度（`p^0.82` 的对数比例反推），`p=0` 严格源 Rect、`p=1` 严格全屏，低进度自动贴合源按钮/行真实宽高比；源快照改为 `curRect` 水平 + 垂直居中。圆角仍线性 `source → screen` 并按 `min(w,h)/2` 钳制。
- **容器 alpha 与源控件严格垫底**：容器整体 alpha 展开 `0→.015` 拉满、收起 `.025→0` 羽化；真实源控件展开 `.015` 前恒 1、`.015→.035` 退场，收起 `.045→.025` 先亮满。任意 p 的 PD 合成总 alpha `>=0.99`；收起弹簧 `visibilityThreshold=0.003`。所有锚点统一 `sourceSurfaceColor→pagePaperColor`：展开 `.06→.32`、收起 `.24→.50`。
- **无重叠 Fade-Through**：展开源快照 `0→.16` 退净、目标内容 `.22→.65` EaseOutCubic 淡入；收起目标内容 `.90→.44` 退净、源快照 `.32→.12` 浮现。
- **预测性返回 / 普通返回景深**：`isOccludedProvider` 增加 `predictiveProgress > 0.001` 硬门控；`anchorDepthForClose()` 对静止全屏普通返回强制从 `1f` 起步，预测性提交继承当前真实 effectiveDepth；`onPredictiveBackStart` 首帧原子重置 pBack/dragStart，首帧 touch delta 强制 0；静止全屏记录 `lastDrawnRect=fullRect`，内容层 `TransformOrigin(0,0)` 与 `ModulateAlpha` 全程恒定；零命中保活外层移除 `fillMaxSize()`，改为 loose 约束 + `Constraints.fixed(maxW,maxH)` 测内层，`layout(0,0)` 不再被 coerce 回 W×H，`apparentToRealOffset` 恒为 0。`graphicsLayer { clip = useSnapshotLayer }` 移到 `.layout` 外层。详情底栏曲线保持 `.32→.72` / `pBack 0→.60→.25f` / `.92→.48`。
- **模糊 / 底栏 / 阴影 / 描边**：景深收起曲线 `pow(inverseLerp(0.01, 0.92, p), 0.85)`，模糊量化 `0.25dp`；悬浮底栏 `translationY = depth * 20dp`、`alpha = 1 - depth * 1.15`；容器落地阴影乘 `computeLandingShadowFade(0.04 → 0.22)`；容器内叠加 `sin(p*π)` 1dp 高光内描边（深色 0.12 / 浅色 0.06）。
- **作息页 Opaque Shared-Axis Push**：列表态 ↔ 编辑态改为不透明前景微推入——编辑页容器首帧即铺 `colors.paper` 页面底色（`pageAlpha` 独立控制），前景内容 `alpha .25 → 1`（`110ms × effectsScale`）与 `Surface` 弹簧 `+28dp → 0dp` 并行；底层列表同步 `0 → -12dp`、`alpha 1 → 0.82`。退出使用 `ContainerExit` 弹簧反向滑出、列表平滑回位；PredictiveBack 直接驱动 `backProgress` 让编辑页右移与列表回正，取消弹性归位，四档速度含 `OFF` 均瞬时降级。保留编辑页不透明，深色模式不再出现 1–2 帧全黑空窗。
- **CadenceMotion 物理动效体系**：默认 `SMOOTH` 为基准 `ContainerEnter .38/.92`、`ContainerExit .33/.96`；三档 `SNAPPY .76 / SMOOTH 1.00 / ELEGANT 1.26`、阻尼增量 `.02 / 0 / -.02`、effects `.80 / 1.00 / 1.22`、初速度 `1.4 / 1.1 / .75`。设置页顺序改为 `迅捷 → 丝滑 → 优雅 → 关闭`。微交互 `Interactive .192 / Micro .2816 / Compact .384 / Surface .4864` 保留旧 SMOOTH 实际时长；特效 `EffectsEnter 180ms` / `EffectsExit 95ms`；底栏标签阈值 `0.76 → 0.96`，`0↔2` 保留短淡入淡出。

### 下一 Agent 待办
1. **PMW110 真机验收（优先）**：浅 / 深 × 极简墨灰 / 暖纸刊物 / 鼠尾草绿 / 动态取色；四档动画速度 + 系统「移除动画」。
   - 底部 Tab：胶囊内无灰字/灰图标；`0↔2` 短淡出/静默切页/短淡入无白闪、不扫过中间课表，高频连点不闪白；`0↔1` / `1↔2` 横向切页、拖拽/按压缩放/落定微表情正常；静置 `gfxinfo` 均值 ≤8.3ms、Janky ≤10%。
   - 周视图：17→13 折跃无第 14 周穿帮、无时间轴横劈、中段无白屏眨眼；标题数字垂直滚轮与 ` · 非本周` 收放不抢跑；点击「回到本周」/顶栏回本周时 FAB 与旧周轻退同帧收起；回到本周时今日徽章 67% 微呼吸 + tick；四档速度与「移除动画」降级、拖拽中断复位、FAB 右下轻沉均正常。
   - 今日容器变换：页头 `+` / 空态胶囊 → 新建课程；Chronos 焦点 / 待上 / 已完成展开 / 全完成回顾 + Bento 全部课卡 → 详情；滚动态点击、切日后首点、空态保存后返回、删除 / 改期返回兜底；深浅色与四档速度均一致。
   - 设置二级页 / 弹窗：作息模板新建 / 编辑 / 复制与系统返回；课表管理 / 调休新建编辑的下拉、遮罩、保存、预测性返回取消与确认；键盘弹起输入；打开课表编辑器时旧 Toast 自动收起；四档速度与关闭档景深跳过。
   - 微观收口：0.2x 慢放逐帧复核容器 `progress=0` 严格贴合源 `Rect`/圆角、无等比迷你全屏竖框；展开与缩回中段目标内容不提前空壳，源控件与容器末段交叉淡变无断层；作息页 Opaque Push 无黑窗/无叠字、PredictiveBack 跟手；今日页头 `+` / 空态胶囊无 `++` 双影、无亮灰/大黑方块；设置页「桌面小组件」滚动后返回源占位与真实行像素级重合、无 12–16dp 上浮压行；浅/深色与四档速度、关闭档、其他圆形 + / 课程卡 / 设置行锚点无回归。
   - `CadenceMotion`：响应周期换算、四档周期/阻尼/刚度排序、OFF 跳过空间动画但保留 120ms 容器淡出、可见阈值与 120Hz 尾帧；容器展开/收起、BottomSheet 入场/退场、跨周 Surface 弹簧、0↔2 短淡入淡出、开关/分段/按压/Jelly 随档位联动、标签 0.76 阈值。
   - 深色：小组件壁纸切换胶囊、顶栏分割线、色板对勾、周次选中块、分段控件、吸顶渐隐。
   - 布局：今日/课表/设置滚到底末项完整露出；48dp 主 CTA 与 44dp 次级按钮并列节奏；周视图教室号单行、课名无孤字。
2. **设计取舍确认（用户）**：单节行高百分比、圆角/字号语义档位；「回到今日 / 回到本周」共享 6dp 阴影为唯一浮层阴影例外；顶栏日历图标在其他周上下文执行「回到本周」、本周内保持「切换今日视图」；教室号 `TextAutoSize` 下限 8sp；Tab 保留已验收的 `invertedBg` / `invertedInk`，跨格使用独立 jump 进度。
3. 真机通过后 `assembleRelease` 覆盖安装 PMW110，并把结论追加到本文档。
4. 每次代码修改构建通过后，按 AGENTS 2.4 自动刷新局域网分享并回报下载页/直链/SHA-256。

### 锁定决策
- 纯本地离线优先：Manifest 不声明 `INTERNET`，禁止网络请求、埋点、广告与厂商推送 SDK。
- Room v3（6 表）不可扁平化；调休只写 `schedule_swaps`，不直接改原始课表；冲突判定过滤已结束/非本周课程。
- 流体云：`POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle`；最小前台服务保活，非活跃期零常驻；链式单闹钟用 `setExact`，禁止 `setAlarmClock`。
- 底部 Tab 使用已验收的墨黑/反色胶囊；三段式 Z 轴容器与 `settledPage` 手势隔离不可破坏。
- 日常构建保留 Gradle daemon + configuration cache；`--no-daemon` 仅用于 CI/冷启动复现。

### 验证命令
```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

### 交接红线
- 先读 `AGENTS.md` 全文；不改数据库 Schema / Preference Key / 路由参数。
- 未经用户确认不 push、不重置分支历史、不更换签名配置。
- 仓库不写临时脚本 / 截图 / 交接草稿；临时产物放会话 `scratch/`。
- 用户固定要求：每轮构建通过后自动把最新 `app-release.apk` 重新发布到局域网（AGENTS 2.4）。

---

## 简史
- **2026-12-09**：流体云「最小前台服务」架构通过真机验收；零常驻 Alarm 路线因 ColorOS 划卡杀进程 + 清空 Alarm 记为 NO-GO。
- **2026-12-10**：今日页 B/C 双版式；课程详情改版；底栏 C 无界渐隐；2×2 小组件 D 方案；备注清理 + DB v3 迁移。
- **2026-12-11**：主 CTA/顶栏/底栏留白/文案统一；今日顶栏与周视图排版；深色模式对比度修复；底栏液态弹簧 + 双层蒙版多轮精调、终版收口与 `0↔2` 切页对齐；周视图跨周折跃、白屏低谷消除、顶栏周次滚轮与「回到本周 / 今日」悬浮胶囊统一；今日页全入口容器变换适配；设置二级页 Shared Axis / 共享 BottomSheet 动效重构；12fps 微观 1 帧残影收口；CadenceMotion 物理动效 Token 体系与全站曲线收口；编译性能优化。更早实现细节从 git log 追溯。
