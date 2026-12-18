package com.example.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.todo.data.Category
import com.example.todo.data.Settings
import com.example.todo.domain.Data

private fun hexOf(c: Color): String = "#%06X".format(c.toArgb() and 0xFFFFFF)

private fun argbOf(c: Color): Long = c.toArgb().toLong() and 0xFFFFFFFFL

@Composable
private fun ColorRow(label: String, color: Color, isSet: Boolean, onEdit: () -> Unit, onReset: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable(onClick = onEdit)
        )
        Column(Modifier.weight(1f)) {
            Text(label)
            Text(
                hexOf(color) + if (isSet) "" else " · 기본",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline
            )
        }
        if (isSet) TextButton(onClick = onReset) { Text("기본값") }
        AppButton(onClick = onEdit) { Text("변경") }
    }
}

/** 색상 설정: 테마 + 배경색 / 하단 푸터 / 버튼 색상 / 글자 색을 RGB로 직접 지정 */
@Composable
fun ColorSettingsSheet(vm: TodoViewModel, settings: Settings) {
    var editing by remember { mutableStateOf<String?>(null) }
    val c = appColors(settings)
    val noOverride = settings.bgColor == 0L && settings.footerColor == 0L &&
        settings.buttonColor == 0L && settings.textColor == 0L && settings.pointColor == 0L

    Column(Modifier.fillMaxWidth()) {
        Text("색상 설정", style = MaterialTheme.typography.titleLarge)

        SectionLabel("테마 (고르면 아래 색상이 기본값으로 돌아가요)")
        ChipRow {
            listOf("TOMATO" to "토마토 가든", "GARDEN" to "토마토 텃밭", "BLUE" to "화이트·블루", "BLACK" to "화이트·블랙", "YELLOW" to "화이트·노랑").forEach { (v, l) ->
                AppChip(l, settings.theme == v && noOverride) {
                    vm.updateSettings { s ->
                        s.copy(theme = v, bgColor = 0L, footerColor = 0L, buttonColor = 0L, textColor = 0L, pointColor = 0L)
                    }
                }
            }
        }

        SectionLabel("RGB로 직접 정하기")
        ColorRow("배경색", c.bg, settings.bgColor != 0L, { editing = "bg" }) {
            vm.updateSettings { it.copy(bgColor = 0L) }
        }
        ColorRow("하단 푸터", c.footer, settings.footerColor != 0L, { editing = "footer" }) {
            vm.updateSettings { it.copy(footerColor = 0L) }
        }
        ColorRow("버튼 색상", c.accent, settings.buttonColor != 0L, { editing = "button" }) {
            vm.updateSettings { it.copy(buttonColor = 0L) }
        }
        ColorRow("글자 색", c.text, settings.textColor != 0L, { editing = "text" }) {
            vm.updateSettings { it.copy(textColor = 0L) }
        }
        ColorRow("포인트 색 (취소 버튼)", c.point, settings.pointColor != 0L, { editing = "point" }) {
            vm.updateSettings { it.copy(pointColor = 0L) }
        }

        Spacer(Modifier.height(16.dp))
        AppButton(
            onClick = {
                vm.updateSettings { it.copy(bgColor = 0L, footerColor = 0L, buttonColor = 0L, textColor = 0L, pointColor = 0L) }
            }
        ) { Text("모두 기본값으로") }
    }

    val key = editing
    if (key != null) {
        val cur = when (key) {
            "bg" -> c.bg
            "footer" -> c.footer
            "button" -> c.accent
            "point" -> c.point
            else -> c.text
        }
        RgbPickerDialog(argbOf(cur), onDismiss = { editing = null }) { v ->
            vm.updateSettings { s ->
                when (key) {
                    "bg" -> s.copy(bgColor = v)
                    "footer" -> s.copy(footerColor = v)
                    "button" -> s.copy(buttonColor = v)
                    "point" -> s.copy(pointColor = v)
                    else -> s.copy(textColor = v)
                }
            }
            editing = null
        }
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
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "색 바꾸기", onClick = onColor),
            contentAlignment = Alignment.Center
        ) { Tomato(tomatoFor(cat.color), size = 34.dp) }
        AppField(
            value = name,
            onValueChange = {
                val v = it.replace("\n", "")
                name = v
                if (v.isNotBlank()) onRename(v)
            },
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDelete, enabled = canDelete) { Text("삭제", color = if (canDelete) RED else MaterialTheme.colorScheme.outline) }
    }
}

/** 준비된 색 중에서 고르거나, RGB로 직접 고르는 창 */
@Composable
fun CategoryColorDialog(current: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { c ->
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape).clickable { onPick(c) },
                                    contentAlignment = Alignment.Center
                                ) { Tomato(tomatoFor(c), size = 40.dp) }
                            }
                        }
                    }
                }
            },
            dismissButton = { CancelButton("닫기", onClick = onDismiss) },
            confirmButton = { AppButton(onClick = { rgb = true }) { Text("RGB로 직접 선택") } }
        )
    }
}

/** 카테고리 설정: 추가 / 이름 변경 / 색상 / 삭제 */
@Composable
fun CategorySettingsSheet(vm: TodoViewModel, data: Data) {
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableStateOf(PALETTE[0]) }
    var colorFor by remember { mutableStateOf<Category?>(null) }
    var pickNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    Column(Modifier.fillMaxWidth()) {
        Text("카테고리 설정", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        data.cats.forEach { c ->
            CategoryRow(
                cat = c,
                canDelete = data.cats.size > 1,
                onRename = { n -> vm.updateCategory(c.copy(name = n)) },
                onColor = { colorFor = c },
                onDelete = { deleting = c }
            )
        }
        SectionLabel("새 카테고리")
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "색 고르기") { pickNew = true },
                contentAlignment = Alignment.Center
            ) { Tomato(tomatoFor(newColor), size = 34.dp) }
            AppField(
                value = newName,
                onValueChange = { newName = it.replace("\n", "") },
                placeholder = { Text("카테고리 이름") },
                modifier = Modifier.weight(1f)
            )
            AppButton(
                enabled = newName.isNotBlank(),
                onClick = { vm.addCategory(newName.trim(), newColor); newName = "" }
            ) { Text("추가") }
        }
    }

    val del = deleting
    if (del != null) {
        val to = data.cats.firstOrNull { it.id != del.id }?.name ?: ""
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("'${del.name}' 카테고리를 삭제할까요?") },
            text = { Text("안에 있는 할 일은 지워지지 않고 '$to'(으)로 옮겨져요.") },
            dismissButton = { CancelButton(onClick = { deleting = null }) },
            confirmButton = { AppButton(onClick = { deleting = null; vm.deleteCategory(del) }) { Text("삭제") } }
        )
    }

    val target = colorFor
    if (target != null) {
        CategoryColorDialog(target.color, onDismiss = { colorFor = null }) { c ->
            vm.updateCategory(target.copy(color = c))
            colorFor = null
        }
    }
    if (pickNew) {
        CategoryColorDialog(newColor, onDismiss = { pickNew = false }) { c ->
            newColor = c
            pickNew = false
        }
    }
}
