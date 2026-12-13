package com.gleb.schedule8v

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class BellTime(
    val number: Int,
    val startMin: Int,
    val endMin: Int
) {
    fun startFormatted(): String = formatMinutes(startMin)
    fun endFormatted(): String = formatMinutes(endMin)
}

data class LessonEntry(
    val number: Int,
    val subject: String,
    val room: String = ""
)

data class LessonSlot(
    val number: Int,
    val subject: String,
    val room: String,
    val startMin: Int,
    val endMin: Int
) {
    fun displayTitle(): String = if (room.isNotBlank()) "$subject ($room)" else subject
    fun startFormatted(): String = formatMinutes(startMin)
    fun endFormatted(): String = formatMinutes(endMin)
}

data class ScheduleConfig(
    var className: String,
    val lessonsByDay: MutableMap<Int, MutableList<LessonEntry>>,
    val bellsByDay: MutableMap<Int, MutableList<BellTime>>
)

data class WidgetState(
    val dayTitle: String,
    val statusPill: String,
    val currentLesson: LessonSlot?,
    val currentRemainingMin: Int,
    val currentProgressPct: Int,
    val nextLabel: String,
    val nextSubject: String,
    val nextTime: String
)

fun formatMinutes(totalMinutes: Int): String {
    val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
    return String.format("%02d:%02d", clamped / 60, clamped % 60)
}

