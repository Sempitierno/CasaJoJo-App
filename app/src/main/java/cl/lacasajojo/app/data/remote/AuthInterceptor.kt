package cl.lacasajojo.app.data.remote

import cl.lacasajojo.app.data.repository.SesionStore
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor de OkHttp: se ejecuta en TODAS las peticiones antes de salir al servidor.
 *
 * 1. Si hay sesión, agrega el header "Authorization: Bearer <token>". Así no hay que pasar el
 *    token a mano en cada función de CasaJoJoApi.
 * 2. Si el servidor responde 401 a una petición que llevaba token, significa que el token venció
 *    o es inválido: se cierra la sesión y la app vuelve sola a la pantalla de login (porque la
 *    navegación observa la sesión).
 */
class AuthInterceptor(private val sesion: SesionStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sesion.token
        val peticion = if (token != null) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }

        val respuesta = chain.proceed(peticion)
        if (respuesta.code == 401 && token != null) {
            sesion.cerrar()
        }
        return respuesta
    }
}
