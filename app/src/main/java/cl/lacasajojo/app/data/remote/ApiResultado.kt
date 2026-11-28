package cl.lacasajojo.app.data.remote

import cl.lacasajojo.app.data.remote.dto.ApiErrorDto
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

/**
 * Resultado de una llamada al backend. En vez de lanzar excepciones hacia arriba, cada llamada
 * termina en uno de estos tres casos y el repositorio decide qué mostrar.
 */
sealed interface ApiResultado<out T> {
    /** 2xx: la operación funcionó. [datos] es el cuerpo de la respuesta (null en un 204). */
    data class Exito<T>(val datos: T) : ApiResultado<T>

    /** El servidor respondió con error (400, 401, 403, 404, 409, 503...). */
    data class ErrorHttp(
        val codigo: Int,
        val mensaje: String,
        val errores: Map<String, String> = emptyMap()
    ) : ApiResultado<Nothing>

    /** No se pudo llegar al servidor (sin internet, backend apagado, timeout). */
    data object SinConexion : ApiResultado<Nothing>
}

const val MENSAJE_SIN_CONEXION = "No hay conexión con el servidor. Revisa tu internet e intenta nuevamente."

private val gson = Gson()

/**
 * Ejecuta una llamada de Retrofit y la convierte en [ApiResultado] manejando las excepciones:
 * - IOException (sin red, timeout, servidor apagado) -> SinConexion
 * - Respuesta 4xx/5xx -> ErrorHttp con el "mensaje" y los "errores" que envía el backend
 * - CancellationException se vuelve a lanzar: es la forma normal de cancelar una corrutina.
 *
 * Uso: val r = llamarApi { api.login(LoginRequest(correo, clave)) }
 */
suspend fun <T> llamarApi(llamada: suspend () -> Response<T>): ApiResultado<T> {
    return try {
        val respuesta = llamada()
        if (respuesta.isSuccessful) {
            @Suppress("UNCHECKED_CAST")
            ApiResultado.Exito(respuesta.body() as T)
        } else {
            val error = leerError(respuesta.errorBody()?.string())
            ApiResultado.ErrorHttp(
                codigo = respuesta.code(),
                mensaje = error?.mensaje ?: mensajePorCodigo(respuesta.code()),
                errores = error?.errores ?: emptyMap()
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        ApiResultado.SinConexion
    } catch (e: Exception) {
        ApiResultado.ErrorHttp(-1, "Respuesta inesperada del servidor. Intenta nuevamente.")
    }
}

private fun leerError(json: String?): ApiErrorDto? =
    if (json.isNullOrBlank()) null
    else try {
        gson.fromJson(json, ApiErrorDto::class.java)
    } catch (e: Exception) {
        null
    }

private fun mensajePorCodigo(codigo: Int): String = when (codigo) {
    401 -> "Tu sesión venció. Inicia sesión nuevamente."
    403 -> "No tienes permisos para realizar esta acción."
    404 -> "No se encontró lo que buscabas."
    in 500..599 -> "El servidor tuvo un problema. Intenta en unos segundos."
    else -> "No se pudo completar la operación."
}

/** Texto para mostrar al usuario a partir de cualquier resultado con error. */
fun ApiResultado<*>.mensajeError(): String? = when (this) {
    is ApiResultado.Exito -> null
    is ApiResultado.ErrorHttp -> mensaje
    ApiResultado.SinConexion -> MENSAJE_SIN_CONEXION
}
