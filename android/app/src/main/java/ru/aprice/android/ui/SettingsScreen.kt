package ru.aprice.android.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.aprice.android.BuildConfig

/**
 * Экран настроек. Секция «Справочник»: дата установленного каталога, проверка и установка
 * обновления, ручной выбор файла `aprice.db`.
 *
 * @param onBack кнопка «назад».
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    // Системный выбор файла; MIME любой — у .db он зависит от файлового менеджера
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) viewModel.importFromUri(uri)
    }
    ScreenScaffold(title = "Настройки", onBack = onBack) { padding ->
        ScreenBody(padding) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                CatalogSection(
                    state = state,
                    onCheck = viewModel::checkForUpdates,
                    onDownload = viewModel::downloadAndInstall,
                    onPickFile = { pickFile.launch(arrayOf("*/*")) },
                )
                // Временная секция для проверки Drom с устройства; только в debug-сборках
                if (BuildConfig.DEBUG) SiteProbeSection()
            }
        }
    }
}

/** Секция «Справочник» (без привязки к ViewModel — удобно для превью). */
@Composable
fun CatalogSection(
    state: CatalogUiState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onPickFile: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Справочник", style = MaterialTheme.typography.titleLarge)
        Text("Текущий справочник: ${state.currentCatalogText()}")

        val busy = state.isDownloading || state.checkStatus == CheckStatus.Checking
        Button(onClick = onCheck, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Проверить обновления")
        }
        state.checkStatus.toText()?.let { Text(it) }

        Button(onClick = onDownload, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Скачать и установить")
        }
        if (state.isDownloading) {
            if (state.progress > 0f) {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                Text("${(state.progress * 100).toInt()} %")
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        OutlinedButton(onClick = onPickFile, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Указать файл aprice.db вручную")
        }
        state.message?.let { Text(it) }
    }
}
