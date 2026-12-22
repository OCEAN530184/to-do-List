package com.example.todo.domain

import com.example.todo.data.Category
import com.example.todo.data.Completion
import com.example.todo.data.Memo
import com.example.todo.data.SubDone
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

val UNIT_LABELS = mapOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한")
/** 우선순위 1~4의 이름 · 뜻 · 위젯에 쓰는 짧은 이름 */
val QUADRANTS = listOf("지금 따기", "얼른 솎기", "익히는 중", "씨앗 보관")
val QUADRANT_HINTS = listOf("급하고 중요한 일", "급하지만 가벼운 일", "중요하지만 천천히 할 일", "나중에 해도 되는 일")
val QUADRANT_SHORT = listOf("따기", "솎기", "익힘", "씨앗")
val WEEKDAY_NAMES = listOf("월", "화", "수", "목", "금", "토", "일")

fun Task.isRepeat(): Boolean = mode == "REPEAT" && unit != "NONE"

fun Task.unitLabel(): String = UNIT_LABELS[unit] ?: unit

/** 그 날짜에 이 할 일이 표시되는지 (무기한 할 일은 항상 false) */
fun Task.occursOn(d: LocalDate): Boolean {
    if (unit == "NONE") return false

    if (mode == "DATE") {
        val s = startDate?.let { LocalDate.parse(it) } ?: return false
        val e = endDate?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) } ?: s
        return !d.isBefore(s) && !d.isAfter(e)
    }

    startDate?.let { if (d.isBefore(LocalDate.parse(it))) return false }
    endDate?.takeIf { it.isNotBlank() }?.let { if (d.isAfter(LocalDate.parse(it))) return false }

    return if (unit == "MONTH") {
        // 여러 날짜는 weekdays 에 비트(1일=bit0)로 저장합니다. 예전 데이터는 dayOfMonth 한 개.
        if (weekdays != 0) ((weekdays shr (d.dayOfMonth - 1)) and 1) == 1
        else dayOfMonth == 0 || d.dayOfMonth == dayOfMonth
    } else {
        weekdays == 0 || ((weekdays shr (d.dayOfWeek.value - 1)) and 1) == 1
    }
}

fun Task.occursInRange(from: LocalDate, to: LocalDate): Boolean {
    var d = from
    while (!d.isAfter(to)) {
        if (occursOn(d)) return true
        d = d.plusDays(1)
    }
    return false
}

/** 완료 기록 키: 반복 할 일은 날짜별, 그 외는 "all" */
fun Task.doneKey(d: LocalDate): String = if (isRepeat()) d.toString() else "all"

fun completionId(taskId: Long, key: String): String = "$taskId|$key"

/** 한 주는 앱과 위젯 모두 일요일부터 시작합니다. */
fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

fun dayName(d: LocalDate): String = WEEKDAY_NAMES[d.dayOfWeek.value - 1]

fun longDate(d: LocalDate): String = "${d.monthValue}월 ${d.dayOfMonth}일 (${dayName(d)})"

fun timeCmp(a: Task, b: Task): Int {
    val ta = a.time
    val tb = b.time
    return when {
        ta != null && tb != null -> ta.compareTo(tb)
        ta != null -> -1
        tb != null -> 1
        else -> 0
    }
}

val TIME_ORDER = Comparator<Task> { a, b -> timeCmp(a, b) }

