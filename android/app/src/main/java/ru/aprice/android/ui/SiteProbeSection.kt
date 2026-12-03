package ru.aprice.android.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import ru.aprice.android.parsers.SiteParser
import ru.aprice.android.parsers.SiteProbe
import ru.aprice.android.parsers.autoru.AutoRuParser
import ru.aprice.android.parsers.drom.DromParser

/** Площадки, доступные в debug-пробе. */
enum class ProbeSite(val label: String, val newParser: () -> SiteParser) {
    DROM("Drom", { DromParser() }),
    AUTO_RU("Auto.ru", { AutoRuParser() }),
}

/** Состояние debug-пробы: идёт ли запрос и текст последнего результата. */
data class SiteProbeUiState(val running: Boolean = false, val text: String? = null)

/** ViewModel временной debug-секции «Проверка сайта». */
class SiteProbeViewModel(application: Application) : AndroidViewModel(application) {
    private val client = (application as APriceApp).container.httpClient.newBuilder()
        .callTimeout(30, TimeUnit.SECONDS).build()
    private val _state = MutableStateFlow(SiteProbeUiState())

    /** Текущее состояние. */
    val state: StateFlow<SiteProbeUiState> = _state.asStateFlow()

    /** Запускает заход на выбранную площадку по введённым параметрам. */
    fun run(site: ProbeSite, brand: String, model: String, yearFrom: String, yearTo: String) {
        if (_state.value.running) return
        if (brand.isBlank() || model.isBlank()) {
            _state.value = SiteProbeUiState(text = "Укажите марку и модель")
            return
        }
        _state.value = SiteProbeUiState(running = true)
        viewModelScope.launch {
            val criteria = SearchCriteria(
                brand = brand,
                model = model,
                yearFrom = yearFrom.trim().toIntOrNull(),
                yearTo = yearTo.trim().toIntOrNull(),
            )
            _state.value = SiteProbeUiState(text = SiteProbe(client, site.newParser()).run(criteria).toText())
        }
    }
}

/**
 * ВРЕМЕННАЯ debug-секция «Проверка сайта» (показывается только в debug-сборках; будет удалена).
 * Выбор сайта (Drom | Auto.ru), общие поля и кнопка «Сходить»: с устройства проверяется, что
 * сайт отдаётся и парсится с мобильного IP.
 */
@Composable
fun SiteProbeSection(viewModel: SiteProbeViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    var site by rememberSaveable { mutableStateOf(ProbeSite.DROM) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var brand by rememberSaveable { mutableStateOf("Ford") }
    var model by rememberSaveable { mutableStateOf("Focus") }
    var yearFrom by rememberSaveable { mutableStateOf("2021") }
    var yearTo by rememberSaveable { mutableStateOf("2023") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Проверка сайта (debug)", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Сайт: ${site.label} ▾")
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            ProbeSite.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = { site = option; menuOpen = false })
            }
        }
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
        Button(
            onClick = { viewModel.run(site, brand, model, yearFrom, yearTo) },
            enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Сходить") }
        if (state.running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        state.text?.let { Text(it) }
    }
}
