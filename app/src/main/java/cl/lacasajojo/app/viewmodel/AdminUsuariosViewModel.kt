package cl.lacasajojo.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.lacasajojo.app.data.dao.UsuarioDao
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminUsuariosUi(
    val usuarios: List<UsuarioEntity> = emptyList(),
    val usuarioActualId: Long? = null,
    val cargando: Boolean = true
)

class AdminUsuariosViewModel(
    private val usuarioDao: UsuarioDao,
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
            val lista = usuarioDao.obtenerUsuarios()
            _ui.update {
                it.copy(usuarios = lista, usuarioActualId = actualId, cargando = false)
            }
        }
    }

    fun cambiarRol(usuarioId: Long, nuevoRol: Rol) {
        // El administrador no puede quitarse su propio rol (se quedaría sin acceso al panel).
        if (usuarioId == _ui.value.usuarioActualId) return
        viewModelScope.launch {
            if (usuarioDao.actualizarRol(usuarioId, nuevoRol) > 0) {
                _ui.update { it.copy(usuarios = usuarioDao.obtenerUsuarios()) }
            }
        }
    }

    fun eliminarUsuario(usuarioId: Long) {
        if (usuarioId == _ui.value.usuarioActualId) return
        viewModelScope.launch {
            if (usuarioDao.eliminarPorId(usuarioId) > 0) {
                _ui.update { it.copy(usuarios = usuarioDao.obtenerUsuarios()) }
            }
        }
    }
}