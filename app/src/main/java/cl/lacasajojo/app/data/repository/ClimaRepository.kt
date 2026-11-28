package cl.lacasajojo.app.data.repository

import cl.lacasajojo.app.data.remote.ApiResultado
import cl.lacasajojo.app.data.remote.externa.ClimaActualDto
import cl.lacasajojo.app.data.remote.externa.OpenMeteoApi
import cl.lacasajojo.app.data.remote.llamarApi
import cl.lacasajojo.app.data.remote.mensajeError
import cl.lacasajojo.app.util.Ubicacion
import kotlin.math.roundToInt

/** Clima listo para mostrar en la interfaz (ya traducido desde el DTO de Open-Meteo). */
data class Clima(
    val temperatura: Int,
    val viento: Int,
    val descripcion: String,
    val emoji: String,
    val sugerencia: String
)

sealed interface ClimaResultado {
    data class Exito(val clima: Clima) : ClimaResultado
    data class Fallo(val mensaje: String) : ClimaResultado
}

/**
 * Consume la API externa Open-Meteo para mostrar el clima en Viña del Mar (donde está el local).
 * No guarda nada en Room ni toca los microservicios: es información de apoyo para el cliente.
 */
class ClimaRepository(private val api: OpenMeteoApi) {

    suspend fun climaDelLocal(): ClimaResultado {
        val r = llamarApi { api.climaActual(Ubicacion.LATITUD, Ubicacion.LONGITUD) }
        if (r !is ApiResultado.Exito) {
            return ClimaResultado.Fallo(r.mensajeError() ?: MENSAJE_SIN_CLIMA)
        }
        val actual = r.datos?.current
        val clima = actual?.let { aClima(it) } ?: return ClimaResultado.Fallo(MENSAJE_SIN_CLIMA)
        return ClimaResultado.Exito(clima)
    }

    companion object {
        const val MENSAJE_SIN_CLIMA = "No se pudo obtener el clima en este momento."

        /** Convierte el DTO en [Clima]. Devuelve null si faltan la temperatura o el código. */
        fun aClima(dto: ClimaActualDto): Clima? {
            val temperatura = dto.temperatura ?: return null
            val codigo = dto.codigo ?: return null
            val (descripcion, emoji) = describir(codigo, dto.esDeDia != 0)
            return Clima(
                temperatura = temperatura.roundToInt(),
                viento = (dto.viento ?: 0.0).roundToInt(),
                descripcion = descripcion,
                emoji = emoji,
                sugerencia = sugerir(temperatura, codigo)
            )
        }

        /** Códigos meteorológicos WMO que usa Open-Meteo -> texto y emoji. */
        fun describir(codigo: Int, deDia: Boolean = true): Pair<String, String> = when (codigo) {
            0 -> "Despejado" to if (deDia) "☀️" else "🌙"
            1, 2 -> "Parcialmente nublado" to "⛅"
            3 -> "Nublado" to "☁️"
            45, 48 -> "Neblina" to "🌫️"
            in 51..57 -> "Llovizna" to "🌦️"
            in 61..67, in 80..82 -> "Lluvia" to "🌧️"
            in 71..77, 85, 86 -> "Nieve" to "❄️"
            in 95..99 -> "Tormenta" to "⛈️"
            else -> "Variable" to "🌡️"
        }

        /** Recomendación del menú según el clima (regla de negocio simple del local). */
        fun sugerir(temperatura: Double, codigo: Int): String = when {
            codigo in 51..67 || codigo in 80..82 || codigo >= 95 ->
                "Día de lluvia: pide con tiempo y retira tu almuerzo calentito."
            temperatura >= 25 -> "Hace calor: acompaña tu almuerzo con una bebida fría y una ensalada."
            temperatura <= 12 -> "Hace frío: un plato de fondo caliente es la mejor opción."
            else -> "Buen día para retirar tu almuerzo en el local."
        }
    }
}
