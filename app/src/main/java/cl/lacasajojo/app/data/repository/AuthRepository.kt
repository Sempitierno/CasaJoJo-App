package cl.lacasajojo.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import cl.lacasajojo.app.data.dao.UsuarioDao
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.util.ErroresCambioPassword
import cl.lacasajojo.app.util.ErroresPerfil
import cl.lacasajojo.app.util.ErroresRegistro
import cl.lacasajojo.app.util.ErroresRestablecer
import cl.lacasajojo.app.util.PasswordHasher
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

sealed interface RecuperarResultado {
    data class Exito(val codigoDemo: String) : RecuperarResultado
    data class Fallo(val mensaje: String) : RecuperarResultado
}

sealed interface RestablecerResultado {
    data object Exito : RestablecerResultado
    data class Fallo(val errores: ErroresRestablecer, val general: String? = null) : RestablecerResultado
}

sealed interface PerfilResultado {
    data class Exito(val perfil: PerfilUsuario) : PerfilResultado
    data class Fallo(val errores: ErroresPerfil, val general: String? = null) : PerfilResultado
}

sealed interface CambioPasswordResultado {
    data object Exito : CambioPasswordResultado
    data class Fallo(val errores: ErroresCambioPassword, val general: String? = null) : CambioPasswordResultado
}

