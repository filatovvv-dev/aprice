package ru.aprice.android.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Экран настроек: лимиты сбора, обновление справочной базы.
 *
 * Скелет: содержимое появится в отдельной задаче.
 *
 * @param onBack кнопка «назад».
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    ScreenScaffold(title = "Настройки", onBack = onBack) { padding ->
        ScreenBody(padding) {
            Text("TODO: настройки приложения")
        }
    }
}
