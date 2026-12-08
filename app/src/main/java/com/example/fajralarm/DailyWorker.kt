package com.example.fajralarm

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** يعيد جلب الأوقات وجدولة المنبهات كل ~12 ساعة حتى تبقى دقيقة مع تغيّر الفصول. */
class DailyWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        FajrScheduler.scheduleAll(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
