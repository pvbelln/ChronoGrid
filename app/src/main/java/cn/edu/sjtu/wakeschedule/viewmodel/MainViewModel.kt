package cn.edu.sjtu.wakeschedule.viewmodel

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.edu.sjtu.wakeschedule.WakeScheduleApp
import cn.edu.sjtu.wakeschedule.data.DefaultTimeSchemes
import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.data.entity.ScheduleEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSchemeEntity
import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity
import cn.edu.sjtu.wakeschedule.importer.ScheduleImportExport
import cn.edu.sjtu.wakeschedule.importer.SjtuJwParser
import cn.edu.sjtu.wakeschedule.model.BackgroundMode
import cn.edu.sjtu.wakeschedule.model.ReminderConfig
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.ThemePreset
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.reminder.ClassReminderScheduler
import cn.edu.sjtu.wakeschedule.widget.TodayScheduleWidgetProvider
import cn.edu.sjtu.wakeschedule.widget.WeekScheduleWidgetProvider
import cn.edu.sjtu.wakeschedule.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class MainUiState(
    val isReady: Boolean = false,
    val schedules: List<ScheduleEntity> = emptyList(),
    val activeSchedule: ScheduleEntity? = null,
    val timeSchemes: List<TimeSchemeEntity> = emptyList(),
    val activeTimeSlots: List<TimeSlotEntity> = emptyList(),
    val courses: List<CourseEntity> = emptyList(),
    val theme: ThemeConfig = ThemeConfig(),
    val currentActualWeek: Int = 1,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WakeScheduleApp
    private val repo = app.scheduleRepository
    private val themeRepo = app.themeRepository

    private val messageFlow = MutableStateFlow<String?>(null)

    private val activeScheduleFlow = repo.observeActiveSchedule()

    private val activeSlotsFlow = activeScheduleFlow.flatMapLatest { schedule ->
        if (schedule == null) flowOf(emptyList()) else repo.observeTimeSlots(schedule.timeSchemeId)
    }

    private val activeCoursesFlow = activeScheduleFlow.flatMapLatest { schedule ->
        if (schedule == null) flowOf(emptyList()) else repo.observeCourses(schedule.id)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repo.observeAllSchedules(),
        activeScheduleFlow,
        repo.observeAllTimeSchemes(),
        activeSlotsFlow,
        combine(activeCoursesFlow, themeRepo.themeFlow, messageFlow) { c, t, m -> Triple(c, t, m) }
    ) { schedules, activeSchedule, schemes, slots, triple ->
        val (courses, theme, msg) = triple
        val currentWeek = activeSchedule?.calculateCurrentWeek(LocalDate.now()) ?: 1
        MainUiState(
            isReady = activeSchedule != null,
            schedules = schedules,
            activeSchedule = activeSchedule,
            timeSchemes = schemes,
            activeTimeSlots = slots,
            courses = courses,
            theme = theme,
            currentActualWeek = currentWeek,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }

    fun postMessage(msg: String) {
        messageFlow.value = msg
    }

    fun observeSlotsForScheme(schemeId: Long): Flow<List<TimeSlotEntity>> =
        repo.observeTimeSlots(schemeId)

    // ================= 课程增删改 =================

    fun saveCourse(course: CourseEntity, syncSameNameStyle: Boolean) {
        viewModelScope.launch {
            repo.saveCourse(course, syncSameNameStyle)
            postMessage("已保存课程：${course.courseName}")
        }
    }

    fun deleteCourseSingleWeek(course: CourseEntity, week: Int) {
        viewModelScope.launch {
            repo.deleteCourseSingleWeek(course.id, week)
            postMessage("已删除第${week}周的「${course.courseName}」")
        }
    }

    fun deleteCourseSlotAllWeeks(course: CourseEntity) {
        viewModelScope.launch {
            repo.deleteCourseSlotAllWeeks(course)
            postMessage("已删除「${course.courseName}」该时间段的全部节次")
        }
    }

    fun deleteCourseAllSlots(course: CourseEntity) {
        viewModelScope.launch {
            repo.deleteCourseAllSlots(course.scheduleId, course.courseName)
            postMessage("已删除「${course.courseName}」在所有时间段的全部课程")
        }
    }

    fun rescheduleDayCourses(
        fromWeek: Int,
        fromDayOfWeek: Int,
        toWeek: Int,
        toDayOfWeek: Int,
        clearTargetDayFirst: Boolean
    ) {
        viewModelScope.launch {
            val scheduleId = uiState.value.activeSchedule?.id ?: return@launch
            val movedCount = repo.rescheduleDayCourses(
                scheduleId = scheduleId,
                fromWeek = fromWeek,
                fromDayOfWeek = fromDayOfWeek,
                toWeek = toWeek,
                toDayOfWeek = toDayOfWeek,
                clearTargetDayFirst = clearTargetDayFirst
            )
            if (movedCount > 0) {
                val days = listOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
                postMessage(
                    "调课成功：已将第${fromWeek}周${days[fromDayOfWeek]}的 $movedCount 节课程移至第${toWeek}周${days[toDayOfWeek]}"
                )
            } else {
                postMessage("源日期当天没有可调动的课程")
            }
        }
    }

    // ================= 多课表与学期配置 =================

    fun createSchedule(name: String, startDate: LocalDate, totalWeeks: Int, timeSchemeId: Long) {
        viewModelScope.launch {
            repo.createSchedule(
                name = name,
                startDateEpochDay = startDate.toEpochDay(),
                totalWeeks = totalWeeks,
                timeSchemeId = timeSchemeId,
                setAsActive = true
            )
            postMessage("已新建并切换至课表：$name")
        }
    }

    fun updateScheduleSettings(schedule: ScheduleEntity) {
        viewModelScope.launch {
            repo.updateSchedule(schedule)
            postMessage("已更新课表设置")
        }
    }

    fun switchActiveSchedule(scheduleId: Long) {
        viewModelScope.launch {
            repo.switchActiveSchedule(scheduleId)
        }
    }

    fun deleteSchedule(scheduleId: Long) {
        viewModelScope.launch {
            if (uiState.value.schedules.size <= 1) {
                postMessage("至少需保留一份课表")
                return@launch
            }
            repo.deleteSchedule(scheduleId)
            postMessage("已删除课表")
        }
    }

    // ================= 上海交大 i.sjtu.edu.cn 导入与示例数据 =================

    fun importFromSjtuContent(
        rawContent: String,
        importAsNewSchedule: Boolean,
        overrideScheduleName: String? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                val state = uiState.value
                val palette = ThemePresets.getPalette(state.theme.paletteId)
                val parsed = withContext(Dispatchers.Default) {
                    SjtuJwParser.parseAuto(rawContent, scheduleId = 0L, palette = palette)
                }
                require(parsed.courses.isNotEmpty()) { "未解析到任何有效排课记录，请确认当前学期已有排课" }

                val sjtuSchemeId = state.timeSchemes.firstOrNull {
                    it.name.contains("SJTU") || it.name.contains("上海交大")
                }?.id ?: state.activeSchedule?.timeSchemeId ?: state.timeSchemes.first().id

                val targetScheduleId = if (importAsNewSchedule || state.activeSchedule == null) {
                    val todayMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val startMonday = state.activeSchedule?.let { LocalDate.ofEpochDay(it.startDateEpochDay) }
                        ?: todayMonday.minusWeeks(7)
                    val scheduleTitle = overrideScheduleName?.takeIf { it.isNotBlank() }
                        ?: parsed.suggestedScheduleName
                        ?: "SJTU 导入课表"
                    val maxWeek = maxOf(18, parsed.courses.maxOfOrNull { it.endWeek } ?: 18)
                    repo.createSchedule(
                        name = scheduleTitle,
                        startDateEpochDay = startMonday.toEpochDay(),
                        totalWeeks = maxWeek,
                        timeSchemeId = sjtuSchemeId,
                        setAsActive = true
                    )
                } else {
                    state.activeSchedule.id
                }

                repo.replaceCoursesInSchedule(targetScheduleId, parsed.courses)
                parsed
            }.onSuccess { parsed ->
                val distinctCount = parsed.courses.map { it.courseName }.distinct().size
                val extra = if (parsed.practicalNotes.isNotEmpty()) {
                    "（另含实践课 ${parsed.practicalNotes.size} 门）"
                } else ""
                postMessage("成功导入课表：$distinctCount 门课程，共 ${parsed.courses.size} 个排课时段$extra")
                onSuccess?.invoke()
            }.onFailure { e ->
                postMessage("导入失败：${e.message}")
            }
        }
    }

    fun loadSjtuSampleCourses(asNewSchedule: Boolean = false) {
        importFromSjtuContent(
            rawContent = DefaultTimeSchemes.SAMPLE_SJTU_KBLIST_JSON,
            importAsNewSchedule = asNewSchedule,
            overrideScheduleName = "示例课表"
        )
    }

    // ================= JSON / CSV / ICS 导入导出 =================

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val state = uiState.value
                val schedule = state.activeSchedule ?: error("当前无激活课表")
                val schemeName = state.timeSchemes.firstOrNull { it.id == schedule.timeSchemeId }?.name ?: "默认作息"
                val content = withContext(Dispatchers.Default) {
                    ScheduleImportExport.exportToJson(
                        schedule = schedule,
                        schemeName = schemeName,
                        slots = state.activeTimeSlots,
                        courses = state.courses,
                        themeConfig = state.theme
                    )
                }
                writeTextToUri(uri, content)
            }.onSuccess {
                postMessage("已成功导出 JSON 完整课表备份")
            }.onFailure { e ->
                postMessage("导出 JSON 失败：${e.message}")
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val courses = uiState.value.courses
                val content = withContext(Dispatchers.Default) {
                    ScheduleImportExport.exportToCsv(courses)
                }
                writeTextToUri(uri, content)
            }.onSuccess {
                postMessage("已成功导出 CSV 课表文件（支持 Excel 直接打开）")
            }.onFailure { e ->
                postMessage("导出 CSV 失败：${e.message}")
            }
        }
    }

    fun exportIcsToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val state = uiState.value
                val schedule = state.activeSchedule ?: error("当前无激活课表")
                val content = withContext(Dispatchers.Default) {
                    ScheduleImportExport.exportToIcs(
                        schedule = schedule,
                        slots = state.activeTimeSlots,
                        courses = state.courses
                    )
                }
                writeTextToUri(uri, content)
            }.onSuccess {
                postMessage("已成功导出 .ics 日历文件，可导入系统日历提醒")
            }.onFailure { e ->
                postMessage("导出 ICS 失败：${e.message}")
            }
        }
    }

    fun importJsonFromUri(uri: Uri, createNewSchedule: Boolean, restoreThemeIfPresent: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                val raw = readTextFromUri(uri)
                val state = uiState.value
                val palette = ThemePresets.getPalette(state.theme.paletteId)
                val bundle = withContext(Dispatchers.Default) {
                    ScheduleImportExport.importFromJsonOrSjtu(raw, 0L, palette)
                }

                // 如果备份包内携带了自定义时间方案节次，按需另存为新时间方案
                var targetSchemeId = state.activeSchedule?.timeSchemeId ?: state.timeSchemes.first().id
                if (bundle.timeSlots.isNotEmpty()) {
                    val matched = state.timeSchemes.firstOrNull { it.name == bundle.timeSchemeName }
                    targetSchemeId = matched?.id ?: repo.saveAsNewTimeScheme(
                        schemeName = bundle.timeSchemeName.ifBlank { "导入作息方案" },
                        slots = bundle.timeSlots
                    )
                }

                val scheduleId = if (createNewSchedule || state.activeSchedule == null) {
                    repo.createSchedule(
                        name = bundle.scheduleName.ifBlank { "导入课表" },
                        startDateEpochDay = bundle.startDateEpochDay,
                        totalWeeks = bundle.totalWeeks.coerceIn(1, 30),
                        timeSchemeId = targetSchemeId,
                        setAsActive = true
                    )
                } else {
                    val cur = state.activeSchedule
                    repo.updateSchedule(cur.copy(timeSchemeId = targetSchemeId))
                    cur.id
                }

                repo.replaceCoursesInSchedule(scheduleId, bundle.courses)
                if (restoreThemeIfPresent && bundle.themeConfig != null) {
                    themeRepo.saveTheme(bundle.themeConfig)
                    WidgetUpdater.notifyAllWidgets(app)
                }
                bundle.courses.size
            }.onSuccess { count ->
                postMessage("成功从 JSON 导入 $count 条课程记录")
            }.onFailure { e ->
                postMessage("导入 JSON 失败：${e.message}")
            }
        }
    }

    fun importCsvFromUri(uri: Uri, appendToCurrent: Boolean) {
        viewModelScope.launch {
            runCatching {
                val raw = readTextFromUri(uri)
                val state = uiState.value
                val schedule = state.activeSchedule ?: error("当前无激活课表")
                val palette = ThemePresets.getPalette(state.theme.paletteId)
                val courses = withContext(Dispatchers.Default) {
                    ScheduleImportExport.importFromCsv(raw, schedule.id, palette)
                }
                require(courses.isNotEmpty()) { "CSV 中未解析到有效课程行" }
                if (appendToCurrent) {
                    repo.appendCoursesToSchedule(schedule.id, courses)
                } else {
                    repo.replaceCoursesInSchedule(schedule.id, courses)
                }
                courses.size
            }.onSuccess { count ->
                postMessage("成功从 CSV 导入 $count 条课程记录")
            }.onFailure { e ->
                postMessage("导入 CSV 失败：${e.message}")
            }
        }
    }

    // ================= 时间方案：修改每节课开始时间、持续时间并另存为新方案 =================

    fun updateExistingTimeScheme(schemeId: Long, newName: String?, slots: List<TimeSlotEntity>) {
        viewModelScope.launch {
            repo.updateTimeSchemeSlots(schemeId, newName, slots)
            postMessage("已更新时间方案（共 ${slots.size} 节）")
        }
    }

    fun saveAsNewTimeScheme(
        schemeName: String,
        slots: List<TimeSlotEntity>,
        applyToCurrentSchedule: Boolean
    ) {
        viewModelScope.launch {
            val activeSchedule = if (applyToCurrentSchedule) uiState.value.activeSchedule else null
            repo.saveAsNewTimeScheme(
                schemeName = schemeName,
                slots = slots,
                bindToSchedule = activeSchedule
            )
            postMessage(
                if (applyToCurrentSchedule) "已另存为「$schemeName」并应用到当前课表"
                else "已另存为新时间方案「$schemeName」"
            )
        }
    }

    fun applyTimeSchemeToActiveSchedule(schemeId: Long) {
        viewModelScope.launch {
            val active = uiState.value.activeSchedule ?: return@launch
            repo.updateSchedule(active.copy(timeSchemeId = schemeId))
            val schemeName = uiState.value.timeSchemes.firstOrNull { it.id == schemeId }?.name ?: ""
            postMessage("当前课表已切换至作息方案：$schemeName")
        }
    }

    fun deleteCustomTimeScheme(schemeId: Long) {
        viewModelScope.launch {
            repo.deleteCustomTimeScheme(schemeId)
            postMessage("已删除自定义时间方案")
        }
    }

    // ================= 深度定制与美化（主界面 + 桌面小组件） =================

    fun updateTheme(transform: (ThemeConfig) -> ThemeConfig) {
        viewModelScope.launch {
            val updated = transform(uiState.value.theme)
            themeRepo.saveTheme(updated)
            WidgetUpdater.notifyAllWidgets(app)
        }
    }

    fun applyPreset(preset: ThemePreset, recolorExistingCourses: Boolean, syncToWidget: Boolean) {
        viewModelScope.launch {
            val current = uiState.value.theme
            val nextConfig = preset.config.copy(
                backgroundImagePath = current.backgroundImagePath,
                timeAxisMode = current.timeAxisMode,
                showWeekend = current.showWeekend,
                mondayFirst = current.mondayFirst,
                widgetTheme = if (syncToWidget) preset.config.widgetTheme else current.widgetTheme
            )
            themeRepo.saveTheme(nextConfig)
            if (recolorExistingCourses) {
                val activeId = uiState.value.activeSchedule?.id
                if (activeId != null) {
                    repo.applyPaletteToScheduleCourses(
                        activeId,
                        ThemePresets.getPalette(preset.config.paletteId)
                    )
                }
            } else {
                WidgetUpdater.notifyAllWidgets(app)
            }
            postMessage("已套用主题：${preset.name}")
        }
    }

    fun applyCoursePalette(paletteId: String) {
        viewModelScope.launch {
            val palette = ThemePresets.getPalette(paletteId)
            val updatedTheme = uiState.value.theme.copy(paletteId = paletteId)
            themeRepo.saveTheme(updatedTheme)
            uiState.value.activeSchedule?.id?.let { scheduleId ->
                repo.applyPaletteToScheduleCourses(scheduleId, palette)
            }
            postMessage("已使用「${palette.name}」重新分配课程颜色")
        }
    }

    fun syncWidgetThemeFromMainScreen() {
        updateTheme { main ->
            val currentWt = main.widgetTheme
            main.copy(
                widgetTheme = currentWt.copy(
                    useGradient = main.backgroundMode == BackgroundMode.GRADIENT,
                    backgroundColorHex = main.backgroundColorHex,
                    backgroundEndColorHex = main.backgroundEndColorHex,
                    gradientAngleDeg = main.gradientAngleDeg,
                    patternStyle = main.patternStyle,
                    patternColorHex = main.patternColorHex,
                    patternAlpha = main.patternAlpha,
                    patternScale = main.patternScale,
                    patternStrokeDp = main.patternStrokeDp,
                    cardAlpha = main.cardAlpha,
                    primaryTextColorHex = main.headerTextColorHex,
                    secondaryTextColorHex = main.subTextColorHex,
                    accentColorHex = main.accentColorHex,
                    showWeekendInWeekWidget = main.showWeekend
                )
            )
        }
        postMessage("已将主界面配色、底纹与卡片透明度同步至桌面小组件")
    }

    fun importCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val savedPath = withContext(Dispatchers.IO) {
                    val dir = File(app.filesDir, "wallpapers").apply { mkdirs() }
                    val target = File(dir, "custom_bg_${System.currentTimeMillis()}.jpg")
                    // 先读取尺寸做采样保护，避免超大原图占用内存
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    app.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, boundsOpts)
                    }
                    var sample = 1
                    while (boundsOpts.outWidth / sample > 1600 || boundsOpts.outHeight / sample > 2800) {
                        sample *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = app.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, decodeOpts)
                    } ?: error("无法解码所选图片")

                    FileOutputStream(target).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    // 清理旧壁纸文件
                    dir.listFiles()?.filter { it.absolutePath != target.absolutePath }?.forEach { it.delete() }
                    target.absolutePath
                }
                val updated = uiState.value.theme.copy(
                    backgroundMode = BackgroundMode.IMAGE,
                    backgroundImagePath = savedPath
                )
                themeRepo.saveTheme(updated)
            }.onSuccess {
                postMessage("已设置自定义课表背景壁纸")
            }.onFailure { e ->
                postMessage("设置壁纸失败：${e.message}")
            }
        }
    }

    fun clearCustomWallpaper() {
        updateTheme { cur ->
            cur.backgroundImagePath?.let { runCatching { File(it).delete() } }
            cur.copy(
                backgroundMode = BackgroundMode.GRADIENT,
                backgroundImagePath = null
            )
        }
        postMessage("已移除自定义壁纸")
    }

    fun requestPinDesktopWidget(isWeekWidget: Boolean) {
        val manager = AppWidgetManager.getInstance(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val provider = if (isWeekWidget) {
                ComponentName(app, WeekScheduleWidgetProvider::class.java)
            } else {
                ComponentName(app, TodayScheduleWidgetProvider::class.java)
            }
            val accepted = manager.requestPinAppWidget(provider, null, null)
            if (!accepted) {
                postMessage("桌面启动器未响应固定请求，请长按手机桌面空白处在小组件列表中添加")
            }
        } else {
            postMessage("请长按手机桌面空白处，在桌面小部件中找到「拾光课表」拖出即可")
        }
    }

    fun forceRefreshWidgets() {
        WidgetUpdater.notifyAllWidgets(app)
        postMessage("已向所有桌面小组件发送刷新指令")
    }

    // ================= 上课提醒设置 =================

    fun updateReminderConfig(enabled: Boolean, minutesBefore: Int) {
        viewModelScope.launch {
            val safeMinutes = minutesBefore.coerceIn(0, 30)
            val updated = uiState.value.theme.copy(
                reminderConfig = ReminderConfig(enabled = enabled, minutesBefore = safeMinutes)
            )
            themeRepo.saveTheme(updated)
            val next = ClassReminderScheduler.rescheduleNextReminder(app)
            if (enabled) {
                val tip = if (next != null) {
                    val t = next.triggerDateTime
                    "已开启上课提醒（课前 ${safeMinutes} 分钟），下次提醒：${t.monthValue}/${t.dayOfMonth} %02d:%02d".format(t.hour, t.minute)
                } else {
                    "已开启上课提醒（课前 ${safeMinutes} 分钟），未来14天暂无待提醒课程"
                }
                postMessage(tip)
            } else {
                postMessage("已关闭上课提醒")
            }
        }
    }

    fun sendTestReminderNotification() {
        val cfg = uiState.value.theme.reminderConfig
        val prefix = if (cfg.minutesBefore == 0) "现在开始上课" else "${cfg.minutesBefore}分钟后上课"
        val sent = ClassReminderScheduler.showReminderNotification(
            context = app,
            title = "【测试】$prefix：高等数学",
            content = "08:00-09:40 · @东上院102 · 系统通知渠道工作正常",
            notificationId = 99001
        )
        postMessage(
            if (sent) "已发送测试提醒通知，请查看手机状态栏"
            else "未授予系统通知权限，请在弹出的授权窗口或系统设置中允许通知"
        )
    }

    private suspend fun writeTextToUri(uri: Uri, content: String) = withContext(Dispatchers.IO) {
        app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("无法写入目标文件")
    }

    private suspend fun readTextFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        app.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("无法读取所选文件")
    }
}
