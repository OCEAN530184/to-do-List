package com.example.todo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Category
import com.example.todo.data.Settings
import com.example.todo.domain.Data
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PALETTE = listOf(
    0xFFA9C1E6L, 0xFFF2BCBCL, 0xFFB2DCBFL, 0xFFF3DC9BL, 0xFFD7C4ECL,
    0xFFF5C9A0L, 0xFF9FD3D6L, 0xFFC9D6A3L, 0xFFE8B4D0L, 0xFFB8B8C8L
)

@Composable
fun SettingsScreen(vm: TodoViewModel, data: Data, settings: Settings, onNotif: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableStateOf(PALETTE[0]) }
    var colorFor by remember { mutableStateOf<Category?>(null) }
    var pickNew by remember { mutableStateOf(false) }
    var pickTheme by remember { mutableStateOf(false) }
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

        SectionLabel("색상 테마")
        ChipRow {
            listOf("BLUE" to "화이트·블루", "BLACK" to "화이트·블랙", "YELLOW" to "화이트·노랑").forEach { (v, l) ->
                AppChip(l, settings.theme == v) { vm.updateSettings { s -> s.copy(theme = v) } }
            }
            AppChip("기타 색상 (RGB)", settings.theme == "CUSTOM", dotColor = settings.customColor) { pickTheme = true }
        }

        SectionLabel("카테고리")
        data.cats.forEach { c ->
            CategoryRow(
                cat = c,
                canDelete = data.cats.size > 1,
                onRename = { n -> vm.updateCategory(c.copy(name = n)) },
                onColor = { colorFor = c },
                onDelete = { vm.deleteCategory(c) }
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(newColor)).clickable { pickNew = true })
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it.replace("\n", "") },
                placeholder = { Text("새 카테고리") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = newName.isNotBlank(),
                onClick = { vm.addCategory(newName.trim(), newColor); newName = "" },
                shape = RoundedCornerShape(12.dp)
            ) { Text("추가") }
        }

        SectionLabel("위젯")
        Text(
            "홈 화면을 길게 눌러 위젯 목록에서 '주간 위젯', '단위별 위젯'을 추가하세요.\n" +
                "단위별 위젯은 추가할 때 월/주/일/무기한/우선순위/태그 중 보여줄 것을 고를 수 있어요.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.outline
        )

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

    if (pickTheme) {
        RgbPickerDialog(settings.customColor, onDismiss = { pickTheme = false }) { c ->
            vm.updateSettings { s -> s.copy(theme = "CUSTOM", customColor = c) }
            pickTheme = false
        }
    }
    val target = colorFor
    if (target != null) {
        ColorDialog(target.color, onDismiss = { colorFor = null }) { c ->
            vm.updateCategory(target.copy(color = c))
            colorFor = null
        }
    }
    if (pickNew) {
        ColorDialog(newColor, onDismiss = { pickNew = false }) { c ->
            newColor = c
            pickNew = false
        }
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

@Composable
private fun CategoryRow(cat: Category, canDelete: Boolean, onRename: (String) -> Unit, onColor: () -> Unit, onDelete: () -> Unit) {
    var name by remember(cat.id) { mutableStateOf(cat.name) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(cat.color)).clickable(onClick = onColor))
        OutlinedTextField(
            value = name,
            onValueChange = {
                val v = it.replace("\n", "")
                name = v
                if (v.isNotBlank()) onRename(v)
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDelete, enabled = canDelete) { Text("삭제") }
    }
}

/** 준비된 색 중에서 고르거나, RGB로 직접 고르는 창 */
@Composable
private fun ColorDialog(current: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    var rgb by remember { mutableStateOf(false) }
    if (rgb) {
        RgbPickerDialog(current, onDismiss = onDismiss, onPick = onPick)
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("색상 선택") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PALETTE.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { c ->
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(c)).clickable { onPick(c) })
                            }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
            confirmButton = { TextButton(onClick = { rgb = true }) { Text("RGB로 직접 선택") } }
        )
    }
}
