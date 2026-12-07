package app.cadence.android.data.local.db

import androidx.room.TypeConverter
import app.cadence.android.data.local.db.entity.SwapType

class ScheduleTypeConverters {

    @TypeConverter
    fun fromWeeksList(weeks: List<Int>): String {
        return weeks
            .asSequence()
            .filter { it > 0 }
            .distinct()
            .sorted()
            .joinToString(separator = ",")
    }

    @TypeConverter
    fun toWeeksList(serialized: String): List<Int> {
        if (serialized.isBlank()) return emptyList()
        return serialized
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .distinct()
            .sorted()
    }

    @TypeConverter
    fun fromSwapType(type: SwapType): String = type.name

    @TypeConverter
    fun toSwapType(raw: String): SwapType =
        runCatching { SwapType.valueOf(raw) }.getOrDefault(SwapType.DAY_OFF)
}
