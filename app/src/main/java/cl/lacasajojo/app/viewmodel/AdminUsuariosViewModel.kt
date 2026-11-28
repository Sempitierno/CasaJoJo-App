package cl.lacasajojo.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminUsuariosUi(
    val usuarios: List<UsuarioEntity> = emptyList(),
    val usuarioActualId: Long? = null,
    val cargando: Boolean = true,
    /** Error del servidor (sin conexión, sin permisos, "debe quedar al menos un administrador"...). */
    val error: String? = null
)

class AdminUsuariosViewModel(
    private val usuarios: UsuarioRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(AdminUsuariosUi())
    val ui: StateFlow<AdminUsuariosUi> = _ui.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        viewModelScope.launch {
            _ui.update { it.copy(cargando = true) }
            val actualId = auth.usuarioActual.firstOrNull()?.id
            val (lista, error) = usuarios.obtenerUsuarios()
            _ui.update {
                it.copy(usuarios = lista, usuarioActualId = actualId, cargando = false, error = error)
            }
        }
    }

    fun cambiarRol(usuarioId: Long, nuevoRol: Rol) {
        // El administrador no puede quitarse su propio rol (se quedaría sin acceso al panel).
        if (usuarioId == _ui.value.usuarioActualId) return
        viewModelScope.launch { recargarTras(usuarios.cambiarRol(usuarioId, nuevoRol)) }
    }

    fun eliminarUsuario(usuarioId: Long) {
        if (usuarioId == _ui.value.usuarioActualId) return
        viewModelScope.launch { recargarTras(usuarios.eliminarPorId(usuarioId)) }
    }

    fun descartarError() {
        _ui.update { it.copy(error = null) }
    }

    /** Si la operación funcionó vuelve a pedir la lista; si no, muestra el error. */
    private suspend fun recargarTras(error: String?) {
        if (error != null) {
            _ui.update { it.copy(error = error) }
            return
        }
        val (lista, errorLista) = usuarios.obtenerUsuarios()
        _ui.update { it.copy(usuarios = if (errorLista == null) lista else it.usuarios, error = errorLista) }
    }
}
