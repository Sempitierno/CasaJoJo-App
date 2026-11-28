package cl.lacasajojo.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.lacasajojo.app.data.repository.Clima
import cl.lacasajojo.app.data.repository.ClimaRepository
import cl.lacasajojo.app.data.repository.ClimaResultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estado de la tarjeta del clima (API externa). */
sealed interface ClimaUiState {
    data object Cargando : ClimaUiState
    data class Exito(val clima: Clima) : ClimaUiState
    data class Error(val mensaje: String) : ClimaUiState
}

/** Pide el clima a la API externa al abrir el panel del cliente; si falla, se puede reintentar. */
class ClimaViewModel(private val repositorio: ClimaRepository) : ViewModel() {

    private val _ui = MutableStateFlow<ClimaUiState>(ClimaUiState.Cargando)
    val ui: StateFlow<ClimaUiState> = _ui.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _ui.value = ClimaUiState.Cargando
        viewModelScope.launch {
            _ui.value = when (val r = repositorio.climaDelLocal()) {
                is ClimaResultado.Exito -> ClimaUiState.Exito(r.clima)
                is ClimaResultado.Fallo -> ClimaUiState.Error(r.mensaje)
            }
        }
    }
}
