package app.cadence.android.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {

    @Transaction
    @Query("SELECT * FROM courses WHERE schedule_id = :scheduleId ORDER BY id ASC")
    fun observeCoursesWithNodes(scheduleId: Long): Flow<List<CourseWithNodes>>

    @Transaction
    @Query("SELECT * FROM courses WHERE schedule_id = :scheduleId ORDER BY id ASC")
    suspend fun getCoursesWithNodes(scheduleId: Long): List<CourseWithNodes>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :courseId")
    suspend fun getCourseWithNodes(courseId: Long): CourseWithNodes?

    @Query("SELECT COUNT(*) FROM courses WHERE schedule_id = :scheduleId")
    suspend fun countCoursesInSchedule(scheduleId: Long): Int

    @Query("SELECT * FROM courses ORDER BY id ASC")
    suspend fun getAllCourses(): List<CourseEntity>

    @Query("SELECT * FROM course_time_nodes ORDER BY id ASC")
    suspend fun getAllNodes(): List<CourseTimeNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE id = :courseId")
    suspend fun deleteCourseById(courseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<CourseTimeNodeEntity>)

    @Query("DELETE FROM course_time_nodes WHERE course_id = :courseId")
    suspend fun deleteNodesByCourseId(courseId: Long)

    @Query("DELETE FROM course_time_nodes WHERE id = :nodeId")
    suspend fun deleteNodeById(nodeId: Long)

    @Query("SELECT COUNT(*) FROM course_time_nodes WHERE course_id = :courseId")
    suspend fun countNodesForCourse(courseId: Long): Int

    @Transaction
    suspend fun upsertCourseWithNodes(
        course: CourseEntity,
        nodes: List<CourseTimeNodeEntity>,
    ): Long {
        val now = System.currentTimeMillis()
        val courseId = if (course.id == 0L) {
            insertCourse(course.copy(updatedAt = now))
        } else {
            updateCourse(course.copy(updatedAt = now))
            deleteNodesByCourseId(course.id)
            course.id
        }
        if (nodes.isNotEmpty()) {
            insertNodes(nodes.map { it.copy(id = 0L, courseId = courseId) })
        }
        return courseId
    }

    @Transaction
    suspend fun deleteSingleNodeOrWholeCourse(courseId: Long, nodeId: Long) {
        deleteNodeById(nodeId)
        if (countNodesForCourse(courseId) == 0) {
            deleteCourseById(courseId)
        }
    }
}
