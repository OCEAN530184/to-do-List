package com.example.todo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.todo.data.Task
import com.example.todo.domain.isRepeat
import com.example.todo.domain.shortDate
import com.example.todo.domain.weekStart
import com.example.todo.ui.appColors
import com.example.todo.ui.tomatoFor
import com.example.todo.ui.tomatoOf
import com.example.todo.ui.tomatoRes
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
    // 위젯이 커지면 글자도 조금 커집니다.
    val look = WidgetLook(appColors(s.settings), 14f * minOf(size.width.value / 220f, size.height.value / 180f).coerceIn(1f, 1.2f))
    val today = LocalDate.now()
    val data = s.data
    val kind = WidgetPrefs.getString(ctx, "kind_$widgetId", "DAY")
    val tagId = WidgetPrefs.getLong(ctx, "tag_$widgetId", data.cats.firstOrNull()?.id ?: 1L)
    val tag = data.cat(tagId) ?: data.cats.firstOrNull()

    val monthStart = today.withDayOfMonth(1)
    val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
    val weekFrom = weekStart(today)

    val items: List<Task> = when (kind) {
        "MONTH" -> data.sortedForDay(data.onRange(monthStart, monthEnd), today)
        "WEEK" -> data.sortedForDay(data.onRange(weekFrom, weekFrom.plusDays(6)), today)
        "NONE" -> data.sortedForDay(data.tasks.filter { it.unit == "NONE" }, today)
        "PRIO" -> data.tasks.filter { !data.isDone(it, today) }.sortedBy { if (it.priority == 0) 5 else it.priority }
        "TAG" -> data.tasks.filter { it.categoryId == tag?.id && !data.isDone(it, today) }.sortedBy { if (it.priority == 0) 5 else it.priority }
        else -> data.sortedForDay(data.onDay(today), today)
    }
    val title = when (kind) {
        "MONTH" -> "이번 달"
        "WEEK" -> "이번 주"
        "NONE" -> "무기한"
        "PRIO" -> "우선순위"
        "TAG" -> tag?.name ?: "카테고리"
        else -> "오늘 ${shortDate(today)}"
    }
    // 여러 날이 섞이는 목록에서는 날짜도 함께 보여줍니다.
    val mixed = kind != "DAY" && kind != "NONE"
    fun note(t: Task): String? = when {
        !mixed || t.unit == "NONE" -> null
        t.isRepeat() -> "반복"
        else -> t.startDate?.let { shortDate(LocalDate.parse(it)) }
    }

    WidgetFrame(
        look,
        header = {
            Row(
                GlanceModifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 8.dp).clickable(openApp(ctx)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = if (kind == "TAG" && tag != null) tomatoFor(tag.color) else tomatoOf(1)
                Image(ImageProvider(tomatoRes(icon, true)), contentDescription = null, modifier = GlanceModifier.size(22.dp))
                Text(
                    title,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight().padding(horizontal = 6.dp),
                    style = TextStyle(fontSize = (look.fs + 2f).sp, fontWeight = FontWeight.Bold, color = look.ink)
                )
                Text(
                    "${items.count { !data.isDone(it, today) }}",
                    style = TextStyle(fontSize = (look.fs + 2f).sp, fontWeight = FontWeight.Bold, color = look.accent)
                )
            }
        }
    ) {
        if (items.isEmpty()) WidgetEmpty(look)
        else LazyColumn(GlanceModifier.fillMaxSize()) {
            items(items, itemId = { it.id }) { t -> WidgetTask(ctx, t, data, today, look, note(t)) }
        }
    }
}
