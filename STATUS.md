# Cadence 项目状态

> 更新：2026-12-20 · 分支 `main` · 当前版本 **1.10.2 / versionCode 89**

## 1. 当前快照

| 项 | 状态 |
| :--- | :--- |
| 仓库 | https://github.com/FloppyPuff/Cadence（Public，默认 `main`） |
| 当前分支 | `main`（以 `git log -1` / `git status -sb` 为准） |
| 工作区 | `D:/DesktopFolder/Code/Schedule` |
| 技术矩阵 | AGP `9.1.1` · Kotlin `2.4.10` · Compose BOM `2026.09.00`（`compose.ui 1.12.1` / `material3 1.4.0`）· `minSdk 26` / `targetSdk 35` / `compileSdk 37` · Java 17 |
| 最新验证 | `testDebugUnitTest` **41 类 / 264 tests / 0 failures / 0 errors**；`assembleRelease`（含 `lintVitalRelease` + R8）**BUILD SUCCESSFUL** |
| APK | `app/build/outputs/apk/release/app-release.apk`（11,297,097 bytes / 10.77 MiB；`1.10.2` / `89`） |
| 真机基线 | **PMW110**（Android 17 / ColorOS / Vulkan / `1272×2768`）；120Hz、实时玻璃、Tab 拖拽与 2×2 小组件已完成浅/深真机抽查 |

### 局域网分享

- 下载页：http://10.33.3.248:8080/hlutnrn3qi/ （当前 **1.10.2** / `89`）
- 直链：http://10.33.3.248:8080/hlutnrn3qi/Cadence-1.10.2-release.apk
- SHA-256：`196C1115B549A0A4C933CF48FD5F4C196146FFC0B23FD43616765227E26F1AA5`
- 服务目录：`%TEMP%\opencode\cadence-lan-share`（`0.0.0.0:8080`，`--public-host 10.33.3.248`）

## 2. 当前能力基线

- **数据 / 离线**：纯本地零网络（无 `INTERNET`）；Room v3 六表（`courses` / `course_time_nodes` 不可扁平化）；调休只写 `schedule_swaps` 并读取时重定向；冲突判定过滤已结束与非本周课程。
- **导航 / 交互**：3-Tab 底栏 `今日 / 课表 / 设置`；底部「无界渐隐」悬浮 Dock 路线 B（外壳 56dp、选中 90×48dp、未选中 54dp、中点呼吸 52dp）；底栏拖拽以 `dragProgress` 单向实时镜像 `HorizontalPager`（`requestScrollToPage` + `mapContinuousProgressToPager`），松手通过 `TapSwitchDriveGate.beginPagerSyncedSettlement()` 无缝交给 Pager 吸附；三层 Z 轴容器（主壳 / 二级页+课程详情 / 课程编辑）与预测性返回。
- **视觉 / 主题**：Linen Cobalt 三套配色 × 明暗共 6 套色票（雾紫 `SOFT_BENTO` / 黑白 `PURE_MONO` / 圣诞 `CHRISTMAS`）+ 圣诞飘雪；展示字体 `Space Grotesk`（默认）/ `Google Sans Flex` 运行时切换（官方 OFL 1.1，许可文件保留）；连续圆角、无横线体系、顶光组件与四档触感。
- **实时玻璃**：自研 `CadenceGlassBackdrop`（API 31+ 单通 GPU 模糊 + Vibrancy + 邻域过采样 + 边界微描边），覆盖 Dock、顶栏、Modal、Toast、课程上下文菜单与二级页；`glass_blur_enabled` 全局开关，关闭 / 减弱动态效果 / API < 31 零开销回退；滚动源层约 60Hz 节流、本地模糊层 0.25× 降采样。
- **动效 / 性能**：`CadenceMotion` 双轨（空间弹簧 + Tween）、三档速度（`ELEGANT / SMOOTH / SNAPPY`）、`ReducedMotion` 降级；`JellyTouch` 物理回弹、3D 按压倾斜、容器变形与多 Session 抢占；PMW110 120Hz 模糊关 legacy Janky 1.8%–8.0%，Perfetto 系统轨迹仅 1 帧 `App Deadline Missed`。
- **提醒 / 流体云 / 小组件**：链式精准提醒（`USE_EXACT_ALARM` 单闹钟 + 开机/覆盖安装自愈）；原生 `POST_PROMOTED_NOTIFICATIONS` + `ProgressStyle` 流体云；4 款 Glance 小组件（`FocusNext` 2×2 / `TodayList` 4×2·4×3 / `DualDay` 4×2 / `WeekGrid` 4×4），`TodayList` 自动切明日、动态列表 `chunked(8)`、`WidgetHubScreen` 管理实例。
- **2×2 专注小组件 v2**：顶栏纯文字日期始终锚定今天，仅 `IN_PROGRESS` 保留「● 进行中」胶囊；去除理论/实验文字徽标与教师行，实验课用绿点 + 绿色楼栋前缀；Hero 与下节预告统一三段式骨架（时间/节次 → 课名 → 底对齐教室），预告去双胶囊并统一 `nodeRangeText`；短课名按宽度自适应放大（4–5 字最高 21sp、6 字约 17.5sp、7 字回落 15sp），长课名保持两行安全字号。

