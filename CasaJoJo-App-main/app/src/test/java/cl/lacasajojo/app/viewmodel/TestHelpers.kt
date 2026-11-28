package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.entity.PedidoConDetalle
import cl.lacasajojo.app.data.entity.PedidoEntity
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.entity.ProductoEntity
import cl.lacasajojo.app.data.entity.Rol
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Los StateFlow creados con stateIn(WhileSubscribed) solo "trabajan" si alguien los observa.
 * En la app lo hace la pantalla; en los tests lo hacemos nosotros con este colector de fondo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.recolectar(flow: StateFlow<*>) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { } }
}

/** Datos de ejemplo reutilizables por todos los tests. */
object Datos {
    val cliente = PerfilUsuario(1L, "Ana Pérez", "ana@correo.cl", Rol.CLIENTE)
    val admin = PerfilUsuario(2L, "Admin JoJo", "admin@correo.cl", Rol.ADMINISTRADOR)

    fun producto(
        id: Long = 1L,
        nombre: String = "Pastel de choclo",
        categoria: CategoriaProducto = CategoriaProducto.PLATO_FONDO,
        precio: Int = 5000,
        disponible: Boolean = true,
        publicado: Boolean = true
    ) = ProductoEntity(
        id = id, nombre = nombre, categoria = categoria, descripcion = "",
        precio = precio, disponible = disponible, publicado = publicado
    )

    fun pedido(
        id: String = "abcdefgh-1",
        estado: EstadoPedido = EstadoPedido.RECIBIDO,
        horaRetiro: Long = 1_000L,
        creadoEn: Long = 1_000L
    ) = PedidoEntity(
        id = id, clienteId = 1L, clienteNombre = "Ana Pérez", clienteCorreo = "ana@correo.cl",
        creadoEn = creadoEn, horaRetiro = horaRetiro, especificaciones = "", total = 5000,
        estado = estado, estadoNotificado = estado, actualizadoEn = creadoEn
    )

    fun conDetalle(p: PedidoEntity = pedido()) = PedidoConDetalle(p, emptyList())
}
