package com.example.todo

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.example.todo.notify.NotifScheduler
import com.example.todo.widget.UnitWidget
import com.example.todo.widget.WidgetBus
import com.example.todo.widget.WeeklyWidget

/** 데이터/설정이 바뀔 때 알림 예약과 위젯을 함께 갱신합니다. */
object Hooks {
    suspend fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        try {
            NotifScheduler.reschedule(app)
        } catch (e: Exception) {
        }
        WidgetBus.bump()
        try {
            WeeklyWidget().updateAll(app)
            UnitWidget().updateAll(app)
        } catch (e: Exception) {
        }
    }
}
