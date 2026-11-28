package cl.lacasajojo.app.data.repository

import cl.lacasajojo.app.data.dao.PedidoDao
import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.entity.PedidoConDetalle
import cl.lacasajojo.app.data.entity.PedidoEntity
import cl.lacasajojo.app.data.remote.ApiResultado
import cl.lacasajojo.app.data.remote.CasaJoJoApi
import cl.lacasajojo.app.data.remote.aConDetalle
import cl.lacasajojo.app.data.remote.dto.CrearPedidoRequest
import cl.lacasajojo.app.data.remote.dto.EstadoRequest
import cl.lacasajojo.app.data.remote.dto.FotoRequest
import cl.lacasajojo.app.data.remote.dto.PedidoDto
import cl.lacasajojo.app.data.remote.llamarApi
import cl.lacasajojo.app.data.remote.mensajeError
import cl.lacasajojo.app.util.ErroresPedido
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Pedidos (comandas). Fuente de verdad: ms-pedidos. Room es el caché local.
 *
 * Las listas se refrescan cada [INTERVALO_MS] mientras la pantalla está abierta: así el administrador
 * ve llegar los pedidos nuevos y el cliente ve el cambio de estado (y recibe la notificación).
 */
class PedidoRepository(
    private val pedidoDao: PedidoDao,
    private val api: CasaJoJoApi,
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {

    private val _errorSincronizacion = MutableStateFlow<String?>(null)
    val errorSincronizacion: StateFlow<String?> = _errorSincronizacion.asStateFlow()

    /** Todos los pedidos (personal). */
    fun observarTodos(): Flow<List<PedidoConDetalle>> =
        cacheConRefresco(pedidoDao.observarTodos(), INTERVALO_MS) { refrescar(clienteId = null) }

    /** Foto de perfil de cada cliente que tiene una: id del cliente -> nombre del archivo. */
    fun observarFotosClientes(): Flow<Map<Long, String>> =
        pedidoDao.observarFotosClientes().map { lista -> lista.associate { it.clienteId to it.fotoPerfil } }

    /** Solo los pedidos del cliente indicado. */
    fun observarDeCliente(clienteId: Long): Flow<List<PedidoConDetalle>> =
        cacheConRefresco(pedidoDao.observarDeCliente(clienteId), INTERVALO_MS) { refrescar(clienteId) }

    /** Un pedido, únicamente si pertenece al cliente indicado. */
    fun observarUnoDeCliente(pedidoId: String, clienteId: Long): Flow<PedidoConDetalle?> =
        cacheConRefresco(pedidoDao.observarUnoDeCliente(pedidoId, clienteId), INTERVALO_MS) { refrescar(clienteId) }

    suspend fun obtener(pedidoId: String): PedidoConDetalle? = pedidoDao.obtenerPorId(pedidoId)

    /** Pedidos con cambio de estado sin notificar. Se refresca para detectar cambios hechos en cocina. */
    fun observarPendientesDeNotificar(clienteId: Long): Flow<List<PedidoEntity>> =
        cacheConRefresco(pedidoDao.observarPendientesDeNotificar(clienteId), INTERVALO_MS) { refrescar(clienteId) }

    /**
     * Trae los pedidos del servidor y reemplaza el caché. El servidor filtra según el token:
     * un cliente recibe solo los suyos. [clienteId] indica qué parte del caché se reemplaza.
     */
    suspend fun refrescar(clienteId: Long?): Boolean {
        val r = llamarApi { api.listarPedidos() }
        _errorSincronizacion.value = r.mensajeError()
        if (r !is ApiResultado.Exito) return false
        pedidoDao.reemplazar(r.datos.orEmpty().map { it.aConDetalle() }, clienteId)
        return true
    }

    suspend fun marcarNotificado(pedidoId: String, estado: EstadoPedido) {
        // Primero local (para no repetir la notificación aunque no haya red) y luego el servidor.
        pedidoDao.marcarEstadoNotificado(pedidoId, estado)
        llamarApi { api.marcarNotificado(pedidoId, EstadoRequest(estado.name)) }
    }

    /** Cambia el estado de un pedido (personal). Devuelve true si el servidor lo aceptó. */
    suspend fun cambiarEstado(pedidoId: String, nuevoEstado: EstadoPedido): Boolean =
        guardarRespuesta(llamarApi { api.cambiarEstado(pedidoId, EstadoRequest(nuevoEstado.name)) })

    /** Asocia la foto tomada en cocina a un pedido. Devuelve true si se guardó. */
    suspend fun asignarFoto(pedidoId: String, nombreArchivo: String): Boolean =
        guardarRespuesta(llamarApi { api.asignarFotoPedido(pedidoId, FotoRequest(nombreArchivo)) })

    /**
     * Valida en el teléfono y envía el pedido a ms-pedidos, que vuelve a validar, usa los precios
     * vigentes, rechaza productos agotados y calcula el total. Si el id ya existía (doble toque),
     * el servidor devuelve el mismo pedido sin duplicarlo.
     */
    suspend fun crearPedido(solicitud: SolicitudPedido): PedidoResultado {
        val errores = Validaciones.validarPedido(
            hayPlatoDeFondo = solicitud.seleccion.containsKey(CategoriaProducto.PLATO_FONDO),
            horaRetiroMillis = solicitud.horaRetiroMillis,
            ahoraMillis = reloj(),
            especificaciones = solicitud.especificaciones
        )
        if (errores.hayErrores) {
            return PedidoResultado.Invalido(errores)
        }

        val cuerpo = CrearPedidoRequest(
            id = solicitud.idPedido,
            seleccion = solicitud.seleccion.mapKeys { it.key.name },
            especificaciones = solicitud.especificaciones.trim(),
            horaRetiro = solicitud.horaRetiroMillis
        )
        return when (val r = llamarApi { api.crearPedido(cuerpo) }) {
            is ApiResultado.Exito -> {
                val pedido = r.datos.aConDetalle()
                pedidoDao.guardarConDetalle(pedido.pedido, pedido.detalles)
                PedidoResultado.Exito(pedido.pedido.id, pedido.pedido.total)
            }
            is ApiResultado.ErrorHttp ->
                if (r.codigo == 400 && r.errores.isNotEmpty()) {
                    PedidoResultado.Invalido(
                        ErroresPedido(
                            platoDeFondo = r.errores["platoDeFondo"],
                            horaRetiro = r.errores["horaRetiro"],
                            especificaciones = r.errores["especificaciones"]
                        )
                    )
                } else {
                    // 409: producto agotado o despublicado. El mensaje del servidor dice cuál.
                    PedidoResultado.Rechazado(r.mensaje)
                }
            ApiResultado.SinConexion -> PedidoResultado.Rechazado(r.mensajeError()!!)
        }
    }

    private suspend fun guardarRespuesta(r: ApiResultado<PedidoDto>): Boolean {
        if (r !is ApiResultado.Exito) return false
        val pedido = r.datos.aConDetalle()
        pedidoDao.guardarConDetalle(pedido.pedido, pedido.detalles)
        return true
    }

    companion object {
        const val INTERVALO_MS = 15_000L
    }
}
