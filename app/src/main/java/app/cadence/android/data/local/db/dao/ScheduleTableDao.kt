package app.cadence.android.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleTableDao {

    @Query("SELECT * FROM schedule_tables ORDER BY id ASC")
    fun observeAll(): Flow<List<ScheduleTableEntity>>

    @Query("SELECT * FROM schedule_tables WHERE id = :scheduleId")
    fun observeById(scheduleId: Long): Flow<ScheduleTableEntity?>

    @Query("SELECT * FROM schedule_tables WHERE id = :scheduleId")
    suspend fun getById(scheduleId: Long): ScheduleTableEntity?

    @Query("SELECT * FROM schedule_tables ORDER BY id ASC LIMIT 1")
    suspend fun getFirst(): ScheduleTableEntity?

    @Query("SELECT COUNT(*) FROM schedule_tables")
    suspend fun countSchedules(): Int

    @Query("SELECT COUNT(*) FROM schedule_tables WHERE time_table_template_id = :templateId")
    suspend fun countSchedulesUsingTemplate(templateId: Long): Int

    @Query("SELECT * FROM schedule_tables ORDER BY id ASC")
    suspend fun getAll(): List<ScheduleTableEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleTableEntity): Long

    @Update
    suspend fun update(schedule: ScheduleTableEntity)

    @Delete
    suspend fun delete(schedule: ScheduleTableEntity)

    @Query("DELETE FROM schedule_tables")
    suspend fun deleteAll()
}
