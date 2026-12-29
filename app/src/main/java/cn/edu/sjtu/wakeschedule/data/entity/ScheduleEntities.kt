package cn.edu.sjtu.wakeschedule.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import cn.edu.sjtu.wakeschedule.model.WeekType
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
@Entity(tableName = "time_schemes")
data class TimeSchemeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "time_slots",
    foreignKeys = [
        ForeignKey(
            entity = TimeSchemeEntity::class,
            parentColumns = ["id"],
            childColumns = ["schemeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["schemeId", "nodeIndex"], unique = true)]
)
data class TimeSlotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val schemeId: Long,
    val nodeIndex: Int,
    val startMinute: Int,
    val durationMinutes: Int
) {
    val endMinute: Int get() = (startMinute + durationMinutes).coerceAtMost(24 * 60 - 1)
    val startTimeText: String get() = formatMinute(startMinute)
    val endTimeText: String get() = formatMinute(endMinute)

    companion object {
        fun formatMinute(totalMinutes: Int): String {
            val clamped = totalMinutes.coerceIn(0, 24 * 60 - 1)
            val h = clamped / 60
            val m = clamped % 60
            return "%02d:%02d".format(h, m)
        }

        fun parseTime(hhmm: String): Int? {
            val parts = hhmm.trim().split(":", "：")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }
    }
}

@Serializable
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val startDateEpochDay: Long,
    val totalWeeks: Int = 18,
    val timeSchemeId: Long,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun calculateCurrentWeek(today: LocalDate = LocalDate.now()): Int {
        val start = LocalDate.ofEpochDay(startDateEpochDay)
        // 对齐到开学周的周一
        val alignedStart = start.minusDays((start.dayOfWeek.value - 1).toLong())
        val diffDays = ChronoUnit.DAYS.between(alignedStart, today)
        val rawWeek = if (diffDays >= 0) (diffDays / 7).toInt() + 1 else 1
        return rawWeek.coerceIn(1, totalWeeks.coerceAtLeast(1))
    }

    fun dateForWeekAndDay(week: Int, dayOfWeek: Int): LocalDate {
        val start = LocalDate.ofEpochDay(startDateEpochDay)
        val alignedMonday = start.minusDays((start.dayOfWeek.value - 1).toLong())
        return alignedMonday
            .plusWeeks((week - 1).toLong())
            .plusDays((dayOfWeek.coerceIn(1, 7) - 1).toLong())
    }
}

@Serializable
@Entity(
    tableName = "courses",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["scheduleId"])]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scheduleId: Long,
    val courseName: String,
    val teacher: String = "",
    val room: String = "",
    val dayOfWeek: Int, // 1=周一 .. 7=周日
    val startNode: Int, // 1-based 起始节次
    val stepNodes: Int = 2, // 持续节数 (>=1)
    val startWeek: Int = 1,
    val endWeek: Int = 16,
    val weekType: Int = WeekType.ALL.code,
    val colorHex: Long = 0xFFC8161D,
    val customTextColorHex: Long? = null,
    val courseCode: String = "",
    val credit: String = "",
    val note: String = "",
    val customStartMinute: Int? = null,
    val customDurationMinutes: Int? = null
) {
    val endNode: Int get() = startNode + stepNodes.coerceAtLeast(1) - 1
    val weekTypeEnum: WeekType get() = WeekType.fromCode(weekType)

    fun isActiveInWeek(week: Int): Boolean {
        if (week !in startWeek..endWeek) return false
        return weekTypeEnum.matchesWeek(week)
    }

    fun resolveStartMinute(slotMap: Map<Int, TimeSlotEntity>): Int {
        customStartMinute?.let { return it }
        val firstSlot = slotMap[startNode]
        if (firstSlot != null) return firstSlot.startMinute
        return 8 * 60 + (startNode - 1) * 55
    }

    fun resolveEndMinute(slotMap: Map<Int, TimeSlotEntity>): Int {
        if (customStartMinute != null && customDurationMinutes != null) {
            return (customStartMinute + customDurationMinutes).coerceAtMost(24 * 60 - 1)
        }
        val lastSlot = slotMap[endNode]
        if (lastSlot != null) return lastSlot.endMinute
        val start = resolveStartMinute(slotMap)
        return (start + stepNodes * 45 + (stepNodes - 1).coerceAtLeast(0) * 10).coerceAtMost(24 * 60 - 1)
    }

    fun weekRangeSummary(): String {
        val base = if (startWeek == endWeek) "${startWeek}周" else "${startWeek}-${endWeek}周"
        return when (weekTypeEnum) {
            WeekType.ALL -> base
            WeekType.ODD -> "$base(单)"
            WeekType.EVEN -> "$base(双)"
        }
    }
}