## 3. 近期变更摘要

- **1.8.0–1.9.4**：全局实时背景模糊 P1–P3；玻璃穿透/白晕/滑块边界修复与纯函数加固；移除强制全屏录制、滚动源节流与 0.25× 模糊降采样，Perfetto 验证 120Hz 达标。
- **1.9.5–1.9.8**：底部 Tab 栏路线 B 重构；单一连续几何源 + 中点呼吸收缩；`TapSwitchDriveGate` 防快点竞态；底栏拖拽实时联动 Pager 并无缝交接松手吸附。
- **1.9.9–1.10.1**：2×2 专注小组件先后完成下节预告重排、窄卡胶囊防裁切、v2 降噪三段式骨架与短课名自适应放大。
- **1.10.2**：构建提速——移除 `material-icons-extended`（18 处残留图标改用 `CadenceLineIcons`），新增 `-PskipLintVital` 内部快速 Release 开关（仅跳过 lintVital，R8 full mode 保留；里程碑仍跑完整 `assembleRelease`）。
- 更早提交历史见 `git log --oneline`；工程约束与验证流程见 `AGENTS.md`。

## 4. 验收与待办

- **已验收**：PMW110 浅/深玻璃关键路径、滑块边界、上下文菜单、容器进出、移除动画降级、字体切换；1.10.1 真机浅/深确认 2×2 预告卡三段式排版与短课名放大无裁切。
- **待复核**：4 款小组件全部状态（当前桌面仅常驻 2×2 实例）与主题切换；三 Tab `PagerSnap`、果冻跟手、上下文菜单拖拽橡皮筋、分段滑块、3D 倾斜、多 Session 抢占、预测性返回与弹窗退场。
- **后续**：补 README 截图（今日 / 课表 / 设置 / 课程详情 / 小组件）；清理 `ReminderScheduler` / `CadenceApp` 已知弃用告警。

## 5. 验证与发版

```powershell
$env:JAVA_HOME = "D:\Software\Tool\AndroidStudio\jbr"
.\gradlew.bat compileDebugKotlin     # 内循环；未改 Room/Hilt 注解可追加 -x kspDebugKotlin
.\gradlew.bat testDebugUnitTest      # 41 类 / 264 tests
.\gradlew.bat assembleRelease        # 正式发版（完整 lintVital + R8）
.\gradlew.bat assembleRelease -PskipLintVital   # 内部快速迭代：仅跳过 lintVital，保留 R8 full
```

- 每次构建通过后自动递增 `app/build.gradle.kts` 的 `versionName` / `versionCode`，重建 `assembleRelease`，重启局域网分享并回报版本、下载页、直链与 SHA-256。
- 分享脚本、APK 副本与临时文件只放 `%TEMP%\opencode`，不写入仓库；未经用户明确同意不推送或改写 `main` 历史。
