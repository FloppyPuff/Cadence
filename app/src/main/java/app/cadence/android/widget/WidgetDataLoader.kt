package app.cadence.android.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.updateAll
import app.cadence.android.MainActivity
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.prefs.UserPreferencesDataStore
import app.cadence.android.ui.theme.LinenColorScheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun database(): ScheduleDatabase
    fun prefsDataStore(): UserPreferencesDataStore
    fun widgetDataMapper(): WidgetDataMapper
}

data class LoadedWidgetSource(
    val schedule: ScheduleTableEntity?,
    val courses: List<CourseWithNodes>,
    val swaps: List<ScheduleSwapEntity>,
    val timeSlots: List<TimeSlotEntity>,
    val appColorScheme: LinenColorScheme = LinenColorScheme.SOFT_BENTO,
)

object WidgetDataLoader {

    fun entryPoint(context: Context): WidgetEntryPoint =
        EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

    suspend fun loadForConfig(
        context: Context,
        config: WidgetInstanceConfig,
    ): LoadedWidgetSource {
        val ep = entryPoint(context)
        val db = ep.database()
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val scheduleDao = db.scheduleTableDao()

        val targetId = if (config.scheduleId > 0L) config.scheduleId else prefs.activeScheduleId
        val schedule = targetId?.let { scheduleDao.getById(it) } ?: scheduleDao.getFirst()
            ?: return LoadedWidgetSource(null, emptyList(), emptyList(), emptyList(), prefs.colorScheme)

        val courses = db.courseDao().getCoursesWithNodes(schedule.id)
        val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
        val templateWithSlots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)
        val timeSlots = templateWithSlots?.sortedSlots.orEmpty()

        return LoadedWidgetSource(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            timeSlots = timeSlots,
            appColorScheme = prefs.colorScheme,
        )
    }
}

object WidgetDeepLinks {
    const val SCHEME = "cadence"

    fun openScheduleAction(context: Context, scheduleId: Long): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("$SCHEME://schedule/$scheduleId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return actionStartActivity(intent)
    }

    fun openCourseAction(
        context: Context,
        scheduleId: Long,
        courseId: Long,
        nodeId: Long,
        date: LocalDate? = null,
    ): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = buildCourseUri(scheduleId, courseId, nodeId, date)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return actionStartActivity(intent)
    }

    fun buildCourseIntent(
        context: Context,
        scheduleId: Long,
        courseId: Long,
        nodeId: Long,
        date: LocalDate? = null,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = buildCourseUri(scheduleId, courseId, nodeId, date)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    private fun buildCourseUri(
        scheduleId: Long,
        courseId: Long,
        nodeId: Long,
        date: LocalDate?,
    ): Uri {
        val builder = Uri.parse("$SCHEME://course/$courseId/node/$nodeId")
            .buildUpon()
            .appendQueryParameter("scheduleId", scheduleId.toString())
        if (date != null) {
            builder.appendQueryParameter("date", date.toString())
        }
        return builder.build()
    }
}

object WidgetRefreshHelper {
    private val allProviderClasses = arrayOf(
        FocusNextWidgetReceiver::class.java,
        TodayListWidgetReceiver::class.java,
        DualDayWidgetReceiver::class.java,
        WeekGridWidgetReceiver::class.java,
    )

    fun hasAnyPlacedWidgets(context: Context): Boolean {
        val appContext = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appContext)
        return allProviderClasses.any { cls ->
            runCatching { mgr.getAppWidgetIds(ComponentName(appContext, cls)).isNotEmpty() }
                .getOrDefault(false)
        }
    }

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appContext)
        if (hasInstances(mgr, appContext, FocusNextWidgetReceiver::class.java)) {
            runCatching { FocusNextWidget().updateAll(appContext) }
        }
        if (hasInstances(mgr, appContext, TodayListWidgetReceiver::class.java)) {
            runCatching { TodayListWidget().updateAll(appContext) }
        }
        if (hasInstances(mgr, appContext, DualDayWidgetReceiver::class.java)) {
            runCatching { DualDayWidget().updateAll(appContext) }
        }
        if (hasInstances(mgr, appContext, WeekGridWidgetReceiver::class.java)) {
            runCatching { WeekGridWidget().updateAll(appContext) }
        }
    }

    private fun hasInstances(mgr: AppWidgetManager, context: Context, cls: Class<*>): Boolean {
        return runCatching { mgr.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty() }
            .getOrDefault(false)
    }
}
