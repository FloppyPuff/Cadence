# Current Status

## 交接快照（2026-12-11 · 分支 `feat/ui-polish`）

### 仓库
- HEAD：`feat/ui-polish` 分支最新提交 `feat(ui,motion): unify week/today transitions and shared sheets`，未 push。
- 工作区干净；该提交包含此前全部 UI / 动效 / 文档改动。
- 验证：`compileDebugKotlin` / `assembleDebug`（D8）通过；`testDebugUnitTest` **161 tests / 0 failures**；`assembleRelease`（R8）通过，APK `2026-12-11 22:49`。
- **尚未真机验收**：`adb devices` 无设备，改动未安装到 PMW110。
- 局域网分享服务运行中：`http://10.33.3.248:8080/hlutnrn3qi/`（最新 APK SHA-256 `B593BEB30D96915B48F659EDA4ED1B8F6260147E5E1FE5169B3D615EE44B14EB`）。

### 当前已落地
- **UI 统一**：主 CTA 48dp 胶囊；通栏次级按钮 44dp 胶囊；顶栏两级化（实心主操作 / 浅灰次级）；浮动底栏留白与 104dp 渐隐遮罩共享化。
- **今日 / 周视图**：今日页顶栏 `+` 统一为 38dp 圆形按钮，BENTO 两行标题与按钮垂直居中；课卡 Balanced 换行；教室号 ≤6 字符单行自适应；左侧色条间距 +0.5dp。
- **深色修复**：小组件壁纸切换胶囊跟随壁纸明暗；色板对勾固定白色；顶栏分割线统一；1–16 周选中块柔和炭灰底 + 主题描边；分段控件提亮；吸顶预览下方柔和渐隐。
- **底部 Tab**：液态弹簧 + 双层蒙版反色；中段收至 88dp、速度拉伸 11%、标签 `0.76 → 0.96` 出现；`0↔2` 页面切换已与 `0↔1` / `1↔2` 统一为同一条 `animateScrollToPage` 横向切页动画（不再单独淡入淡出）；底栏跨格胶囊保留 jump 光斑并抑制中间标签；相邻切换与手动滑页不变。
- **周视图跨周跳转**：FAB「回到本周」、顶栏日历快捷（浏览其他周时上下文变为回到本周）、周次选择器及选择器内一键回本周统一走 `WeekJumpAnimator`；相邻周 `spring(0.90, 280/360/520)`，跨多周「旧周轻退 110/135/85ms（alpha EaseInCubic 压至 0.05）→ 近乎透明静默切页 → 目标周 alpha 0.18 起步、EaseOutCubic 110/138/83ms 拉满，位移/缩放仍走 270/335/205ms 长尾」；所有逐帧属性在 `graphicsLayer` 绘制层读取，拖拽 / 再点击即时取消并复位。顶栏数字垂直滚轮与 ` · 非本周` 水平收放同步阶段 2；回到当前周时今日徽章在入场 67% 处微呼吸 + tick；FAB 点击即进入 `returningToCurrentWeek` 乐观隐藏（可见性改为 `currentPage != currentWeekPage && !returning`），完成或拖拽打断复位；FAB 与「回到今日」共享 `LinenFloatingReturnCapsule`（卡片面 + 细描边 + 6dp 轻阴影，0.92 缩放 + 8dp 右下出入场）。
- **今日容器变换**：页头 `+`（38dp 正圆 / 19f）、空态 `+ 添加课程` 胶囊（42dp / 21f）接入 `motionAnchor`，与 Chronos Hero、待上 Rail、已完成折叠行 / 全完成回顾行及 Bento 全部课程卡统一复用 `ContainerTransformHost` 与共享源坐标采集；`SharedMotionKeys.todayTopbarAdd(date)` / `todayEmptyAdd(date)` 日期级唯一 Key，避免日 Pager 预加载邻页覆盖；空态保存成功主动 `invalidateAnchor()`，删除 / 改期沿用 `CourseDetailScreen` 与锚点缺失兜底，回程不再飞向 `(0,0)`。同时修复新锚点在冻结期首次挂载不入表的问题，切日后首次点击也能精准起飞。
- **设置二级页与共享 BottomSheet**：作息时间编辑器采用方案 B「Shared Axis + PredictiveBack」——列表常驻、编辑器以 +28dp 淡入 / 0.985 微舒展进入，退出 240ms 反向轻退；侧滑实时右移 36dp、缩放至 0.96、20dp 圆角，取消弹性回位，优雅 / 舒缓 / 灵敏 / 关闭按 1 / 1.25 / 0.75 / 0 联动。新增应用内 `LinenModalBottomSheet`：保留最后内容快照至退场结束、统一遮罩 / 下拉 / 保存 / 系统返回通道、预测性返回下沉 24dp + 0.97 微缩、36×4 顶把手、320ms 长尾入场 / 240ms 干净退场、0.34/0.52 遮罩与 0.968 背景景深；已迁移课表管理、调休、快捷课表切换与 PDF 修正 Sheets。打开课表编辑器时主动清除旧 Toast；弹窗通栏 CTA 全部确认为 `LinenPrimaryButton` WIDE（CircleShape / 48dp）。

- **编译性能**：启用 configuration cache、显式增量编译、`MaxMetaspaceSize=1g`；日常命令移除 `--no-daemon`。单文件增量约 11s，无变更 compile 约 1.7s。

### 下一 Agent 待办
1. **PMW110 真机验收（优先）**：浅 / 深 × 极简墨灰 / 暖纸刊物 / 鼠尾草绿 / 动态取色；四档动画速度 + 系统「移除动画」。
   - 底部 Tab：胶囊内无灰字/灰图标；`0↔2` 页面横向切页与 `0↔1` / `1↔2` 完全一致，无单独淡入淡出；相邻切换/拖拽/按压缩放/落定微表情正常；静置 `gfxinfo` 均值 ≤8.3ms、Janky ≤10%。
   - 周视图：17→13 折跃无第 14 周穿帮、无时间轴横劈、中段无白屏眨眼；标题数字垂直滚轮与 ` · 非本周` 收放不抢跑；点击「回到本周」/顶栏回本周时 FAB 与旧周轻退同帧收起；回到本周时今日徽章 67% 微呼吸 + tick；四档速度与「移除动画」降级、拖拽中断复位、FAB 右下轻沉均正常。
   - 今日容器变换：页头 `+` / 空态胶囊 → 新建课程；Chronos 焦点 / 待上 / 已完成展开 / 全完成回顾 + Bento 全部课卡 → 详情；滚动态点击、切日后首点、空态保存后返回、删除 / 改期返回兜底；深浅色与四档速度均一致。
   - 设置二级页 / 弹窗：作息模板新建 / 编辑 / 复制与系统返回；课表管理 / 调休新建编辑的下拉、遮罩、保存、预测性返回取消与确认；键盘弹起输入；打开课表编辑器时旧 Toast 自动收起；四档速度与关闭档景深跳过。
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
- **2026-12-11**：主 CTA/顶栏/底栏留白/文案统一；今日顶栏与周视图排版；深色模式对比度修复；底栏液态弹簧 + 双层蒙版多轮精调、终版收口与 `0↔2` 切页对齐；周视图跨周折跃、白屏低谷消除、顶栏周次滚轮与「回到本周 / 今日」悬浮胶囊统一；今日页全入口容器变换适配；设置二级页 Shared Axis / 共享 BottomSheet 动效重构；编译性能优化。更早实现细节从 git log 追溯。
