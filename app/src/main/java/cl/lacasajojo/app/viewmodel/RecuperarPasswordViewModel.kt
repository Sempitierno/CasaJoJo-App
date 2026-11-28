package cl.lacasajojo.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.RecuperarResultado
import cl.lacasajojo.app.data.repository.RestablecerResultado
import cl.lacasajojo.app.util.ErroresRestablecer
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecuperarPasswordUi(
    val paso: Int = 1, // 1 = solicitar código, 2 = restablecer contraseña
    val correo: String = "",
    val errorCorreo: String? = null,
    val codigoDemo: String? = null,
    val codigo: String = "",
    val nuevaPassword: String = "",
    val confirmacion: String = "",
    val erroresPaso2: ErroresRestablecer = ErroresRestablecer(),
    val errorGeneral: String? = null,
    val cargando: Boolean = false,
    val restablecido: Boolean = false
)

class RecuperarPasswordViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _ui = MutableStateFlow(RecuperarPasswordUi())
    val ui: StateFlow<RecuperarPasswordUi> = _ui.asStateFlow()

    fun onCorreoChange(valor: String) {
        _ui.update { it.copy(correo = valor, errorCorreo = null, errorGeneral = null) }
    }

    fun onCodigoChange(valor: String) {
        _ui.update {
            it.copy(
                codigo = valor.filter { c -> c.isDigit() }.take(Validaciones.LARGO_CODIGO_RECUPERACION),
                erroresPaso2 = it.erroresPaso2.copy(codigo = null),
                errorGeneral = null
            )
        }
    }

    fun onNuevaPasswordChange(valor: String) {
        _ui.update {
            it.copy(
                nuevaPassword = valor,
                erroresPaso2 = it.erroresPaso2.copy(nuevaPassword = null, confirmacion = null),
                errorGeneral = null
            )
        }
    }

    fun onConfirmacionChange(valor: String) {
        _ui.update {
            it.copy(
                confirmacion = valor,
                erroresPaso2 = it.erroresPaso2.copy(confirmacion = null),
                errorGeneral = null
            )
        }
    }

    fun solicitarCodigo() {
        val actual = _ui.value
        if (actual.cargando) return

        val err = Validaciones.validarSolicitarRecuperacion(actual.correo)
        if (err.hayErrores) {
            _ui.update { it.copy(errorCorreo = err.correo) }
            return
        }

        _ui.update { it.copy(cargando = true, errorGeneral = null) }
        viewModelScope.launch {
            when (val res = auth.solicitarRecuperacion(actual.correo)) {
                is RecuperarResultado.Exito -> _ui.update {
                    it.copy(
                        cargando = false,
                        paso = 2,
                        codigoDemo = res.codigoDemo
                    )
                }
                is RecuperarResultado.Fallo -> _ui.update {
                    it.copy(cargando = false, errorGeneral = res.mensaje)
                }
            }
        }
    }

    fun restablecer() {
        val actual = _ui.value
        if (actual.cargando || actual.restablecido) return

        val err = Validaciones.validarRestablecerPassword(
            actual.codigo, actual.nuevaPassword, actual.confirmacion
        )
        if (err.hayErrores) {
            _ui.update { it.copy(erroresPaso2 = err) }
            return
        }

        _ui.update { it.copy(cargando = true, errorGeneral = null) }
        viewModelScope.launch {
            when (val res = auth.restablecerPassword(
                actual.correo, actual.codigo, actual.nuevaPassword, actual.confirmacion
            )) {
                is RestablecerResultado.Exito -> _ui.update {
                    it.copy(cargando = false, restablecido = true)
                }
                is RestablecerResultado.Fallo -> _ui.update {
                    it.copy(cargando = false, erroresPaso2 = res.errores, errorGeneral = res.general)
                }
            }
        }
    }
}