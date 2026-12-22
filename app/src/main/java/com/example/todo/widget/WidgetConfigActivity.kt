package com.example.todo.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import com.example.todo.data.SettingsStore
import com.example.todo.data.TodoDatabase
import com.example.todo.ui.AppChip
import com.example.todo.ui.ChipRow
import com.example.todo.ui.TodoTheme
import kotlinx.coroutines.launch

/** 단위별 위젯을 홈 화면에 추가할 때 뜨는 설정 화면 */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wid = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val settings0 = SettingsStore(this).load()
        val dao = TodoDatabase.get(this).dao()
        setContent {
            TodoTheme(settings0) {
                val cats by dao.observeCategories().collectAsState(initial = emptyList())
                var kind by remember { mutableStateOf(WidgetPrefs.getString(this@WidgetConfigActivity, "kind_$wid", "DAY")) }
                var tag by remember { mutableStateOf(WidgetPrefs.getLong(this@WidgetConfigActivity, "tag_$wid", 0L)) }
                val scope = rememberCoroutineScope()
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Text("단위별 위젯 설정", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(16.dp))
                    Text("보여줄 단위", style = MaterialTheme.typography.labelLarge)
                    ChipRow {
                        listOf("MONTH" to "월", "WEEK" to "주", "DAY" to "일", "NONE" to "무기한", "PRIO" to "우선순위", "TAG" to "카테고리")
                            .forEach { (v, l) -> AppChip(l, kind == v) { kind = v } }
                    }
                    if (kind == "TAG") {
                        Spacer(Modifier.height(12.dp))
                        Text("표시할 카테고리", style = MaterialTheme.typography.labelLarge)
                        ChipRow {
                            cats.forEach { c ->
                                AppChip(c.name, (if (tag == 0L) cats.firstOrNull()?.id else tag) == c.id, dotColor = c.color) { tag = c.id }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            WidgetPrefs.setString(this@WidgetConfigActivity, "kind_$wid", kind)
                            val t = if (tag == 0L) (cats.firstOrNull()?.id ?: 1L) else tag
                            WidgetPrefs.setLong(this@WidgetConfigActivity, "tag_$wid", t)
                            scope.launch {
                                UnitWidget().updateAll(this@WidgetConfigActivity)
                                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
                                finish()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) { Text("완료") }
                }
            }
        }
    }
}
