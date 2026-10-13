package com.example.todo.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.todo.MainActivity
import com.example.todo.domain.WEEKDAY_NAMES
import com.example.todo.domain.Data
import com.example.todo.domain.monday
import com.example.todo.domain.occursOn
import com.example.todo.data.Task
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

private val INK = Color(0xFF25282C)
private val MUTED = Color(0xFF8A9099)

@Composable
fun WTaskRow(t: Task, data: Data, date: LocalDate, prefix: String = "") {
    val done = data.isDone(t, date)
    CheckBox(
        checked = done,
        onCheckedChange = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(WidgetKeys.TASK to t.id, WidgetKeys.DATE to date.toString())
        ),
        text = prefix + t.title,
        style = TextStyle(
            fontSize = 12.sp,
            color = ColorProvider(if (done) MUTED else INK),
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
        ),
        modifier = GlanceModifier.fillMaxWidth()
    )
}

@Composable
private fun WeeklyContent(ctx: Context, s: Snapshot, widgetId: Int, tick: Int) {
    val size = LocalSize.current
    val col = appColors(s.settings)
    val accent = ColorProvider(col.accent)
    val today = LocalDate.now()
    val offset = remember(tick) { WidgetPrefs.getInt(ctx, "off_$widgetId", 0) }
    val mon = monday(today).plusWeeks(offset.toLong())
    val data = s.data
    val open = actionStartActivity(
        Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            this.data = Uri.parse("todo://widget/$widgetId")
        }
    )
    val wide = size.width.value >= 200f
    val rows = ((size.height.value - 44f) / 28f).toInt().coerceAtLeast(1)

    fun dayTasks(d: LocalDate): List<Task> = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)

    Column(
        GlanceModifier.fillMaxSize().background(ColorProvider(Color.White)).cornerRadius(22.dp).padding(10.dp)
    ) {
        if (wide) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${mon.monthValue}/${mon.dayOfMonth} ~ ${mon.plusDays(6).monthValue}/${mon.plusDays(6).dayOfMonth}",
                    modifier = GlanceModifier.clickable(open),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ColorProvider(INK))
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    "‹",
                    modifier = GlanceModifier.padding(horizontal = 10.dp).clickable(
                        actionRunCallback<ChangeWeekAction>(actionParametersOf(WidgetKeys.WID to widgetId, WidgetKeys.DELTA to -1))
                    ),
                    style = TextStyle(fontSize = 18.sp, color = accent)
                )
                Text(
                    "›",
                    modifier = GlanceModifier.padding(horizontal = 10.dp).clickable(
                        actionRunCallback<ChangeWeekAction>(actionParametersOf(WidgetKeys.WID to widgetId, WidgetKeys.DELTA to 1))
                    ),
                    style = TextStyle(fontSize = 18.sp, color = accent)
                )
            }
        } else {
            Text(
                "오늘 ${today.monthValue}/${today.dayOfMonth}",
                modifier = GlanceModifier.clickable(open),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ColorProvider(INK))
            )
        }

        if (size.height.value >= 220f && wide) {
            // 큰 크기: 요일별 한 줄
            for (i in 0..6) {
                val d = mon.plusDays(i.toLong())
                val list = dayTasks(d)
                val isToday = d == today
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${WEEKDAY_NAMES[i]} ${d.dayOfMonth}",
                        modifier = GlanceModifier.width(46.dp),
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) accent else ColorProvider(INK)
                        )
                    )
                    Text(
                        if (list.isEmpty()) "-" else list.take(3).joinToString("  ") {
                            (if (data.isDone(it, d)) "✓" else "·") + it.title
                        },
                        maxLines = 1,
                        style = TextStyle(fontSize = 11.sp, color = ColorProvider(if (list.isEmpty()) MUTED else INK))
                    )
                }
            }
        } else if (wide) {
            // 중간 크기: 7일 요약 + 오늘 할 일
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
                for (i in 0..6) {
                    val d = mon.plusDays(i.toLong())
                    val n = dayTasks(d).size
                    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(WEEKDAY_NAMES[i], style = TextStyle(fontSize = 10.sp, color = ColorProvider(MUTED)))
                        Text(
                            "${d.dayOfMonth}",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (d == today) accent else ColorProvider(INK)
                            )
                        )
                        Text(
                            if (n == 0) " " else "●".repeat(minOf(n, 3)),
                            style = TextStyle(fontSize = 7.sp, color = accent)
                        )
                    }
                }
            }
            val base = if (offset == 0) today else mon
            val list = dayTasks(base)
            val n = (rows - 2).coerceAtLeast(1)
            list.take(n).forEach { WTaskRow(it, data, base) }
            if (list.size > n) Text("+${list.size - n}개", style = TextStyle(fontSize = 11.sp, color = ColorProvider(MUTED)))
        } else {
            // 작은 크기: 오늘 할 일
            val list = dayTasks(today)
            if (list.isEmpty()) Text("할 일이 없어요", style = TextStyle(fontSize = 12.sp, color = ColorProvider(MUTED)))
            val n = rows.coerceAtLeast(1)
            val shown = if (list.size > n) (n - 1).coerceAtLeast(1) else list.size
            list.take(shown).forEach { WTaskRow(it, data, today) }
            if (list.size > shown) Text("+${list.size - shown}개", style = TextStyle(fontSize = 11.sp, color = ColorProvider(MUTED)))
        }
    }
}
