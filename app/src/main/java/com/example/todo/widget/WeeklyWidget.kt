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
import com.example.todo.data.Task
import com.example.todo.domain.Data
import com.example.todo.domain.dayName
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

private val INK = Color(0xFF25282C)
private val MUTED = Color(0xFF8A9099)

@Composable
fun WTaskRow(
    t: Task, data: Data, date: LocalDate, prefix: String = "", fontSize: Float = 12f,
    ink: Color = INK, muted: Color = MUTED
) {
    val done = data.isDone(t, date)
    CheckBox(
        checked = done,
        onCheckedChange = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(WidgetKeys.TASK to t.id, WidgetKeys.DATE to date.toString())
        ),
        text = prefix + t.title,
        style = TextStyle(
            fontSize = fontSize.sp,
            color = ColorProvider(if (done) muted else ink),
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
        ),
        modifier = GlanceModifier.fillMaxWidth()
    )
}

@Composable
private fun WeeklyContent(ctx: Context, s: Snapshot, widgetId: Int, tick: Int) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    // 위젯이 커질수록 글자를 키우고 더 많은 할 일을 보여줍니다.
    val scale = minOf(w / 170f, h / 110f).coerceIn(1f, 1.45f)
    val fs = 12f * scale
    val col = appColors(s.settings)
    val accent = ColorProvider(col.accent)
    val ink = col.text
    val muted = col.text.copy(alpha = 0.55f)
    val today = LocalDate.now()
    val offset = remember(tick) { WidgetPrefs.getInt(ctx, "off_$widgetId", 0) }
    val first = weekStart(today).plusWeeks(offset.toLong())
    val data = s.data
    val open = actionStartActivity(
        Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            this.data = Uri.parse("todo://widget/$widgetId")
        }
    )
    val wide = w >= 200f
    val large = wide && h >= 200f

    fun dayTasks(d: LocalDate): List<Task> = data.sortedForDay(data.tasks.filter { it.occursOn(d) }, d)
    // 끝나지 않은 무기한 할 일은 맨 뒤에 함께 보여줍니다.
    fun dayAll(d: LocalDate): List<Task> = data.sortedForDay(data.onDay(d), d)

    Column(
        GlanceModifier.fillMaxSize().background(ColorProvider(col.bg)).cornerRadius(22.dp).padding(10.dp)
    ) {
        if (wide) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${first.monthValue}/${first.dayOfMonth} ~ ${first.plusDays(6).monthValue}/${first.plusDays(6).dayOfMonth}",
                    modifier = GlanceModifier.clickable(open),
                    style = TextStyle(fontSize = (fs + 1f).sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink))
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    "‹",
                    modifier = GlanceModifier.padding(horizontal = 10.dp).clickable(
                        actionRunCallback<ChangeWeekAction>(actionParametersOf(WidgetKeys.WID to widgetId, WidgetKeys.DELTA to -1))
                    ),
                    style = TextStyle(fontSize = (fs + 6f).sp, color = accent)
                )
                Text(
                    "›",
                    modifier = GlanceModifier.padding(horizontal = 10.dp).clickable(
                        actionRunCallback<ChangeWeekAction>(actionParametersOf(WidgetKeys.WID to widgetId, WidgetKeys.DELTA to 1))
                    ),
                    style = TextStyle(fontSize = (fs + 6f).sp, color = accent)
                )
            }
        } else {
            Text(
                "오늘 ${today.monthValue}/${today.dayOfMonth}",
                modifier = GlanceModifier.clickable(open),
                style = TextStyle(fontSize = (fs + 1f).sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink))
            )
        }

        if (large) {
            // 큰 크기: 7일 줄이 위젯 높이를 가득 채우고, 넓을수록 제목을 더 많이 보여줍니다.
            val openTasks = data.tasks.filter { it.unit == "NONE" && !data.isDone(it, today) }
            val rowH = (h - 44f * scale) / (if (openTasks.isEmpty()) 7f else 8f)
            val lines = if (rowH >= 40f) 2 else 1
            val maxTitles = if (w >= 330f) 4 else 3
            for (i in 0..6) {
                val d = first.plusDays(i.toLong())
                val list = dayTasks(d)
                val isToday = d == today
                Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${dayName(d)} ${d.dayOfMonth}",
                        modifier = GlanceModifier.width((46f * scale).dp),
                        style = TextStyle(
                            fontSize = fs.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) accent else ColorProvider(ink)
                        )
                    )
                    Text(
                        if (list.isEmpty()) "-" else list.take(maxTitles).joinToString("  ") {
                            (if (data.isDone(it, d)) "✓" else "·") + it.title
                        } + (if (list.size > maxTitles) "  +${list.size - maxTitles}" else ""),
                        maxLines = lines,
                        style = TextStyle(fontSize = (fs - 1f).sp, color = ColorProvider(if (list.isEmpty()) muted else ink))
                    )
                }
            }
            if (openTasks.isNotEmpty()) {
                Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "무기한",
                        modifier = GlanceModifier.width((46f * scale).dp),
                        style = TextStyle(fontSize = fs.sp, fontWeight = FontWeight.Bold, color = ColorProvider(ink))
                    )
                    Text(
                        openTasks.take(maxTitles).joinToString("  ") { "·" + it.title } +
                            (if (openTasks.size > maxTitles) "  +${openTasks.size - maxTitles}" else ""),
                        maxLines = lines,
                        style = TextStyle(fontSize = (fs - 1f).sp, color = ColorProvider(ink))
                    )
                }
            }
        } else if (wide) {
            // 중간 크기: 7일 요약 + 선택한 날의 할 일
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
                for (i in 0..6) {
                    val d = first.plusDays(i.toLong())
                    val n = dayTasks(d).size
                    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(dayName(d), style = TextStyle(fontSize = (fs - 2f).sp, color = ColorProvider(muted)))
                        Text(
                            "${d.dayOfMonth}",
                            style = TextStyle(
                                fontSize = (fs + 1f).sp,
                                fontWeight = FontWeight.Bold,
                                color = if (d == today) accent else ColorProvider(ink)
                            )
                        )
                        Text(
                            if (n == 0) " " else "●".repeat(minOf(n, 3)),
                            style = TextStyle(fontSize = (7f * scale).sp, color = accent)
                        )
                    }
                }
            }
            val base = if (offset == 0) today else first
            val list = dayAll(base)
            val n = ((h - 44f * scale - 52f * scale) / (26f * scale)).toInt().coerceAtLeast(1)
            val shown = if (list.size > n) (n - 1).coerceAtLeast(1) else list.size
            list.take(shown).forEach { WTaskRow(it, data, base, "", fs, ink, muted) }
            if (list.size > shown) Text("+${list.size - shown}개", style = TextStyle(fontSize = (fs - 1f).sp, color = ColorProvider(muted)))
        } else {
            // 작은 크기: 오늘 할 일
            val list = dayAll(today)
            if (list.isEmpty()) Text("할 일이 없어요", style = TextStyle(fontSize = fs.sp, color = ColorProvider(muted)))
            val n = ((h - 40f * scale) / (26f * scale)).toInt().coerceAtLeast(1)
            val shown = if (list.size > n) (n - 1).coerceAtLeast(1) else list.size
            list.take(shown).forEach { WTaskRow(it, data, today, "", fs, ink, muted) }
            if (list.size > shown) Text("+${list.size - shown}개", style = TextStyle(fontSize = (fs - 1f).sp, color = ColorProvider(muted)))
        }
    }
}
