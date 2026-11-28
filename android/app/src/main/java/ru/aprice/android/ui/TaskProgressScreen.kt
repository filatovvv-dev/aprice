package ru.aprice.android.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Экран выполнения задания: прогресс по площадкам.
 *
 * Скелет: индикаторы и состояние CAPTCHA появятся в отдельной задаче.
 *
 * @param onShowResults переход к результатам.
 * @param onBack кнопка «назад».
 */
@Composable
fun TaskProgressScreen(onShowResults: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold(title = "Выполнение задания", onBack = onBack) { padding ->
        ScreenBody(padding) {
            Text("TODO: прогресс сбора по площадкам")
            Button(onClick = onShowResults) { Text("К результатам") }
        }
    }
}
