package app.cadence.android.domain.util

import app.cadence.android.data.local.db.entity.TimeSlotEntity
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 作息时间段（HH:mm）解析、校验与下一节智能顺延工具。
 */
object TimeSlotHelper {

    private val hhmmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val hhmmRegex: Regex = Regex("^\\d{1,2}:\\d{2}$")

    fun parseTimeOrNull(raw: String): LocalTime? {
        val trimmed = raw.trim()
        if (!hhmmRegex.matches(trimmed)) return null
        val normalized = if (trimmed.length == 4) "0$trimmed" else trimmed
        return runCatching { LocalTime.parse(normalized, hhmmFormatter) }.getOrNull()
    }

    fun formatTime(time: LocalTime): String = time.format(hhmmFormatter)

    fun isValidSlotRange(startRaw: String, endRaw: String): Boolean {
        val start = parseTimeOrNull(startRaw) ?: return false
        val end = parseTimeOrNull(endRaw) ?: return false
        return end.isAfter(start)
    }

    fun shiftTimeMinutes(raw: String, deltaMinutes: Long): String {
        val parsed = parseTimeOrNull(raw) ?: return raw
        val totalMinutes = (parsed.hour * 60 + parsed.minute + deltaMinutes)
            .coerceIn(0L, 23L * 60L + 59L)
        return formatTime(LocalTime.of((totalMinutes / 60).toInt(), (totalMinutes % 60).toInt()))
    }

    /**
     * 基于已有末尾节次自动推算下一节的起止时间（默认课间 10 分钟、课长 45 分钟）。
     */
    fun suggestNextSlot(
        existingSlots: List<TimeSlotEntity>,
        templateId: Long = 0L,
        breakMinutes: Long = 10L,
        durationMinutes: Long = 45L,
    ): TimeSlotEntity {
        val nextIndex = (existingSlots.maxOfOrNull { it.nodeIndex } ?: 0) + 1
        val lastEnd = existingSlots.maxByOrNull { it.nodeIndex }
            ?.endTime
            ?.let(::parseTimeOrNull)
            ?: LocalTime.of(7, 50)

        val startMinutes = (lastEnd.hour * 60 + lastEnd.minute + breakMinutes)
            .coerceAtMost(23L * 60L + 10L)
        val endMinutes = (startMinutes + durationMinutes)
            .coerceAtMost(23L * 60L + 59L)

        return TimeSlotEntity(
            templateId = templateId,
            nodeIndex = nextIndex,
            startTime = formatTime(LocalTime.of((startMinutes / 60).toInt(), (startMinutes % 60).toInt())),
            endTime = formatTime(LocalTime.of((endMinutes / 60).toInt(), (endMinutes % 60).toInt())),
        )
    }
}
