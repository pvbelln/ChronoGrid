package cn.edu.sjtu.wakeschedule.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import cn.edu.sjtu.wakeschedule.data.dao.ScheduleDao
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.importer.SjtuJwParser
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Database(
    entities = [
        TimeSchemeEntity::class,
        TimeSlotEntity::class,
        ScheduleEntity::class,
        CourseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun scheduleDao(): ScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wake_schedule_sjtu.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * 确保内置时间方案与默认课表已初始化（幂等安全）
         */
        suspend fun ensureSeeded(dao: ScheduleDao) {
            val schemes = dao.getAllTimeSchemes()
            val defaultSchemeId = if (schemes.isEmpty()) {
                val sjtuId = dao.saveAsNewTimeScheme(
                    name = DefaultTimeSchemes.SJTU_SCHEME_NAME,
                    slots = DefaultTimeSchemes.buildSjtu14Slots(0),
                    isBuiltIn = true
                )
                dao.saveAsNewTimeScheme(
                    name = DefaultTimeSchemes.STANDARD_12_SCHEME_NAME,
                    slots = DefaultTimeSchemes.buildStandard12Slots(0),
                    isBuiltIn = true
                )
                sjtuId
            } else {
                schemes.first().id
            }

            val schedules = dao.getAllSchedules()
            if (schedules.isEmpty()) {
                // 默认将当前周设为第 8 周，便于随时预览与使用，用户可在设置中一键修改开学日期
                val todayMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val defaultStartMonday = todayMonday.minusWeeks(7)
                val scheduleId = dao.insertSchedule(
                    ScheduleEntity(
                        name = "上海交大课表",
                        startDateEpochDay = defaultStartMonday.toEpochDay(),
                        totalWeeks = 18,
                        timeSchemeId = defaultSchemeId,
                        isActive = true
                    )
                )
                dao.switchActiveSchedule(scheduleId)
            } else if (schedules.none { it.isActive }) {
                dao.switchActiveSchedule(schedules.first().id)
            }

            // 修复旧版本导入时误将 32 位十六进制 kch_id UUID 存为课程代码的记录
            val uuidRegex = Regex("^[0-9A-Fa-f]{24,36}$")
            for (s in dao.getAllSchedules()) {
                val existingCourses = dao.getCoursesSync(s.id)
                for (c in existingCourses) {
                    if (uuidRegex.matches(c.courseCode.trim())) {
                        val cleaned = SjtuJwParser.resolveCleanCourseCode("", "", c.note)
                        dao.updateCourse(c.copy(courseCode = cleaned))
                    }
                }
            }
        }
    }
}
