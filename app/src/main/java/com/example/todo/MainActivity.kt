package com.example.todo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.todo.ui.TodayScreen
import com.example.todo.ui.TodoTheme
import com.example.todo.ui.TodoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TodoTheme {
                val vm: TodoViewModel = viewModel()
                TodayScreen(vm)
            }
        }
    }
}
