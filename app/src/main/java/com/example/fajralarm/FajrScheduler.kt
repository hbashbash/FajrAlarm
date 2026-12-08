package com.example.fajralarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object FajrScheduler {
    // الفرق بالدقائق عن وقت الفجر: قبل 15، وقت الفجر، بعد 10
    private val OFFSETS = listOf(-15, 0, 10)
    private const val DAYS_AHEAD = 2

    // طريقة الحساب: 5 = الهيئة المصرية العامة للمساحة (شائعة في فلسطين). غيّرها إذا لزم.
    private const val METHOD = 5

    fun prefs(c: Context) = c.getSharedPreferences("fajr", Context.MODE_PRIVATE)

    /** يجلب وقت الفجر من الإنترنت لتاريخ معيّن. يجب استدعاؤه من thread خلفي. */
    private fun fetchFajr(city: String, country: String, date: LocalDate): ZonedDateTime {
        val d = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val url = "https://api.aladhan.com/v1/timingsByCity/$d?city=" +
            URLEncoder.encode(city, "UTF-8") + "&country=" +
            URLEncoder.encode(country, "UTF-8") + "&method=$METHOD"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val data = JSONObject(body).getJSONObject("data")
        val fajr = data.getJSONObject("timings").getString("Fajr").substring(0, 5)
        val zone = ZoneId.of(data.getJSONObject("meta").getString("timezone"))
        return ZonedDateTime.of(date, LocalTime.parse(fajr), zone)
    }

    /** يجلب الأوقات ويجدول المنبهات. يرجع نصاً يصف ما تم جدولته. */
    fun scheduleAll(ctx: Context): String {
        val p = prefs(ctx)
        val city = p.getString("city", "Gaza")!!
        val country = p.getString("country", "Palestine")!!
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = ZonedDateTime.now()
        val fmt = DateTimeFormatter.ofPattern("EEE d/M HH:mm")
        val sb = StringBuilder()

        for (day in 0 until DAYS_AHEAD) {
            val fajr = fetchFajr(city, country, LocalDate.now().plusDays(day.toLong()))
            OFFSETS.forEachIndexed { i, off ->
                val t = fajr.plusMinutes(off.toLong())
                val code = day * 10 + i
                val pi = pending(ctx, code, off)
                am.cancel(pi)
                if (t.isAfter(now)) {
                    am.setAlarmClock(
                        AlarmManager.AlarmClockInfo(t.toInstant().toEpochMilli(), pi), pi
                    )
                    sb.append("• ").append(t.format(fmt)).append('\n')
                }
            }
        }
        return sb.toString().ifBlank { "لا توجد منبهات قادمة" }
    }

    private fun pending(ctx: Context, code: Int, off: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).putExtra("offset", off)
        return PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
