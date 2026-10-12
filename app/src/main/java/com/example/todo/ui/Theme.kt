package com.example.todo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun TodoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF7DA3D6),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE9F0FA),
            onPrimaryContainer = Color(0xFF25282C),
            background = Color.White,
            surface = Color.White
        ),
        content = content
    )
}
