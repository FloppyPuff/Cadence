package app.cadence.android.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateWithSlots
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeTableTemplateDao {

    @Transaction
    @Query("SELECT * FROM time_table_templates ORDER BY id ASC")
    fun observeAllWithSlots(): Flow<List<TimeTableTemplateWithSlots>>

    @Transaction
    @Query("SELECT * FROM time_table_templates WHERE id = :templateId")
    fun observeByIdWithSlots(templateId: Long): Flow<TimeTableTemplateWithSlots?>

    @Transaction
    @Query("SELECT * FROM time_table_templates WHERE id = :templateId")
    suspend fun getByIdWithSlots(templateId: Long): TimeTableTemplateWithSlots?

    @Query("SELECT COUNT(*) FROM time_table_templates")
    suspend fun countTemplates(): Int

    @Query("SELECT * FROM time_table_templates ORDER BY id ASC LIMIT 1")
    suspend fun getFirstTemplate(): TimeTableTemplateEntity?

    @Query("SELECT * FROM time_table_templates ORDER BY id ASC")
    suspend fun getAllTemplates(): List<TimeTableTemplateEntity>

    @Query("SELECT * FROM time_slots ORDER BY template_id ASC, node_index ASC")
    suspend fun getAllSlots(): List<TimeSlotEntity>

    @Query("DELETE FROM time_table_templates")
    suspend fun deleteAllTemplates()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: TimeTableTemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: TimeTableTemplateEntity)

    @Delete
    suspend fun deleteTemplate(template: TimeTableTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(slots: List<TimeSlotEntity>)

    @Query("DELETE FROM time_slots WHERE template_id = :templateId")
    suspend fun deleteSlotsByTemplate(templateId: Long)

    @Transaction
    suspend fun replaceTemplateSlots(templateId: Long, slots: List<TimeSlotEntity>) {
        deleteSlotsByTemplate(templateId)
        insertSlots(slots.map { it.copy(templateId = templateId) })
    }
}
