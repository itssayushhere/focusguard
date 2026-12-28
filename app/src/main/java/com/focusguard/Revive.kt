package com.focusguard

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import kotlin.concurrent.thread

/**
 * A killed accessibility service stays "on" in Settings but dead. Switching it off and on again brings it back,
 * which needs WRITE_SECURE_SETTINGS: adb shell pm grant com.focusguard android.permission.WRITE_SECURE_SETTINGS
 */
object Revive {
    const val REVIVING = "reviving"
    private const val KEY = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES

    fun canRestart(c: Context) =
        c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private fun entries(c: Context) =
        Settings.Secure.getString(c.contentResolver, KEY).orEmpty().split(':').filter { it.isNotEmpty() }

    /** Switched on in Settings. Says nothing about whether it is running: see GuardService.running. */
    fun isOn(c: Context) = entries(c).any { it.startsWith("${c.packageName}/") }

    /** Restarts the service only if it is switched on but dead. Blocks briefly, so call it off the main thread. */
    @Synchronized
    fun restartIfDead(c: Context): Boolean {
        val prefs = WatchList.prefs(c)
        if (GuardService.running || !canRestart(c)) return false
        // Off means the user got through the pause screen, unless we were killed halfway through a restart.
        if (!isOn(c) && !prefs.getBoolean(REVIVING, false)) return false
        prefs.edit().putBoolean(REVIVING, true).commit()
        // Only our own entry is touched: other accessibility apps stay as they are.
        val others = entries(c).filterNot { it.startsWith("${c.packageName}/") }
        Settings.Secure.putString(c.contentResolver, KEY, others.joinToString(":"))
        Thread.sleep(500)
        val me = ComponentName(c, GuardService::class.java).flattenToString()
        Settings.Secure.putString(c.contentResolver, KEY, (others + me).joinToString(":"))
        Settings.Secure.putInt(c.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        prefs.edit().remove(REVIVING).commit()
        return true
    }
}

/** Checks every 15 minutes (the shortest Android allows); this is what wakes us after super power saving. */
class ReviveJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            Revive.restartIfDead(this)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val ID = 1

        fun schedule(c: Context) {
            if (!BuildConfig.GUARDED) return // the Play build has no such service
            val jobs = c.getSystemService(JobScheduler::class.java)
            if (jobs.getPendingJob(ID) != null) return
            jobs.schedule(JobInfo.Builder(ID, ComponentName(c, ReviveJob::class.java))
                .setPeriodic(15 * 60_000L).setPersisted(true).build())
        }
    }
}
