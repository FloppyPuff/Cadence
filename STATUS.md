# Current Status

## 交接快照（2026-12-11 · 分支 `feat/ui-polish`）

### 当前位置
- 本轮 Design System Polish 已提交为单个 commit（14 个 UI 源文件 + 本文档），基于 `ba65c12`；工作区干净、未 push。
- 验证结果：`compileDebugKotlin` 通过；`testDebugUnitTest` **149 tests / 0 failures**；`assembleRelease`（R8）通过。
- **尚未真机验收**：交接时 `adb devices` 无连接设备，改动未安装到 PMW110。

### 本轮已完成（四项 UI 细节统一）
1. **主 CTA 胶囊化**：`LinenPrimaryButton` 的 `WIDE` 由 `44dp / 12dp 圆角` 改为 `48dp / CircleShape`（`PILL` 保持 42dp）；课程详情页移除 `heightIn(52dp)` 覆盖；PDF 核对页并排主/次按钮补垂直居中。
2. **悬浮底栏**：新增 `LinenBottomDockContentSpacer()` 统一今日 / 课表 / 设置三页底部留白；`LinenBottomDockScrim` 渐变改为 `0% → 50%@30% → 100%@63%`；`bottomScrollClearance` 收口为 `floatingDockScrimHeight + 28.dp`（仍 132dp）。底栏遮罩与留白在 `ba65c12` 已存在，本轮为共享化与渐变微调。
3. **文案去技术化**：`TodayLayoutStyle` 删除 `shortLabel`，不再出现 `B · / C ·`；`单节行高` 显示相对默认 56dp 的百分比；`卡片圆角` → 方正 / 微圆 / 柔和 / 圆润；`文字大小` → 紧凑 / 标准 / 偏大 / 特大；底层 dp/sp 计算与 Preference Key 未变。
4. **顶栏分级**：新增 `LinenTopBarPrimaryButton`（实心 `cobaltFill`、35dp）替换课程编辑 / 作息模板 / 背景裁切三处手写「保存 / 应用」；`LinenTopBarTonalButton` 默认 tone 改为 `NEUTRAL`，课表管理 / 作息时间 / 调休 / 外观统一浅灰细描边；调休页右上角改为常驻「+ 新建」。

### 下一 Agent 待办
1. **PMW110 真机验收（优先）**：浅色 / 深色 × 极简墨灰 / 暖纸刊物 / 鼠尾草绿 / 动态取色，四档动画速度 + 系统「移除动画」，重点核对：
   - 课程详情页 48dp 胶囊「编辑课程」与下方「删除课程」的视觉节奏；
   - 导入与备份页卡片内「选择 PDF 文件」、PDF 核对页并排主/次按钮；
   - 今日 / 课表 / 设置滚到底时末项是否完整露出、渐隐是否柔和（尤其设置页「触感反馈」所在卡片）；
   - 今日页样式分段器无 `B · / C ·`，外观与主题页滑块无 `dp / sp`；
   - 课程编辑 / 作息模板 / 背景裁切顶栏为实心胶囊，课表管理 / 作息时间 / 调休 / 外观为浅灰胶囊；调休页空态与有记录均有「+ 新建」。
2. **设计取舍确认（用户）**：`单节行高` 采用「相对默认 56dp 的百分比」、圆角 / 字号采用语义档位；若需调整，只改 `AppearanceScreen.kt` 展示层。
3. 真机通过后按既有习惯 `assembleRelease` 覆盖安装，并把验收结论追加到本文档。
4. 已知范围边界：`LinenSecondaryButton` 仍为 `44dp / 12dp 圆角`（非主 CTA，本轮未统一）；两级顶栏按钮规范仅写在组件 KDoc，未写入 AGENTS.md（用户决定不改守则）。

### 验证命令（Windows PowerShell / pwsh）
```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat testDebugUnitTest --no-daemon
.\gradlew.bat assembleRelease --no-daemon
adb install -r app\build\outputs\apk\release\app-release.apk
```

