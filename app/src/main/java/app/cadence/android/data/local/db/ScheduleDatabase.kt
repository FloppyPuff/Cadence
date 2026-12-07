package app.cadence.android.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.cadence.android.data.local.db.dao.CourseDao
import app.cadence.android.data.local.db.dao.ScheduleSwapDao
import app.cadence.android.data.local.db.dao.ScheduleTableDao
import app.cadence.android.data.local.db.dao.TimeTableTemplateDao
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity

@Database(
    entities = [
        TimeTableTemplateEntity::class,
        TimeSlotEntity::class,
        ScheduleTableEntity::class,
        CourseEntity::class,
        CourseTimeNodeEntity::class,
        ScheduleSwapEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(ScheduleTypeConverters::class)
abstract class ScheduleDatabase : RoomDatabase() {
    abstract fun timeTableTemplateDao(): TimeTableTemplateDao
    abstract fun scheduleTableDao(): ScheduleTableDao
    abstract fun courseDao(): CourseDao
    abstract fun scheduleSwapDao(): ScheduleSwapDao

    companion object {
        const val DATABASE_NAME = "cadence.db"
    }
}
