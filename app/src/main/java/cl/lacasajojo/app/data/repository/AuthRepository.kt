package cl.lacasajojo.app.data.repository

import cl.lacasajojo.app.data.dao.UsuarioDao
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.remote.ApiResultado
import cl.lacasajojo.app.data.remote.CasaJoJoApi
import cl.lacasajojo.app.data.remote.MENSAJE_SIN_CONEXION
import cl.lacasajojo.app.data.remote.aEntidad
import cl.lacasajojo.app.data.remote.aPerfil
import cl.lacasajojo.app.data.remote.dto.ActualizarPerfilRequest
import cl.lacasajojo.app.data.remote.dto.CambiarPasswordRequest
import cl.lacasajojo.app.data.remote.dto.FotoRequest
import cl.lacasajojo.app.data.remote.dto.LoginRequest
import cl.lacasajojo.app.data.remote.dto.RecuperarRequest
import cl.lacasajojo.app.data.remote.dto.RegistroRequest
import cl.lacasajojo.app.data.remote.dto.RestablecerRequest
import cl.lacasajojo.app.data.remote.llamarApi
import cl.lacasajojo.app.util.ErroresCambioPassword
import cl.lacasajojo.app.util.ErroresPerfil
import cl.lacasajojo.app.util.ErroresRegistro
import cl.lacasajojo.app.util.ErroresRestablecer
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

sealed interface RecuperarResultado {
    /** [codigoDemo]: el backend lo devuelve solo en modo demostración (no hay envío de correo real). */
    data class Exito(val codigoDemo: String?) : RecuperarResultado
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

/**
 * Registro, inicio de sesión, recuperación de contraseña y "Mi perfil" contra ms-usuarios.
 *
 * - Primero valida en el teléfono (Validaciones): respuesta inmediata y no se gasta una llamada.
 * - Luego llama al backend, que vuelve a validar (nunca se confía solo en el cliente).
 * - Al iniciar sesión guarda el token en [sesion] y una copia del usuario en Room, para que la
 *   interfaz pueda observar el perfil con Flow igual que antes.
 */
class AuthRepository(
    private val usuarioDao: UsuarioDao,
    private val sesion: SesionStore,
    private val api: CasaJoJoApi
) {

    /** Usuario con la sesión iniciada (null si no hay sesión). */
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
        val errores = Validaciones.validarRegistro(nombreCompleto, correo, password, confirmacion, rol)
        if (errores.hayErrores || rol == null) {
            return RegistroResultado.Fallo(errores)
        }
        val cuerpo = RegistroRequest(
            nombreCompleto = nombreCompleto.trim(),
            correo = Validaciones.normalizarCorreo(correo),
            password = password,
            rol = rol.name
        )
        return when (val r = llamarApi { api.registrar(cuerpo) }) {
            is ApiResultado.Exito -> RegistroResultado.Exito(r.datos.aPerfil())
            is ApiResultado.ErrorHttp -> RegistroResultado.Fallo(
                when (r.codigo) {
                    409 -> ErroresRegistro(correo = MENSAJE_CORREO_DUPLICADO)
                    // Sin token de administrador, el backend solo permite crear CLIENTES.
                    401, 403 -> ErroresRegistro(rol = "Solo un administrador puede crear cuentas de personal")
                    400 -> ErroresRegistro(
                        nombre = r.errores["nombreCompleto"],
                        correo = r.errores["correo"],
                        password = r.errores["password"],
                        rol = r.errores["rol"],
                        general = if (r.errores.isEmpty()) r.mensaje else null
                    )
                    else -> ErroresRegistro(general = r.mensaje)
                }
            )
            ApiResultado.SinConexion -> RegistroResultado.Fallo(ErroresRegistro(general = MENSAJE_SIN_CONEXION))
        }
    }

    suspend fun iniciarSesion(correo: String, password: String): LoginResultado {
        val errores = Validaciones.validarLogin(correo, password)
        if (errores.hayErrores) {
            return LoginResultado.Fallo(errores.correo ?: errores.password ?: MENSAJE_CREDENCIALES)
        }
        val cuerpo = LoginRequest(Validaciones.normalizarCorreo(correo), password)
        return when (val r = llamarApi { api.login(cuerpo) }) {
            is ApiResultado.Exito -> {
                val respuesta = r.datos
                // Copia local del perfil (caché) y luego la sesión: la navegación reacciona a la sesión.
                usuarioDao.guardar(respuesta.usuario.aEntidad())
                sesion.iniciar(respuesta.usuario.id, respuesta.token)
                LoginResultado.Exito(respuesta.usuario.aPerfil())
            }
            is ApiResultado.ErrorHttp ->
                LoginResultado.Fallo(if (r.codigo == 401) MENSAJE_CREDENCIALES else r.mensaje)
            ApiResultado.SinConexion -> LoginResultado.Fallo(MENSAJE_SIN_CONEXION)
        }
    }

    /** Guarda la foto de perfil en el servidor y en el caché. Devuelve true si se guardó. */
    suspend fun cambiarFotoPerfil(usuarioId: Long, nombreArchivo: String): Boolean {
        val r = llamarApi { api.cambiarFotoPerfil(usuarioId, FotoRequest(nombreArchivo)) }
        if (r !is ApiResultado.Exito) return false
        usuarioDao.actualizarFotoPerfil(usuarioId, nombreArchivo)
        return true
    }

