package com.gleb.schedule8v

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class BellsEditorActivity : Activity() {
    private lateinit var config: ScheduleConfig
    private var selectedDay: Int = Calendar.MONDAY
    private val startInputs = mutableMapOf<Int, EditText>()
    private val endInputs = mutableMapOf<Int, EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ScheduleData.load(this)
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        selectedDay = if (today in ScheduleData.weekDays) today else Calendar.MONDAY
        buildUi()
    }

    private fun saveCurrentDayToMemory(): Boolean {
        val list = mutableListOf<BellTime>()
        for (num in 1..9) {
            val st = parseMinutes(startInputs[num]?.text?.toString() ?: "")
            val en = parseMinutes(endInputs[num]?.text?.toString() ?: "")
            if (st == null || en == null || en <= st) {
                Toast.makeText(this, "Проверь время для урока $num (формат ЧЧ:ММ)", Toast.LENGTH_SHORT).show()
                return false
            }
            list.add(BellTime(num, st, en))
        }
        config.bellsByDay[selectedDay] = list
        return true
    }

    private fun buildUi() {
        val dp = resources.displayMetrics.density
        fun Int.dp(): Int = (this * dp).toInt()

        val root = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0D1017")) }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(), 18.dp(), 16.dp(), 28.dp())
        }
        root.addView(container)

        container.addView(TextView(this).apply {
            text = "Расписание звонков"
            textSize = 22f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 10.dp())
        })

        // Day selector
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (d in ScheduleData.weekDays) {
            val active = (d == selectedDay)
            val b = Button(this).apply {
                text = ScheduleData.getShortDayName(d)
                textSize = 11f
                setPadding(0, 0, 0, 0)
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (active) "#3B73F6" else "#1A202E"))
                    cornerRadius = 10.dp().toFloat()
                }
                setOnClickListener {
                    if (saveCurrentDayToMemory()) {
                        selectedDay = d
                        buildUi()
                    }
                }
            }
            dayRow.addView(b, LinearLayout.LayoutParams(0, 38.dp(), 1f).apply { marginEnd = 4.dp() })
        }
        container.addView(dayRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 10.dp() })

        // Quick bell presets row
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val presets = listOf("40 мин" to "standard", "1-й 30м" to "mon_thu", "1-й 20м" to "wed")
        for ((label, key) in presets) {
            val pb = Button(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.parseColor("#C8DBFF"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1C2740"))
                    cornerRadius = 10.dp().toFloat()
                }
                setOnClickListener {
                    config.bellsByDay[selectedDay] = ScheduleData.buildPresetBells(key)
                    buildUi()
                }
            }
            presetRow.addView(pb, LinearLayout.LayoutParams(0, 36.dp(), 1f).apply { marginEnd = 5.dp() })
        }
        container.addView(presetRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 12.dp() })

        startInputs.clear()
        endInputs.clear()
        val bells = (config.bellsByDay[selectedDay] ?: ScheduleData.buildPresetBells("standard")).associateBy { it.number }

        for (num in 1..9) {
            val b = bells[num] ?: BellTime(num, 8 * 60 + (num - 1) * 50, 8 * 60 + (num - 1) * 50 + 40)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            val lbl = TextView(this).apply {
                text = "Урок $num"
                textSize = 14f
                setTextColor(Color.parseColor("#9BC0FF"))
                setTypeface(null, Typeface.BOLD)
            }
            val stEt = EditText(this).apply {
                setText(b.startFormatted())
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(10.dp(), 8.dp(), 10.dp(), 8.dp())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181E2B"))
                    cornerRadius = 10.dp().toFloat()
                }
            }
            val dash = TextView(this).apply {
                text = " — "
                setTextColor(Color.parseColor("#7D889E"))
            }
            val enEt = EditText(this).apply {
                setText(b.endFormatted())
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(10.dp(), 8.dp(), 10.dp(), 8.dp())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181E2B"))
                    cornerRadius = 10.dp().toFloat()
                }
            }
            startInputs[num] = stEt
            endInputs[num] = enEt

            row.addView(lbl, LinearLayout.LayoutParams(72.dp(), LinearLayout.LayoutParams.WRAP_CONTENT))
            row.addView(stEt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(dash, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            row.addView(enEt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            container.addView(row)
        }

        val saveBtn = Button(this).apply {
            text = "Сохранить звонки"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B73F6"))
                cornerRadius = 14.dp().toFloat()
            }
            setOnClickListener {
                if (saveCurrentDayToMemory()) {
                    ScheduleData.save(this@BellsEditorActivity, config)
                    ScheduleWidgetProvider.updateAllWidgets(this@BellsEditorActivity)
                    Toast.makeText(this@BellsEditorActivity, "Звонки сохранены!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
        container.addView(saveBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 46.dp()
        ).apply { topMargin = 14.dp() })

        setContentView(root)
    }
}
