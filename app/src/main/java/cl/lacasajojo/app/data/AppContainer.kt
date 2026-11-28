package cl.lacasajojo.app.data

import android.content.Context
import cl.lacasajojo.app.data.database.AppDatabase
import cl.lacasajojo.app.data.remote.CasaJoJoApi
import cl.lacasajojo.app.data.remote.RetrofitClient
import cl.lacasajojo.app.data.remote.externa.ClimaRetrofit
import cl.lacasajojo.app.data.repository.ClimaRepository
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.MenuRepository
import cl.lacasajojo.app.data.repository.PedidoRepository
import cl.lacasajojo.app.data.repository.SesionPreferences
import cl.lacasajojo.app.data.repository.SesionStore
import cl.lacasajojo.app.data.repository.UsuarioRepository
import cl.lacasajojo.app.util.NotificadorAndroid
import cl.lacasajojo.app.util.NotificadorPedidos

/**
 * Contenedor de dependencias manual (sin librerías de inyección, para mantener el código simple).
 * Se crea una sola vez en CasaJoJoApplication y los ViewModels reciben de aquí los repositorios.
 *
 * Cada repositorio recibe dos fuentes de datos: el DAO de Room (caché local) y la API de Retrofit
 * (microservicios). Los ViewModels no saben de dónde vienen los datos: solo hablan con el repositorio.
 */
class AppContainer(contexto: Context) {

    private val contextoApp: Context = contexto.applicationContext

    val database: AppDatabase by lazy { AppDatabase.obtener(contextoApp) }

    val sesion: SesionStore by lazy { SesionPreferences(contextoApp) }

    /** Una sola instancia de Retrofit para toda la app (la API externa del clima usa otra). */
    val api: CasaJoJoApi by lazy { RetrofitClient.crearApi(sesion) }

    val notificador: NotificadorPedidos by lazy { NotificadorAndroid(contextoApp) }

    val authRepository: AuthRepository by lazy {
        AuthRepository(usuarioDao = database.usuarioDao(), sesion = sesion, api = api)
    }

    val menuRepository: MenuRepository by lazy {
        MenuRepository(productoDao = database.productoDao(), api = api)
    }

    val pedidoRepository: PedidoRepository by lazy {
        PedidoRepository(pedidoDao = database.pedidoDao(), api = api)
    }

    val usuarioRepository: UsuarioRepository by lazy {
        UsuarioRepository(dao = database.usuarioDao(), api = api)
    }

    /** API externa (Open-Meteo): instancia de Retrofit separada, sin token. */
    val climaRepository: ClimaRepository by lazy { ClimaRepository(ClimaRetrofit.crearApi()) }
}
