package app.cadence.android.data.local.db

import androidx.room.withTransaction
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 首次启动自动预置「默认作息模板（12 节）」与「我的第一个课表」。
 * 全流程幂等，在单一 Room 事务内执行，避免重复初始化。
 */
@Singleton
class DefaultScheduleSeeder @Inject constructor(
    private val database: ScheduleDatabase,
) {
    suspend fun seedIfEmpty(today: LocalDate = LocalDate.now()): Long {
        return database.withTransaction {
            val templateDao = database.timeTableTemplateDao()
            val scheduleDao = database.scheduleTableDao()

            val templateId = templateDao.getFirstTemplate()?.id ?: run {
                val createdTemplateId = templateDao.insertTemplate(
                    TimeTableTemplateEntity(name = DEFAULT_TEMPLATE_NAME),
                )
                templateDao.insertSlots(buildDefaultTimeSlots(createdTemplateId))
                createdTemplateId
            }

            scheduleDao.getFirst()?.id ?: run {
                val termMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                scheduleDao.insert(
                    ScheduleTableEntity(
                        name = DEFAULT_SCHEDULE_NAME,
                        startDate = termMonday.toString(),
                        totalWeeks = 20,
                        maxNodesPerDay = DEFAULT_SLOTS.size,
                        timeTableTemplateId = templateId,
                    ),
                )
            }
        }
    }

    companion object {
        const val DEFAULT_TEMPLATE_NAME = "默认作息"
        const val DEFAULT_SCHEDULE_NAME = "我的第一个课表"

        val DEFAULT_SLOTS: List<Pair<String, String>> = listOf(
            "08:00" to "08:45",
            "08:55" to "09:40",
            "10:00" to "10:45",
            "10:55" to "11:40",
            "14:00" to "14:45",
            "14:55" to "15:40",
            "16:00" to "16:45",
            "16:55" to "17:40",
            "19:00" to "19:45",
            "19:55" to "20:40",
            "20:50" to "21:35",
            "21:45" to "22:30",
        )

        fun buildDefaultTimeSlots(templateId: Long): List<TimeSlotEntity> =
            DEFAULT_SLOTS.mapIndexed { idx, (start, end) ->
                TimeSlotEntity(
                    templateId = templateId,
                    nodeIndex = idx + 1,
                    startTime = start,
                    endTime = end,
                )
            }
    }
}
