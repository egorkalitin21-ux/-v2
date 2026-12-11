package com.hyperos.schoolwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.os.Build
import android.widget.RemoteViews
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object WidgetEngine {
    const val ACTION_TICK = "com.hyperos.schoolwidget.TICK"
    const val ACTION_TOGGLE = "com.hyperos.schoolwidget.TOGGLE"

    fun refreshAll(ctx: Context) {
        val awm = AppWidgetManager.getInstance(ctx)
        awm.getAppWidgetIds(ComponentName(ctx, Widget2x2Provider::class.java)).forEach { update2x2(ctx, awm, it) }
        awm.getAppWidgetIds(ComponentName(ctx, Widget4x2Provider::class.java)).forEach { update4x2(ctx, awm, it) }
        awm.getAppWidgetIds(ComponentName(ctx, Widget4x4Provider::class.java)).forEach { update4x4(ctx, awm, it) }
        scheduleNextTick(ctx)
    }

    private fun scheduleNextTick(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(ctx, Widget4x4Provider::class.java).apply { action = ACTION_TICK }
        val pi = PendingIntent.getBroadcast(ctx, 777, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Update every 15 seconds so the lesson progress slider moves visibly and bottom-right accent light shimmers smoothly
        val next = System.currentTimeMillis() + 15000L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.set(AlarmManager.RTC, next, pi)
        } else {
            am.setExact(AlarmManager.RTC, next, pi)
        }
    }

    /**
     * Generates a rounded bitmap with pure black background and a slowly shimmering
     * accent-colored ambient light in the bottom-right corner.
     */
    fun renderAmbientGlowBitmap(width: Int, height: Int, accentColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val radius = 56f

        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        // Base pure black fill
        canvas.drawColor(Color.BLACK)

        // Slow time-based phase for ambient shimmer in bottom-right corner
        val phase = (System.currentTimeMillis() / 4000.0)
        val shiftX = (cos(phase) * (width * 0.08)).toFloat()
        val shiftY = (sin(phase) * (height * 0.08)).toFloat()
        val alphaPulse = (115 + (sin(phase * 1.3) * 45)).toInt().coerceIn(65, 165)

        val r = Color.red(accentColor)
        val g = Color.green(accentColor)
        val b = Color.blue(accentColor)

        val glowCenter1X = width * 0.88f + shiftX
        val glowCenter1Y = height * 0.90f + shiftY
        val glowRadius1 = (width.coerceAtLeast(height)) * 0.72f

        val grad1 = RadialGradient(
            glowCenter1X, glowCenter1Y, glowRadius1,
            intArrayOf(Color.argb(alphaPulse, r, g, b), Color.argb(alphaPulse / 3, r, g, b), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad1 }
        canvas.drawRect(rect, p1)

        // Secondary subtle highlight in bottom-right corner
        val grad2 = RadialGradient(
            width * 0.96f - shiftX * 0.5f, height * 0.96f - shiftY * 0.5f, glowRadius1 * 0.5f,
            intArrayOf(Color.argb((alphaPulse * 0.85f).toInt(), r, g, b), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad2 }
        canvas.drawRect(rect, p2)

        return bmp
    }

    private fun secs(s: String): Int {
        val p = s.split(":")
        return if (p.size == 2) ((p[0].toIntOrNull() ?: 0) * 60 + (p[1].toIntOrNull() ?: 0)) * 60 else 0
    }

    private data class State(
        val dayName: String, val mainTitle: String, val timerStr: String,
        val nextStr: String, val progress1000: Int, val dayIdx: Int, val isSun: Boolean
    )

    private fun computeState(ctx: Context): State {
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val names = listOf("ВОСКРЕСЕНЬЕ", "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА")
        val isSun = dow == Calendar.SUNDAY
        val dayIdx = if (isSun) 0 else dow - 2
        if (isSun) return State(names[0], "Выходной", "Отдых", "Уроков нет", 1000, 0, true)

        val list = Store.lessons(ctx, dayIdx)
        val bells = Store.bells(ctx)
        val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)

        for (i in 0 until 9) {
            val l = list.getOrNull(i) ?: continue
            if (l.name.isBlank()) continue
            val b = bells.getOrNull(i) ?: Bell("08:30", "09:15")
            val s = secs(b.start)
            val e = secs(b.end)
            val rm = if (l.room.isNotBlank()) " • Каб. ${l.room}" else ""

            if (nowSec < s) {
                val minsLeft = ((s - nowSec) / 60) + 1
                return State(names[dow - 1], "Далее: ${l.name}", "Через $minsLeft мин$rm", "Начало в ${b.start}", 120, dayIdx, false)
            }
            if (nowSec in s until e) {
                val pct1000 = (((nowSec - s) * 1000L) / (e - s).coerceAtLeast(1)).toInt().coerceIn(30, 1000)
                val minsLeft = ((e - nowSec) / 60) + 1
                val nxt = (i + 1 until 9).mapNotNull { list.getOrNull(it)?.takeIf { x -> x.name.isNotBlank() }?.let { x -> "${it + 1}. ${x.name}" } }.firstOrNull() ?: "Конец уроков"
                return State(names[dow - 1], "${i + 1}. ${l.name}", "Звонок: $minsLeft мин$rm", "Далее: $nxt", pct1000, dayIdx, false)
            }
        }
        return State(names[dow - 1], "Уроки окончены", "Готово", "Все уроки прошли", 1000, dayIdx, false)
    }

    private fun openAppPi(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun update2x2(ctx: Context, awm: AppWidgetManager, id: Int) {
        val v = RemoteViews(ctx.packageName, R.layout.widget_2x2)
        val st = computeState(ctx)
        val acc = Store.accent(ctx)
        v.setImageViewBitmap(R.id.w2_glow, renderAmbientGlowBitmap(360, 360, acc))
        v.setTextColor(R.id.w2_day, acc)
        v.setTextColor(R.id.w2_subj, Color.WHITE)
        v.setTextViewText(R.id.w2_day, st.dayName)
        v.setTextViewText(R.id.w2_subj, st.mainTitle)
        v.setTextViewText(R.id.w2_timer, st.timerStr)
        v.setProgressBar(R.id.w2_prog, 1000, st.progress1000, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            v.setColorStateList(R.id.w2_prog, "setProgressTintList", ColorStateList.valueOf(acc))
        }
        v.setOnClickPendingIntent(R.id.w2_root, openAppPi(ctx))
        awm.updateAppWidget(id, v)
    }

    fun update4x2(ctx: Context, awm: AppWidgetManager, id: Int) {
        val v = RemoteViews(ctx.packageName, R.layout.widget_4x2)
        val st = computeState(ctx)
        val acc = Store.accent(ctx)
        v.setImageViewBitmap(R.id.w42_glow, renderAmbientGlowBitmap(680, 340, acc))
        v.setTextColor(R.id.w42_day, acc)
        v.setTextColor(R.id.w42_subj, Color.WHITE)
        v.setTextViewText(R.id.w42_day, st.dayName)
        v.setTextViewText(R.id.w42_pill, st.timerStr)
        v.setTextViewText(R.id.w42_subj, st.mainTitle)
        v.setTextViewText(R.id.w42_next, st.nextStr)
        v.setProgressBar(R.id.w42_prog, 1000, st.progress1000, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            v.setColorStateList(R.id.w42_prog, "setProgressTintList", ColorStateList.valueOf(acc))
        }
        v.setOnClickPendingIntent(R.id.w42_root, openAppPi(ctx))
        awm.updateAppWidget(id, v)
    }

    fun update4x4(ctx: Context, awm: AppWidgetManager, id: Int) {
        val v = RemoteViews(ctx.packageName, R.layout.widget_4x4)
        val st = computeState(ctx)
        val acc = Store.accent(ctx)

        v.setImageViewBitmap(R.id.w44_glow, renderAmbientGlowBitmap(680, 720, acc))
        v.setTextColor(R.id.w44_day, acc)
        v.setTextColor(R.id.w44_timer, Color.WHITE)
        v.setTextViewText(R.id.w44_day, st.dayName)
        v.setTextViewText(R.id.w44_timer, st.timerStr)
        v.setProgressBar(R.id.w44_prog, 1000, st.progress1000, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            v.setColorStateList(R.id.w44_prog, "setProgressTintList", ColorStateList.valueOf(acc))
        }

        val cal = Calendar.getInstance()
        val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
        val dKey = "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.DAY_OF_YEAR)}"
        val list = Store.lessons(ctx, st.dayIdx)
        val bells = Store.bells(ctx)

        v.removeAllViews(R.id.w44_list)
        for (i in 0 until 9) {
            val l = list.getOrNull(i) ?: continue
            if (l.name.isBlank()) continue
            val b = bells.getOrNull(i) ?: Bell("08:30", "09:15")
            val tk = "${dKey}_${st.dayIdx}_$i"
            val done = Store.isDone(ctx, tk) || (!st.isSun && nowSec >= secs(b.end))
            val curr = !done && !st.isSun && nowSec in secs(b.start) until secs(b.end)

            val row = RemoteViews(ctx.packageName, R.layout.widget_row)
            val label = if (l.room.isNotBlank()) "${i + 1}. ${l.name} (${l.room})" else "${i + 1}. ${l.name}"
            row.setTextViewText(R.id.row_name, label)
            row.setTextViewText(R.id.row_time, "${b.start}–${b.end}")
            row.setTextColor(R.id.row_name, if (curr) acc else if (done) 0x66FFFFFF else Color.WHITE)

            if (done) {
                row.setInt(R.id.row_name, "setPaintFlags", Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG)
            }

            val ti = Intent(ctx, Widget4x4Provider::class.java).apply {
                action = ACTION_TOGGLE
                putExtra("k", tk)
            }
            val tpi = PendingIntent.getBroadcast(ctx, 3000 + i, ti, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            row.setOnClickPendingIntent(R.id.row_box, tpi)
            v.addView(R.id.w44_list, row)
        }

        v.setOnClickPendingIntent(R.id.w44_day, openAppPi(ctx))
        awm.updateAppWidget(id, v)
    }
}

class Widget2x2Provider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = WidgetEngine.refreshAll(c)
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); WidgetEngine.refreshAll(c) }
}

class Widget4x2Provider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = WidgetEngine.refreshAll(c)
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); WidgetEngine.refreshAll(c) }
}

class Widget4x4Provider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = WidgetEngine.refreshAll(c)
    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == WidgetEngine.ACTION_TOGGLE) {
            i.getStringExtra("k")?.let { Store.toggleDone(c, it) }
        }
        WidgetEngine.refreshAll(c)
    }
}
