package cn.edu.sjtu.wakeschedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.DefaultTimeSchemes
import cn.edu.sjtu.wakeschedule.importer.SjtuJwParser
import cn.edu.sjtu.wakeschedule.model.PatternStyle
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.ui.theme.PatternRenderer
import cn.edu.sjtu.wakeschedule.widget.WeekWidgetRenderer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DatabaseAndWidgetRenderTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun timeSchemeSaveAsAndScheduleBinding_persistsCustomStartAndDuration() = runBlocking {
        val dao = db.scheduleDao()
        AppDatabase.ensureSeeded(dao)

        val schemes = dao.getAllTimeSchemes()
        assertEquals(2, schemes.size)
        val sjtuScheme = schemes.first { it.name == DefaultTimeSchemes.SJTU_SCHEME_NAME }
        val origSlots = dao.getTimeSlotsSync(sjtuScheme.id)
        assertEquals(14, origSlots.size)

        // 修改第1节开始时间为 08:30、持续时间为 50 分钟，并另存为新时间方案
        val customSlots = origSlots.map { slot ->
            if (slot.nodeIndex == 1) {
                slot.copy(startMinute = 8 * 60 + 30, durationMinutes = 50)
            } else slot
        }
        val newSchemeId = dao.saveAsNewTimeScheme(
            name = "交大冬季延时作息",
            slots = customSlots
        )

        val activeSchedule = dao.getActiveScheduleSync()
        assertNotNull(activeSchedule)
        dao.updateSchedule(activeSchedule!!.copy(timeSchemeId = newSchemeId))

        val savedNewSlots = dao.getTimeSlotsSync(newSchemeId)
        assertEquals(14, savedNewSlots.size)
        assertEquals("08:30", savedNewSlots.first().startTimeText)
        assertEquals("09:20", savedNewSlots.first().endTimeText)
        assertEquals(50, savedNewSlots.first().durationMinutes)

        // 验证原内置交大方案未被污染
        val untouchedOrig = dao.getTimeSlotsSync(sjtuScheme.id)
        assertEquals("08:00", untouchedOrig.first().startTimeText)
        assertEquals(45, untouchedOrig.first().durationMinutes)
    }

    @Test
    fun renderAllPatternsAndWidgetThemes_respectsAlphaAndGeneratesCrispBitmaps() = runBlocking {
        val dao = db.scheduleDao()
        AppDatabase.ensureSeeded(dao)
        val schedule = dao.getActiveScheduleSync()!!
        val slots = dao.getTimeSlotsSync(schedule.timeSchemeId)
        val courses = SjtuJwParser.parseAuto(DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON, schedule.id).courses

        // 1. 遍历验证全部 10 种底纹在离屏渲染下无异常
        for (style in PatternStyle.entries) {
            val bmp = PatternRenderer.createWidgetSurfaceBitmap(
                widthPx = 360,
                heightPx = 220,
                density = 2.0f,
                useGradient = true,
                bgStartHex = 0xFFFFFFFF,
                bgEndHex = 0xFFF4ECEF,
                gradientAngleDeg = 135,
                bgAlpha = 0.85f,
                patternStyle = style,
                patternColorHex = 0xFFC8161D,
                patternAlpha = 0.18f,
                patternScale = 1.0f,
                patternStrokeDp = 1.2f,
                cornerRadiusDp = 20f,
                borderEnabled = true,
                borderColorHex = 0xFFFFFFFF,
                borderAlpha = 0.5f
            )
            assertEquals(360, bmp.width)
            assertEquals(220, bmp.height)
        }

        // 2. 验证 0% 全透明底板小组件确实具备透明像素通道
        val transparentSurface = PatternRenderer.createWidgetSurfaceBitmap(
            widthPx = 300,
            heightPx = 200,
            density = 2.0f,
            useGradient = false,
            bgStartHex = 0xFFFFFFFF,
            bgEndHex = 0xFFFFFFFF,
            gradientAngleDeg = 0,
            bgAlpha = 0.0f,
            patternStyle = PatternStyle.NONE,
            patternColorHex = 0xFF000000,
            patternAlpha = 0.0f,
            patternScale = 1.0f,
            patternStrokeDp = 1.0f,
            cornerRadiusDp = 20f,
            borderEnabled = false,
            borderColorHex = 0xFFFFFFFF,
            borderAlpha = 0.0f
        )
        assertEquals(0, Color.alpha(transparentSurface.getPixel(150, 100)))

        // 3. 渲染多套代表性主题的小组件预览图，输出至 build/widget-previews 供视觉审计
        val outDir = File("build/widget-previews").apply { mkdirs() }
        val previewThemes = listOf(
            ThemePresets.presets.first { it.id == "sjtu_crimson" },
            ThemePresets.presets.first { it.id == "cyber_dark" },
            ThemePresets.presets.first { it.id == "macaron_sakura" }
        )
        val monday = LocalDate.ofEpochDay(schedule.startDateEpochDay).plusWeeks(7) // 第8周周一
        for (preset in previewThemes) {
            val widgetBmp = WeekWidgetRenderer.renderWeekScheduleBitmap(
                widthPx = 720,
                heightPx = 760,
                density = 2.0f,
                schedule = schedule,
                slots = slots,
                courses = courses,
                theme = preset.config,
                today = monday
            )
            assertTrue(widgetBmp.width > 0 && widgetBmp.height > 0)
            val file = File(outDir, "week_widget_${preset.id}.png")
            FileOutputStream(file).use { fos ->
                widgetBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            assertTrue(file.exists() && file.length() > 1024)
        }
    }

    @Test
    fun threeScopeCourseDeletionAndDayReschedule_workAtomically() = runBlocking {
        val dao = db.scheduleDao()
        AppDatabase.ensureSeeded(dao)
        val schedule = dao.getActiveScheduleSync()!!
        val courses = SjtuJwParser.parseAuto(DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON, schedule.id).courses
        dao.replaceCoursesForSchedule(schedule.id, courses)

        // 1. 仅删除「这一次」课程：删除数学分析(周一1-2节) 第 8 周 -> 应拆分为 1-7周 与 9-16周
        val mathMon = dao.getCoursesSync(schedule.id).first { it.courseName == "数学分析 (A类)" && it.dayOfWeek == 1 }
        dao.removeSingleWeekByCourseId(mathMon.id, targetWeek = 8)
        val mathMonSegments = dao.getCoursesSync(schedule.id)
            .filter { it.courseName == "数学分析 (A类)" && it.dayOfWeek == 1 }
            .sortedBy { it.startWeek }
        assertEquals(2, mathMonSegments.size)
        assertEquals(1 to 7, mathMonSegments[0].startWeek to mathMonSegments[0].endWeek)
        assertEquals(9 to 16, mathMonSegments[1].startWeek to mathMonSegments[1].endWeek)
        assertTrue(mathMonSegments.none { it.isActiveInWeek(8) })
        assertTrue(mathMonSegments.any { it.isActiveInWeek(7) })
        assertTrue(mathMonSegments.any { it.isActiveInWeek(9) })

        // 2. 删除「该时间段」全部节次：应同时移除拆分后的周一两段，但保留周三 3-4 节的数学分析
        dao.deleteCourseSlotAllWeeks(schedule.id, "数学分析 (A类)", dayOfWeek = 1, startNode = 1, stepNodes = 2)
        val remainingMath = dao.getCoursesSync(schedule.id).filter { it.courseName == "数学分析 (A类)" }
        assertEquals(1, remainingMath.size)
        assertEquals(3, remainingMath.first().dayOfWeek)

        // 3. 删除「该课程所有时间段」：彻底清空所有数学分析
        dao.deleteCourseAllSlots(schedule.id, "数学分析 (A类)")
        assertTrue(dao.getCoursesSync(schedule.id).none { it.courseName == "数学分析 (A类)" })

        // 4. 整天调课：将第 8 周周二的全部课程移动到第 8 周周六
        val tueBefore = dao.getCoursesSync(schedule.id).filter { it.dayOfWeek == 2 && it.isActiveInWeek(8) }
        assertTrue(tueBefore.isNotEmpty())
        val movedCount = dao.rescheduleDayCourses(
            scheduleId = schedule.id,
            fromWeek = 8,
            fromDayOfWeek = 2,
            toWeek = 8,
            toDayOfWeek = 6,
            clearTargetDayFirst = false
        )
        assertEquals(tueBefore.size, movedCount)
        val afterAll = dao.getCoursesSync(schedule.id)
        // 第 8 周周二应已清空，第 8 周周六应出现这几门课，第 7/9 周周二不受影响
        assertTrue(afterAll.none { it.dayOfWeek == 2 && it.isActiveInWeek(8) })
        assertEquals(tueBefore.size, afterAll.count { it.dayOfWeek == 6 && it.isActiveInWeek(8) })
        assertEquals(tueBefore.size, afterAll.count { it.dayOfWeek == 2 && it.isActiveInWeek(7) })
        assertEquals(tueBefore.size, afterAll.count { it.dayOfWeek == 2 && it.isActiveInWeek(9) })
    }
}
