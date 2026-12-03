package ru.aprice.android.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.aprice.android.APriceApp
import ru.aprice.android.parsers.SearchCriteria
import ru.aprice.android.parsers.drom.DromProbe

/** Состояние debug-пробы Drom: идёт ли запрос и текст последнего результата. */
data class DromProbeUiState(val running: Boolean = false, val text: String? = null)

/** ViewModel временной debug-секции «Проверка Drom». */
class DromProbeViewModel(application: Application) : AndroidViewModel(application) {
    private val probe = DromProbe(
        (application as APriceApp).container.httpClient.newBuilder().callTimeout(30, TimeUnit.SECONDS).build(),
    )
    private val _state = MutableStateFlow(DromProbeUiState())

    /** Текущее состояние. */
    val state: StateFlow<DromProbeUiState> = _state.asStateFlow()

    /** Запускает заход на Drom по введённым параметрам. */
    fun run(brand: String, model: String, yearFrom: String, yearTo: String) {
        if (_state.value.running) return
        if (brand.isBlank() || model.isBlank()) {
            _state.value = DromProbeUiState(text = "Укажите марку и модель")
            return
        }
        _state.value = DromProbeUiState(running = true)
        viewModelScope.launch {
            val criteria = SearchCriteria(
                brand = brand,
                model = model,
                yearFrom = yearFrom.trim().toIntOrNull(),
                yearTo = yearTo.trim().toIntOrNull(),
            )
            _state.value = DromProbeUiState(text = probe.run(criteria).toText())
        }
    }
}

/**
 * ВРЕМЕННАЯ debug-секция «Проверка Drom» (показывается только в debug-сборках; будет удалена).
 * Позволяет с устройства проверить, что Drom отдаёт и парсится с мобильного IP.
 */
@Composable
fun DromProbeSection(viewModel: DromProbeViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    var brand by rememberSaveable { mutableStateOf("Ford") }
    var model by rememberSaveable { mutableStateOf("Focus") }
    var yearFrom by rememberSaveable { mutableStateOf("2021") }
    var yearTo by rememberSaveable { mutableStateOf("2023") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Проверка Drom (debug)", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(brand, { brand = it }, label = { Text("Марка") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(model, { model = it }, label = { Text("Модель") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            yearFrom, { yearFrom = it }, label = { Text("Год от") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            yearTo, { yearTo = it }, label = { Text("Год до") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.run(brand, model, yearFrom, yearTo) }, enabled = !state.running, modifier = Modifier.fillMaxWidth()) {
            Text("Сходить")
        }
        if (state.running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        state.text?.let { Text(it) }
    }
}
