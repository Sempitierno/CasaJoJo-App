package cl.lacasajojo.app.data.remote.externa

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Instancia de Retrofit SOLO para la API externa del clima. Se separa de RetrofitClient a propósito:
 * no lleva el AuthInterceptor (nunca enviamos nuestro token a un tercero) y usa HTTPS.
 */
object ClimaRetrofit {

    const val URL_BASE = "https://api.open-meteo.com/"

    fun crearApi(urlBase: String = URL_BASE): OpenMeteoApi {
        val cliente = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(urlBase)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenMeteoApi::class.java)
    }
}
