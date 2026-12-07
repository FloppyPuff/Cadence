package app.cadence.android.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleSwapDao {

    @Query("SELECT * FROM schedule_swaps WHERE schedule_id = :scheduleId ORDER BY target_date ASC")
    fun observeBySchedule(scheduleId: Long): Flow<List<ScheduleSwapEntity>>

    @Query("SELECT * FROM schedule_swaps WHERE schedule_id = :scheduleId ORDER BY target_date ASC")
    suspend fun getBySchedule(scheduleId: Long): List<ScheduleSwapEntity>

    @Query("SELECT * FROM schedule_swaps ORDER BY id ASC")
    suspend fun getAllSwaps(): List<ScheduleSwapEntity>

    @Query("SELECT * FROM schedule_swaps WHERE schedule_id = :scheduleId AND target_date = :targetDate LIMIT 1")
    suspend fun getByDate(scheduleId: Long, targetDate: String): ScheduleSwapEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(swap: ScheduleSwapEntity): Long

    @Delete
    suspend fun delete(swap: ScheduleSwapEntity)

    @Query("DELETE FROM schedule_swaps WHERE id = :swapId")
    suspend fun deleteById(swapId: Long)

    @Query("DELETE FROM schedule_swaps WHERE schedule_id = :scheduleId AND target_date = :targetDate")
    suspend fun deleteByScheduleAndDate(scheduleId: Long, targetDate: String)
}