### 交接红线
- 先读 `AGENTS.md` 全文；不改数据库 Schema / Preference Key / 路由参数。
- 未经用户确认不 push、不重置分支历史、不更换签名配置。
- 仓库不写临时脚本 / 截图 / 交接草稿，临时产物放会话 `scratch/`。

---

> 以下为历史记录（按时间正序），仅供追溯；当前状态以上方「交接快照」为准。

## 历史：流体云最小前台服务架构（2026-12-09）
- 流体云「最小前台服务」架构已通过主包真机验收：仅在活跃提醒期间以同一个实况通知 `startForeground` 保住进程与通知；划掉任务不消失，非活跃期零常驻。

## 历史：实现与真机实测（2026-12-09）
- **推翻零常驻 Alarm 方案**：PMW110 实测证明 ColorOS 划掉任务会杀掉进程并**取消该包全部 Alarm**（`dumpsys alarm` 中该包闹钟归零），700ms/1500ms 恢复闹钟结构上不可行；`onTaskRemoved` 本身能执行，但闹钟被系统清掉。
- `reminder/LiveReminderTaskGuardService.kt` 改为**最小前台服务**：
  - 仅在 `hasActiveLiveWindow` 且已有缓存的实况通知时启动；`ContextCompat.startForegroundService` + `startForeground(61900, 同一个通知)`，**不增加任何额外通知**；
  - Manifest 增加 `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` 与 `specialUse` + subtype property；
  - `onTaskRemoved` 不取消通知、不 stopSelf，700ms 后在存活进程内直接 `sync(forceRestore=true)` 静默补发；
  - `startIfNeeded(requireShowing=true)`：非「刚投递」路径必须确认通知仍在状态栏，用户已手动划掉时绝不用缓存通知复活；
  - `cancelLiveUpdate` / 开关关闭 / 下课 Dismiss 时清快照、取消脉冲、`stopService`，恢复零常驻。
- `reminder/ReminderScheduler.kt`：
  - 缓存最近一次构建的 `Notification` 供前台服务复用；投递成功后无条件启动前台哨兵；
  - 删除已被系统行为证伪的「划掉恢复闹钟」死代码（61003 / `EXTRA_FORCE_RESTORE` 接收器分支）；
  - 5 分钟脉冲改用 `setExact`（ColorOS 会把 `setExactAndAllowWhileIdle` 批成带窗口闹钟），绝不使用 `setAlarmClock`；
  - 保留 Chronometer（仅 target > now）、静默恢复/脉冲（`setSilent` 等价方案 + `GROUP_ALERT_SUMMARY`）、`forceRestore` / `pulseOnly` 语义。
- `ClassReminderReceiver.kt`：保留 pulse 分支；删除 restore 分支。
- `AndroidManifest.xml`：新增 FGS 权限与 service 类型；保留 exact-alarm 权限变更广播。
- harness：`HarnessSeedReceiver` 新增 `future_class=true`（2 分钟后开课、lead 0），用于验证真实后台闹钟能否拉起 FGS。
- 测试：全量 **130 tests / 0 failures**，`assembleRelease`（R8）通过，APK 22:55；已安装主包到 PMW110。

## 历史：真机已验证（2026-12-09）
1. 前台服务启动时 `isForeground=true foregroundId=61900`，通知 flags 含 `FOREGROUND_SERVICE|PROMOTED_ONGOING|NO_CLEAR`，无额外通知。
2. 划掉任务：`onTaskRemoved` 执行 → 700ms 后 `sync live update forced restore` → `live update posted`；进程 PID 存活、通知保持、无 `process killed` 日志。
3. 关闭提醒开关：通知消失、`dumpsys activity services` 中前台服务消失（非活跃期零常驻）。
4. 后台 shell 广播无精确闹钟白名单，FGS 启动被拒（`tempAllowListReason:<null>`）——符合预期，非真实闹钟路径。
5. **harness 待机桶陷阱**：测试包曾被 ColorOS 放入受限待机桶，`setAlarmClock` 被 `adjustment=+2d23h` 推迟；已用 `am set-standby-bucket active` + `deviceidle whitelist` 修正。主包 `app.cadence.android` 为日常使用应用，不受此测试包影响。
6. **主包真实课前闹钟后台定点拉起 FGS：通过**（用户主包实测）——后台闹钟触发后 FGS 以 `isForeground=true foregroundId=61900` 正常启动，实况通知为同一个 61900。
7. **主包划掉后台 700ms 静默恢复：通过**（用户主包实测）——划掉多任务后通知在 700ms 内静默补回，进程与 FGS 存活。

