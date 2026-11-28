package ru.aprice.android.ui

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Экран ввода параметров оценки (марка, модель, годы, коробка, топливо, цена).
 *
 * Скелет: поля ввода появятся в отдельной задаче.
 *
 * @param onStart переход к экрану выполнения задания.
 * @param onOpenSettings переход к настройкам.
 * @param onBack кнопка «назад».
 */
@Composable
fun SpecInputScreen(onStart: () -> Unit, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold(title = "Параметры оценки", onBack = onBack) { padding ->
        ScreenBody(padding) {
            Text("TODO: форма ввода параметров автомобиля")
            Button(onClick = onStart) { Text("Оценить") }
            OutlinedButton(onClick = onOpenSettings) { Text("Настройки") }
        }
    }
}
