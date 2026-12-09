# Current Status

## 当前目标
- 流体云「最小前台服务」架构已通过主包真机验收：仅在活跃提醒期间以同一个实况通知 `startForeground` 保住进程与通知；划掉任务不消失，非活跃期零常驻。

## 刚刚完成（真机实测驱动）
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

## 真机已验证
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

## 未完成 / 可选复验
- 课中 5 分钟脉冲推进、Chronometer 倒计时、背靠背交棒、下课准时收回尚未逐项单独复验（不阻塞本次存档）。
- 代码已提交 `e6d6359`；本 STATUS.md 随存档提交。

## 下一步行动（Next Step）
1. 可选：按课中 10 分钟 → 下课 → 背靠背顺序补一次逐项观察。
2. 后续如需合入 `main`，**必须再次征得用户明确确认**。

## 已锁定决策（禁止反复修改）
- ColorOS 划掉任务会取消全部 Alarm：禁止再设计任何「靠进程内 Alarm 在划掉后恢复」的方案。
- 流体云活跃期必须由前台服务保活；复用同一个实况通知，禁止额外 FGS 通知；非活跃期立即 stopService。
- 划掉恢复只在存活 FGS 进程内 700ms 静默补发；不新增恢复闹钟。
- 5 分钟脉冲使用 `setExact`（ColorOS 会批处理 AllowWhileIdle）；禁止 `setAlarmClock`。
- Chronometer 仅在 `targetMillis > now` 时启用；保留 ProgressStyle / Promoted / shortCriticalText / setTimeoutAfter。
