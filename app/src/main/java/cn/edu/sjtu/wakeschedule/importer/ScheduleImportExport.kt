package cn.edu.sjtu.wakeschedule.importer

import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.model.CoursePalette
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.model.WeekType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Serializable
data class ScheduleBackupBundle(
    val formatVersion: Int = 1,
    val appName: String = "WakeSchedule-SJTU",
    val scheduleName: String,
    val startDateEpochDay: Long,
    val totalWeeks: Int,
    val timeSchemeName: String,
    val timeSlots: List<TimeSlotEntity>,
    val courses: List<CourseEntity>,
    val themeConfig: ThemeConfig? = null
)

object ScheduleImportExport {

    private val prettyJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // ================= JSON 备份导出与导入 =================

    fun exportToJson(
        schedule: ScheduleEntity,
        schemeName: String,
        slots: List<TimeSlotEntity>,
        courses: List<CourseEntity>,
        themeConfig: ThemeConfig?
    ): String {
        val bundle = ScheduleBackupBundle(
            scheduleName = schedule.name,
            startDateEpochDay = schedule.startDateEpochDay,
            totalWeeks = schedule.totalWeeks,
            timeSchemeName = schemeName,
            timeSlots = slots,
            courses = courses,
            themeConfig = themeConfig
        )
        return prettyJson.encodeToString(bundle)
    }

    fun importFromJsonOrSjtu(
        rawJson: String,
        targetScheduleId: Long,
        palette: CoursePalette = ThemePresets.palettes.first()
    ): ScheduleBackupBundle {
        val trimmed = rawJson.trim().removePrefix("\uFEFF")
        if (trimmed.contains("\"kbList\"")) {
            val sjtu = SjtuJwParser.parseKbListJson(trimmed, targetScheduleId, palette)
            return ScheduleBackupBundle(
                scheduleName = sjtu.suggestedScheduleName ?: "上海交大导入课表",
                startDateEpochDay = java.time.LocalDate.now().toEpochDay(),
                totalWeeks = 18,
                timeSchemeName = "",
                timeSlots = emptyList(),
                courses = sjtu.courses
            )
        }
        val decoded = prettyJson.decodeFromString<ScheduleBackupBundle>(trimmed)
        return decoded.copy(
            courses = decoded.courses.map { it.copy(id = 0, scheduleId = targetScheduleId) }
        )
    }

    // ================= CSV 导出与导入（兼容本应用及 WakeUp 课程表 CSV） =================

    private const val CSV_HEADER =
        "课程名称,星期,开始节次,结束节次,开始周,结束周,单双周,教室,教师,课程代码,学分,颜色Hex,自定义开始时间,自定义时长(分),备注"

