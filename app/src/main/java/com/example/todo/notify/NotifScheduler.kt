package com.example.todo.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.todo.data.Settings
import com.example.todo.data.SettingsStore
import com.example.todo.data.Task
import com.example.todo.data.TodoDatabase
import com.example.todo.data.loadData
import com.example.todo.domain.Data
import com.example.todo.domain.occursOn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 앞으로 8일치 알림 이벤트를 계산하고, 가장 가까운 것 하나에 알람을 맞춥니다.
 * 알람이 울리면 해당 시각이 된 이벤트를 알림으로 보여주고 다음 알람을 다시 맞춥니다.
 */
object NotifScheduler {
    private const val REQ = 7001
    private const val WINDOW = 10 * 60 * 1000L

    data class Ev(val at: Long, val key: String, val kind: String, val taskId: Long, val date: LocalDate, val n: Int)

    /** 기본 알림은 시간이 정해진 모든 할 일에 옵니다. */
    @Suppress("UNUSED_PARAMETER")
    private fun passes(t: Task, s: Settings): Boolean = true

    private fun millis(dt: LocalDateTime): Long = dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun parseTime(s: String, fallback: LocalTime): LocalTime =
        try { LocalTime.parse(s) } catch (e: Exception) { fallback }

    fun buildEvents(data: Data, s: Settings): List<Ev> {
        val out = ArrayList<Ev>()
        val today = LocalDate.now()
        for (off in 0..7) {
            val date = today.plusDays(off.toLong())
            for (t in data.tasks) {
                val time = t.time ?: continue
                // 할 일에 따로 정한 알림이 있으면 그걸 따르고, 없으면 설정의 기본값(대상 · 몇 분 전)
                if (t.alarm == -2) continue
                if (t.alarm < 0 && !passes(t, s)) continue
                if (!t.occursOn(date) || data.isDone(t, date)) continue
                val lead = if (t.alarm >= 0) t.alarm else s.lead
                val base = LocalDateTime.of(date, parseTime(time, LocalTime.of(9, 0))).minusMinutes(lead.toLong())
                out.add(Ev(millis(base), "T|${t.id}|$date|0", "TASK", t.id, date, 0))
                if (s.snooze > 0) {
                    for (k in 1..3) {
                        out.add(Ev(millis(base.plusMinutes((k * s.snooze).toLong())), "T|${t.id}|$date|$k", "TASK", t.id, date, k))
                    }
                }
            }
            if (s.morningOn) {
                val at = LocalDateTime.of(date, parseTime(s.morningTime, LocalTime.of(9, 0)))
                out.add(Ev(millis(at), "AM|$date", "AM", 0, date, 0))
            }
            if (s.eveningOn) {
                val at = LocalDateTime.of(date, parseTime(s.eveningTime, LocalTime.of(21, 0)))
                out.add(Ev(millis(at), "PM|$date", "PM", 0, date, 0))
            }
        }
        return out
    }

    fun inDnd(s: Settings, now: LocalTime): Boolean {
        if (!s.dndOn) return false
        val a = parseTime(s.dndStart, LocalTime.of(22, 0))
        val b = parseTime(s.dndEnd, LocalTime.of(7, 0))
        return if (a.isBefore(b)) !now.isBefore(a) && now.isBefore(b) else !now.isBefore(a) || now.isBefore(b)
    }

