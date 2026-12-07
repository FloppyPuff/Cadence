package app.cadence.android.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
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

        /** v1 -> v2：为 schedule_tables 增补精细化课表外观列，全部带安全默认值，无损保留原有数据 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN show_saturday INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN show_sunday INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN show_time_axis_times INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN center_card_text INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN show_location_on_card INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN show_note_on_card INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE schedule_tables ADD COLUMN non_current_week_alpha REAL NOT NULL DEFAULT 0.5")
            }
        }
    }
}
