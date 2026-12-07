package app.cadence.android.data.parser

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ScheduleBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val templates: List<TimeTableTemplateEntity>,
    val timeSlots: List<TimeSlotEntity>,
    val schedules: List<ScheduleTableEntity>,
    val courses: List<CourseEntity>,
    val courseNodes: List<CourseTimeNodeEntity>,
    val swaps: List<ScheduleSwapEntity>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

enum class BackupRestoreMode {
    OVERWRITE,
    MERGE,
}

object ScheduleBackupSerializer {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(payload: ScheduleBackupPayload): String =
        json.encodeToString(ScheduleBackupPayload.serializer(), payload)

    fun decode(rawJson: String): Result<ScheduleBackupPayload> = runCatching {
        val payload = json.decodeFromString(ScheduleBackupPayload.serializer(), rawJson)
        require(payload.schemaVersion in 1..ScheduleBackupPayload.CURRENT_SCHEMA_VERSION) {
            "不支持的备份格式版本：v${payload.schemaVersion}"
        }
        require(payload.templates.isNotEmpty() && payload.schedules.isNotEmpty()) {
            "备份文件缺少有效的作息模板或课表数据"
        }
        payload
    }
}