data class Data(
    val tasks: List<Task>,
    val cats: List<Category>,
    val memos: Map<Long, List<Memo>>,
    val subs: Map<Long, List<SubTask>>,
    val done: Set<String>,
    val doneAt: Map<String, Long> = emptyMap(),
    val subDone: Set<String> = emptySet()
) {
    /** 반복 할 일의 하위 작업은 날짜마다 따로 체크합니다. */
    fun subIsDone(t: Task, s: SubTask, d: LocalDate): Boolean =
        if (t.isRepeat()) "${s.id}|$d" in subDone else s.done

    fun cat(id: Long): Category? = cats.firstOrNull { it.id == id }
    fun isDone(t: Task, d: LocalDate): Boolean = completionId(t.id, t.doneKey(d)) in done
    fun memosOf(t: Task): List<Memo> = memos[t.id].orEmpty()
    fun subsOf(t: Task): List<SubTask> = subs[t.id].orEmpty()
    fun doneDates(t: Task): List<String> =
        done.filter { it.startsWith("${t.id}|") }.map { it.substringAfter('|') }.sortedDescending()

    /**
     * 시간 있는 일 먼저(시간순) → 나머지 등록순.
     * 날짜가 정해진 할 일 → 무기한 할 일 → 완료한 일 순서로 뒤에 놓습니다.
     */
    fun sortedForDay(list: List<Task>, d: LocalDate): List<Task> =
        list.sortedWith(TIME_ORDER).sortedBy { t ->
            when {
                isDone(t, d) -> 2
                t.unit == "NONE" -> 1
                else -> 0
            }
        }

    /** 그 날에 해당하는 할 일 + 아직 끝나지 않은 무기한 할 일(맨 뒤) */
    fun onDay(d: LocalDate): List<Task> =
        tasks.filter { it.occursOn(d) } + tasks.filter { it.unit == "NONE" && !isDone(it, d) }

    /** 기간에 해당하는 할 일 + 아직 끝나지 않은 무기한 할 일(맨 뒤) */
    fun onRange(from: LocalDate, to: LocalDate): List<Task> =
        tasks.filter { it.occursInRange(from, to) } + tasks.filter { it.unit == "NONE" && !isDone(it, from) }

    /** 완료 기록 전체: 반복 할 일은 날짜마다 하나씩, 그 외는 하나. 최신 날짜 순서 */
    fun doneEntries(): List<DoneEntry> {
        val zone = java.time.ZoneId.systemDefault()
        val out = ArrayList<DoneEntry>()
        for (t in tasks) {
            if (t.isRepeat()) {
                for (k in doneDates(t)) {
                    if (k == "all") continue
                    val d = LocalDate.parse(k)
                    out.add(DoneEntry(t, d, d, doneAt[completionId(t.id, k)] ?: 0L))
                }
            } else if (completionId(t.id, "all") in done) {
                val at = doneAt[completionId(t.id, "all")] ?: t.lastDoneAt
                val d = if (at > 0) java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate() else LocalDate.of(2000, 1, 1)
                out.add(DoneEntry(t, null, d, at))
            }
        }
        return out.sortedWith(compareByDescending<DoneEntry> { it.sortDate }.thenByDescending { it.at })
    }

    companion object {
        val EMPTY = Data(emptyList(), emptyList(), emptyMap(), emptyMap(), emptySet())
    }
}

fun buildData(
    tasks: List<Task>,
    cats: List<Category>,
    memos: List<Memo>,
    subs: List<SubTask>,
    completions: List<Completion>,
    subDone: List<SubDone> = emptyList()
): Data = Data(
    tasks,
    cats,
    memos.groupBy { it.taskId },
    subs.groupBy { it.taskId },
    completions.map { completionId(it.taskId, it.dateKey) }.toSet(),
    completions.associate { completionId(it.taskId, it.dateKey) to it.doneAt },
    subDone.map { "${it.subId}|${it.dateKey}" }.toSet()
)

fun isOverdue(t: Task, d: LocalDate?, done: Boolean, today: LocalDate): Boolean {
    if (done || t.unit == "NONE") return false
    if (d != null) return d.isBefore(today)
    if (t.mode == "DATE") {
        val e = (t.endDate ?: t.startDate)?.let { LocalDate.parse(it) } ?: return false
        return e.isBefore(today)
    }
    return false
}

fun describeSchedule(t: Task): String {
    val wd = if (t.weekdays == 0) "전체 요일" else
        WEEKDAY_NAMES.filterIndexed { i, _ -> ((t.weekdays shr i) and 1) == 1 }.joinToString("·") + "요일"
    return when {
        t.unit == "NONE" -> "무기한 (반복·날짜 없음)"
        t.isRepeat() -> {
            val base = when (t.unit) {
                "MONTH" -> {
                    val days = (1..31).filter { ((t.weekdays shr (it - 1)) and 1) == 1 }
                    "매월 " + (
                        if (days.isNotEmpty()) days.joinToString("·") + "일"
                        else if (t.dayOfMonth > 0) "${t.dayOfMonth}일"
                        else "(매일 표시)"
                    ) + " 반복"
                }
                "WEEK" -> "매주 $wd 반복"
                else -> "매일 반복" + (if (t.weekdays != 0) " ($wd)" else "")
            }
            base + " · 기간 ${t.startDate ?: "처음"} ~ ${t.endDate ?: "계속"}"
        }
        else -> {
            val e = t.endDate
            "날짜 지정: ${t.startDate ?: "-"}" + (if (e != null && e != t.startDate) " ~ $e" else "")
        }
    }
}

/** date = 반복 할 일의 해당 날짜(없으면 null), sortDate = 정렬/표시용 날짜 */
data class DoneEntry(val task: Task, val date: LocalDate?, val sortDate: LocalDate, val at: Long)

/** 반복 할 일의 "가장 최근 날짜": 오늘 이전 가장 가까운 날, 없으면 앞으로 가장 가까운 날 */
fun Task.latestDate(today: LocalDate): LocalDate? {
    var d = today
    for (i in 0..366) {
        if (occursOn(d)) return d
        d = d.minusDays(1)
    }
    d = today.plusDays(1)
    for (i in 0..366) {
        if (occursOn(d)) return d
        d = d.plusDays(1)
    }
    return null
}

fun shortDate(d: LocalDate): String = "${d.monthValue}/${d.dayOfMonth}(${WEEKDAY_NAMES[d.dayOfWeek.value - 1]})"
