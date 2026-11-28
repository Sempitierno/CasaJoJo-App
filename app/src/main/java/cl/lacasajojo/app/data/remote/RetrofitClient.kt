package cl.lacasajojo.app.data.remote

import cl.lacasajojo.app.BuildConfig
import cl.lacasajojo.app.data.repository.SesionStore
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Construye la instancia de Retrofit para nuestros microservicios.
 *
 * - URL base: BuildConfig.API_BASE_URL (definida en app/build.gradle.kts). En el emulador
 *   10.0.2.2 es el "localhost" del computador, donde corre el gateway en el puerto 8080.
 * - OkHttpClient: el cliente HTTP real. Le agregamos el AuthInterceptor (token) y, solo en debug,
 *   un logger que muestra las peticiones en Logcat (filtrar por "okhttp").
 * - GsonConverterFactory: convierte JSON <-> data classes de Kotlin.
 *
 * Es distinta de la instancia de la API externa (clima): otra URL base y sin token.
 * Se crea UNA sola vez en AppContainer.
 */
object RetrofitClient {

    fun crearApi(sesion: SesionStore, urlBase: String = BuildConfig.API_BASE_URL): CasaJoJoApi {
        val logger = HttpLoggingInterceptor().apply {
            // BASIC: método, URL, código y tiempo. No usar BODY: mostraría contraseñas en Logcat.
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        val cliente = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sesion))
            .addInterceptor(logger)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(urlBase)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CasaJoJoApi::class.java)
    }
}
