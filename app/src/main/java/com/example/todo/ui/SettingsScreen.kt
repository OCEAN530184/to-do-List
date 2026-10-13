package com.example.todo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    vm: TodoViewModel,
    settings: Settings,
    onColors: () -> Unit,
    onCategories: () -> Unit,
    onNotif: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = vm.exportJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    true
                } catch (e: Exception) {
                    false
                }
            }
            message = if (ok) "백업 파일을 저장했어요" else "백업에 실패했어요"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("설정", style = MaterialTheme.typography.titleLarge)

        SectionLabel("색상")
        OutlinedButton(onClick = onColors, shape = RoundedCornerShape(12.dp)) { Text("색상 설정") }

        SectionLabel("카테고리")
        OutlinedButton(onClick = onCategories, shape = RoundedCornerShape(12.dp)) { Text("카테고리 설정") }

        SectionLabel("데이터")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { exportLauncher.launch("todo-backup.json") }, shape = RoundedCornerShape(12.dp)) {
                Text("백업")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, shape = RoundedCornerShape(12.dp)) {
                Text("불러오기")
            }
        }

        SectionLabel("알림")
        OutlinedButton(onClick = onNotif, shape = RoundedCornerShape(12.dp)) { Text("알림 설정") }

        if (message != null) {
            Spacer(Modifier.height(12.dp))
            Text(message ?: "", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(24.dp))
    }

    val uri = pendingImport
    if (uri != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("불러올까요?") },
            text = { Text("현재 데이터가 백업 파일의 내용으로 모두 바뀌어요.") },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("취소") } },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val text = withContext(Dispatchers.IO) {
                            try {
                                ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
                            } catch (e: Exception) {
                                null
                            }
                        }
                        message = if (text != null && vm.importJson(text)) "불러오기를 마쳤어요" else "올바른 백업 파일이 아니에요"
                    }
                }) { Text("불러오기") }
            }
        )
    }
}
