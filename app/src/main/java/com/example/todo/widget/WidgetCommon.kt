package com.example.todo.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.example.todo.Hooks
import com.example.todo.data.Settings
import com.example.todo.data.SettingsStore
import com.example.todo.data.TodoDatabase
import com.example.todo.data.loadData
import com.example.todo.data.toggleCompletion
import com.example.todo.domain.Data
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
