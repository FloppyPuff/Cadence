package app.cadence.android.harness

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.prefs.UserPreferencesDataStore
import app.cadence.android.reminder.ReminderEntryPoint
import app.cadence.android.reminder.ReminderScheduler
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 仅存在于 harness 变体（applicationId = app.cadence.android.harness）。
 *
 * 用途：现场造一节「正在进行中」的课（开始于 10 分钟前，结束于 50 分钟后），
 * 触发流体云实况通知，用来验证「划掉后台 → 重开 App」的补发恢复链路。
 *
 * 用法：
 * adb shell am broadcast -a app.cadence.harness.SEED \
 *   -n app.cadence.android.harness/app.cadence.android.harness.HarnessSeedReceiver
 */
private const val EXTRA_FUTURE_CLASS = "future_class"

class HarnessSeedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val futureClass = intent.getBooleanExtra(EXTRA_FUTURE_CLASS, false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    ReminderEntryPoint::class.java,
                )
                seed(entryPoint.database(), entryPoint.prefsDataStore(), futureClass)

                // 先补发当前实况（进程内会记录该相位），随后重建下一次排程。
                ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                    context = appContext,
                    allowCatchUp = true,
                )
                ReminderScheduler.scheduleNext(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun seed(
        db: ScheduleDatabase,
        prefs: UserPreferencesDataStore,
        futureClass: Boolean,
    ) {
        // 独立包名 + 独立数据库，每次播种前清空，保证可重复执行。
        db.scheduleTableDao().deleteAll()
        db.timeTableTemplateDao().deleteAllTemplates()

        val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
        val now = LocalTime.now()
        val firstStart = if (futureClass) now.plusMinutes(2) else now.minusMinutes(10)
        val firstEnd = if (futureClass) firstStart.plusMinutes(45) else now.plusMinutes(50)
        val leadMinutes = if (futureClass) 0 else 30
        val templateId = db.timeTableTemplateDao().insertTemplate(
            TimeTableTemplateEntity(name = "Harness"),
        )
        val slots = buildList {
            // 默认：第 1 节横跨当前时刻；future_class=true：1 分钟后开课，用于真实闹钟路径。
            add(
                TimeSlotEntity(
                    templateId = templateId,
                    nodeIndex = 1,
                    startTime = firstStart.format(timeFormat),
                    endTime = firstEnd.format(timeFormat),
                ),
            )
            for (index in 2..12) {
                val start = now.plusMinutes(60L * (index - 1))
                add(
                    TimeSlotEntity(
                        templateId = templateId,
                        nodeIndex = index,
                        startTime = start.format(timeFormat),
                        endTime = start.plusMinutes(45).format(timeFormat),
                    ),
                )
            }
        }
        db.timeTableTemplateDao().insertSlots(slots)

        // startDate = 本周周一 => 今天属于第 1 周，节点 weeks = [1] 才会被命中。
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        val scheduleId = db.scheduleTableDao().insert(
            ScheduleTableEntity(
                name = "Harness",
                startDate = monday.toString(),
                totalWeeks = 20,
                timeTableTemplateId = templateId,
                reminderEnabled = true,
                reminderMinutesBefore = leadMinutes,
            ),
        )
        val courseId = db.courseDao().insertCourse(
            CourseEntity(
                scheduleId = scheduleId,
                name = "Harness 测试课",
                colorHex = "#4E6AF0",
            ),
        )
        db.courseDao().insertNodes(
            listOf(
                CourseTimeNodeEntity(
                    courseId = courseId,
                    dayOfWeek = LocalDate.now().dayOfWeek.value,
                    startNode = 1,
                    step = 1,
                    weeks = listOf(1),
                    room = "测试楼A101",
                    teacher = "Harness",
                ),
            ),
        )
        prefs.setActiveScheduleId(scheduleId)
    }
}