## 路线 1（零常驻）真机实验：NO-GO（2026-12-09，分支 `exp/zero-resident-route1`）
- 实验内容：旁路 FGS（`Route1Experiment.DISABLE_FGS`）+ 纯 `notify(61900)` + `setExcludeFromRecents(true)` + 5min 脉冲；SEED 临时课表为「上课中」。
- 阶段一通过：SEED 后通知 61900 正常投递，`dumpsys activity services` 无 `LiveReminderTaskGuardService`，任务 `isExcluded=true`（多任务卡片隐藏）。
- 阶段二**一键清理失败**（PMW110 ColorOS 17）：
  - `23:28:16.082 am_kill: [0,693,app.cadence.android,430,430,o-kill(40) K|null with swipe up]`
  - `23:28:16.083 am_kill: [0,693,app.cadence.android,430,remove task,0]`
  - 清理后 `pidof` 为空、活动 61900 消失；闹钟**未被清零**，23:29:35 由 `ClassReminderReceiver` 脉冲冷启动（pid 6522）并补回通知 —— 但实况通知出现 **79 秒空窗**（23:28:16 → 23:29:35）。
- 结论：隐藏多任务卡片不能阻止 ColorOS 一键清理杀进程；仅靠闹钟冷启动存在可见空窗，不满足流体云连续可见要求。**维持最小 FGS 方案**，实验代码已全部还原，临时课表已 CLEANUP。

## 历史：未完成 / 可选复验（2026-12-09）
- 课中 5 分钟脉冲推进、Chronometer 倒计时、背靠背交棒、下课准时收回尚未逐项单独复验（不阻塞本次存档）。
- 代码已提交 `e6d6359`；本 STATUS.md 随存档提交。

## 历史：下一步行动（Next Step，2026-12-09）
1. 可选：按课中 10 分钟 → 下课 → 背靠背顺序补一次逐项观察。
2. 后续如需合入 `main`，**必须再次征得用户明确确认**。

## 历史：已锁定决策（禁止反复修改）
- ColorOS 划掉任务会取消全部 Alarm：禁止再设计任何「靠进程内 Alarm 在划掉后恢复」的方案。
- 流体云活跃期必须由前台服务保活；复用同一个实况通知，禁止额外 FGS 通知；非活跃期立即 stopService。
- 划掉恢复只在存活 FGS 进程内 700ms 静默补发；不新增恢复闹钟。
- 5 分钟脉冲使用 `setExact`（ColorOS 会批处理 AllowWhileIdle）；禁止 `setAlarmClock`。
- Chronometer 仅在 `targetMillis > now` 时启用；保留 ProgressStyle / Promoted / shortCriticalText / setTimeoutAfter。

## 并行 UI 工作：课程详情页改版（2026-12-10，基于高保真 HTML 原型）
- `ui/schedule/CourseDetailScreen.kt` 版式重排：
  - 极简顶栏（返回键 + 「课程详情」+ 右侧留白），底部分割线仅在内容滚过顶部 6dp 后 180ms 淡入；
  - Hero：主题色 4×22dp 竖条 + 24sp 课程名 + 16dp 缩进「本周有课 / 非本周」状态胶囊与 ≤6 字备注微胶囊；
  - 核心卡：58/42 双栏 Bento（左「上课时间 + 节次 + 起止时间」/ 右「上课教室 + 轻触复制」），20dp 内缩分割线，下方右对齐周次/教师/学分/备注行；
  - 底部常驻操作区：52dp 反色墨底「编辑课程」主 CTA + 无框红色「删除课程」文字操作；继续随容器变形独立进退。
