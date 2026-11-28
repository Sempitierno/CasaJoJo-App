package cl.lacasajojo.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.CambioPasswordResultado
import cl.lacasajojo.app.data.repository.PerfilResultado
import cl.lacasajojo.app.util.ErroresCambioPassword
import cl.lacasajojo.app.util.ErroresPerfil
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerfilUi(
    val usuario: PerfilUsuario? = null,
    val nombre: String = "",
    val correo: String = "",
    val erroresPerfil: ErroresPerfil = ErroresPerfil(),
    val guardandoPerfil: Boolean = false,

    val passwordActual: String = "",
    val passwordNueva: String = "",
    val confirmacionPassword: String = "",
    val erroresPassword: ErroresCambioPassword = ErroresCambioPassword(),
    val guardandoPassword: Boolean = false,

    val mensajeExito: String? = null,
    val errorGeneral: String? = null
)

class PerfilViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _ui = MutableStateFlow(PerfilUi())
    val ui: StateFlow<PerfilUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val perfil = auth.usuarioActual.firstOrNull()
            if (perfil != null) {
                _ui.update {
                    it.copy(
                        usuario = perfil,
                        nombre = perfil.nombreCompleto,
                        correo = perfil.correo
                    )
                }
            }
        }
    }

    fun onNombreChange(valor: String) {
        _ui.update {
            it.copy(
                nombre = valor,
                erroresPerfil = it.erroresPerfil.copy(nombre = null),
                mensajeExito = null,
                errorGeneral = null
            )
        }
    }

    fun onCorreoChange(valor: String) {
        _ui.update {
            it.copy(
                correo = valor,
                erroresPerfil = it.erroresPerfil.copy(correo = null),
                mensajeExito = null,
                errorGeneral = null
            )
        }
    }

    fun onPasswordActualChange(valor: String) {
        _ui.update {
            it.copy(
                passwordActual = valor,
                erroresPassword = it.erroresPassword.copy(actual = null),
                mensajeExito = null,
                errorGeneral = null
            )
        }
    }

    fun onPasswordNuevaChange(valor: String) {
        _ui.update {
            it.copy(
                passwordNueva = valor,
                erroresPassword = it.erroresPassword.copy(nueva = null, confirmacion = null),
                mensajeExito = null,
                errorGeneral = null
            )
        }
    }

    fun onConfirmacionPasswordChange(valor: String) {
        _ui.update {
            it.copy(
                confirmacionPassword = valor,
                erroresPassword = it.erroresPassword.copy(confirmacion = null),
                mensajeExito = null,
                errorGeneral = null
            )
        }
    }

    fun guardarFoto(nombreArchivo: String) {
        val id = _ui.value.usuario?.id ?: return
        viewModelScope.launch {
            if (auth.cambiarFotoPerfil(id, nombreArchivo)) {
                _ui.update {
                    it.copy(
                        usuario = it.usuario?.copy(fotoPerfil = nombreArchivo),
                        mensajeExito = "Foto de perfil actualizada"
                    )
                }
            }
        }
    }

    fun guardarPerfil() {
        val actual = _ui.value
        val id = actual.usuario?.id ?: return
        if (actual.guardandoPerfil) return

        val err = Validaciones.validarPerfil(actual.nombre, actual.correo)
        if (err.hayErrores) {
            _ui.update { it.copy(erroresPerfil = err) }
            return
        }

        _ui.update { it.copy(guardandoPerfil = true, mensajeExito = null, errorGeneral = null) }
        viewModelScope.launch {
            when (val res = auth.actualizarPerfil(id, actual.nombre, actual.correo)) {
                is PerfilResultado.Exito -> _ui.update {
                    it.copy(
                        guardandoPerfil = false,
                        usuario = res.perfil,
                        nombre = res.perfil.nombreCompleto,
                        correo = res.perfil.correo,
                        mensajeExito = "Datos del perfil actualizados"
                    )
                }
                is PerfilResultado.Fallo -> _ui.update {
                    it.copy(
                        guardandoPerfil = false,
                        erroresPerfil = res.errores,
                        errorGeneral = res.general
                    )
                }
            }
        }
    }

    fun cambiarPassword() {
        val actual = _ui.value
        val usuario = actual.usuario ?: return
        if (actual.guardandoPassword) return

        val err = Validaciones.validarCambioPassword(
            actual.passwordActual, actual.passwordNueva, actual.confirmacionPassword
        )
        if (err.hayErrores) {
            _ui.update { it.copy(erroresPassword = err) }
            return
        }

        _ui.update { it.copy(guardandoPassword = true, mensajeExito = null, errorGeneral = null) }
        viewModelScope.launch {
            when (val res = auth.cambiarPassword(
                usuario.id, usuario.correo, actual.passwordActual, actual.passwordNueva, actual.confirmacionPassword
            )) {
                is CambioPasswordResultado.Exito -> _ui.update {
                    it.copy(
                        guardandoPassword = false,
                        passwordActual = "",
                        passwordNueva = "",
                        confirmacionPassword = "",
                        mensajeExito = "Contraseña actualizada correctamente"
                    )
                }
                is CambioPasswordResultado.Fallo -> _ui.update {
                    it.copy(
                        guardandoPassword = false,
                        erroresPassword = res.errores,
                        errorGeneral = res.general
                    )
                }
            }
        }
    }

    fun avisarError(mensaje: String) {
        _ui.update { it.copy(errorGeneral = mensaje) }
    }
}