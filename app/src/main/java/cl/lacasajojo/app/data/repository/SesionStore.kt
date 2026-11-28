package cl.lacasajojo.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Guarda quién tiene la sesión iniciada: el id del usuario y el token JWT que entregó el backend.
 * NUNCA se guarda la contraseña.
 *
 * [token] e [iniciar] con token tienen implementación por defecto para no romper los fakes y
 * mocks que ya usan los tests.
 */
interface SesionStore {
    val usuarioId: StateFlow<Long?>

    /** Token JWT para el header Authorization (null si no hay sesión). */
    val token: String? get() = null

    fun iniciar(id: Long)

    fun iniciar(id: Long, token: String) = iniciar(id)

    fun cerrar()
}

/**
 * Implementación con SharedPreferences privadas de la app. La sesión se mantiene al cerrar y abrir
 * la aplicación hasta que el usuario cierra sesión o el token vence (el servidor responde 401).
 */
class SesionPreferences(
    contexto: Context,
    nombreArchivo: String = NOMBRE_POR_DEFECTO
) : SesionStore {

    private val preferencias: SharedPreferences =
        contexto.applicationContext.getSharedPreferences(nombreArchivo, Context.MODE_PRIVATE)

    private val estado = MutableStateFlow(leerGuardado())

    override val usuarioId: StateFlow<Long?> = estado.asStateFlow()

    override val token: String?
        get() = preferencias.getString(CLAVE_TOKEN, null)

    /** Una sesión antigua sin token (de antes del backend) no sirve: se pide iniciar sesión de nuevo. */
    private fun leerGuardado(): Long? {
        val valor = preferencias.getLong(CLAVE_USUARIO_ID, SIN_SESION)
        val hayToken = preferencias.getString(CLAVE_TOKEN, null) != null
        return if (valor == SIN_SESION || !hayToken) null else valor
    }

    override fun iniciar(id: Long) {
        preferencias.edit().putLong(CLAVE_USUARIO_ID, id).apply()
        estado.value = id
    }

    override fun iniciar(id: Long, token: String) {
        // commit() (síncrono) para que el token ya esté guardado cuando salga la siguiente petición.
        preferencias.edit()
            .putLong(CLAVE_USUARIO_ID, id)
            .putString(CLAVE_TOKEN, token)
            .commit()
        estado.value = id
    }

    override fun cerrar() {
        preferencias.edit().remove(CLAVE_USUARIO_ID).remove(CLAVE_TOKEN).apply()
        estado.value = null
    }

    companion object {
        const val NOMBRE_POR_DEFECTO = "sesion_casajojo"
        private const val CLAVE_USUARIO_ID = "usuario_id"
        private const val CLAVE_TOKEN = "token"
        private const val SIN_SESION = -1L
    }
}