- `ui/components/LinenButtons.kt`：`LinenPrimaryButton` 新增 `LinenPrimaryButtonTone.INK`（`invertedBg/invertedInk`），默认 `ACCENT` 行为不变。
- `ui/navigation/CadenceRoot.kt`：详情页接入教室复制（`ClipboardManager` + 全局 Toast「已复制教室：…」）；详情页 Toast 上移 128dp 避开底部操作区。
- 保留：冲突课程分段切换、锚点失效降级、编辑返回实时刷新、容器变形 footer 进度、系统字体与深浅主题令牌。
- 验证：142 tests / 0 failures；`assembleDebug` 通过；PMW110 浅色/深色、复制 Toast、编辑入口、删除确认弹窗均现场验证。
- 已提交；分支 `feat/tactile-ui-upgrade`。

## 并行 UI 工作：今日页双版式 B/C 与设置切换（2026-12-10）
- 新增 `TodayLayoutStyle`（`CHRONOS` / `BENTO`），持久化键 `cadence_prefs.today_layout_style`，默认 `CHRONOS`；DataStore → Repository → MainViewModel → MainActivity → CadenceRoot 全链路打通。
- 设置 → 显示与组件 → 「今日页样式」：`B · 时空折叠` / `C · 晨昏 Bento` 二选一 + 当前方案描述；切换即时生效，杀进程重启后保留。
- 方案 B（时空折叠）：
  - 紧凑日期页头 + 第 N 周胶囊 + 周历卡；
  - 已完成课程单行收折/展开回顾（含共享容器锚点）；
  - 焦点 Hero：进行中显示进度条/剩余分钟，下一节显示 NEXT 倒计时，非今日显示首节时间；墨底或主题色底；
  - 「稍后课程」真实贯通时间轴轨 + 卡片；
  - 全天完结态：结案卡（累计课时 + 可展开回顾）+ 明日首节预告与早八提示（明日有课时）。
- 方案 C（晨昏 Bento）：
  - `WEEK · DAY` 眉标 + 极简墨色周历条；
  - 今日节奏光谱：08:00–21:00 真实比例色块、当前时刻指针、理论/实验图例；
  - 三指标：今日堂数 / 总课时 / 实验课程；
  - 课程卡：实验课虚线绿轨 + 暖灰底 + 「实验」徽章，理论课实心主题色轨；每节 `▮` 体量条；完成态整体降权；
  - 晨昏微光：08–11 晨曦暖蜜、11–17 午后纸白、17 后暮色陶土（仅 C，静态径向渐变）。
- 实验课由课程名包含「实验」推断（当前数据模型无独立课程类型字段）。
- 保留：跟手翻日 HorizontalPager、课程详情共享容器锚点、底部渐隐、调休横幅/放假态/空态添加锚点。
- 修复：C 课程卡完成态 alpha `graphicsLayer` 移到 `clickable` 之后，避免课程卡拦截横向翻日手势。
- 新增 `TodayCourseModelsTest`（相位/进度/倒计时/实验课识别）4 项；全量 **146 tests / 0 failures**；`assembleDebug` 通过。
- PMW110 现场验证：B/C 浅色与深色、设置切换与持久化、周历切日、卡片点击进详情、C 卡片横滑翻日均通过；系统已恢复浅色。
- R8 `assembleRelease` 通过并覆盖安装 PMW110（release 沿用 debug 签名，课表与偏好保留）；release 包今日页 C 版式启动/渲染正常，无崩溃日志。
- 已提交。

