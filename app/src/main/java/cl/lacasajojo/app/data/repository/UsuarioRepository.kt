package cl.lacasajojo.app.data.repository

import cl.lacasajojo.app.data.dao.UsuarioDao
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.remote.ApiResultado
import cl.lacasajojo.app.data.remote.CasaJoJoApi
import cl.lacasajojo.app.data.remote.aEntidad
import cl.lacasajojo.app.data.remote.dto.CambiarRolRequest
import cl.lacasajojo.app.data.remote.llamarApi
import cl.lacasajojo.app.data.remote.mensajeError

/** Resultado de una operación de administración de usuarios: null = éxito; si no, el mensaje de error. */
typealias ErrorUsuarios = String?

/**
 * Administración de usuarios (solo ADMINISTRADOR) contra ms-usuarios. Así el administrador asigna los
 * roles de personal (COCINERO, CAJERO): en el registro público todas las cuentas nacen como CLIENTE.
 */
class UsuarioRepository(
    private val dao: UsuarioDao,
    private val api: CasaJoJoApi
) {

    /** Lista de usuarios del servidor, o el mensaje de error. */
    suspend fun obtenerUsuarios(): Pair<List<UsuarioEntity>, ErrorUsuarios> =
        when (val r = llamarApi { api.listarUsuarios() }) {
            is ApiResultado.Exito -> r.datos.map { it.aEntidad() } to null
            else -> emptyList<UsuarioEntity>() to r.mensajeError()
        }

    suspend fun cambiarRol(id: Long, nuevoRol: Rol): ErrorUsuarios {
        val r = llamarApi { api.cambiarRol(id, CambiarRolRequest(nuevoRol.name)) }
        if (r is ApiResultado.Exito) dao.actualizarRol(id, nuevoRol)
        return r.mensajeError()
    }

    suspend fun eliminarPorId(id: Long): ErrorUsuarios {
        val r = llamarApi { api.eliminarUsuario(id) }
        if (r is ApiResultado.Exito) dao.eliminarPorId(id)
        return r.mensajeError()
    }
}
