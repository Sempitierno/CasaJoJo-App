package cl.lacasajojo.app.data.remote.externa

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Contrato con la API externa Open-Meteo. Es independiente de [cl.lacasajojo.app.data.remote.CasaJoJoApi]
 * (nuestros microservicios): otra URL base, sin token y sin guardar nada en Room.
 *
 * Ejemplo de la petición que se arma:
 * https://api.open-meteo.com/v1/forecast?latitude=-33.0245&longitude=-71.5518
 *     &current=temperature_2m,weather_code,wind_speed_10m,is_day&timezone=America/Santiago
 */
interface OpenMeteoApi {

    @GET("v1/forecast")
    suspend fun climaActual(
        @Query("latitude") latitud: Double,
        @Query("longitude") longitud: Double,
        @Query("current") variables: String = "temperature_2m,weather_code,wind_speed_10m,is_day",
        @Query("timezone") zonaHoraria: String = "America/Santiago"
    ): Response<PronosticoDto>
}
