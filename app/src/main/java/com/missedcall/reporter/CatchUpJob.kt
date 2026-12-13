package com.missedcall.reporter

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/** Periodic catch-up (about every 15 min, survives reboot). Works even when the service was killed by the phone. */
class CatchUpJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        val app = applicationContext
        val s = Store(app)
        if (!s.monitoring || !s.setupDone) { jobFinished(p, false); return false }
        if (s.mode == Store.MODE_SMS) { jobFinished(p, false); return false }
        Thread {
            try { Reporter.checkAndReport(app, "job") } catch (e: Exception) { }
            jobFinished(p, false)
        }.start()
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean = true

    companion object {
        private const val ID = 4711
        fun schedule(c: Context) {
            try {
                val js = c.getSystemService(JobScheduler::class.java)
                val info = JobInfo.Builder(ID, ComponentName(c, CatchUpJob::class.java))
                    .setPeriodic(15 * 60 * 1000L).setPersisted(true).build()
                js.schedule(info)
            } catch (e: Exception) { }
        }
        fun cancel(c: Context) { try { c.getSystemService(JobScheduler::class.java).cancel(ID) } catch (e: Exception) { } }
    }
}
