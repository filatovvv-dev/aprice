package ru.aprice.android.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Экран результатов: пять статистик цен, график и список объявлений.
 *
 * Скелет: содержимое появится в отдельной задаче.
 *
 * @param onBack кнопка «назад».
 */
@Composable
fun ResultsScreen(onBack: () -> Unit) {
    ScreenScaffold(title = "Результаты", onBack = onBack) { padding ->
        ScreenBody(padding) {
            Text("TODO: статистика, график, список объявлений")
        }
    }
}
