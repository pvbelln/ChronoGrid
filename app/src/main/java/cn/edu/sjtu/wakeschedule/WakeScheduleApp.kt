package cn.edu.sjtu.wakeschedule

import android.app.Application
import cn.edu.sjtu.wakeschedule.data.AppDatabase
import cn.edu.sjtu.wakeschedule.data.ScheduleRepository
import cn.edu.sjtu.wakeschedule.data.ThemePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WakeScheduleApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val themeRepository: ThemePreferencesRepository by lazy { ThemePreferencesRepository(this) }
    val scheduleRepository: ScheduleRepository by lazy {
        ScheduleRepository(this, database.scheduleDao(), themeRepository)
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            scheduleRepository.ensureInitialized()
        }
    }
}