    private fun pendingIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
        return PendingIntent.getBroadcast(ctx, REQ, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun processed(ctx: Context): Set<String> =
        ctx.getSharedPreferences("notif_state", Context.MODE_PRIVATE).getStringSet("done", emptySet()) ?: emptySet()

    private fun saveProcessed(ctx: Context, keys: Set<String>) {
        ctx.getSharedPreferences("notif_state", Context.MODE_PRIVATE).edit().putStringSet("done", HashSet(keys)).apply()
    }

    private fun setAlarm(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(ctx)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun canExact(ctx: Context): Boolean {
        val am = ctx.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    /** 10초 뒤에 시험 알림이 오도록 알람을 맞춥니다. (앱을 닫아도 오는지 확인용) */
    fun scheduleTest(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val i = Intent(ctx, AlarmReceiver::class.java).putExtra("test", true)
        val pi = PendingIntent.getBroadcast(ctx, 7002, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = System.currentTimeMillis() + 10_000
        try {
            if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** 다음에 울릴 예약 알림을 글로 알려줍니다. */
    suspend fun nextInfo(ctx: Context): String {
        return try {
            val s = SettingsStore(ctx).load()
            if (!s.notifOn) return "알림이 꺼져 있어요"
            val data = loadData(TodoDatabase.get(ctx).dao())
            val now = System.currentTimeMillis()
            val done = processed(ctx)
            val ev = buildEvents(data, s)
                .filter { it.key !in done && it.at > now - WINDOW }
                .minByOrNull { it.at }
                ?: return "예약된 알림이 없어요 (시간을 정한 할 일이 있어야 시간 알림이 와요)"
            val dt = java.time.Instant.ofEpochMilli(ev.at).atZone(ZoneId.systemDefault()).toLocalDateTime()
            val name = when (ev.kind) {
                "AM" -> "아침 요약"
                "PM" -> "저녁 리마인더"
                else -> data.tasks.firstOrNull { it.id == ev.taskId }?.title ?: ""
            }
            "${dt.monthValue}/${dt.dayOfMonth} " + "%02d:%02d".format(dt.hour, dt.minute) + " · " + name
        } catch (e: Exception) {
            "확인하지 못했어요"
        }
    }

    suspend fun reschedule(ctx: Context) {
        val s = SettingsStore(ctx).load()
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!s.notifOn) {
            am.cancel(pendingIntent(ctx))
            return
        }
        val data = loadData(TodoDatabase.get(ctx).dao())
        val now = System.currentTimeMillis()
        val done = processed(ctx)
        val next = buildEvents(data, s)
            .filter { it.key !in done && it.at > now - WINDOW }
            .minOfOrNull { it.at }
        val tomorrow = millis(LocalDate.now().plusDays(1).atTime(0, 5))
        val target = if (next == null) tomorrow else minOf(maxOf(next, now + 2000), tomorrow)
        setAlarm(ctx, target)
    }

    suspend fun fire(ctx: Context) {
        val s = SettingsStore(ctx).load()
        if (!s.notifOn) return
        val data = loadData(TodoDatabase.get(ctx).dao())
        val now = System.currentTimeMillis()
        val events = buildEvents(data, s)
        val done = processed(ctx)
        val due = events.filter { it.key !in done && it.at <= now && it.at > now - WINDOW }
        val mute = inDnd(s, LocalTime.now())

        for (ev in due) {
            if (mute) continue
            when (ev.kind) {
                "TASK" -> {
                    val t = data.tasks.firstOrNull { it.id == ev.taskId } ?: continue
                    if (data.isDone(t, ev.date)) continue
                    val time = t.time ?: ""
                    val text = when {
                        ev.n > 0 -> "다시 알림 · $time"
                        s.lead > 0 -> "${s.lead}분 뒤 시작 · $time"
                        else -> "지금 시작 · $time"
                    }
                    Notifier.show(ctx, s, t.title, text, t.id, (t.id * 10 + ev.n).toInt())
                }
                "AM", "PM" -> {
                    val list = data.tasks.filter {
                        passes(it, s) && it.occursOn(ev.date) && !data.isDone(it, ev.date)
                    }
                    // 아침에는 밀린 일도 같이 알려줍니다.
                    val late = if (ev.kind == "AM") data.tasks.count {
                        com.example.todo.domain.isOverdue(it, null, data.isDone(it, ev.date), ev.date)
                    } else 0
                    if (list.isEmpty() && late == 0) continue
                    val names = list.take(3).joinToString(", ") { it.title } +
                        (if (list.size > 3) " 외 ${list.size - 3}개" else "")
                    if (ev.kind == "AM") Notifier.show(
                        ctx, s,
                        "오늘 할 일 ${list.size}개" + (if (late > 0) " · 밀린 일 ${late}개" else ""),
                        names.ifBlank { "밀린 일을 오늘로 옮겨 보세요" }, null, 9001
                    )
                    else Notifier.show(ctx, s, "아직 못 한 할 일 ${list.size}개", names, null, 9002)
                }
            }
        }

        val keys = events.map { it.key }.toSet()
        saveProcessed(ctx, (done intersect keys) + due.map { it.key })
        reschedule(ctx)
    }
}
