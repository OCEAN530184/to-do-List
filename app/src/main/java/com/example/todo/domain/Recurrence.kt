package com.example.todo.domain

import com.example.todo.data.Category
import com.example.todo.data.Completion
import com.example.todo.data.Memo
import com.example.todo.data.SubTask
import com.example.todo.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

val UNIT_LABELS = mapOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한")
val QUADRANTS = listOf("지금 하기", "계획하기", "위임하기", "제거하기")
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

fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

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
    val done: Set<String>
) {
    fun cat(id: Long): Category? = cats.firstOrNull { it.id == id }
    fun isDone(t: Task, d: LocalDate): Boolean = completionId(t.id, t.doneKey(d)) in done
    fun memosOf(t: Task): List<Memo> = memos[t.id].orEmpty()
    fun subsOf(t: Task): List<SubTask> = subs[t.id].orEmpty()
    fun doneDates(t: Task): List<String> =
        done.filter { it.startsWith("${t.id}|") }.map { it.substringAfter('|') }.sortedDescending()

    /** 시간 있는 일 먼저(시간순) → 나머지 등록순, 완료한 일은 맨 뒤 */
    fun sortedForDay(list: List<Task>, d: LocalDate): List<Task> =
        list.sortedWith(TIME_ORDER).sortedBy { isDone(it, d) }

    companion object {
        val EMPTY = Data(emptyList(), emptyList(), emptyMap(), emptyMap(), emptySet())
    }
}

fun buildData(
    tasks: List<Task>,
    cats: List<Category>,
    memos: List<Memo>,
    subs: List<SubTask>,
    completions: List<Completion>
): Data = Data(
    tasks,
    cats,
    memos.groupBy { it.taskId },
    subs.groupBy { it.taskId },
    completions.map { completionId(it.taskId, it.dateKey) }.toSet()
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
