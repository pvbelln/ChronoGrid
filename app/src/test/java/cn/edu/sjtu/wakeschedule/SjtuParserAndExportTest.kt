package cn.edu.sjtu.wakeschedule

import cn.edu.sjtu.wakeschedule.data.DefaultTimeSchemes
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.importer.ScheduleImportExport
import cn.edu.sjtu.wakeschedule.importer.SjtuJwParser
import cn.edu.sjtu.wakeschedule.model.PatternStyle
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.model.WeekType
import cn.edu.sjtu.wakeschedule.model.WidgetThemeConfig
import cn.edu.sjtu.wakeschedule.reminder.ClassReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SjtuParserAndExportTest {

    @Test
    fun parseSjtuSampleKbListJson_extractsAllCoursesAndWeeksCorrectly() {
        val result = SjtuJwParser.parseAuto(
            rawContent = DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON,
            scheduleId = 1L
        )
        assertEquals("交大 2026-2027 秋季学期", result.suggestedScheduleName)
        assertEquals(10, result.courses.size)

        // 验证同名课程获得完全一致的颜色分配
        val mathCourses = result.courses.filter { it.courseName == "数学分析 (A类)" }
        assertEquals(2, mathCourses.size)
        assertEquals(mathCourses[0].colorHex, mathCourses[1].colorHex)

        // 验证双周实验课
        val lab = result.courses.first { it.courseName == "程序设计上机实验" }
        assertEquals(4, lab.dayOfWeek)
        assertEquals(7, lab.startNode)
        assertEquals(2, lab.stepNodes)
        assertEquals(WeekType.EVEN, lab.weekTypeEnum)
        assertFalse(lab.isActiveInWeek(3))
        assertTrue(lab.isActiveInWeek(4))

        // 验证晚间 11-13 节连排与交大 14 节标准作息结束时间 (18:00 - 20:20)
        val aiCourse = result.courses.first { it.courseName == "人工智能与深度学习导论" }
        assertEquals(11, aiCourse.startNode)
        assertEquals(13, aiCourse.endNode)
        val sjtuSlotMap = DefaultTimeSchemes.buildSjtu14Slots(1L).associateBy { it.nodeIndex }
        assertEquals(18 * 60, aiCourse.resolveStartMinute(sjtuSlotMap))
        assertEquals(20 * 60 + 20, aiCourse.resolveEndMinute(sjtuSlotMap))
    }

    @Test
    fun parseComplexZhengfangWeeksAndNodes_handlesSegmentedAndDiscreteWeeks() {
        val segments = SjtuJwParser.parseWeekSegments("1-4周(单),6-10周(双),13周")
        assertEquals(3, segments.size)
        assertEquals(Triple(1, 4, WeekType.ODD), segments[0])
        assertEquals(Triple(6, 10, WeekType.EVEN), segments[1])
        assertEquals(Triple(13, 13, WeekType.ALL), segments[2])

        val discrete = SjtuJwParser.parseWeekSegments("3,5,7,9周")
        assertEquals(4, discrete.size)
        assertEquals(3, discrete[0].first)
        assertEquals(9, discrete[3].second)

        val nonContiguousNodes = SjtuJwParser.parseNodeRanges("1-2,5-6节")
        assertEquals(listOf(1 to 2, 5 to 6), nonContiguousNodes)
    }

    @Test
    fun parseSjtuHtmlFallbackTable_extractsCoursesFromDom() {
        val sampleHtml = """
            <html><head><title>上海交通大学学生课表</title></head>
            <body>
              <table id="kbgrid_table_0">
                <tr>
                  <td id="2-3">
                    <div class="timetable_con">
                      <span class="title">数据结构◇</span>
                      <p><span title="节/周">(3-4节)1-16周(单)</span></p>
                      <p><span title="上课地点">东中院4-201</span></p>
                      <p><span title="教师">张老师</span></p>
                    </div>
                  </td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val parsed = SjtuJwParser.parseAuto(sampleHtml, scheduleId = 2L)
        assertEquals(1, parsed.courses.size)
        val c = parsed.courses.first()
        assertEquals("数据结构", c.courseName)
        assertEquals(2, c.dayOfWeek)
        assertEquals(3, c.startNode)
        assertEquals(2, c.stepNodes)
        assertEquals("东中院4-201", c.room)
        assertEquals("张老师", c.teacher)
        assertEquals(WeekType.ODD, c.weekTypeEnum)
    }

    @Test
    fun jsonCsvAndIcsExportImport_roundTripsLosslessly() {
        val startMonday = LocalDate.of(2026, 9, 14)
        val schedule = ScheduleEntity(
            id = 5L,
            name = "2026秋交大主修",
            startDateEpochDay = startMonday.toEpochDay(),
            totalWeeks = 16,
            timeSchemeId = 1L,
            isActive = true
        )
        val slots = DefaultTimeSchemes.buildSjtu14Slots(1L)
        val courses = SjtuJwParser.parseAuto(DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON, 5L).courses

        val customTheme = ThemeConfig(
            presetId = "custom",
            patternStyle = PatternStyle.HEX_HONEYCOMB,
            patternAlpha = 0.22f,
            cardAlpha = 0.76f,
            widgetTheme = WidgetThemeConfig(
                backgroundAlpha = 0.30f,
                patternStyle = PatternStyle.ACADEMIC_CREST,
                patternAlpha = 0.18f,
                cardAlpha = 0.80f
            )
        )

        // 1. JSON 备份往返测试
        val exportedJson = ScheduleImportExport.exportToJson(
            schedule = schedule,
            schemeName = DefaultTimeSchemes.SJTU_SCHEME_NAME,
            slots = slots,
            courses = courses,
            themeConfig = customTheme
        )
        val restoredBundle = ScheduleImportExport.importFromJsonOrSjtu(exportedJson, targetScheduleId = 9L)
        assertEquals(courses.size, restoredBundle.courses.size)
        assertEquals(14, restoredBundle.timeSlots.size)
        assertNotNull(restoredBundle.themeConfig)
        assertEquals(PatternStyle.HEX_HONEYCOMB, restoredBundle.themeConfig?.patternStyle)
        assertEquals(0.30f, restoredBundle.themeConfig?.widgetTheme?.backgroundAlpha ?: 0f, 0.001f)
        assertEquals(PatternStyle.ACADEMIC_CREST, restoredBundle.themeConfig?.widgetTheme?.patternStyle)

        // 2. CSV 导出与导入往返测试 + WakeUp CSV 兼容测试
        val exportedCsv = ScheduleImportExport.exportToCsv(courses)
        val csvRestored = ScheduleImportExport.importFromCsv(exportedCsv, targetScheduleId = 9L)
        assertEquals(courses.size, csvRestored.size)
        assertEquals(courses.first().courseName, csvRestored.first().courseName)

        val wakeupCsv = """
            课程名称,星期,开始节数,结束节数,老师,地点,周数
            操作系统,3,1,2,陈海波,东上院205,"1-8周(单),10-16周"
        """.trimIndent()
        val wakeupParsed = ScheduleImportExport.importFromCsv(wakeupCsv, 9L, ThemePresets.palettes.first())
        assertEquals(2, wakeupParsed.size)
        assertEquals(WeekType.ODD, wakeupParsed[0].weekTypeEnum)
        assertEquals(10, wakeupParsed[1].startWeek)

        // 3. ICS 日历导出验证
        val ics = ScheduleImportExport.exportToIcs(schedule, slots, courses.take(1))
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("SUMMARY:数学分析 (A类)"))
        assertTrue(ics.contains("LOCATION:东上院102"))
        assertTrue(ics.contains("DTSTART;TZID=Asia/Shanghai:20260914T080000"))
        assertTrue(ics.contains("DTEND;TZID=Asia/Shanghai:20260914T094000"))
    }

    @Test
    fun parseSjtuCourseCode_filters32HexUuidAndExtractsRealCode() {
        val rawJson = """
            {
              "kbList": [
                {
                  "kcmc": "电子电路系统实验",
                  "xm": "申赞伟",
                  "cdmc": "不排教室",
                  "xqj": "5",
                  "jcs": "6-8",
                  "zcd": "1-16周",
                  "kch_id": "BD3E0EE3F0C51ED6E055F8163EE1DCCC",
                  "jxbmc": "(2026-2027-1)-AI2618-03",
                  "xf": "3"
                },
                {
                  "kcmc": "数据结构",
                  "xm": "孟桂娥",
                  "cdmc": "东上院212",
                  "xqj": "1",
                  "jcs": "7-8",
                  "zcd": "1-16周",
                  "kch": "CS2602",
                  "kch_id": "ABCDEF0123456789ABCDEF0123456789",
                  "jxbmc": "(2026-2027-1)-CS2602-01",
                  "xf": "4"
                }
              ]
            }
        """.trimIndent()

        val parsed = SjtuJwParser.parseKbListJson(rawJson, 1L)
        assertEquals(2, parsed.courses.size)
        assertEquals("AI2618", parsed.courses[0].courseCode)
        assertEquals("CS2602", parsed.courses[1].courseCode)
    }

    @Test
    fun findNextReminderOccurrence_computes0To30MinLeadTimesAndSkipsPastClasses() {
        val startMonday = LocalDate.of(2026, 9, 14) // Week 1 Monday
        val schedule = ScheduleEntity(
            id = 1L,
            name = "2026秋",
            startDateEpochDay = startMonday.toEpochDay(),
            totalWeeks = 16,
            timeSchemeId = 1L,
            isActive = true
        )
        val slots = DefaultTimeSchemes.buildSjtu14Slots(1L)
        val courses = SjtuJwParser.parseAuto(DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON, 1L).courses

        // 周一早上 07:30，提前 15 分钟提醒 -> 应命中 08:00 的数学分析，触发时间 07:45
        val r15 = ClassReminderScheduler.findNextReminderOccurrence(
            schedule = schedule,
            slots = slots,
            courses = courses,
            minutesBefore = 15,
            now = LocalDateTime.of(2026, 9, 14, 7, 30)
        )
        assertNotNull(r15)
        assertEquals("数学分析 (A类)", r15!!.courses.first().courseName)
        assertEquals(LocalDateTime.of(2026, 9, 14, 7, 45), r15.triggerDateTime)

        // 提前 0 分钟（准点）提醒 -> 07:55 查询应命中 08:00 触发
        val r0 = ClassReminderScheduler.findNextReminderOccurrence(
            schedule = schedule,
            slots = slots,
            courses = courses,
            minutesBefore = 0,
            now = LocalDateTime.of(2026, 9, 14, 7, 55)
        )
        assertNotNull(r0)
        assertEquals(LocalDateTime.of(2026, 9, 14, 8, 0), r0!!.triggerDateTime)

        // 07:50 查询提前 30 分钟提醒 -> 08:00 课程的 07:30 提醒已过，应顺延至 14:00 线性代数的 13:30 提醒
        val r30 = ClassReminderScheduler.findNextReminderOccurrence(
            schedule = schedule,
            slots = slots,
            courses = courses,
            minutesBefore = 30,
            now = LocalDateTime.of(2026, 9, 14, 7, 50)
        )
        assertNotNull(r30)
        assertEquals("线性代数", r30!!.courses.first().courseName)
        assertEquals(LocalDateTime.of(2026, 9, 14, 13, 30), r30.triggerDateTime)
    }
}
