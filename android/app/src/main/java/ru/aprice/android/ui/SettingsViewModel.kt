package ru.aprice.android.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.aprice.android.APriceApp
import ru.aprice.android.update.CheckResult
import ru.aprice.android.update.UpdateError
import ru.aprice.android.update.UpdateResult

/** Состояние и действия секции «Справочник» экрана настроек. */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as APriceApp).container
    private val repository = container.catalogRepository
    private val updater = container.manifestUpdater

    private val _state = MutableStateFlow(CatalogUiState())

    /** Текущее состояние секции. */
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.catalogDateStore.date.collect { date -> _state.update { it.copy(catalogDate = date) } }
        }
        refreshLoaded()
    }

    /** «Проверить обновления»: сравнивает дату манифеста с локальной. */
    fun checkForUpdates() {
        if (_state.value.checkStatus == CheckStatus.Checking || _state.value.isDownloading) return
        _state.update { it.copy(checkStatus = CheckStatus.Checking, message = null) }
        viewModelScope.launch {
            val status = when (val result = updater.checkForUpdate()) {
                CheckResult.UpToDate -> CheckStatus.UpToDate
                is CheckResult.Available -> CheckStatus.Available(result.info.date)
                is CheckResult.Failed -> result.error.toCheckStatus()
            }
            _state.update { it.copy(checkStatus = status) }
        }
    }

    /** «Скачать и установить»: загрузка с прогрессом, затем замена файла справочника. */
    fun downloadAndInstall() {
        if (_state.value.isDownloading) return
        _state.update { it.copy(isDownloading = true, progress = 0f, message = null) }
        viewModelScope.launch {
            val result = updater.downloadAndImport { progress -> _state.update { it.copy(progress = progress) } }
            finishInstall(result)
        }
    }

    /** «Указать файл aprice.db вручную»: устанавливает файл, выбранный через системный диалог. */
    fun importFromUri(uri: Uri) {
        if (_state.value.isDownloading) return
        _state.update { it.copy(isDownloading = true, progress = 0f, message = null) }
        viewModelScope.launch {
            val input = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                } catch (e: java.io.IOException) {
                    null
                } catch (e: SecurityException) {
                    null
                }
            }
            if (input == null) {
                finishInstall(UpdateResult.Failure(UpdateError.Storage("не удалось открыть выбранный файл")))
            } else {
                finishInstall(updater.importFromStream(input))
            }
        }
    }

    private fun finishInstall(result: UpdateResult) {
        val message = when (result) {
            is UpdateResult.Success ->
                if (result.date != null) "Справочник установлен (${result.date.toUiString()})" else "Справочник установлен"
            is UpdateResult.Failure -> result.error.toUserText()
        }
        _state.update {
            it.copy(
                isDownloading = false,
                progress = 0f,
                message = message,
                checkStatus = if (result is UpdateResult.Success) CheckStatus.UpToDate else it.checkStatus,
            )
        }
        refreshLoaded()
    }

    private fun refreshLoaded() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repository.isLoaded }
            _state.update { it.copy(isLoaded = loaded) }
        }
    }

    private fun UpdateError.toCheckStatus(): CheckStatus = when (this) {
        is UpdateError.Network -> CheckStatus.NetworkError
        else -> CheckStatus.Failed(toUserText())
    }
}