    fun exportToCsv(courses: List<CourseEntity>): String {
        val sb = StringBuilder()
        // 添加 UTF-8 BOM，确保 Windows Excel 直接双击打开中文不乱码
        sb.append('\uFEFF')
        sb.appendLine(CSV_HEADER)
        for (c in courses) {
            val colorStr = "#%08X".format(c.colorHex)
            val customStart = c.customStartMinute?.let { TimeSlotEntity.formatMinute(it) }.orEmpty()
            val customDur = c.customDurationMinutes?.toString().orEmpty()
            val row = listOf(
                c.courseName,
                c.dayOfWeek.toString(),
                c.startNode.toString(),
                c.endNode.toString(),
                c.startWeek.toString(),
                c.endWeek.toString(),
                c.weekTypeEnum.label,
                c.room,
                c.teacher,
                c.courseCode,
                c.credit,
                colorStr,
                customStart,
                customDur,
                c.note
            ).joinToString(",") { escapeCsvField(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun importFromCsv(
        csvContent: String,
        targetScheduleId: Long,
        palette: CoursePalette = ThemePresets.palettes.first()
    ): List<CourseEntity> {
        val lines = csvContent
            .removePrefix("\uFEFF")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        require(lines.size >= 2) { "CSV 文件至少需要包含表头与一行课程记录" }

        val headers = parseCsvLine(lines.first()).map { it.trim() }
        fun colIdx(vararg names: String): Int {
            for (n in names) {
                val idx = headers.indexOfFirst { it.equals(n, ignoreCase = true) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val nameIdx = colIdx("课程名称", "课程名", "courseName").let { if (it >= 0) it else 0 }
        val dayIdx = colIdx("星期", "dayOfWeek", "周几").let { if (it >= 0) it else 1 }
        val startNodeIdx = colIdx("开始节次", "开始节数", "startNode").let { if (it >= 0) it else 2 }
        val endNodeIdx = colIdx("结束节次", "结束节数", "endNode").let { if (it >= 0) it else 3 }
        val startWeekIdx = colIdx("开始周", "startWeek")
        val endWeekIdx = colIdx("结束周", "endWeek")
        val weekTypeIdx = colIdx("单双周", "weekType")
        val wakeupWeeksIdx = colIdx("周数", "周次") // 兼容 WakeUp CSV 的单列“1-16周(单)”
        val roomIdx = colIdx("教室", "地点", "上课地点", "room")
        val teacherIdx = colIdx("教师", "老师", "任课教师", "teacher")
        val codeIdx = colIdx("课程代码", "课程号", "courseCode")
        val creditIdx = colIdx("学分", "credit")
        val colorIdx = colIdx("颜色Hex", "颜色", "color")
        val customStartIdx = colIdx("自定义开始时间", "customStart")
        val customDurIdx = colIdx("自定义时长(分)", "自定义时长", "customDuration")
        val noteIdx = colIdx("备注", "note")

        val colorMap = linkedMapOf<String, Long>()
        fun assignColor(courseName: String): Long {
            return colorMap.getOrPut(courseName) {
                palette.colors[colorMap.size % palette.colors.size]
            }
        }

        val result = mutableListOf<CourseEntity>()
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            fun getCol(idx: Int): String = if (idx in cols.indices) cols[idx].trim() else ""

            val courseName = getCol(nameIdx)
            if (courseName.isBlank()) continue

            val day = SjtuJwParser.parseDayOfWeek(getCol(dayIdx))
            if (day !in 1..7) continue

            val sNode = getCol(startNodeIdx).toIntOrNull()?.coerceAtLeast(1) ?: 1
            val eNode = getCol(endNodeIdx).toIntOrNull()?.coerceAtLeast(sNode) ?: sNode
            val step = (eNode - sNode + 1).coerceAtLeast(1)

            val colorHex = parseHexColor(getCol(colorIdx)) ?: assignColor(courseName)
            val customStart = TimeSlotEntity.parseTime(getCol(customStartIdx))
            val customDur = getCol(customDurIdx).toIntOrNull()?.takeIf { it > 0 }

            val weekSegments: List<Triple<Int, Int, WeekType>> = if (startWeekIdx >= 0 && endWeekIdx >= 0) {
                val sw = getCol(startWeekIdx).toIntOrNull()?.coerceAtLeast(1) ?: 1
                val ew = getCol(endWeekIdx).toIntOrNull()?.coerceAtLeast(sw) ?: sw
                val wtStr = getCol(weekTypeIdx)
                val wt = when {
                    wtStr.contains("单") || wtStr == "1" -> WeekType.ODD
                    wtStr.contains("双") || wtStr == "2" -> WeekType.EVEN
                    else -> WeekType.ALL
                }
                listOf(Triple(sw, ew, wt))
            } else if (wakeupWeeksIdx >= 0) {
                SjtuJwParser.parseWeekSegments(getCol(wakeupWeeksIdx))
            } else {
                listOf(Triple(1, 16, WeekType.ALL))
            }

            for ((sw, ew, wt) in weekSegments) {
                result += CourseEntity(
                    scheduleId = targetScheduleId,
                    courseName = courseName,
                    teacher = getCol(teacherIdx),
                    room = getCol(roomIdx),
                    dayOfWeek = day,
                    startNode = sNode,
                    stepNodes = step,
                    startWeek = sw,
                    endWeek = ew,
                    weekType = wt.code,
                    colorHex = colorHex,
                    courseCode = getCol(codeIdx),
                    credit = getCol(creditIdx),
                    note = getCol(noteIdx),
                    customStartMinute = customStart,
                    customDurationMinutes = customDur
                )
            }
        }
        return result
    }

    // ================= iCalendar (.ics) 标准日历导出 =================

    private val icsDateTimeFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    fun exportToIcs(
        schedule: ScheduleEntity,
        slots: List<TimeSlotEntity>,
        courses: List<CourseEntity>
    ): String {
        val slotMap = slots.associateBy { it.nodeIndex }
        val dtStamp = LocalDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))

        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//WakeSchedule SJTU//CN\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")
        sb.append("X-WR-CALNAME:${escapeIcsText(schedule.name)}\r\n")
        sb.append("X-WR-TIMEZONE:Asia/Shanghai\r\n")

        var uidCounter = 1
        for (course in courses) {
            val startMin = course.resolveStartMinute(slotMap)
            val endMin = course.resolveEndMinute(slotMap).coerceAtLeast(startMin + 15)
            val startTime = LocalTime.of((startMin / 60).coerceIn(0, 23), startMin % 60)
            val endTime = LocalTime.of((endMin / 60).coerceIn(0, 23), endMin % 60)

            val maxWeek = minOf(course.endWeek, schedule.totalWeeks)
            for (week in course.startWeek..maxWeek) {
                if (!course.isActiveInWeek(week)) continue
                val date = schedule.dateForWeekAndDay(week, course.dayOfWeek)
                val dtStart = LocalDateTime.of(date, startTime).format(icsDateTimeFmt)
                val dtEnd = LocalDateTime.of(date, endTime).format(icsDateTimeFmt)

                val descParts = listOfNotNull(
                    course.teacher.takeIf { it.isNotBlank() }?.let { "教师: $it" },
                    "节次: 第${course.startNode}-${course.endNode}节 (第${week}周)",
                    course.courseCode.takeIf { it.isNotBlank() }?.let { "课程代码: $it" },
                    course.note.takeIf { it.isNotBlank() }?.let { "备注: $it" }
                ).joinToString("\\n")

                sb.append("BEGIN:VEVENT\r\n")
                sb.append("UID:wakeschedule-${schedule.id}-${course.id}-w$week-${uidCounter++}@sjtu.edu.cn\r\n")
                sb.append("DTSTAMP:$dtStamp\r\n")
                sb.append("DTSTART;TZID=Asia/Shanghai:$dtStart\r\n")
                sb.append("DTEND;TZID=Asia/Shanghai:$dtEnd\r\n")
                sb.append("SUMMARY:${escapeIcsText(course.courseName)}\r\n")
                if (course.room.isNotBlank()) {
                    sb.append("LOCATION:${escapeIcsText(course.room)}\r\n")
                }
                sb.append("DESCRIPTION:$descParts\r\n")
                sb.append("END:VEVENT\r\n")
            }
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    private fun escapeCsvField(field: String): String {
        return if (field.contains(',') || field.contains('"') || field.contains('\n') || field.contains('\r')) {
            "\"${field.replace("\"", "\"\"")}\""
        } else {
            field
        }
    }

    fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < line.length && line[i + 1] == '"') {
                            cur.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cur.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    fields += cur.toString()
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
            i++
        }
        fields += cur.toString()
        return fields
    }

    private fun parseHexColor(raw: String): Long? {
        val hex = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        if (hex.isEmpty()) return null
        return when (hex.length) {
            6 -> ("FF$hex").toLongOrNull(16)
            8 -> hex.toLongOrNull(16)
            else -> null
        }
    }

    private fun escapeIcsText(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")
    }
}
