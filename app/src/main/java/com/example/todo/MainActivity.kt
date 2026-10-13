package com.example.todo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.todo.ui.MainScreen
import com.example.todo.ui.TodoTheme
import com.example.todo.ui.TodoViewModel

class MainActivity : ComponentActivity() {
    private val pendingTask = mutableStateOf<Long?>(null)

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingTask.value = taskIdFrom(intent)
        requestNotifPermission()
        setContent {
            val vm: TodoViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            TodoTheme(settings) {
                MainScreen(
                    vm = vm,
                    openTaskId = pendingTask.value,
                    onOpenHandled = { pendingTask.value = null },
                    onRequestPerm = { requestNotifPermission() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 앱을 열 때마다 알림 예약을 다시 맞춰 둡니다.
        CoroutineScope(Dispatchers.Default).launch { Hooks.refresh(applicationContext) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingTask.value = taskIdFrom(intent)
    }

    private fun taskIdFrom(i: Intent?): Long? =
        i?.getLongExtra(EXTRA_TASK_ID, -1L)?.takeIf { it > 0 }

    private fun requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "taskId"
    }
}
