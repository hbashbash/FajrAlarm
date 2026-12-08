package com.example.fajralarm

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var status: TextView

    private val BG = Color.parseColor("#0F2A24")
    private val CARD = Color.parseColor("#17382F")
    private val GOLD = Color.parseColor("#E0B252")
    private val SOFT = Color.parseColor("#B7CBC4")

    // الاسم بالعربي، اسم المدينة بالإنجليزي (للبحث)، الدولة
    private val cities = listOf(
        Triple("غزة", "Gaza", "Palestine"),
        Triple("رفح", "Rafah", "Palestine"),
        Triple("الخليل", "Hebron", "Palestine"),
        Triple("نابلس", "Nablus", "Palestine"),
        Triple("رام الله", "Ramallah", "Palestine"),
        Triple("القدس", "Jerusalem", "Palestine"),
        Triple("جنين", "Jenin", "Palestine"),
        Triple("القاهرة", "Cairo", "Egypt"),
        Triple("عمّان", "Amman", "Jordan"),
        Triple("مدينة أخرى", "", "")
    )

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun round(color: Int, r: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat()
    }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun field(hint: String) = EditText(this).apply {
        this.hint = hint
        setHintTextColor(SOFT); setTextColor(Color.WHITE)
        background = round(Color.parseColor("#0F2A24"), 12)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
    }

    private fun button(t: String, fill: Int, fg: Int) = Button(this).apply {
        text = t; textSize = 17f; setTextColor(fg); isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        background = round(fill, 16)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(54)
        ).apply { topMargin = dp(14) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = FajrScheduler.prefs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(20), dp(48), dp(20), dp(32))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // الترويسة
        root.addView(text("🌙", 44f, GOLD).apply { gravity = Gravity.CENTER })
        root.addView(text("منبه الفجر", 32f, GOLD, true).apply { gravity = Gravity.CENTER })
        root.addView(text("تصميم حسين بشبش", 16f, SOFT).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(24))
        })

        // بطاقة اختيار المدينة
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(CARD, 20)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        card.addView(text("اختر مدينتك", 16f, Color.WHITE, true))

        val names = cities.map { it.first }
        val adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_item, names
        ) {
            private fun style(v: View, drop: Boolean): View {
                (v as TextView).apply {
                    setTextColor(Color.WHITE); textSize = 17f
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    if (drop) setBackgroundColor(CARD)
                }
                return v
            }
            override fun getView(pos: Int, cv: View?, parent: ViewGroup) =
                style(super.getView(pos, cv, parent), false)
            override fun getDropDownView(pos: Int, cv: View?, parent: ViewGroup) =
                style(super.getDropDownView(pos, cv, parent), true)
        }
        val spinner = Spinner(this).apply {
            this.adapter = adapter
            background = round(BG, 12)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        card.addView(spinner)

        val otherBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
        }
        val cityEt = field("اسم المدينة بالإنجليزية (مثال: Hebron)")
        val countryEt = field("الدولة بالإنجليزية (مثال: Palestine)")
        otherBox.addView(cityEt); otherBox.addView(countryEt)
        card.addView(otherBox)
        root.addView(card)

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                otherBox.visibility = if (pos == cities.lastIndex) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        spinner.setSelection(p.getInt("idx", 0))
        cityEt.setText(p.getString("customCity", ""))
        countryEt.setText(p.getString("customCountry", ""))

        // معلومة عن المواعيد
        root.addView(text(
            "يرن المنبه ٣ مرات: قبل الفجر بربع ساعة، وعند الأذان، وبعده بعشر دقائق",
            14f, SOFT
        ).apply { setPadding(dp(4), dp(16), dp(4), 0) })

        val save = button("حفظ وضبط المنبهات", GOLD, Color.parseColor("#0F2A24"))
        val stop = button("إيقاف المنبه الجاري", CARD, Color.WHITE)
        root.addView(save); root.addView(stop)

        status = text("", 15f, Color.WHITE).apply {
            background = round(CARD, 16)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        root.addView(status)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG); isFillViewport = true; addView(root)
        })

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        fun show(t: String) { status.visibility = View.VISIBLE; status.text = t }

        stop.setOnClickListener {
            startService(Intent(this, AlarmService::class.java).setAction("STOP"))
        }

        save.setOnClickListener {
            val idx = spinner.selectedItemPosition
            val (city, country) = if (idx == cities.lastIndex) {
                Pair(cityEt.text.toString().trim(), countryEt.text.toString().trim())
            } else Pair(cities[idx].second, cities[idx].third)

            if (city.isBlank() || country.isBlank()) {
                show("اكتب اسم المدينة والدولة بالإنجليزية"); return@setOnClickListener
            }
            p.edit().putInt("idx", idx).putString("city", city).putString("country", country)
                .putString("customCity", cityEt.text.toString().trim())
                .putString("customCountry", countryEt.text.toString().trim()).apply()

            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                show("اسمح للتطبيق بضبط المنبهات الدقيقة، ثم ارجع واضغط حفظ")
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
                return@setOnClickListener
            }

            show("جاري جلب أوقات الصلاة من الإنترنت...")
            Thread {
                val msg = try {
                    "تم ضبط المنبهات ✅\n\n" + FajrScheduler.scheduleAll(applicationContext)
                } catch (e: Exception) {
                    "تعذر الجلب، تأكد من الإنترنت واسم المدينة"
                }
                runOnUiThread { show(msg) }
            }.start()

            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "daily-fajr", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<DailyWorker>(12, TimeUnit.HOURS)
                    .setConstraints(
                        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                    ).build()
            )
        }
    }
}