## 今日页入口精简与动画打断跟手修复（2026-12-10）
- 今日页删除「查看课表」悬浮入口：仅在浏览非今日日期时显示「回到今日」胶囊；今日页右下角不再有黑色悬浮按钮。AGENTS.md 的已验收资产描述已同步。
- `ContainerTransformHost` 收起首帧即把目标内容子树布局为 0×0 零命中；快照就绪前不裁切、继续实时绘制飞行动画，快照就绪后再切零命中快照层。解决「点返回后立刻滑动，第一下被 Z=1 内容吞掉」的问题。
- 日 Pager 程序化跳转 Job 在任意新触摸按下时显式取消，不再依赖 MutatorMutex 的隐式打断。
- 真机验证：今日页无「查看课表」；非今日显示「回到今日」且点击即回；外观页返回后立刻上滑，设置页第一下即滚动；收起首帧目标页内容正常绘制不空板。
- R8 `assembleRelease`（**146 tests / 0 failures**）已重新构建并覆盖安装 PMW110；release 包同样验证今日页无「查看课表」、外观页返回后第一下上滑即滚动。
- 已提交。

## 底部 Tab 栏 C 方案「无界渐隐」改造（2026-12-10）
- `LinenFloatingTabBar` 彻底移除外层胶囊底色与描边，改为透明无界轨道，由页面既有纸色渐隐遮罩承托。
- 选中项改为紧致反色墨丸（`invertedBg`）：内部实心图标 + 标签（`invertedInk`）；未选中仅保留线性图标（`inkSecondary`）。浅色下为墨黑丸 + 白字，深色下为浅墨丸 + 深字，与原型 C 的双主题一致。
- 拖拽/跨页跳转过程中墨丸尚未完全覆盖时，实心图标与标签各自准备「纸面安全色」与「墨底反色」两套，按展开度（>0.55）交叉淡化，避免白字落在纸面上。
- 原「1:1 跟手拖拽进度 / 跨档实时切页 / 速度吸附 / 跨档触感 / 非相邻跳页动画 / 四档动画速度联动」全部保留，仅替换视觉与内容着色。
- AGENTS.md 的已验收底栏描述已同步。
- PMW110 真机验证：浅色/深色选中丸与标签、未选中图标、拖拽 Today→Settings 实时切页、Today↔Settings 跳页动画均通过；主题已恢复为深色。
- R8 `assembleRelease`（**146 tests / 0 failures**）已重新构建并覆盖安装 PMW110；release 包冷启动 C 底栏渲染正常，无崩溃日志。
- 已提交。

## 2×2 小组件按原型 D 重构（静态 Hero + 静态光谱，去手动翻页）（2026-12-10）
- 采用原型 D：日期墨胶囊 + 状态微胶囊 + 大字号教室 Hero + 类型标签 + 底部静态剩余课光谱；**彻底移除 ‹ 1/4 › 手动翻页与任何 pager 状态**。
- `WidgetDataMapper.projectFocus` 新增 `spectrumCourses`：只保留焦点日尚未结束的课程（已上完自动剔除）；今日完结并切明日时使用明日全天课程。
- `FocusNextWidget` 删除倒计时/实时进度条/旧 Hero 行，改为零实时刷新设计：无分钟数、无进度；光谱用 8 个等宽采样槽覆盖「首节开始 → 末节结束」，按中点着色并高亮当前 Hero，避开 Glance 10 子节点截断。
- 自动推进沿用 `WidgetUpdateScheduler` 的「课程结束 +5s」边界与 12h WorkManager 兜底；受 ColorOS 限制即便刷新被压到 15 分钟级，也只表现为「晚一点换到下一节」，不会展示过期倒计时。
- 空态（今日已完/无课/放假/未开学/已结课）保留 D 的纸面层级 + `NEXT · 周X 时间` / 课名微卡；`WidgetMiniPreviews` 的 2×2 缩略骨架同步为 D 结构。
- 真机验证：今日已完空态正确显示「今日已完 + 下一节」且无底部裁切；146 tests / 0 failures。
- R8 `assembleRelease`（**146 tests / 0 failures**）已重新安装 PMW110；release 下 2×2 显示「NEXT · 周二 08:30 / 人工智能导论」，无裁切、无崩溃日志。
- 已提交。

