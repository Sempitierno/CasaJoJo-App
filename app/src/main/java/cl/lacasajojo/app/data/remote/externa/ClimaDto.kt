package cl.lacasajojo.app.data.remote.externa

import com.google.gson.annotations.SerializedName

/*
 * DTOs de la API EXTERNA Open-Meteo (https://open-meteo.com). Es pública y no necesita API key.
 * Representan exactamente el JSON que responde GET /v1/forecast?...&current=...
 * @SerializedName conecta el nombre del JSON (snake_case) con la propiedad de Kotlin.
 */

/** Respuesta completa: solo nos interesa el bloque "current" (clima actual). */
data class PronosticoDto(
    val latitude: Double?,
    val longitude: Double?,
    val current: ClimaActualDto?
)

/** Clima actual. weather_code usa los códigos WMO (0 = despejado, 61 = lluvia, etc.). */
data class ClimaActualDto(
    val time: String?,
    @SerializedName("temperature_2m") val temperatura: Double?,
    @SerializedName("weather_code") val codigo: Int?,
    @SerializedName("wind_speed_10m") val viento: Double?,
    @SerializedName("is_day") val esDeDia: Int?
)
