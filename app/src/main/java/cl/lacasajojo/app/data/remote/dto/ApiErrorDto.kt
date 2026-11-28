package cl.lacasajojo.app.data.remote.dto

/**
 * Formato de error que devuelven TODOS los microservicios:
 * {"status":400,"mensaje":"...","errores":{"correo":"Ingresa un correo válido"},"timestamp":...}
 * "errores" trae un mensaje por campo para mostrarlo bajo cada input del formulario.
 */
data class ApiErrorDto(
    val status: Int?,
    val mensaje: String?,
    val errores: Map<String, String>?
)
