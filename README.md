# Cadence

> 纯本地、离线优先的高校课程表 Android 应用。

Cadence 把课表、调休和提醒全部留在设备本地：**不申请网络权限**，没有账号、没有云同步、没有埋点。它支持 PDF 课表解析导入、JSON 备份与 ICS 导出，并通过 4 款桌面小组件、链式精准提醒和 Android 16 / ColorOS 的流体云实况通知，把「下一节课」放在你随时能看到的地方。

## 功能

- **今日 / 课表 / 设置** 三 Tab 主壳，课表为默认冷启动页
- **今日双版式**：时空折叠（Chronos）与晨昏 Bento，可随时切换
- **周课表**：7 列居中排版、非本周虚线灰化、冲突 `+1` 角标、翻周折跃
- **多课表与调休**：法定节假日 / 调课只写覆盖层，不破坏原始课表
- **导入导出**：PDF 坐标级课表提取、JSON 备份恢复、标准 `.ics` 日历导出
- **4 款 Glance 小组件**：FocusNext 2×2、TodayList 4×2 / 4×3、DualDay 4×2、WeekGrid 4×4
- **精准提醒**：链式单闹钟，开机与覆盖安装后自动补排
- **流体云 / Live Updates**：Android 16+ 原生 `ProgressStyle`，ColorOS 17 实况通知
- **Linen Cobalt 设计系统**：16 色莫兰迪课卡、三套浅深配色、四档触感与三档动画速度
- **自研容器变形动效**：共享元素、预测性返回、景深模糊与零命中保活布局

## 截图

<!-- TODO: 补充 PMW110 真机截图（今日 / 课表 / 设置 / 课程详情 / 小组件） -->

> 真机截图整理中。

## 技术栈

| 类别 | 选型 |
| :--- | :--- |
| 语言 / UI | Kotlin 2.4.10 · Jetpack Compose · Material 3 |
| 构建 | AGP 9.1.1 · Gradle 9.8.1 · JDK 17（工具链） |
| SDK | `minSdk 26` · `targetSdk 35` · `compileSdk 37` |
| 数据 | Room 2.8.5（6 表）· DataStore Preferences |
| 依赖注入 | Hilt 2.60.1 |
| 小组件 | Glance 1.1.1 |
| 后台 | WorkManager 2.10.1 · Exact Alarm |
| 解析 | pdfbox-android · kotlinx.serialization |

## 工程结构

单模块 `:app`，包根 `app/src/main/java/app/cadence/android/`：

| 包路径 | 职责 |
| :--- | :--- |
| `data/` | Room / DataStore / PDF 解析 / JSON 备份 / ICS 导出 |
| `domain/` | 周次、单日课表、调休、冲突与周网格纯函数 UseCase |
| `reminder/` | 精准提醒调度、Live Update 状态机、自愈广播 |
| `widget/` | 4 款 Glance 小组件、数据映射与刷新调度 |
| `ui/` | 导航壳、页面、组件、动效引擎与 Linen Cobalt 主题 |

导航采用三层 Z 轴容器：主空间 Pager → 设置二级页 / 课程详情 → 全屏课程编辑器；容器变形、景深与锚点逻辑集中在 `ui/motion/`。

## 构建

前置：JDK 17+、Android SDK 37、Android Studio（或命令行 SDK）。

```powershell
# Windows PowerShell：指向 Android Studio 内置 JBR
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

# 日常增量编译
.\gradlew.bat compileDebugKotlin

# 单元测试
.\gradlew.bat testDebugUnitTest

# Debug 安装包
.\gradlew.bat assembleDebug

# Release（R8 混淆 + 资源收缩）
.\gradlew.bat assembleRelease
```

> 仓库中的 `release` 变体目前复用 debug 签名，便于个人真机覆盖安装并保留本地数据；正式分发前请替换为自己的签名配置。
>
> 另有 `harness` 变体（独立包名与数据库），仅用于真机验证「正在上课」实况通知，不会触碰真实课表。

## 隐私

- `AndroidManifest.xml` **不声明 `INTERNET` 权限**，应用无法发起网络请求。
- 不包含账号、云同步、埋点、广告或厂商推送 SDK。
- 课表、调休、偏好与背景图只保存在本机（`cadence.db` / `cadence_prefs`）。
- 导入与导出均由用户主动触发，文件读写通过系统文件选择器完成。

## 测试与质量

- **27 个测试类 / 169 个单元测试**，覆盖动效曲线、容器 alpha 不变量、提醒状态机、周次计算、解析与小组件映射。
- 真机基线：PMW110（Android 17 / ColorOS）；动效与滚动目标为 120Hz 下每帧均值 `<= 8.3ms`。
- 同时适配浅色 / 深色、三档动画速度与系统「移除动画」降级。

## 设计

界面遵循 **Linen Cobalt**：冷亚麻纸面秩序、钴蓝点睛、16 色莫兰迪课程卡。展示字体支持在「设置 → 外观与主题」中切换 Space Grotesk（默认）与 Google Sans Flex，数字统一开启等宽数字 `tnum`；中文正文使用系统无衬线，HEX / 路径使用等宽字体。

## 许可证

本项目采用 **GNU General Public License v3.0**，详见 [LICENSE](LICENSE)。

这是一个强 copyleft 许可证：你可以自由使用、修改和分发本项目，但分发修改版时必须继续使用 GPL-3.0 并公开对应源代码，不能转为闭源分发。

## 致谢

- [Space Grotesk](https://github.com/floriankarsten/space-grotesk)（SIL Open Font License 1.1，全文见 [licenses/OFL-SpaceGrotesk.txt](licenses/OFL-SpaceGrotesk.txt)）
- [Google Sans Flex](https://github.com/googlefonts/googlesans-flex)（SIL Open Font License 1.1，全文见 [licenses/OFL-GoogleSansFlex.txt](licenses/OFL-GoogleSansFlex.txt)）
- Jetpack Compose、Room、Hilt、Glance、WorkManager 等 Android 开源项目
