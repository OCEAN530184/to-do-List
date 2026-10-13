package com.example.todo.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.todo.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val isTest = intent.getBooleanExtra("test", false)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext
                if (isTest) {
                    Notifier.show(app, SettingsStore(app).load(), "알림 테스트", "앱을 닫아도 알림이 잘 와요", null, 9998)
                } else {
                    NotifScheduler.fire(app)
                }
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                NotifScheduler.reschedule(context.applicationContext)
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}
