package com.example.todo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.todo.data.Task
import com.example.todo.domain.dayName
import com.example.todo.domain.shortDate
import com.example.todo.domain.weekStart
import com.example.todo.domain.occursOn
import com.example.todo.ui.appColors
import java.time.LocalDate

class WeeklyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyWidget()
}

class WeeklyWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initial = WidgetData.load(context)
        provideContent {
            val tick by WidgetBus.tick.collectAsState()
            val snap by produceState(initial, tick) { value = WidgetData.load(context) }
            WeeklyContent(context, snap, widgetId, tick)
        }
    }
}

@Composable
private fun WeeklyContent(ctx: Context, s: Snapshot, widgetId: Int, tick: Int) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val look = WidgetLook(appColors(s.settings), 14f * minOf(w / 260f, h / 220f).coerceIn(1f, 1.2f))
    val today = LocalDate.now()
    val offset = remember(tick) { WidgetPrefs.getInt(ctx, "off_$widgetId", 0) }
    val first = weekStart(today).plusWeeks(offset.toLong())
    val data = s.data

    fun dayTasks(d: LocalDate): List<Task> = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
    val endless = data.tasks.filter { it.unit == "NONE" && !data.isDone(it, today) }

    // 좁게 놓으면 오늘 할 일만
    if (w < 200f) {
        val list = data.sortedForDay(data.onDay(today), today)
        WidgetFrame(look, header = { WidgetTitle(ctx, "오늘 ${shortDate(today)}", look) }) {
            if (list.isEmpty()) WidgetEmpty(look)
            else LazyColumn(GlanceModifier.fillMaxSize()) {
                items(list, itemId = { it.id }) { t -> WidgetTask(ctx, t, data, today, look) }
            }
        }
        return
    }

    // 이번 주는 오늘부터 보여주고, 지난 날은 맨 아래로 보냅니다.
    val week = (0..6).map { first.plusDays(it.toLong()) }
    val days = if (offset == 0) week.filter { !it.isBefore(today) } + week.filter { it.isBefore(today) } else week
    val lists = days.map { it to dayTasks(it) }.filter { (d, l) -> l.isNotEmpty() || d == today }

    WidgetFrame(
        look,
        header = {
            Row(GlanceModifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${first.monthValue}/${first.dayOfMonth} ~ ${week.last().monthValue}/${week.last().dayOfMonth}",
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight().clickable(openApp(ctx)),
                    style = TextStyle(fontSize = (look.fs + 2f).sp, fontWeight = FontWeight.Bold, color = look.ink)
                )
                WeekButton("‹", -1, widgetId, look)
                if (offset != 0) WeekButton("이번 주", -offset, widgetId, look)
                WeekButton("›", 1, widgetId, look)
            }
            // 낮게 놓으면 요일 줄을 빼고 목록에 자리를 줍니다.
            if (h >= 170f) {
                Row(GlanceModifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    week.forEach { d -> DayCell(d, d == today, dayTasks(d).count { !data.isDone(it, d) }, look, GlanceModifier.defaultWeight()) }
                }
            }
        }
    ) {
        if (lists.all { it.second.isEmpty() } && endless.isEmpty()) WidgetEmpty(look)
        else LazyColumn(GlanceModifier.fillMaxSize()) {
            lists.forEach { (d, l) ->
                item { SectionTitle(if (d == today) "오늘 ${shortDate(d)}" else shortDate(d), d == today, look) }
                if (l.isEmpty()) item { WidgetEmpty(look) }
                items(l) { t -> WidgetTask(ctx, t, data, d, look) }
            }
            if (endless.isNotEmpty()) {
                item { SectionTitle("무기한", false, look) }
                items(endless) { t -> WidgetTask(ctx, t, data, today, look) }
            }
        }
    }
}

@Composable
private fun WidgetTitle(ctx: Context, text: String, look: WidgetLook) {
    Text(
        text,
        maxLines = 1,
        modifier = GlanceModifier.fillMaxWidth().padding(start = 6.dp, bottom = 8.dp).clickable(openApp(ctx)),
        style = TextStyle(fontSize = (look.fs + 2f).sp, fontWeight = FontWeight.Bold, color = look.ink)
    )
}

@Composable
private fun WeekButton(label: String, delta: Int, widgetId: Int, look: WidgetLook) {
    Box(
        GlanceModifier.height(40.dp).padding(horizontal = 12.dp).clickable(
            actionRunCallback<ChangeWeekAction>(actionParametersOf(WidgetKeys.WID to widgetId, WidgetKeys.DELTA to delta))
        ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = TextStyle(
                fontSize = (if (label.length == 1) look.fs + 8f else look.fs - 1f).sp,
                fontWeight = FontWeight.Bold,
                color = look.accent
            )
        )
    }
}

/** 요일 · 날짜 · 남은 할 일 수. 오늘은 색을 채웁니다. */
@Composable
private fun DayCell(d: LocalDate, isToday: Boolean, left: Int, look: WidgetLook, modifier: GlanceModifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(dayName(d), style = TextStyle(fontSize = (look.fs - 3f).sp, color = look.muted))
        Box(
            if (isToday) GlanceModifier.size(28.dp).background(look.accent).cornerRadius(14.dp) else GlanceModifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${d.dayOfMonth}",
                style = TextStyle(
                    fontSize = look.fs.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) ColorProvider(look.c.onAccent) else look.ink
                )
            )
        }
        Text(
            if (left == 0) " " else "$left",
            style = TextStyle(fontSize = (look.fs - 3f).sp, fontWeight = FontWeight.Bold, color = look.accent)
        )
    }
}

@Composable
private fun SectionTitle(text: String, strong: Boolean, look: WidgetLook) {
    Text(
        text,
        modifier = GlanceModifier.fillMaxWidth().padding(start = 10.dp, top = 8.dp, bottom = 2.dp),
        style = TextStyle(
            fontSize = (look.fs - 1f).sp,
            fontWeight = FontWeight.Bold,
            color = if (strong) look.accent else look.muted
        )
    )
}
