package cn.edu.sjtu.wakeschedule.data

import android.content.Context
import cn.edu.sjtu.wakeschedule.data.dao.ScheduleDao
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.CoursePalette
import cn.edu.sjtu.wakeschedule.reminder.ClassReminderScheduler
import cn.edu.sjtu.wakeschedule.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow

class ScheduleRepository(
    private val appContext: Context,
    private val dao: ScheduleDao,
    val themeRepo: ThemePreferencesRepository
) {

    fun observeAllSchedules(): Flow<List<ScheduleEntity>> = dao.observeAllSchedules()

    fun observeActiveSchedule(): Flow<ScheduleEntity?> = dao.observeActiveSchedule()

    fun observeAllTimeSchemes(): Flow<List<TimeSchemeEntity>> = dao.observeAllTimeSchemes()

    fun observeTimeSlots(schemeId: Long): Flow<List<TimeSlotEntity>> = dao.observeTimeSlots(schemeId)

    fun observeCourses(scheduleId: Long): Flow<List<CourseEntity>> = dao.observeCourses(scheduleId)

    private suspend fun notifyDataChanged() {
        WidgetUpdater.notifyAllWidgets(appContext)
        ClassReminderScheduler.rescheduleNextReminder(appContext)
    }

    suspend fun ensureInitialized() {
        AppDatabase.ensureSeeded(dao)
        ClassReminderScheduler.rescheduleNextReminder(appContext)
    }

    // ================= 课表管理 =================

    suspend fun createSchedule(
        name: String,
        startDateEpochDay: Long,
        totalWeeks: Int,
        timeSchemeId: Long,
        setAsActive: Boolean = true
    ): Long {
        val newId = dao.insertSchedule(
            ScheduleEntity(
                name = name.trim().ifEmpty { "新建课表" },
                startDateEpochDay = startDateEpochDay,
                totalWeeks = totalWeeks.coerceIn(1, 30),
                timeSchemeId = timeSchemeId,
                isActive = setAsActive
            )
        )
        if (setAsActive) {
            dao.switchActiveSchedule(newId)
        }
        notifyDataChanged()
        return newId
    }

    suspend fun switchActiveSchedule(scheduleId: Long) {
        dao.switchActiveSchedule(scheduleId)
        notifyDataChanged()
    }

    suspend fun updateSchedule(schedule: ScheduleEntity) {
        dao.updateSchedule(schedule)
        notifyDataChanged()
    }

    suspend fun deleteSchedule(scheduleId: Long) {
        val all = dao.getAllSchedules()
        if (all.size <= 1) return // 保留至少一份课表
        val deletingActive = all.firstOrNull { it.id == scheduleId }?.isActive == true
        dao.deleteScheduleById(scheduleId)
        if (deletingActive) {
            dao.getAllSchedules().firstOrNull()?.let { dao.switchActiveSchedule(it.id) }
        }
        notifyDataChanged()
    }

    // ================= 课程增删改与重配色 =================

    suspend fun saveCourse(course: CourseEntity, syncSameNameStyle: Boolean = true) {
        if (course.id == 0L) {
            dao.insertCourse(course)
        } else {
            dao.updateCourse(course)
        }
        if (syncSameNameStyle) {
            dao.updateColorByCourseName(
                scheduleId = course.scheduleId,
                courseName = course.courseName,
                colorHex = course.colorHex,
                textColorHex = course.customTextColorHex
            )
        }
        notifyDataChanged()
    }

    suspend fun deleteCourse(courseId: Long) {
        dao.deleteCourseById(courseId)
        notifyDataChanged()
    }

    suspend fun deleteCourseSingleWeek(courseId: Long, week: Int) {
        dao.removeSingleWeekByCourseId(courseId, week)
        notifyDataChanged()
    }

    suspend fun deleteCourseSlotAllWeeks(course: CourseEntity) {
        dao.deleteCourseSlotAllWeeks(
            scheduleId = course.scheduleId,
            courseName = course.courseName,
            dayOfWeek = course.dayOfWeek,
            startNode = course.startNode,
            stepNodes = course.stepNodes
        )
        notifyDataChanged()
    }

    suspend fun deleteCourseAllSlots(scheduleId: Long, courseName: String) {
        dao.deleteCourseAllSlots(scheduleId, courseName)
        notifyDataChanged()
    }

    suspend fun rescheduleDayCourses(
        scheduleId: Long,
        fromWeek: Int,
        fromDayOfWeek: Int,
        toWeek: Int,
        toDayOfWeek: Int,
        clearTargetDayFirst: Boolean
    ): Int {
        val moved = dao.rescheduleDayCourses(
            scheduleId = scheduleId,
            fromWeek = fromWeek,
            fromDayOfWeek = fromDayOfWeek,
            toWeek = toWeek,
            toDayOfWeek = toDayOfWeek,
            clearTargetDayFirst = clearTargetDayFirst
        )
        if (moved > 0) {
            notifyDataChanged()
        }
        return moved
    }

    suspend fun replaceCoursesInSchedule(scheduleId: Long, courses: List<CourseEntity>) {
        dao.replaceCoursesForSchedule(scheduleId, courses)
        notifyDataChanged()
    }

    suspend fun appendCoursesToSchedule(scheduleId: Long, courses: List<CourseEntity>) {
        dao.insertCourses(courses.map { it.copy(id = 0, scheduleId = scheduleId) })
        notifyDataChanged()
    }

    suspend fun applyPaletteToScheduleCourses(scheduleId: Long, palette: CoursePalette) {
        val courses = dao.getCoursesSync(scheduleId)
        val distinctNames = courses.map { it.courseName }.distinct()
        distinctNames.forEachIndexed { idx, name ->
            val color = palette.colors[idx % palette.colors.size]
            dao.updateColorByCourseName(scheduleId, name, color, null)
        }
        notifyDataChanged()
    }

    // ================= 时间方案管理（自定义每节开始时间、持续时间与另存为） =================

    suspend fun getTimeSlotsSync(schemeId: Long): List<TimeSlotEntity> = dao.getTimeSlotsSync(schemeId)

    suspend fun updateTimeSchemeSlots(schemeId: Long, newName: String?, slots: List<TimeSlotEntity>) {
        if (!newName.isNullOrBlank()) {
            val existing = dao.getTimeSchemeById(schemeId)
            if (existing != null && !existing.isBuiltIn) {
                dao.updateTimeScheme(existing.copy(name = newName.trim()))
            }
        }
        dao.replaceSlotsForScheme(schemeId, slots)
        notifyDataChanged()
    }

    suspend fun saveAsNewTimeScheme(
        schemeName: String,
        slots: List<TimeSlotEntity>,
        bindToSchedule: ScheduleEntity? = null
    ): Long {
        val newSchemeId = dao.saveAsNewTimeScheme(
            name = schemeName,
            slots = slots,
            isBuiltIn = false
        )
        if (bindToSchedule != null) {
            dao.updateSchedule(bindToSchedule.copy(timeSchemeId = newSchemeId))
        }
        notifyDataChanged()
        return newSchemeId
    }

    suspend fun deleteCustomTimeScheme(schemeId: Long) {
        val fallbackId = dao.getAllTimeSchemes().firstOrNull { it.id != schemeId }?.id ?: return
        dao.getAllSchedules()
            .filter { it.timeSchemeId == schemeId }
            .forEach { dao.updateSchedule(it.copy(timeSchemeId = fallbackId)) }
        dao.deleteCustomTimeScheme(schemeId)
        notifyDataChanged()
    }
}