/** Registro, inicio, recuperación de clave y edición de perfil. */
class AuthRepository(
    private val usuarioDao: UsuarioDao,
    private val sesion: SesionStore,
    private val hasher: PasswordHasher = PasswordHasher(),
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {
    // Almacén temporal en memoria para códigos demo mientras se conecta el backend (Bloque A).
    private val codigosDemo = mutableMapOf<String, String>()

    /** Usuario con la sesión iniciada (null si no hay sesión). Se actualiza solo al iniciar o cerrar sesión. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val usuarioActual: Flow<PerfilUsuario?> = sesion.usuarioId.flatMapLatest { id ->
        if (id == null) flowOf<PerfilUsuario?>(null) else usuarioDao.observarPerfil(id)
    }

    suspend fun registrar(
        nombreCompleto: String,
        correo: String,
        password: String,
        confirmacion: String,
        rol: Rol? = Rol.CLIENTE
    ): RegistroResultado {
        val rolFinal = rol ?: Rol.CLIENTE
        val errores = Validaciones.validarRegistro(nombreCompleto, correo, password, confirmacion, rolFinal)
        if (errores.hayErrores) {
            return RegistroResultado.Fallo(errores)
        }
        val correoNormalizado = Validaciones.normalizarCorreo(correo)
        try {
            if (usuarioDao.buscarPorCorreo(correoNormalizado) != null) {
                return RegistroResultado.Fallo(ErroresRegistro(correo = MENSAJE_CORREO_DUPLICADO))
            }
            val claveHash = withContext(Dispatchers.Default) { hasher.hash(password) }
            val usuario = UsuarioEntity(
                nombreCompleto = nombreCompleto.trim(),
                correo = correoNormalizado,
                rol = rolFinal,
                claveHash = claveHash,
                creadoEn = reloj()
            )
            val id = usuarioDao.insertar(usuario)
            return RegistroResultado.Exito(
                PerfilUsuario(id, usuario.nombreCompleto, usuario.correo, usuario.rol)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteConstraintException) {
            return RegistroResultado.Fallo(ErroresRegistro(correo = MENSAJE_CORREO_DUPLICADO))
        } catch (e: Exception) {
            return RegistroResultado.Fallo(
                ErroresRegistro(general = "No se pudo completar el registro. Intenta nuevamente.")
            )
        }
    }

    suspend fun iniciarSesion(correo: String, password: String): LoginResultado {
        val errores = Validaciones.validarLogin(correo, password)
        if (errores.hayErrores) {
            return LoginResultado.Fallo(errores.correo ?: errores.password ?: MENSAJE_CREDENCIALES)
        }
        try {
            val usuario = usuarioDao.buscarPorCorreo(Validaciones.normalizarCorreo(correo))
            if (usuario == null) {
                return LoginResultado.Fallo(MENSAJE_CREDENCIALES)
            }
            val coincide = withContext(Dispatchers.Default) { hasher.verificar(password, usuario.claveHash) }
            if (!coincide) {
                return LoginResultado.Fallo(MENSAJE_CREDENCIALES)
            }
            sesion.iniciar(usuario.id)
            return LoginResultado.Exito(
                PerfilUsuario(usuario.id, usuario.nombreCompleto, usuario.correo, usuario.rol, usuario.fotoPerfil)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return LoginResultado.Fallo("No se pudo iniciar sesión. Intenta nuevamente.")
        }
    }

    /** Paso 1 de recuperación: valida correo y genera código demo (luego llamará a POST /api/auth/recuperar). */
    suspend fun solicitarRecuperacion(correo: String): RecuperarResultado {
        val err = Validaciones.validarSolicitarRecuperacion(correo)
        if (err.hayErrores) return RecuperarResultado.Fallo(err.correo!!)

        val correoNorm = Validaciones.normalizarCorreo(correo)
        return try {
            val usuario = usuarioDao.buscarPorCorreo(correoNorm)
                ?: return RecuperarResultado.Fallo("No existe una cuenta registrada con ese correo")
            val codigo = "123456"
            codigosDemo[correoNorm] = codigo
            RecuperarResultado.Exito(codigo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RecuperarResultado.Fallo("No se pudo procesar la solicitud. Intenta nuevamente.")
        }
    }

    /** Paso 2 de recuperación: verifica código y guarda nueva clave (luego llamará a POST /api/auth/restablecer). */
    suspend fun restablecerPassword(
        correo: String,
        codigo: String,
        nuevaPassword: String,
        confirmacion: String
    ): RestablecerResultado {
        val err = Validaciones.validarRestablecerPassword(codigo, nuevaPassword, confirmacion)
        if (err.hayErrores) return RestablecerResultado.Fallo(err)

        val correoNorm = Validaciones.normalizarCorreo(correo)
        return try {
            val esperado = codigosDemo[correoNorm]
            if (esperado == null || esperado != codigo.trim()) {
                return RestablecerResultado.Fallo(
                    ErroresRestablecer(codigo = "El código ingresado no es válido o expiró")
                )
            }
            val usuario = usuarioDao.buscarPorCorreo(correoNorm)
                ?: return RestablecerResultado.Fallo(ErroresRestablecer(), "Usuario no encontrado")

            val nuevoHash = withContext(Dispatchers.Default) { hasher.hash(nuevaPassword) }
            usuarioDao.actualizarClave(usuario.id, nuevoHash)
            codigosDemo.remove(correoNorm)
            RestablecerResultado.Exito
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RestablecerResultado.Fallo(ErroresRestablecer(), "No se pudo restablecer la contraseña.")
        }
    }

    /** Edita nombre y correo del perfil (luego llamará a PUT /api/usuarios/{id}). */
    suspend fun actualizarPerfil(usuarioId: Long, nombre: String, correo: String): PerfilResultado {
        val err = Validaciones.validarPerfil(nombre, correo)
        if (err.hayErrores) return PerfilResultado.Fallo(err)

        val correoNorm = Validaciones.normalizarCorreo(correo)
        return try {
            val existente = usuarioDao.buscarPorCorreo(correoNorm)
            if (existente != null && existente.id != usuarioId) {
                return PerfilResultado.Fallo(ErroresPerfil(correo = MENSAJE_CORREO_DUPLICADO))
            }
            usuarioDao.actualizarDatos(usuarioId, nombre.trim(), correoNorm)
            val actualizado = usuarioDao.buscarPorCorreo(correoNorm)!!
            PerfilResultado.Exito(
                PerfilUsuario(
                    actualizado.id,
                    actualizado.nombreCompleto,
                    actualizado.correo,
                    actualizado.rol,
                    actualizado.fotoPerfil
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PerfilResultado.Fallo(ErroresPerfil(), "No se pudieron guardar los cambios.")
        }
    }

    /** Cambia la contraseña del usuario autenticado (luego llamará a PUT /api/usuarios/{id}/password). */
    suspend fun cambiarPassword(
        usuarioId: Long,
        correoActual: String,
        passwordActual: String,
        nuevaPassword: String,
        confirmacion: String
    ): CambioPasswordResultado {
        val err = Validaciones.validarCambioPassword(passwordActual, nuevaPassword, confirmacion)
        if (err.hayErrores) return CambioPasswordResultado.Fallo(err)

        return try {
            val usuario = usuarioDao.buscarPorCorreo(Validaciones.normalizarCorreo(correoActual))
                ?: return CambioPasswordResultado.Fallo(ErroresCambioPassword(), "Sesión no válida")
            val coincide = withContext(Dispatchers.Default) { hasher.verificar(passwordActual, usuario.claveHash) }
            if (!coincide) {
                return CambioPasswordResultado.Fallo(
                    ErroresCambioPassword(actual = "La contraseña actual no es correcta")
                )
            }
            val nuevoHash = withContext(Dispatchers.Default) { hasher.hash(nuevaPassword) }
            usuarioDao.actualizarClave(usuarioId, nuevoHash)
            CambioPasswordResultado.Exito
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CambioPasswordResultado.Fallo(ErroresCambioPassword(), "No se pudo actualizar la contraseña.")
        }
    }

    /** Guarda la foto de perfil del usuario con la sesión iniciada. Devuelve true si se guardó. */
    suspend fun cambiarFotoPerfil(usuarioId: Long, nombreArchivo: String): Boolean {
        return try {
            usuarioDao.actualizarFotoPerfil(usuarioId, nombreArchivo) > 0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    fun cerrarSesion() {
        sesion.cerrar()
    }

    companion object {
        const val MENSAJE_CORREO_DUPLICADO = "Ya existe una cuenta registrada con este correo"
        const val MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos"
    }
}