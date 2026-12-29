package cn.edu.sjtu.wakeschedule

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cn.edu.sjtu.wakeschedule.ui.components.CourseDeleteScope
import cn.edu.sjtu.wakeschedule.ui.screens.AboutScreen
import cn.edu.sjtu.wakeschedule.ui.screens.SjtuImportExportScreen
import cn.edu.sjtu.wakeschedule.ui.screens.ThemeCustomizeScreen
import cn.edu.sjtu.wakeschedule.ui.screens.TimeSchemeScreen
import cn.edu.sjtu.wakeschedule.ui.screens.TimetableMainScreen
import cn.edu.sjtu.wakeschedule.ui.theme.ColorUtils
import cn.edu.sjtu.wakeschedule.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WakeScheduleRootApp()
        }
    }
}

@Composable
fun WakeScheduleRootApp(vm: MainViewModel = viewModel()) {
    val uiState by vm.uiState.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val accentColor = ColorUtils.hexToComposeColor(uiState.theme.accentColorHex)
    val bgIsLight = ColorUtils.hexToComposeColor(uiState.theme.backgroundColorHex).luminance() > 0.5f
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowInsetsControllerCompat(window, view)
        controller.isAppearanceLightStatusBars = bgIsLight
        controller.isAppearanceLightNavigationBars = bgIsLight
    }
    val dynamicScheme = remember(accentColor) {
        lightColorScheme(
            primary = accentColor,
            primaryContainer = accentColor.copy(alpha = 0.16f),
            onPrimary = Color.White
        )
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    MaterialTheme(colorScheme = dynamicScheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = "timetable"
            ) {
                composable("timetable") {
                    TimetableMainScreen(
                        uiState = uiState,
                        onNavigateImport = { navController.navigate("import_export") },
                        onNavigateTimeScheme = { navController.navigate("time_scheme") },
                        onNavigateCustomize = { navController.navigate("customize") },
                        onNavigateAbout = { navController.navigate("about") },
                        onLoadSjtuSample = { vm.loadSjtuSampleCourses(asNewSchedule = false) },
                        onSaveCourse = { course, syncColor -> vm.saveCourse(course, syncColor) },
                        onDeleteCourseWithScope = { course, scope, week ->
                            when (scope) {
                                CourseDeleteScope.THIS_OCCURRENCE -> vm.deleteCourseSingleWeek(course, week)
                                CourseDeleteScope.THIS_TIME_SLOT -> vm.deleteCourseSlotAllWeeks(course)
                                CourseDeleteScope.ALL_SLOTS_OF_COURSE -> vm.deleteCourseAllSlots(course)
                            }
                        },
                        onRescheduleDay = { fw, fd, tw, td, clearTarget ->
                            vm.rescheduleDayCourses(fw, fd, tw, td, clearTarget)
                        },
                        onSwitchSchedule = { id -> vm.switchActiveSchedule(id) },
                        onUpdateSchedule = { s -> vm.updateScheduleSettings(s) },
                        onCreateSchedule = { name, start, weeks, schemeId ->
                            vm.createSchedule(name, start, weeks, schemeId)
                        },
                        onDeleteSchedule = { id -> vm.deleteSchedule(id) },
                        onUpdateReminder = { enabled, mins -> vm.updateReminderConfig(enabled, mins) },
                        onSendTestReminder = { vm.sendTestReminderNotification() }
                    )
                }

                composable("import_export") {
                    SjtuImportExportScreen(
                        activeScheduleName = uiState.activeSchedule?.name ?: "上海交大课表",
                        onBack = { navController.popBackStack() },
                        onImportSjtuRaw = { raw, asNew, onDone ->
                            vm.importFromSjtuContent(raw, importAsNewSchedule = asNew, onSuccess = onDone)
                        },
                        onLoadSjtuSample = { asNew -> vm.loadSjtuSampleCourses(asNewSchedule = asNew) },
                        onExportJson = { uri -> vm.exportJsonToUri(uri) },
                        onExportCsv = { uri -> vm.exportCsvToUri(uri) },
                        onExportIcs = { uri -> vm.exportIcsToUri(uri) },
                        onImportJson = { uri, asNew -> vm.importJsonFromUri(uri, asNew) },
                        onImportCsv = { uri, append -> vm.importCsvFromUri(uri, append) },
                        onPostMessage = { msg -> vm.postMessage(msg) }
                    )
                }

                composable("time_scheme") {
                    TimeSchemeScreen(
                        schemes = uiState.timeSchemes,
                        activeSchedule = uiState.activeSchedule,
                        activeSlots = uiState.activeTimeSlots,
                        courses = uiState.courses,
                        reminderConfig = uiState.theme.reminderConfig,
                        observeSlots = { schemeId -> vm.observeSlotsForScheme(schemeId) },
                        onBack = { navController.popBackStack() },
                        onApplySchemeToSchedule = { schemeId -> vm.applyTimeSchemeToActiveSchedule(schemeId) },
                        onUpdateScheme = { schemeId, name, slots ->
                            vm.updateExistingTimeScheme(schemeId, name, slots)
                        },
                        onSaveAsNewScheme = { name, slots, applyNow ->
                            vm.saveAsNewTimeScheme(name, slots, applyNow)
                        },
                        onDeleteCustomScheme = { id -> vm.deleteCustomTimeScheme(id) },
                        onUpdateReminder = { enabled, mins -> vm.updateReminderConfig(enabled, mins) },
                        onSendTestReminder = { vm.sendTestReminderNotification() }
                    )
                }

                composable("customize") {
                    ThemeCustomizeScreen(
                        theme = uiState.theme,
                        schedule = uiState.activeSchedule,
                        slots = uiState.activeTimeSlots,
                        courses = uiState.courses,
                        onBack = { navController.popBackStack() },
                        onUpdateTheme = { transform -> vm.updateTheme(transform) },
                        onApplyPreset = { preset, recolor, syncWidget ->
                            vm.applyPreset(preset, recolor, syncWidget)
                        },
                        onApplyPalette = { palId -> vm.applyCoursePalette(palId) },
                        onPickWallpaper = { uri -> vm.importCustomWallpaper(uri) },
                        onClearWallpaper = { vm.clearCustomWallpaper() },
                        onSyncWidgetFromMain = { vm.syncWidgetThemeFromMainScreen() },
                        onPinWidget = { isWeek -> vm.requestPinDesktopWidget(isWeek) },
                        onRefreshWidgets = { vm.forceRefreshWidgets() }
                    )
                }

                composable("about") {
                    AboutScreen(onBack = { navController.popBackStack() })
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            )
        }
    }
}