fun parseMinutes(hhmm: String): Int? {
    val parts = hhmm.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

object ScheduleData {
    private const val PREFS_NAME = "schedule_prefs_v4"
    private const val KEY_JSON = "config_json"

    val weekDays = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
    )

    private val dayNames = mapOf(
        Calendar.MONDAY to "Понедельник",
        Calendar.TUESDAY to "Вторник",
        Calendar.WEDNESDAY to "Среда",
        Calendar.THURSDAY to "Четверг",
        Calendar.FRIDAY to "Пятница",
        Calendar.SATURDAY to "Суббота",
        Calendar.SUNDAY to "Воскресенье"
    )

    private val shortDayNames = mapOf(
        Calendar.MONDAY to "Пн",
        Calendar.TUESDAY to "Вт",
        Calendar.WEDNESDAY to "Ср",
        Calendar.THURSDAY to "Чт",
        Calendar.FRIDAY to "Пт",
        Calendar.SATURDAY to "Сб",
        Calendar.SUNDAY to "Вс"
    )

    fun getDayName(dow: Int): String = dayNames[dow] ?: ""
    fun getShortDayName(dow: Int): String = shortDayNames[dow] ?: ""

    private fun calToJsDay(calDow: Int): Int = (calDow + 6) % 7
    private fun jsToCalDay(jsDay: Int): Int = if (jsDay == 0) Calendar.SUNDAY else jsDay + 1

    fun buildPresetBells(preset: String): MutableList<BellTime> {
        val list = mutableListOf<BellTime>()
        var cursor = 8 * 60
        for (num in 1..10) {
            val dur = when {
                num == 1 && preset == "mon_thu" -> 30
                num == 1 && preset == "wed" -> 20
                else -> 40
            }
            val start = cursor
            val end = start + dur
            list.add(BellTime(num, start, end))
            val brk = when (preset) {
                "mon_thu", "wed" -> if (num == 3 || num == 4) 20 else 10
                else -> if (num == 2 || num == 3) 20 else 10
            }
            cursor = end + brk
        }
        return list
    }

    fun defaultConfig(): ScheduleConfig {
        val lessons = mutableMapOf<Int, MutableList<LessonEntry>>()
        val bells = mutableMapOf<Int, MutableList<BellTime>>()
        for (d in weekDays) {
            lessons[d] = mutableListOf()
            val preset = when (d) {
                Calendar.MONDAY, Calendar.THURSDAY -> "mon_thu"
                Calendar.WEDNESDAY -> "wed"
                else -> "standard"
            }
            bells[d] = buildPresetBells(preset)
        }
        return ScheduleConfig("Мой класс", lessons, bells)
    }

    fun toUniversalJson(config: ScheduleConfig): String {
        val root = JSONObject()
        root.put("className", config.className)

        val lObj = JSONObject()
        for (d in weekDays) {
            val arr = JSONArray()
            for (item in config.lessonsByDay[d] ?: emptyList()) {
                arr.put(JSONObject().apply {
                    put("n", item.number)
                    put("s", item.subject)
                    put("r", item.room)
                })
            }
            lObj.put(calToJsDay(d).toString(), arr)
        }
        root.put("lessons", lObj)

        val bObj = JSONObject()
        for (d in weekDays) {
            val arr = JSONArray()
            for (bt in config.bellsByDay[d] ?: emptyList()) {
                arr.put(JSONObject().apply {
                    put("n", bt.number)
                    put("st", bt.startMin)
                    put("en", bt.endMin)
                })
            }
            bObj.put(calToJsDay(d).toString(), arr)
        }
        root.put("bells", bObj)
        return root.toString()
    }

    fun fromUniversalJson(raw: String): ScheduleConfig? {
        return try {
            val cleaned = raw.replace("\uFEFF", "").trim()
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            if (startIdx == -1 || endIdx <= startIdx) return null
            val jsonStr = cleaned.substring(startIdx, endIdx + 1)

            val root = JSONObject(jsonStr)
            val cls = root.optString("className", "Мой класс").ifBlank { "Мой класс" }
            val lObj = root.optJSONObject("lessons") ?: return null
            val bObj = root.optJSONObject("bells")
            val def = defaultConfig()

            val lessons = mutableMapOf<Int, MutableList<LessonEntry>>()
            val bells = mutableMapOf<Int, MutableList<BellTime>>()

            for (jsDay in 0..6) {
                val calDow = jsToCalDay(jsDay)
                val lList = mutableListOf<LessonEntry>()
                val lArr = lObj.optJSONArray(jsDay.toString())
                if (lArr != null) {
                    for (i in 0 until lArr.length()) {
                        val o = lArr.optJSONObject(i) ?: continue
                        val n = o.optInt("n", -1)
                        val s = o.optString("s", "").trim()
                        val r = o.optString("r", "").trim()
                        if (n > 0 && s.isNotEmpty()) {
                            lList.add(LessonEntry(n, s, r))
                        }
                    }
                }
                lessons[calDow] = lList

                val bList = mutableListOf<BellTime>()
                val bArr = bObj?.optJSONArray(jsDay.toString())
                if (bArr != null && bArr.length() > 0) {
                    for (i in 0 until bArr.length()) {
                        val o = bArr.optJSONObject(i) ?: continue
                        val n = o.optInt("n", -1)
                        val st = o.optInt("st", -1)
                        val en = o.optInt("en", -1)
                        if (n > 0 && st >= 0 && en > st) {
                            bList.add(BellTime(n, st, en))
                        }
                    }
                }
                if (bList.isEmpty()) {
                    bList.addAll(def.bellsByDay[calDow] ?: buildPresetBells("standard"))
                }
                bells[calDow] = bList
            }
            ScheduleConfig(cls, lessons, bells)
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, config: ScheduleConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, toUniversalJson(config))
            .commit()
    }

    fun load(context: Context): ScheduleConfig {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return defaultConfig()
        return fromUniversalJson(raw) ?: defaultConfig()
    }

    fun getLessonsForDay(config: ScheduleConfig, dow: Int): List<LessonSlot> {
        val list = config.lessonsByDay[dow] ?: return emptyList()
        val bellMap = (config.bellsByDay[dow] ?: emptyList()).associateBy { it.number }
        return list.sortedBy { it.number }.mapNotNull { entry ->
            val b = bellMap[entry.number] ?: return@mapNotNull null
            LessonSlot(entry.number, entry.subject, entry.room, b.startMin, b.endMin)
        }
    }

    private fun nextSchoolDayFirst(config: ScheduleConfig, fromDow: Int): Pair<String, LessonSlot>? {
        val idx = weekDays.indexOf(fromDow).coerceAtLeast(0)
        for (offset in 1..7) {
            val d = weekDays[(idx + offset) % 7]
            val slots = getLessonsForDay(config, d)
            if (slots.isNotEmpty()) {
                val label = if (offset == 1) "ЗАВТРА (${getShortDayName(d)})" else "ДАЛЕЕ (${getShortDayName(d)})"
                return label to slots.first()
            }
        }
        return null
    }

    fun computeState(context: Context, now: Calendar = Calendar.getInstance()): WidgetState {
        val config = load(context)
        val dow = now.get(Calendar.DAY_OF_WEEK)
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val cls = config.className.ifBlank { "Уроки" }
        val dayShort = getShortDayName(dow)
        val slots = getLessonsForDay(config, dow)

        val active = slots.firstOrNull { nowMin in it.startMin until it.endMin }
        if (active != null) {
            val total = (active.endMin - active.startMin).coerceAtLeast(1)
            val elapsed = (nowMin - active.startMin).coerceIn(0, total)
            val remaining = (active.endMin - nowMin).coerceAtLeast(1)
            val pct = (elapsed * 100) / total
            val nextToday = slots.firstOrNull { it.startMin >= active.endMin }

            return if (nextToday != null) {
                WidgetState(
                    dayTitle = "$cls • $dayShort",
                    statusPill = "${active.number} урок • ${remaining}м",
                    currentLesson = active,
                    currentRemainingMin = remaining,
                    currentProgressPct = pct,
                    nextLabel = "ДАЛЕЕ",
                    nextSubject = nextToday.displayTitle(),
                    nextTime = nextToday.startFormatted()
                )
            } else {
                WidgetState(
                    dayTitle = "$cls • $dayShort",
                    statusPill = "Посл. • ${remaining}м",
                    currentLesson = active,
                    currentRemainingMin = remaining,
                    currentProgressPct = pct,
                    nextLabel = "КОНЕЦ",
                    nextSubject = "Конец уроков",
                    nextTime = active.endFormatted()
                )
            }
        }

        val upcoming = slots.firstOrNull { it.startMin > nowMin }
        if (upcoming != null) {
            val waitMin = upcoming.startMin - nowMin
            val isBreak = slots.any { it.endMin <= nowMin }
            val status = if (isBreak) "Перемена ${waitMin}м" else "Через ${waitMin}м"
            return WidgetState(
                dayTitle = "$cls • $dayShort",
                statusPill = status,
                currentLesson = null,
                currentRemainingMin = 0,
                currentProgressPct = 0,
                nextLabel = "ДАЛЕЕ",
                nextSubject = "${upcoming.number}. ${upcoming.displayTitle()}",
                nextTime = upcoming.startFormatted()
            )
        }

        val nextDay = nextSchoolDayFirst(config, dow)
        return if (nextDay != null) {
            WidgetState(
                dayTitle = "$cls • $dayShort",
                statusPill = if (dow == Calendar.SUNDAY) "Выходной" else "Готово",
                currentLesson = null,
                currentRemainingMin = 0,
                currentProgressPct = 0,
                nextLabel = nextDay.first,
                nextSubject = "${nextDay.first}: ${nextDay.second.displayTitle()}",
                nextTime = nextDay.second.startFormatted()
            )
        } else {
            WidgetState(
                dayTitle = "$cls • $dayShort",
                statusPill = "Пусто",
                currentLesson = null,
                currentRemainingMin = 0,
                currentProgressPct = 0,
                nextLabel = "",
                nextSubject = "Открой и вставь код",
                nextTime = ""
            )
        }
    }
}