    /** Recuperar contraseña, paso 1: el backend genera un código de 6 dígitos que vence en 15 minutos. */
    suspend fun solicitarRecuperacion(correo: String): RecuperarResultado {
        val err = Validaciones.validarSolicitarRecuperacion(correo)
        if (err.hayErrores) return RecuperarResultado.Fallo(err.correo!!)
        val cuerpo = RecuperarRequest(Validaciones.normalizarCorreo(correo))
        return when (val r = llamarApi { api.recuperar(cuerpo) }) {
            is ApiResultado.Exito -> RecuperarResultado.Exito(r.datos.codigoDemo)
            is ApiResultado.ErrorHttp -> RecuperarResultado.Fallo(
                if (r.codigo == 404) MENSAJE_SIN_CUENTA else r.errores["correo"] ?: r.mensaje
            )
            ApiResultado.SinConexion -> RecuperarResultado.Fallo(MENSAJE_SIN_CONEXION)
        }
    }

    /** Recuperar contraseña, paso 2: el backend verifica el código y guarda la contraseña nueva. */
    suspend fun restablecerPassword(
        correo: String,
        codigo: String,
        nuevaPassword: String,
        confirmacion: String
    ): RestablecerResultado {
        val err = Validaciones.validarRestablecerPassword(codigo, nuevaPassword, confirmacion)
        if (err.hayErrores) return RestablecerResultado.Fallo(err)
        val cuerpo = RestablecerRequest(Validaciones.normalizarCorreo(correo), codigo.trim(), nuevaPassword)
        return when (val r = llamarApi { api.restablecer(cuerpo) }) {
            is ApiResultado.Exito -> RestablecerResultado.Exito
            is ApiResultado.ErrorHttp -> RestablecerResultado.Fallo(
                ErroresRestablecer(codigo = r.errores["codigo"], nuevaPassword = r.errores["nuevaPassword"]),
                general = if (r.errores.isEmpty()) r.mensaje else null
            )
            ApiResultado.SinConexion -> RestablecerResultado.Fallo(ErroresRestablecer(), MENSAJE_SIN_CONEXION)
        }
    }

    /** Mi perfil: cambia nombre y correo en el servidor y actualiza el caché local. */
    suspend fun actualizarPerfil(usuarioId: Long, nombre: String, correo: String): PerfilResultado {
        val err = Validaciones.validarPerfil(nombre, correo)
        if (err.hayErrores) return PerfilResultado.Fallo(err)
        val cuerpo = ActualizarPerfilRequest(nombre.trim(), Validaciones.normalizarCorreo(correo))
        return when (val r = llamarApi { api.actualizarPerfil(usuarioId, cuerpo) }) {
            is ApiResultado.Exito -> {
                val usuario = r.datos
                usuarioDao.actualizarDatos(usuario.id, usuario.nombreCompleto, usuario.correo)
                PerfilResultado.Exito(usuario.aPerfil())
            }
            is ApiResultado.ErrorHttp -> PerfilResultado.Fallo(
                ErroresPerfil(
                    nombre = r.errores["nombreCompleto"],
                    correo = if (r.codigo == 409) MENSAJE_CORREO_DUPLICADO else r.errores["correo"]
                ),
                general = if (r.errores.isEmpty() && r.codigo != 409) r.mensaje else null
            )
            ApiResultado.SinConexion -> PerfilResultado.Fallo(ErroresPerfil(), MENSAJE_SIN_CONEXION)
        }
    }

    /** Mi perfil: cambia la contraseña. El backend exige la contraseña actual. */
    suspend fun cambiarPassword(
        usuarioId: Long,
        correoActual: String,
        passwordActual: String,
        nuevaPassword: String,
        confirmacion: String
    ): CambioPasswordResultado {
        val err = Validaciones.validarCambioPassword(passwordActual, nuevaPassword, confirmacion)
        if (err.hayErrores) return CambioPasswordResultado.Fallo(err)
        val cuerpo = CambiarPasswordRequest(passwordActual, nuevaPassword)
        return when (val r = llamarApi { api.cambiarPassword(usuarioId, cuerpo) }) {
            is ApiResultado.Exito -> CambioPasswordResultado.Exito
            is ApiResultado.ErrorHttp -> CambioPasswordResultado.Fallo(
                ErroresCambioPassword(actual = r.errores["passwordActual"], nueva = r.errores["nuevaPassword"]),
                general = if (r.errores.isEmpty()) r.mensaje else null
            )
            ApiResultado.SinConexion -> CambioPasswordResultado.Fallo(ErroresCambioPassword(), MENSAJE_SIN_CONEXION)
        }
    }

    fun cerrarSesion() {
        sesion.cerrar()
    }

    companion object {
        const val MENSAJE_CORREO_DUPLICADO = "Ya existe una cuenta registrada con este correo"
        const val MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos"
        const val MENSAJE_SIN_CUENTA = "No existe una cuenta registrada con ese correo"
    }
}
