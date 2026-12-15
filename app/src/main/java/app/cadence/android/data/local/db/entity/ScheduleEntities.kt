package app.cadence.android.data.local.db.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

@Serializable
enum class SwapType {
    DAY_OFF,
    REPLACE_WITH_DATE,
}

@Serializable
@Entity(tableName = "time_table_templates")
data class TimeTableTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "time_slots",
    foreignKeys = [
        ForeignKey(
            entity = TimeTableTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["template_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["template_id"])],
)
data class TimeSlotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "template_id")
    val templateId: Long,
    @ColumnInfo(name = "node_index")
    val nodeIndex: Int,
    @ColumnInfo(name = "start_time")
    val startTime: String,
    @ColumnInfo(name = "end_time")
    val endTime: String,
)

@Immutable
@Serializable
data class ScheduleAppearance(
    @ColumnInfo(name = "background_uri")
    val backgroundUri: String? = null,
    @ColumnInfo(name = "background_blur_radius")
    val backgroundBlurRadius: Float = 0f,
    @ColumnInfo(name = "background_dim_alpha")
    val backgroundDimAlpha: Float = 0.25f,
    @ColumnInfo(name = "node_height_dp")
    val nodeHeightDp: Int = 56,
    @ColumnInfo(name = "card_corner_radius_dp")
    val cardCornerRadiusDp: Int = 13,
    @ColumnInfo(name = "card_alpha")
    val cardAlpha: Float = 0.94f,
    @ColumnInfo(name = "font_size_sp")
    val fontSizeSp: Int = 12,
    @ColumnInfo(name = "show_grid_lines")
    val showGridLines: Boolean = true,
    @ColumnInfo(name = "show_teacher_on_card")
    val showTeacherOnCard: Boolean = true,
    /** 为 null 时自动沿用老字段 [ScheduleTableEntity.showWeekend]，保障旧库与旧备份无损兼容 */
    @ColumnInfo(name = "show_saturday")
    val showSaturday: Boolean? = null,
    /** 为 null 时自动沿用老字段 [ScheduleTableEntity.showWeekend] */
    @ColumnInfo(name = "show_sunday")
    val showSunday: Boolean? = null,
    @ColumnInfo(name = "show_time_axis_times")
    val showTimeAxisTimes: Boolean = true,
    @ColumnInfo(name = "center_card_text")
    val centerCardText: Boolean = false,
    @ColumnInfo(name = "show_location_on_card")
    val showLocationOnCard: Boolean = true,
    @ColumnInfo(name = "show_note_on_card")
    val showNoteOnCard: Boolean = false,
    @ColumnInfo(name = "non_current_week_alpha")
    val nonCurrentWeekAlpha: Float = 0.50f,
)

@Immutable
@Serializable
@Entity(
    tableName = "schedule_tables",
    foreignKeys = [
        ForeignKey(
            entity = TimeTableTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["time_table_template_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["time_table_template_id"])],
)
data class ScheduleTableEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "start_date")
    val startDate: String,
    @ColumnInfo(name = "total_weeks")
    val totalWeeks: Int = 20,
    @ColumnInfo(name = "max_nodes_per_day")
    val maxNodesPerDay: Int = 12,
    @ColumnInfo(name = "time_table_template_id")
    val timeTableTemplateId: Long,
    @ColumnInfo(name = "first_day_of_week")
    val firstDayOfWeek: Int = 1,
    @ColumnInfo(name = "show_weekend")
    val showWeekend: Boolean = true,
    @ColumnInfo(name = "show_non_current_week_courses")
    val showNonCurrentWeekCourses: Boolean = true,
    @ColumnInfo(name = "reminder_enabled")
    val reminderEnabled: Boolean = false,
    @ColumnInfo(name = "reminder_minutes_before")
    val reminderMinutesBefore: Int = 15,
    @Embedded
    val appearance: ScheduleAppearance = ScheduleAppearance(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val effectiveShowSaturday: Boolean
        get() = appearance.showSaturday ?: showWeekend

    val effectiveShowSunday: Boolean
        get() = appearance.showSunday ?: showWeekend
}

@Immutable
@Serializable
@Entity(
    tableName = "courses",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleTableEntity::class,
            parentColumns = ["id"],
            childColumns = ["schedule_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["schedule_id"])],
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long,
    val name: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String,
    val credit: Float? = null,
    val note: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Serializable
@Entity(
    tableName = "course_time_nodes",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["course_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["course_id"])],
)
data class CourseTimeNodeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "course_id")
    val courseId: Long,
    @ColumnInfo(name = "day_of_week")
    val dayOfWeek: Int,
    @ColumnInfo(name = "start_node")
    val startNode: Int,
    val step: Int,
    val weeks: List<Int>,
    val room: String = "",
    val teacher: String = "",
)

@Immutable
@Serializable
@Entity(
    tableName = "schedule_swaps",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleTableEntity::class,
            parentColumns = ["id"],
            childColumns = ["schedule_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["schedule_id"]),
        Index(value = ["schedule_id", "target_date"]),
    ],
)
data class ScheduleSwapEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long,
    @ColumnInfo(name = "target_date")
    val targetDate: String,
    @ColumnInfo(name = "swap_type")
    val swapType: SwapType,
    @ColumnInfo(name = "source_date")
    val sourceDate: String? = null,
    val reason: String = "",
)

@Immutable
data class TimeTableTemplateWithSlots(
    @Embedded
    val template: TimeTableTemplateEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "template_id",
    )
    val slots: List<TimeSlotEntity>,
) {
    val sortedSlots: List<TimeSlotEntity>
        get() = slots.sortedBy { it.nodeIndex }
}

@Immutable
data class CourseWithNodes(
    @Embedded
    val course: CourseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "course_id",
    )
    val nodes: List<CourseTimeNodeEntity>,
)
