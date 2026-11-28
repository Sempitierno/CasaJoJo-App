package cl.lacasajojo.app.data.remote.dto

/*
 * DTO (Data Transfer Object): clases que representan EXACTAMENTE el JSON que viaja entre la app y
 * el backend. Gson las convierte desde y hacia JSON usando los nombres de las propiedades, por eso
 * deben llamarse igual que en el backend (ms-usuarios).
 *
 * Los enums (rol) viajan como String y se convierten en Mapeos.kt: así, si el backend envía un
 * valor que la app todavía no conoce, la app no se cae.
 */

/** Cuerpo de POST /api/auth/login */
data class LoginRequest(
    val correo: String,
    val password: String
)

/** Respuesta de POST /api/auth/login. El token se envía después en cada petición. */
data class LoginResponse(
    val token: String,
    val expiraEn: Long,
    val usuario: UsuarioDto
)

/** Cuerpo de POST /api/auth/registro */
data class RegistroRequest(
    val nombreCompleto: String,
    val correo: String,
    val password: String,
    val rol: String?
)

/** Usuario tal como lo devuelve ms-usuarios (nunca trae la contraseña). */
data class UsuarioDto(
    val id: Long,
    val nombreCompleto: String,
    val correo: String,
    val rol: String,
    val fotoPerfil: String?,
    val creadoEn: Long?
)

/** Cuerpo para cambiar una foto (perfil o pedido). null quita la foto. */
data class FotoRequest(
    val foto: String?
)

/** Cuerpo de POST /api/auth/recuperar */
data class RecuperarRequest(
    val correo: String
)

/** Respuesta de POST /api/auth/recuperar. codigoDemo solo viene en modo demostración (sin correo real). */
data class RecuperarResponse(
    val mensaje: String,
    val codigoDemo: String?,
    val expiraEn: Long?
)

/** Cuerpo de POST /api/auth/restablecer */
data class RestablecerRequest(
    val correo: String,
    val codigo: String,
    val nuevaPassword: String
)

/** Cuerpo de PUT /api/usuarios/{id} */
data class ActualizarPerfilRequest(
    val nombreCompleto: String,
    val correo: String
)

/** Cuerpo de PUT /api/usuarios/{id}/password */
data class CambiarPasswordRequest(
    val passwordActual: String,
    val nuevaPassword: String
)

/** Cuerpo de PATCH /api/usuarios/{id}/rol */
data class CambiarRolRequest(
    val rol: String
)
