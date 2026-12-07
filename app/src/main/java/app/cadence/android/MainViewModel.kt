package app.cadence.android

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.distinctUntilChanged
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import app.cadence.android.data.local.prefs.UserPreferences
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.IcsCalendarExporter
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.PdfParseResult
import app.cadence.android.data.parser.PdfScheduleExtractor
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.data.parser.ScheduleBackupSerializer
import app.cadence.android.data.repository.ScheduleRepository
import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.LinenThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class MainUiState(
    val isReady: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val activeSchedule: ScheduleTableEntity? = null,
    val activeTemplate: TimeTableTemplateWithSlots? = null,
    val allSchedules: List<ScheduleTableEntity> = emptyList(),
    val allTemplates: List<TimeTableTemplateWithSlots> = emptyList(),
    val courses: List<CourseWithNodes> = emptyList(),
    val swaps: List<ScheduleSwapEntity> = emptyList(),
    val currentWeekInfo: CurrentWeekInfo? = null,
) {
    val schedulesCount: Int get() = allSchedules.size
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: ScheduleRepository,
    private val pdfScheduleExtractor: PdfScheduleExtractor,
    private val icsCalendarExporter: IcsCalendarExporter,
    val calculateCurrentWeek: CalculateCurrentWeekUseCase,
    val getDayCourses: GetDayCoursesUseCase,
    val buildWeekGrid: BuildWeekGridUseCase,
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    private val activeScheduleFlow = repository.observeActiveSchedule()

    private val activeTemplateFlow = activeScheduleFlow.flatMapLatest { schedule ->
        if (schedule == null) {
            flowOf(null)
        } else {
            repository.observeTimeTableTemplate(schedule.timeTableTemplateId)
        }
    }

    private val activeCoursesFlow = activeScheduleFlow.flatMapLatest { schedule ->
        if (schedule == null) {
            flowOf(emptyList())
        } else {
            repository.observeCoursesWithNodes(schedule.id)
        }
    }

    private val activeSwapsFlow = activeScheduleFlow.flatMapLatest { schedule ->
        if (schedule == null) {
            flowOf(emptyList())
        } else {
            repository.observeSwaps(schedule.id)
        }
    }

    private val collectionsFlow = combine(
        repository.observeAllSchedules(),
        repository.observeTimeTableTemplates(),
    ) { schedules, templates -> schedules to templates }

    val uiState: StateFlow<MainUiState> = combine(
        repository.userPreferences,
        collectionsFlow,
        activeScheduleFlow,
        activeTemplateFlow,
        combine(activeCoursesFlow, activeSwapsFlow) { courses, swaps -> courses to swaps },
    ) { prefs, (allSchedules, allTemplates), activeSchedule, activeTemplate, (courses, swaps) ->
        val today = LocalDate.now()
        val weekInfo = activeSchedule?.let { schedule ->
            runCatching { LocalDate.parse(schedule.startDate) }.getOrNull()?.let { startDate ->
                calculateCurrentWeek(
                    startDate = startDate,
                    totalWeeks = schedule.totalWeeks,
                    today = today,
                )
            }
        }

        MainUiState(
            isReady = activeSchedule != null,
            preferences = prefs,
            activeSchedule = activeSchedule,
            activeTemplate = activeTemplate,
            allSchedules = allSchedules,
            allTemplates = allTemplates,
            courses = courses,
            swaps = swaps,
            currentWeekInfo = weekInfo,
        )
    }.distinctUntilChanged().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    fun saveCourse(
        course: CourseEntity,
        nodes: List<CourseTimeNodeEntity>,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.upsertCourse(course, nodes)
            onCompleted()
        }
    }

    fun deleteCourseNode(courseId: Long, nodeId: Long, onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCourseNode(courseId, nodeId)
            onCompleted()
        }
    }

    fun deleteWholeCourse(courseId: Long, onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCourse(courseId)
            onCompleted()
        }
    }

    fun selectSchedule(scheduleId: Long) {
        viewModelScope.launch {
            repository.selectActiveSchedule(scheduleId)
        }
    }

    fun saveSchedule(
        schedule: ScheduleTableEntity,
        switchToIt: Boolean,
        onCompleted: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            if (schedule.id == 0L) {
                val createdId = repository.createSchedule(schedule)
                if (switchToIt) {
                    repository.selectActiveSchedule(createdId)
                }
                onCompleted("已创建课表「${schedule.name}」")
            } else {
                repository.updateSchedule(schedule)
                onCompleted("课表「${schedule.name}」已更新")
            }
        }
    }

    fun updateScheduleDirect(schedule: ScheduleTableEntity) {
        viewModelScope.launch {
            repository.updateSchedule(schedule)
        }
    }

    fun deleteSchedule(
        schedule: ScheduleTableEntity,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.deleteScheduleSafely(schedule)
            onResult(result)
        }
    }

    fun bindTemplateToActiveSchedule(
        templateId: Long,
        onCompleted: () -> Unit = {},
    ) {
        val current = uiState.value.activeSchedule ?: return
        viewModelScope.launch {
            repository.updateSchedule(current.copy(timeTableTemplateId = templateId))
            onCompleted()
        }
    }

    fun saveTemplate(
        template: TimeTableTemplateEntity,
        slots: List<TimeSlotEntity>,
        onCompleted: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            val isNew = template.id == 0L
            repository.saveTemplateWithSlots(template, slots)
            onCompleted(if (isNew) "已创建作息模板「${template.name}」" else "作息模板「${template.name}」已保存")
        }
    }

    fun deleteTemplate(
        template: TimeTableTemplateEntity,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.deleteTemplateSafely(template)
            onResult(result)
        }
    }

    fun saveSwap(
        swap: ScheduleSwapEntity,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.upsertSwap(swap)
            onCompleted()
        }
    }

    fun deleteSwap(
        swapId: Long,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.deleteSwap(swapId)
            onCompleted()
        }
    }

    suspend fun parsePdfUri(uri: Uri): Result<PdfParseResult> =
        pdfScheduleExtractor.extractAndParse(uri)

    fun importParsedCourses(
        items: List<ParsedCourseItem>,
        targetScheduleId: Long?,
        newScheduleName: String?,
        mergeSameName: Boolean,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.importParsedCourses(
                items = items,
                targetScheduleId = targetScheduleId,
                newScheduleName = newScheduleName,
                mergeSameName = mergeSameName,
            )
            onCompleted()
        }
    }

    suspend fun buildJsonBackup(): String {
        val payload = repository.exportFullBackup()
        return ScheduleBackupSerializer.encode(payload)
    }

    suspend fun restoreJsonBackup(
        payload: ScheduleBackupPayload,
        mode: BackupRestoreMode,
    ): Result<Int> = runCatching {
        repository.restoreFullBackup(payload, mode)
    }

    suspend fun buildIcsForActiveSchedule(): Result<Pair<String, Int>> = runCatching {
        val state = uiState.value
        val schedule = state.activeSchedule ?: error("当前没有可用课表")
        val slots = state.activeTemplate?.sortedSlots.orEmpty()
        val exported = icsCalendarExporter.export(
            schedule = schedule,
            coursesWithNodes = state.courses,
            swaps = state.swaps,
            timeSlots = slots,
        )
        exported.content to exported.eventCount
    }

    fun setThemeMode(mode: LinenThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.setUseDynamicColor(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticsEnabled(enabled)
        }
    }

    fun setMotionSpeed(preset: MotionSpeedPreset) {
        viewModelScope.launch {
            repository.setMotionSpeed(preset)
        }
    }

    fun markNotificationGuideCompleted() {
        viewModelScope.launch {
            repository.setNotificationGuideCompleted(true)
        }
    }
}
