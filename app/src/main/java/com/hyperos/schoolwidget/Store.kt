package com.hyperos.schoolwidget

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class Lesson(val name: String, val room: String)
data class Bell(val start: String, val end: String)

object Store {
    private const val PREF = "hyper_school_pref_v2"

    fun accent(c: Context) = c.getSharedPreferences(PREF, 0).getInt("acc", Color.parseColor("#3482FF"))

    fun saveAccent(c: Context, acc: Int) {
        c.getSharedPreferences(PREF, 0).edit().putInt("acc", acc).apply()
    }

    fun bells(c: Context): List<Bell> {
        val def = listOf(
            Bell("08:30","09:15"), Bell("09:25","10:10"), Bell("10:30","11:15"),
            Bell("11:35","12:20"), Bell("12:30","13:15"), Bell("13:25","14:10"),
            Bell("14:20","15:05"), Bell("15:15","16:00"), Bell("16:10","16:55")
        )
        val raw = c.getSharedPreferences(PREF, 0).getString("bells", null) ?: return def
        val a = JSONArray(raw)
        return (0 until a.length()).map { Bell(a.getJSONObject(it).getString("s"), a.getJSONObject(it).getString("e")) }
    }

    fun saveBells(c: Context, list: List<Bell>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("s", it.start).put("e", it.end)) }
        c.getSharedPreferences(PREF, 0).edit().putString("bells", a.toString()).apply()
    }

    fun lessons(c: Context, day: Int): List<Lesson> {
        val raw = c.getSharedPreferences(PREF, 0).getString("day_$day", null)
        if (raw == null) {
            return List(9) { i ->
                when (i) {
                    0 -> Lesson("Алгебра", "305")
                    1 -> Lesson("Русский язык", "210")
                    2 -> Lesson("Физика", "401")
                    3 -> Lesson("История", "112")
                    4 -> Lesson("Английский", "208")
                    5 -> Lesson("Информатика", "312")
                    6 -> Lesson("Литература", "210")
                    7 -> Lesson("Практикум", "401")
                    8 -> Lesson("Электив", "305")
                    else -> Lesson("", "")
                }
            }
        }
        val a = JSONArray(raw)
        return (0 until a.length()).map { Lesson(a.getJSONObject(it).getString("n"), a.getJSONObject(it).getString("r")) }
    }

    fun saveLessons(c: Context, day: Int, list: List<Lesson>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("n", it.name).put("r", it.room)) }
        c.getSharedPreferences(PREF, 0).edit().putString("day_$day", a.toString()).apply()
    }

    fun isDone(c: Context, k: String) = c.getSharedPreferences(PREF, 0).getBoolean("d_$k", false)
    fun toggleDone(c: Context, k: String) {
        val sp = c.getSharedPreferences(PREF, 0)
        sp.edit().putBoolean("d_$k", !sp.getBoolean("d_$k", false)).apply()
    }
}
