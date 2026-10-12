package com.example.todo.domain

import com.example.todo.data.Task
import java.time.LocalDate

fun Task.isRepeat(): Boolean = mode == "REPEAT" && unit != "NONE"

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
        dayOfMonth == 0 || d.dayOfMonth == dayOfMonth
    } else {
        weekdays == 0 || ((weekdays shr (d.dayOfWeek.value - 1)) and 1) == 1
    }
}

/** 완료 기록 키: 반복 할 일은 날짜별, 그 외는 "all" */
fun Task.doneKey(d: LocalDate): String = if (isRepeat()) d.toString() else "all"

fun completionId(taskId: Long, key: String): String = "$taskId|$key"
