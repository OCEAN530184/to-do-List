package com.example.todo.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.todo.MainActivity
import com.example.todo.data.Task
import com.example.todo.domain.monday
import com.example.todo.domain.occursInRange
import com.example.todo.domain.occursOn
import com.example.todo.ui.appColors
import java.time.LocalDate

class UnitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UnitWidget()
}

class UnitWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initial = WidgetData.load(context)
        provideContent {
            val tick by WidgetBus.tick.collectAsState()
            val snap by produceState(initial, tick) { value = WidgetData.load(context) }
            UnitContent(context, snap, widgetId, tick)
        }
    }
}

@Composable
private fun UnitContent(ctx: Context, s: Snapshot, widgetId: Int, tick: Int) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    // 위젯이 커질수록 글자를 키우고 더 많은 할 일을 보여줍니다.
    val scale = minOf(w / 170f, h / 110f).coerceIn(1f, 1.45f)
    val fs = 12f * scale
    val col = appColors(s.settings)
    val today = LocalDate.now()
    val data = s.data
    val kind = WidgetPrefs.getString(ctx, "kind_$widgetId", "DAY")
    val tagId = WidgetPrefs.getLong(ctx, "tag_$widgetId", data.cats.firstOrNull()?.id ?: 1L)
    val tag = data.cat(tagId) ?: data.cats.firstOrNull()

    val monthStart = today.withDayOfMonth(1)
    val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
    val weekStart = monday(today)

    val items: List<Task> = when (kind) {
        "MONTH" -> data.sortedForDay(data.tasks.filter { it.occursInRange(monthStart, monthEnd) }, today)
        "WEEK" -> data.sortedForDay(data.tasks.filter { it.occursInRange(weekStart, weekStart.plusDays(6)) }, today)
        "NONE" -> data.sortedForDay(data.tasks.filter { it.unit == "NONE" }, today)
        "PRIO" -> data.tasks.filter { !data.isDone(it, today) }.sortedBy { if (it.priority == 0) 5 else it.priority }
        "TAG" -> data.tasks.filter { it.categoryId == tag?.id && !data.isDone(it, today) }.sortedBy { if (it.priority == 0) 5 else it.priority }
        else -> data.sortedForDay(data.tasks.filter { it.occursOn(today) }, today)
    }
    val title = when (kind) {
        "MONTH" -> "월간"
        "WEEK" -> "주간"
        "NONE" -> "무기한"
        "PRIO" -> "우선순위"
        "TAG" -> "● ${tag?.name ?: "태그"}"
        else -> "일간"
    }
    val withBadge = kind == "PRIO" || kind == "TAG"
    val rows = ((h - 40f * scale) / (26f * scale)).toInt().coerceAtLeast(1)
    val shown = if (items.size > rows) (rows - 1).coerceAtLeast(1) else items.size
    val open = actionStartActivity(
        Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            this.data = Uri.parse("todo://widget/$widgetId")
        }
    )

    Column(
        GlanceModifier.fillMaxSize().background(ColorProvider(col.bg)).cornerRadius(22.dp).padding(10.dp)
    ) {
        Text(
            "$title  ${items.size}",
            modifier = GlanceModifier.clickable(open).padding(bottom = 4.dp),
            style = TextStyle(fontSize = (fs + 1f).sp, fontWeight = FontWeight.Bold, color = ColorProvider(col.accent))
        )
        if (items.isEmpty()) {
            Text("할 일이 없어요", style = TextStyle(fontSize = fs.sp, color = ColorProvider(col.text.copy(alpha = 0.55f))))
        }
        items.take(shown).forEach { t ->
            WTaskRow(t, data, today, if (withBadge) (if (t.priority == 0) "-" else "${t.priority}") + "  " else "", fs, col.text, col.text.copy(alpha = 0.55f))
        }
        if (items.size > shown) {
            Text("+${items.size - shown}개 더", style = TextStyle(fontSize = (fs - 1f).sp, color = ColorProvider(col.text.copy(alpha = 0.55f))))
        }
    }
}
