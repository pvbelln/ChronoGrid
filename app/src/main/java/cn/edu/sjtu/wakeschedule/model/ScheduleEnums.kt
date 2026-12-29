package cn.edu.sjtu.wakeschedule.model

import kotlinx.serialization.Serializable

@Serializable
enum class WeekType(val code: Int, val label: String) {
    ALL(0, "每周"),
    ODD(1, "单周"),
    EVEN(2, "双周");

    fun matchesWeek(week: Int): Boolean = when (this) {
        ALL -> true
        ODD -> week % 2 == 1
        EVEN -> week % 2 == 0
    }

    companion object {
        fun fromCode(code: Int): WeekType = entries.firstOrNull { it.code == code } ?: ALL
    }
}

@Serializable
enum class TimeAxisMode(val label: String) {
    PROPORTIONAL_TIME("真实时间比例轴"),
    WAKEUP_CLASSIC("WakeUp 经典节次轴")
}

@Serializable
enum class BackgroundMode(val label: String) {
    SOLID("纯色背景"),
    GRADIENT("双色渐变"),
    IMAGE("自定义壁纸")
}
