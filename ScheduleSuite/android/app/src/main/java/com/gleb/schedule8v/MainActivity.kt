package com.gleb.schedule8v

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {

    override fun onResume() {
        super.onResume()
        ScheduleWidgetProvider.updateAllWidgets(this)
        ScheduleWidgetProvider.scheduleNextMinuteTick(this)
        renderUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderUi()
    }

    private fun readClipboard(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this)?.toString() ?: ""
    }

    private fun tryImport(raw: String): Boolean {
        val parsed = ScheduleData.fromUniversalJson(raw)
        return if (parsed != null) {
            ScheduleData.save(this, parsed)
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Загружен класс: ${parsed.className}!", Toast.LENGTH_SHORT).show()
            renderUi()
            true
        } else {
            Toast.makeText(this, "Код не распознан — скопируй его целиком", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun showPasteDialog() {
        val input = EditText(this).apply {
            hint = "Вставь или введи код класса вручную..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            isSingleLine = false
            minLines = 3
            maxLines = 6
        }
        AlertDialog.Builder(this)
            .setTitle("Вставить код класса")
            .setMessage("Вставь код вручную ниже или нажми «Из буфера».")
            .setView(input)
            .setPositiveButton("Загрузить") { _, _ ->
                tryImport(input.text.toString())
            }
            .setNeutralButton("Из буфера") { _, _ ->
                tryImport(readClipboard())
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun copyCurrentSchedule() {
        val config = ScheduleData.load(this)
        val code = ScheduleData.toUniversalJson(config)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Код расписания", code))
        Toast.makeText(this, "Код расписания (${config.className}) скопирован!", Toast.LENGTH_SHORT).show()
    }

    private fun renderUi() {
        val config = ScheduleData.load(this)
        val state = ScheduleData.computeState(this)
        val dp = resources.displayMetrics.density
        fun Int.dp(): Int = (this * dp).toInt()

        val root = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0D1017")) }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(), 20.dp(), 16.dp(), 28.dp())
        }
        root.addView(container)

        container.addView(TextView(this).apply {
            text = "Расписание • ${config.className}"
            textSize = 24f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        })

        container.addView(TextView(this).apply {
            text = "${state.statusPill} • Следующий: ${state.nextSubject} (${state.nextTime})"
            textSize = 13f
            setTextColor(Color.parseColor("#8EA8DC"))
            setPadding(0, 4.dp(), 0, 14.dp())
        })

        // Row 1: Уроки | Звонки
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val lessonsBtn = Button(this).apply {
            text = "Уроки"
            textSize = 14f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B73F6"))
                cornerRadius = 13.dp().toFloat()
            }
            setOnClickListener { startActivity(Intent(this@MainActivity, LessonsEditorActivity::class.java)) }
        }
        val bellsBtn = Button(this).apply {
            text = "Звонки"
            textSize = 14f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#242D42"))
                setStroke(1.dp(), Color.parseColor("#3B73F6"))
                cornerRadius = 13.dp().toFloat()
            }
            setOnClickListener { startActivity(Intent(this@MainActivity, BellsEditorActivity::class.java)) }
        }
        row1.addView(lessonsBtn, LinearLayout.LayoutParams(0, 46.dp(), 1f).apply { marginEnd = 6.dp() })
        row1.addView(bellsBtn, LinearLayout.LayoutParams(0, 46.dp(), 1f).apply { marginStart = 6.dp() })
        container.addView(row1, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 8.dp() })

        // Row 2: Вставить код | Скопировать код
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val pasteBtn = Button(this).apply {
            text = "Вставить код"
            textSize = 13.5f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C6E4F"))
                cornerRadius = 13.dp().toFloat()
            }
            setOnClickListener { showPasteDialog() }
        }
        val copyBtn = Button(this).apply {
            text = "Скопировать код"
            textSize = 13.5f
            setTextColor(Color.parseColor("#DCE8FF"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1B2438"))
                setStroke(1.dp(), Color.parseColor("#324468"))
                cornerRadius = 13.dp().toFloat()
            }
            setOnClickListener { copyCurrentSchedule() }
        }
        row2.addView(pasteBtn, LinearLayout.LayoutParams(0, 44.dp(), 1f).apply { marginEnd = 6.dp() })
        row2.addView(copyBtn, LinearLayout.LayoutParams(0, 44.dp(), 1f).apply { marginStart = 6.dp() })
        container.addView(row2, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 16.dp() })

        val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        for (day in ScheduleData.weekDays) {
            val slots = ScheduleData.getLessonsForDay(config, day)
            if (day == Calendar.SUNDAY && slots.isEmpty()) continue
            val isToday = (day == todayDow)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14.dp(), 12.dp(), 14.dp(), 12.dp())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (isToday) "#17243D" else "#151922"))
                    setStroke(1.dp(), Color.parseColor(if (isToday) "#3B73F6" else "#242B3A"))
                    cornerRadius = 18.dp().toFloat()
                }
            }

            card.addView(TextView(this).apply {
                text = if (isToday) "${ScheduleData.getDayName(day)} (Сегодня)" else ScheduleData.getDayName(day)
                textSize = 16f
                setTextColor(Color.parseColor(if (isToday) "#7DA6FF" else "#DCE4F2"))
                setTypeface(null, Typeface.BOLD)
                setPadding(0, 0, 0, 8.dp())
            })

            if (slots.isEmpty()) {
                card.addView(TextView(this).apply {
                    text = "Выходной / нет уроков"
                    textSize = 13f
                    setTextColor(Color.parseColor("#7D889E"))
                })
            } else {
                for (slot in slots) {
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, 4.dp(), 0, 4.dp())
                    }
                    row.addView(TextView(this).apply {
                        text = "${slot.number}. ${slot.displayTitle()}"
                        textSize = 14f
                        setTextColor(Color.parseColor("#F0F4FA"))
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                    row.addView(TextView(this).apply {
                        text = "${slot.startFormatted()}–${slot.endFormatted()}"
                        textSize = 13f
                        setTextColor(Color.parseColor("#9BC0FF"))
                        setTypeface(null, Typeface.BOLD)
                    })
                    card.addView(row)
                }
            }

            container.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12.dp() })
        }

        setContentView(root)
    }
}