## 备注性质污染修复 + 2×2 空态方案二（2026-12-10）
- 备注只保留真实「选课备注」：`ScheduleTextParser` 不再把 ○实验/●实践/◇上机… 写入 note；新增 `CourseNoteFormatter` 统一剥离旧性质前缀；详情页、课表格、编辑器、ICS 导出全部走清洗。
- 实验课改为「课名末尾带『实验』」判定：详情页短标签、今日 B/C 的 lab 轨/徽章、2×2 的 lab 标/光谱统一；不再根据备注判断。
- DB 升到 **v3**，新增 `MIGRATION_2_3`：清理既有 note 中残留的 `实验/实践/上机/见习/必修` 及 `实验 · xxx` 前缀，用户手写备注原样保留。
- 2×2「今日已完 / 今日无课」空态按方案二重构：移除正文重复「今日已完」、`下一节已排好` 与内层灰盒；主白卡三行 = `下节 · 周X HH:mm` + 实验微标 / 课名（最多两行）/ 独立教室胶囊 + 节次；教室胶囊按内容宽度展开、长教室自动降字号，教室 ≤8 字符时才显示节次；无后续课程退化为 `近期无课 / 全天自由安排`。
- `NextUpcomingSummary` 增补 `isLab` / `sectionRange`；其他尺寸小组件与「今日有课」的 D Hero 状态未改动。
- 验证：**149 tests / 0 failures**；`assembleRelease` 通过并已覆盖安装 PMW110。
- PMW110 真机验收：DB v2→v3 迁移后冷启动无崩溃；`计算机体系结构` 详情页只剩「本周有课」胶囊（无「实验」）；`计算机网络实验` 详情页只显示课名派生的「实验」类型胶囊，无备注行；2×2 空态显示新三行卡（`下节 · 周二 08:30` / `人工智能导论` / `北2A217` + `01-02`），无重复「今日已完」、无副标题、无内层灰盒；浅色/深色均正常，深色为柔和炭灰非纯黑；点击整卡正常拉起主应用。
- 已提交。

## UI 细节统一：主 CTA 胶囊化、底栏留白与文案去技术化（2026-12-11）
- **主 CTA 统一胶囊**：`LinenPrimaryButton` 的 `WIDE` 从 `44dp / 12dp 圆角` 改为 `48dp 全圆角胶囊`（水平 22dp / 垂直 12dp），`PILL` 保持 42dp；「课程详情」移除 `heightIn(52dp)` 局部覆盖，「选择 PDF 文件」「保存修改」等所有通栏主按钮自动对齐。
- **顶栏操作分级固化**：新增 `LinenTopBarPrimaryButton`（实心 `cobaltFill`、35dp、水平 14dp、13.5sp、与浅灰胶囊同按压弹性），替换「新建/编辑课程」「新建/编辑作息模板」「背景裁切」三处手写实心按钮；`LinenTopBarTonalButton` 默认 tone 改为 `NEUTRAL`，课表管理 / 作息时间 / 调休 / 外观「恢复默认」统一浅灰底细描边。
- **调休与放假**：右上角改为常驻「+ 新建」（空态不再隐藏，文案由「添加」统一为「新建」），空态卡片内「添加第一条调休」保留。
- **底栏渐隐与留白**：`LinenBottomDockScrim` 渐变改为 `0% → 30%/50% → 63%/100%` 更柔和的上缘过渡（底栏区域仍严格不透明）；新增 `LinenBottomDockContentSpacer()` 收口今日 / 课表 / 设置三页的 `navigationBarsPadding + bottomScrollClearance`；留白 Token 改为 `floatingDockScrimHeight + 28.dp`（仍为 132dp）。底栏遮罩与留白在上一提交已落地，本轮只做共享化与渐变微调。
- **文案去技术化**：`TodayLayoutStyle` 删除 `shortLabel`，分段器与描述不再出现 `B · / C ·` 编号；「单节行高」改为相对默认 `56dp` 的百分比（如 `100%`），「卡片圆角」改为 `方正 / 微圆 / 柔和 / 圆润`，「文字大小」改为 `紧凑 / 标准 / 偏大 / 特大`；底层 `dp/sp` 计算、持久化 Key 与滑块范围全部不变。
- 验证：`compileDebugKotlin` 通过；**149 tests / 0 failures**；`assembleRelease`（R8）通过。
