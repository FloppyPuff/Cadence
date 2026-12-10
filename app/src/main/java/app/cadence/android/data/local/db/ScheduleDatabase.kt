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
    version = 3,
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

        /**
         * v2 -> v3：清理旧版 PDF 解析写入备注的课程性质前缀。
         *
         * 旧解析会把 `○ 实验 / ● 实践 / ...` 拼进 note，导致所有课程备注都显示「实验」。
         * 课程性质本身应从课名末尾「实验」推断，备注只保留真实「选课备注」。
         * 这里只剥离性质前缀，用户手写备注与其它字段原样保留。
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val legacyTags = listOf("实验", "实践", "上机", "见习", "必修")
                legacyTags.forEach { tag ->
                    db.execSQL(
                        "UPDATE courses SET note = '' WHERE TRIM(note) = ?",
                        arrayOf(tag),
                    )
                    db.execSQL(
                        "UPDATE courses SET note = TRIM(SUBSTR(note, ${tag.length + 4})) " +
                            "WHERE note LIKE ?",
                        arrayOf("$tag · %"),
                    )
                }
            }
        }
    }
}
