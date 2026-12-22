package com.example.todo.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.todo.Hooks
import com.example.todo.MainActivity
import com.example.todo.data.Settings
import com.example.todo.data.SettingsStore
import com.example.todo.data.Task
import com.example.todo.data.TodoDatabase
import com.example.todo.data.loadData
import com.example.todo.data.toggleCompletion
import com.example.todo.domain.Data
import androidx.compose.ui.graphics.Color
import com.example.todo.R
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow

/** 앱/위젯에서 데이터가 바뀌면 값을 올려서 열려 있는 위젯이 다시 그려지게 합니다. */
object WidgetBus {
    val tick = MutableStateFlow(0)
    fun bump() {
        tick.value = tick.value + 1
    }
}

object WidgetKeys {
    val TASK = ActionParameters.Key<Long>("taskId")
    val DATE = ActionParameters.Key<String>("date")
    val WID = ActionParameters.Key<Int>("widgetId")
    val DELTA = ActionParameters.Key<Int>("delta")
}

object WidgetPrefs {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
    fun getInt(ctx: Context, k: String, d: Int): Int = sp(ctx).getInt(k, d)
    fun setInt(ctx: Context, k: String, v: Int) { sp(ctx).edit().putInt(k, v).apply() }
    fun getLong(ctx: Context, k: String, d: Long): Long = sp(ctx).getLong(k, d)
    fun setLong(ctx: Context, k: String, v: Long) { sp(ctx).edit().putLong(k, v).apply() }
    fun getString(ctx: Context, k: String, d: String): String = sp(ctx).getString(k, d) ?: d
    fun setString(ctx: Context, k: String, v: String) { sp(ctx).edit().putString(k, v).apply() }
}

class Snapshot(val data: Data, val settings: Settings)

object WidgetData {
    suspend fun load(ctx: Context): Snapshot {
        val dao = TodoDatabase.get(ctx).dao()
        return Snapshot(loadData(dao), SettingsStore(ctx).load())
    }
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WidgetKeys.TASK] ?: return
        val date = LocalDate.parse(parameters[WidgetKeys.DATE] ?: return)
        val dao = TodoDatabase.get(context).dao()
        val task = dao.getTask(id) ?: return
        toggleCompletion(dao, task, date)
        Hooks.refresh(context)
    }
}

class ChangeWeekAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val wid = parameters[WidgetKeys.WID] ?: return
        val delta = parameters[WidgetKeys.DELTA] ?: 0
        val cur = WidgetPrefs.getInt(context, "off_$wid", 0)
        WidgetPrefs.setInt(context, "off_$wid", cur + delta)
        WidgetBus.bump()
        WeeklyWidget().updateAll(context)
    }
}

// ---------- 두 위젯이 함께 쓰는 모양

/** 위젯 색: 앱과 같은 흰 종이 · 검은 잉크 · 빨간 점 */
class WidgetColors(val bg: Color, val card: Color, val text: Color, val accent: Color, val onAccent: Color)

fun widgetColors(): WidgetColors = WidgetColors(
    bg = Color.White,
    card = Color.White,
    text = Color(0xFF2E2A26),
    accent = Color(0xFFC4432F),
    onAccent = Color.White
)

class WidgetLook(val c: WidgetColors, val fs: Float) {
    val ink = ColorProvider(c.text)
    val muted = ColorProvider(Color(0xFF6E665E))
    val accent = ColorProvider(c.accent)
}

/** task 가 있으면 그 할 일을, 없으면 앱만 엽니다. */
fun openApp(ctx: Context, taskId: Long? = null): Action = actionStartActivity(
    Intent(ctx, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        data = Uri.parse("todo://widget/${taskId ?: 0L}")
        if (taskId != null) putExtra(MainActivity.EXTRA_TASK_ID, taskId)
    }
)

/** 바탕색 위에 흰 카드. 안쪽 목록은 손가락으로 밀어서 끝까지 볼 수 있습니다. */
@Composable
fun WidgetFrame(look: WidgetLook, header: @Composable () -> Unit, body: @Composable () -> Unit) {
    Column(GlanceModifier.fillMaxSize().background(ColorProvider(look.c.bg)).cornerRadius(24.dp).padding(10.dp)) {
        header()
        Box(
            GlanceModifier.fillMaxWidth().defaultWeight().background(ColorProvider(look.c.card)).cornerRadius(18.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) { body() }
    }
}

@Composable
fun WidgetEmpty(look: WidgetLook, text: String = "할 일이 없어요") {
    Text(
        text,
        modifier = GlanceModifier.padding(10.dp),
        style = TextStyle(fontSize = look.fs.sp, color = look.muted)
    )
}

/** 네모 칸을 누르면 완료, 글자를 누르면 그 할 일이 앱에서 열립니다. */
@Composable
fun WidgetTask(ctx: Context, t: Task, data: Data, date: LocalDate, look: WidgetLook, note: String? = null) {
    val done = data.isDone(t, date)
    val subs = data.subsOf(t)
    val meta = listOfNotNull(
        note,
        t.time,
        if (subs.isNotEmpty()) "하위 ${subs.count { data.subIsDone(t, it, date) }}/${subs.size}" else null
    ).joinToString(" · ")
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            GlanceModifier.size(40.dp).clickable(
                actionRunCallback<ToggleTaskAction>(
                    actionParametersOf(WidgetKeys.TASK to t.id, WidgetKeys.DATE to date.toString())
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(if (done) R.drawable.widget_box_done else R.drawable.widget_box),
                contentDescription = if (done) "완료 취소" else "완료",
                modifier = GlanceModifier.size(20.dp)
            )
        }
        Column(GlanceModifier.defaultWeight().padding(vertical = 4.dp).clickable(openApp(ctx, t.id))) {
            Text(
                t.title + (if (!done && t.priority > 0) " " + "●".repeat(t.priority.coerceAtMost(2)) else ""),
                maxLines = 1,
                style = TextStyle(
                    fontSize = look.fs.sp,
                    color = if (done) look.muted else look.ink,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                )
            )
            if (meta.isNotEmpty()) {
                Text(meta, maxLines = 1, style = TextStyle(fontSize = (look.fs - 2f).sp, color = look.muted))
            }
        }
    }
}
