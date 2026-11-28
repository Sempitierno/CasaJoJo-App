package cl.lacasajojo.app.data.remote.dto

/** Pedido con sus líneas, tal como lo devuelve ms-pedidos. Equivale a PedidoConDetalle de Room. */
data class PedidoDto(
    val id: String,
    val clienteId: Long,
    val clienteNombre: String,
    val clienteCorreo: String,
    val creadoEn: Long,
    val horaRetiro: Long,
    val especificaciones: String?,
    val total: Int,
    val estado: String,
    val estadoNotificado: String,
    val actualizadoEn: Long,
    val fotoPedido: String?,
    val detalles: List<DetallePedidoDto>?
)

data class DetallePedidoDto(
    val id: Long,
    val pedidoId: String,
    val categoria: String,
    val productoId: Long?,
    val nombreProducto: String,
    val precioUnitario: Int
)

/**
 * Cuerpo de POST /api/pedidos. No lleva clienteId: el backend lo saca del token, así un cliente
 * no puede crear pedidos a nombre de otro.
 * seleccion: categoría -> id del producto, por ejemplo {"PLATO_FONDO": 1, "BEBIDA": 11}.
 */
data class CrearPedidoRequest(
    val id: String,
    val seleccion: Map<String, Long>,
    val especificaciones: String,
    val horaRetiro: Long
)

/** Cuerpo de PATCH /api/pedidos/{id}/estado y /notificado: {"estado": "EN_PREPARACION"} */
data class EstadoRequest(
    val estado: String
)
