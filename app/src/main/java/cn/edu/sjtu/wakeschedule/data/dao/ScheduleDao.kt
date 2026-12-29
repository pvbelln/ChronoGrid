package cn.edu.sjtu.wakeschedule.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {

    // ================= Time Schemes & Slots =================

    @Query("SELECT * FROM time_schemes ORDER BY isBuiltIn DESC, id ASC")
    fun observeAllTimeSchemes(): Flow<List<TimeSchemeEntity>>

    @Query("SELECT * FROM time_schemes ORDER BY isBuiltIn DESC, id ASC")
    suspend fun getAllTimeSchemes(): List<TimeSchemeEntity>

    @Query("SELECT * FROM time_schemes WHERE id = :schemeId LIMIT 1")
    suspend fun getTimeSchemeById(schemeId: Long): TimeSchemeEntity?

    @Query("SELECT * FROM time_slots WHERE schemeId = :schemeId ORDER BY nodeIndex ASC")
    fun observeTimeSlots(schemeId: Long): Flow<List<TimeSlotEntity>>

    @Query("SELECT * FROM time_slots WHERE schemeId = :schemeId ORDER BY nodeIndex ASC")
    suspend fun getTimeSlotsSync(schemeId: Long): List<TimeSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeScheme(scheme: TimeSchemeEntity): Long

    @Update
    suspend fun updateTimeScheme(scheme: TimeSchemeEntity)

    @Query("DELETE FROM time_schemes WHERE id = :schemeId AND isBuiltIn = 0")
    suspend fun deleteCustomTimeScheme(schemeId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeSlots(slots: List<TimeSlotEntity>)

    @Query("DELETE FROM time_slots WHERE schemeId = :schemeId")
    suspend fun deleteSlotsForScheme(schemeId: Long)

    @Transaction
    suspend fun replaceSlotsForScheme(schemeId: Long, slots: List<TimeSlotEntity>) {
        deleteSlotsForScheme(schemeId)
        val normalized = slots
            .sortedBy { it.nodeIndex }
            .mapIndexed { idx, slot ->
                slot.copy(id = 0, schemeId = schemeId, nodeIndex = idx + 1)
            }
        insertTimeSlots(normalized)
    }

    @Transaction
    suspend fun saveAsNewTimeScheme(name: String, slots: List<TimeSlotEntity>, isBuiltIn: Boolean = false): Long {
        val newId = insertTimeScheme(
            TimeSchemeEntity(
                name = name.trim().ifEmpty { "自定义时间方案" },
                isBuiltIn = isBuiltIn
            )
        )
        val normalized = slots
            .sortedBy { it.nodeIndex }
            .mapIndexed { idx, slot ->
                slot.copy(id = 0, schemeId = newId, nodeIndex = idx + 1)
            }
        insertTimeSlots(normalized)
        return newId
    }

    // ================= Schedules =================

    @Query("SELECT * FROM schedules ORDER BY isActive DESC, id ASC")
    fun observeAllSchedules(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY isActive DESC, id ASC")
    suspend fun getAllSchedules(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE isActive = 1 LIMIT 1")
    fun observeActiveSchedule(): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveScheduleSync(): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: ScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: ScheduleEntity)

    @Query("DELETE FROM schedules WHERE id = :scheduleId")
    suspend fun deleteScheduleById(scheduleId: Long)

    @Query("UPDATE schedules SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE schedules SET isActive = 1 WHERE id = :scheduleId")
    suspend fun markScheduleActive(scheduleId: Long)

    @Transaction
    suspend fun switchActiveSchedule(scheduleId: Long) {
        clearAllActiveFlags()
        markScheduleActive(scheduleId)
    }

    // ================= Courses =================

    @Query("SELECT * FROM courses WHERE scheduleId = :scheduleId ORDER BY dayOfWeek ASC, startNode ASC, startWeek ASC")
    fun observeCourses(scheduleId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE scheduleId = :scheduleId ORDER BY dayOfWeek ASC, startNode ASC, startWeek ASC")
    suspend fun getCoursesSync(scheduleId: Long): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<CourseEntity>)

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("SELECT * FROM courses WHERE id = :courseId LIMIT 1")
    suspend fun getCourseById(courseId: Long): CourseEntity?

    @Query("DELETE FROM courses WHERE id = :courseId")
    suspend fun deleteCourseById(courseId: Long)

    @Query(
        """
        DELETE FROM courses
        WHERE scheduleId = :scheduleId
          AND courseName = :courseName
          AND dayOfWeek = :dayOfWeek
          AND startNode = :startNode
          AND stepNodes = :stepNodes
        """
    )
    suspend fun deleteCourseSlotAllWeeks(
        scheduleId: Long,
        courseName: String,
        dayOfWeek: Int,
        startNode: Int,
        stepNodes: Int
    )

    @Query("DELETE FROM courses WHERE scheduleId = :scheduleId AND courseName = :courseName")
    suspend fun deleteCourseAllSlots(scheduleId: Long, courseName: String)

    /**
     * 仅删除某门课程在 targetWeek 这一周的这一次课，其余周次自动拆分保留
     */
    @Transaction
    suspend fun removeSingleWeekFromCourse(course: CourseEntity, targetWeek: Int) {
        if (!course.isActiveInWeek(targetWeek)) return
        val step = if (course.weekType == 0) 1 else 2
        val prevWeek = targetWeek - step
        val nextWeek = targetWeek + step
        val hasLeft = prevWeek >= course.startWeek
        val hasRight = nextWeek <= course.endWeek

        when {
            !hasLeft && !hasRight -> deleteCourseById(course.id)
            hasLeft && !hasRight -> updateCourse(course.copy(endWeek = prevWeek))
            !hasLeft && hasRight -> updateCourse(course.copy(startWeek = nextWeek))
            else -> {
                updateCourse(course.copy(endWeek = prevWeek))
                insertCourse(course.copy(id = 0L, startWeek = nextWeek))
            }
        }
    }

    @Transaction
    suspend fun removeSingleWeekByCourseId(courseId: Long, targetWeek: Int) {
        val course = getCourseById(courseId) ?: return
        removeSingleWeekFromCourse(course, targetWeek)
    }

    /**
     * 整天调课：将 (fromWeek, fromDayOfWeek) 当天生效的全部课程移动到 (toWeek, toDayOfWeek)
     * 仅影响该源日期的这一天，不破坏这些课程在其它周次的原有排课。
     */
    @Transaction
    suspend fun rescheduleDayCourses(
        scheduleId: Long,
        fromWeek: Int,
        fromDayOfWeek: Int,
        toWeek: Int,
        toDayOfWeek: Int,
        clearTargetDayFirst: Boolean
    ): Int {
        if (fromWeek == toWeek && fromDayOfWeek == toDayOfWeek) return 0
        val allCourses = getCoursesSync(scheduleId)
        val sourceCourses = allCourses.filter {
            it.dayOfWeek == fromDayOfWeek && it.isActiveInWeek(fromWeek)
        }
        if (sourceCourses.isEmpty()) return 0

        if (clearTargetDayFirst) {
            val targetCourses = allCourses.filter {
                it.dayOfWeek == toDayOfWeek && it.isActiveInWeek(toWeek)
            }
            for (tc in targetCourses) {
                removeSingleWeekFromCourse(tc, toWeek)
            }
        }

        val movedCopies = mutableListOf<CourseEntity>()
        for (sc in sourceCourses) {
            removeSingleWeekFromCourse(sc, fromWeek)
            movedCopies += sc.copy(
                id = 0L,
                dayOfWeek = toDayOfWeek,
                startWeek = toWeek,
                endWeek = toWeek,
                weekType = 0 // 单周精确迁移，设为 ALL 即可在 toWeek 生效
            )
        }
        insertCourses(movedCopies)
        return movedCopies.size
    }

    @Query("DELETE FROM courses WHERE scheduleId = :scheduleId")
    suspend fun deleteAllCoursesForSchedule(scheduleId: Long)

    @Query("UPDATE courses SET colorHex = :colorHex, customTextColorHex = :textColorHex WHERE scheduleId = :scheduleId AND courseName = :courseName")
    suspend fun updateColorByCourseName(
        scheduleId: Long,
        courseName: String,
        colorHex: Long,
        textColorHex: Long?
    )

    @Transaction
    suspend fun replaceCoursesForSchedule(scheduleId: Long, courses: List<CourseEntity>) {
        deleteAllCoursesForSchedule(scheduleId)
        insertCourses(courses.map { it.copy(id = 0, scheduleId = scheduleId) })
    }
}
