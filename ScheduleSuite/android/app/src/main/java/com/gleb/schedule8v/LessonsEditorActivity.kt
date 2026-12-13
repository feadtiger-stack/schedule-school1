package com.gleb.schedule8v

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class LessonsEditorActivity : Activity() {
    private lateinit var config: ScheduleConfig
    private var selectedDay: Int = Calendar.MONDAY
    private lateinit var classInput: EditText
    private val subjectInputs = mutableMapOf<Int, EditText>()
    private val roomInputs = mutableMapOf<Int, EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ScheduleData.load(this)
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        selectedDay = if (today == Calendar.SUNDAY) Calendar.MONDAY else today
        buildUi()
    }

    private fun readClipboardText(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this)?.toString() ?: ""
    }

    private fun applyImportedCode(raw: String): Boolean {
        val parsed = ScheduleData.fromUniversalJson(raw)
        return if (parsed != null) {
            config = parsed
            ScheduleData.save(this, config)
            ScheduleWidgetProvider.updateAllWidgets(this)
            if (selectedDay == Calendar.SUNDAY && (config.lessonsByDay[Calendar.SUNDAY].isNullOrEmpty())) {
                selectedDay = Calendar.MONDAY
            }
            Toast.makeText(this, "Загружен класс: ${config.className}!", Toast.LENGTH_SHORT).show()
            buildUi()
            true
        } else {
            false
        }
    }

    private fun saveCurrentDayToMemory(): Boolean {
        val clsRaw = classInput.text.toString().trim()
        // Smart auto-detection: if user pasted a class code into the Class field, import it automatically!
        if (clsRaw.contains("\"lessons\"") && applyImportedCode(clsRaw)) {
            return true
        }
        config.className = clsRaw.ifBlank { "Мой класс" }
        val list = mutableListOf<LessonEntry>()
        for (num in 1..9) {
            val subj = subjectInputs[num]?.text?.toString()?.trim() ?: ""
            val room = roomInputs[num]?.text?.toString()?.trim() ?: ""
            if (subj.contains("\"lessons\"") && applyImportedCode(subj)) {
                return true
            }
            if (subj.isNotEmpty()) {
                list.add(LessonEntry(num, subj, room))
            }
        }
        config.lessonsByDay[selectedDay] = list
        return false
    }

    private fun showImportDialog() {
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
                if (!applyImportedCode(input.text.toString())) {
                    Toast.makeText(this, "Код не распознан — скопируй его целиком", Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("Из буфера") { _, _ ->
                if (!applyImportedCode(readClipboardText())) {
                    Toast.makeText(this, "В буфере не найден код класса", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun copyClassCode() {
        saveCurrentDayToMemory()
        val code = ScheduleData.toUniversalJson(config)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Код класса", code))
        Toast.makeText(this, "Код класса скопирован!", Toast.LENGTH_SHORT).show()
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
            text = "Редактор уроков"
            textSize = 22f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 10.dp())
        })

        val codeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val importBtn = Button(this).apply {
            text = "Вставить код"
            textSize = 12.5f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C6E4F"))
                cornerRadius = 11.dp().toFloat()
            }
            setOnClickListener { showImportDialog() }
        }
        val copyBtn = Button(this).apply {
            text = "Копировать код"
            textSize = 12.5f
            setTextColor(Color.parseColor("#DCE6F7"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D2332"))
                cornerRadius = 11.dp().toFloat()
            }
            setOnClickListener { copyClassCode() }
        }
        codeRow.addView(importBtn, LinearLayout.LayoutParams(0, 40.dp(), 1.15f).apply { marginEnd = 6.dp() })
        codeRow.addView(copyBtn, LinearLayout.LayoutParams(0, 40.dp(), 1f))
        container.addView(codeRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 12.dp() })

        classInput = EditText(this).apply {
            hint = "Класс (например, 8В, 7А, 9Б)"
            setText(if (config.className == "Мой класс") "" else config.className)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#7D889E"))
            isSingleLine = true
            setPadding(12.dp(), 10.dp(), 12.dp(), 10.dp())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#181E2B"))
                setStroke(1.dp(), Color.parseColor("#2E384F"))
                cornerRadius = 12.dp().toFloat()
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val txt = s?.toString() ?: return
                    if (txt.length > 40 && txt.contains("\"lessons\"")) {
                        applyImportedCode(txt)
                    }
                }
            })
        }
        container.addView(classInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 12.dp() })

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
                    if (!saveCurrentDayToMemory()) {
                        selectedDay = d
                        buildUi()
                    }
                }
            }
            dayRow.addView(b, LinearLayout.LayoutParams(0, 38.dp(), 1f).apply { marginEnd = 4.dp() })
        }
        container.addView(dayRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 12.dp() })

        subjectInputs.clear()
        roomInputs.clear()
        val existing = (config.lessonsByDay[selectedDay] ?: emptyList()).associateBy { it.number }

        for (num in 1..9) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            val numLbl = TextView(this).apply {
                text = "$num."
                textSize = 15f
                setTextColor(Color.parseColor("#9BC0FF"))
                setTypeface(null, Typeface.BOLD)
            }
            val subjEt = EditText(this).apply {
                hint = "Урок $num (пусто = окно)"
                setText(existing[num]?.subject ?: "")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#657087"))
                textSize = 14f
                isSingleLine = true
                setPadding(10.dp(), 8.dp(), 10.dp(), 8.dp())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181E2B"))
                    cornerRadius = 10.dp().toFloat()
                }
            }
            val roomEt = EditText(this).apply {
                hint = "Каб."
                setText(existing[num]?.room ?: "")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#657087"))
                textSize = 13f
                isSingleLine = true
                setPadding(8.dp(), 8.dp(), 8.dp(), 8.dp())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#181E2B"))
                    cornerRadius = 10.dp().toFloat()
                }
            }
            subjectInputs[num] = subjEt
            roomInputs[num] = roomEt

            row.addView(numLbl, LinearLayout.LayoutParams(26.dp(), LinearLayout.LayoutParams.WRAP_CONTENT))
            row.addView(subjEt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 6.dp() })
            row.addView(roomEt, LinearLayout.LayoutParams(64.dp(), LinearLayout.LayoutParams.WRAP_CONTENT))
            container.addView(row)
        }

        val saveBtn = Button(this).apply {
            text = "Сохранить и обновить виджет"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B73F6"))
                cornerRadius = 14.dp().toFloat()
            }
            setOnClickListener {
                if (!saveCurrentDayToMemory()) {
                    ScheduleData.save(this@LessonsEditorActivity, config)
                    ScheduleWidgetProvider.updateAllWidgets(this@LessonsEditorActivity)
                    Toast.makeText(this@LessonsEditorActivity, "Уроки сохранены!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
        container.addView(saveBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 46.dp()
        ).apply { topMargin = 14.dp(); bottomMargin = 8.dp() })

        val clearRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val clearDayBtn = Button(this).apply {
            text = "Очистить день"
            textSize = 12f
            setTextColor(Color.parseColor("#DCE6F7"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D2332"))
                cornerRadius = 12.dp().toFloat()
            }
            setOnClickListener {
                config.lessonsByDay[selectedDay] = mutableListOf()
                Toast.makeText(this@LessonsEditorActivity, "День очищен", Toast.LENGTH_SHORT).show()
                buildUi()
            }
        }
        val clearAllBtn = Button(this).apply {
            text = "Очистить всё"
            textSize = 12f
            setTextColor(Color.parseColor("#FFB3BA"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2D1A21"))
                cornerRadius = 12.dp().toFloat()
            }
            setOnClickListener {
                config = ScheduleData.defaultConfig()
                Toast.makeText(this@LessonsEditorActivity, "Всё очищено", Toast.LENGTH_SHORT).show()
                buildUi()
            }
        }
        clearRow.addView(clearDayBtn, LinearLayout.LayoutParams(0, 40.dp(), 1f).apply { marginEnd = 6.dp() })
        clearRow.addView(clearAllBtn, LinearLayout.LayoutParams(0, 40.dp(), 1f))
        container.addView(clearRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
    }
}
