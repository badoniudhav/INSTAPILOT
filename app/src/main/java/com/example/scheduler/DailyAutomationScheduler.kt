package com.example.scheduler

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.ai.CaptionAiRepository
import com.example.data.ai.VideoFrameExtractor
import com.example.data.instagram.HybridInstagramAdapter
import com.example.data.repository.InstaPilotRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Schedules daily background checks on-device via JobScheduler and defines the
 * server-side Cloud Scheduler + Node.js Worker architecture blueprint so scheduled
 * publishing can execute reliably even when the user's phone is switched off.
 */
class DailyAutomationScheduler(private val context: Context) {

    fun scheduleDailyWindow(enabled: Boolean, hour: Int, minute: Int): Long {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
        val nextRunMs = InstaPilotRepository.computeNextDailyRunEpochMs(hour, minute)
        if (!enabled) {
            scheduler?.cancel(JOB_ID)
            Log.d(TAG, "Daily automation job cancelled.")
            return nextRunMs
        }

        val component = ComponentName(context, AutomationJobService::class.java)
        val delayMs = (nextRunMs - System.currentTimeMillis()).coerceAtLeast(60_000L)
        val jobInfo = JobInfo.Builder(JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setMinimumLatency(delayMs)
            .setOverrideDeadline(delayMs + 15 * 60_000L)
            .setPersisted(true)
            .build()

        scheduler?.schedule(jobInfo)
        Log.d(TAG, "Scheduled daily automation job in ${delayMs / 60_000L} mins.")
        return nextRunMs
    }

    companion object {
        private const val TAG = "DailyScheduler"
        private const val JOB_ID = 42019

        val serverArchitectureSteps = listOf(
            "1. Cloud Scheduler triggers Node.js / Cloud Function worker every 15 minutes (0 * * * *).",
            "2. Worker queries Firestore for users whose automationStatus == 'ACTIVE' and nextRunEpochMs <= now.",
            "3. Worker picks oldest PENDING/SCHEDULED Reel (never PUBLISHED), invokes Gemini for unique caption + hashtags.",
            "4. Worker uploads Reel container via Meta Graph API (POST /{ig-user-id}/media) using encrypted server-side token.",
            "5. Executes reliably even when the user's Android device is powered off or offline."
        )
    }
}

class AutomationJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            Log.d(TAG, "Skipping background automation job: user not signed in.")
            return false
        }

        serviceScope.launch {
            try {
                val repo = InstaPilotRepository(applicationContext)
                val ai = CaptionAiRepository(VideoFrameExtractor(applicationContext))
                val adapter = HybridInstagramAdapter()
                repo.executeAutomationCycle(ai, adapter, manualTrigger = false)
            } catch (e: Exception) {
                Log.e(TAG, "Background automation cycle error", e)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return true
    }

    private companion object {
        const val TAG = "AutomationJobService"
    }
}
