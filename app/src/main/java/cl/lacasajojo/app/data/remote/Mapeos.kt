package cl.lacasajojo.app.data.remote

import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.entity.DetallePedidoEntity
import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.entity.PedidoConDetalle
import cl.lacasajojo.app.data.entity.PedidoEntity
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.entity.ProductoEntity
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.remote.dto.DetallePedidoDto
import cl.lacasajojo.app.data.remote.dto.PedidoDto
import cl.lacasajojo.app.data.remote.dto.ProductoDto
import cl.lacasajojo.app.data.remote.dto.ProductoRequest
import cl.lacasajojo.app.data.remote.dto.UsuarioDto

/*
 * Conversión entre DTO (JSON del backend) y Entity (tablas de Room).
 * Se separan a propósito: si el backend cambia su JSON, solo se toca este archivo y los DTO,
 * no las pantallas ni la base de datos local.
 */

/** En el caché local ya no se guarda la contraseña: la valida el servidor. */
private const val SIN_CLAVE_LOCAL = ""

/** Convierte un texto en un valor del enum, o null si la app no conoce ese valor. */
inline fun <reified E : Enum<E>> enumONulo(valor: String?): E? =
    enumValues<E>().firstOrNull { it.name == valor }

/** Si el backend envía un rol que la app aún no maneja, se trata como CLIENTE (el más restringido). */
fun rolDesde(valor: String?): Rol = enumONulo<Rol>(valor) ?: Rol.CLIENTE

/** Si el backend envía un estado nuevo que la app aún no conoce (p. ej. ENTREGADO), se muestra como el último conocido. */
fun estadoDesde(valor: String?): EstadoPedido = enumONulo<EstadoPedido>(valor) ?: EstadoPedido.entries.last()

// ---------- Usuarios ----------

fun UsuarioDto.aEntidad(): UsuarioEntity = UsuarioEntity(
    id = id,
    nombreCompleto = nombreCompleto,
    correo = correo,
    rol = rolDesde(rol),
    claveHash = SIN_CLAVE_LOCAL,
    creadoEn = creadoEn ?: 0L,
    fotoPerfil = fotoPerfil
)

fun UsuarioDto.aPerfil(): PerfilUsuario =
    PerfilUsuario(id, nombreCompleto, correo, rolDesde(rol), fotoPerfil)

// ---------- Productos ----------

/** null si la categoría no existe en la app (ese producto simplemente no se muestra). */
fun ProductoDto.aEntidad(): ProductoEntity? {
    val categoriaLocal = enumONulo<CategoriaProducto>(categoria) ?: return null
    return ProductoEntity(
        id = id,
        nombre = nombre,
        categoria = categoriaLocal,
        descripcion = descripcion ?: "",
        precio = precio,
        disponible = disponible,
        publicado = publicado,
        fotoProducto = fotoProducto
    )
}

fun ProductoEntity.aRequest(): ProductoRequest = ProductoRequest(
    nombre = nombre,
    categoria = categoria.name,
    descripcion = descripcion,
    precio = precio,
    disponible = disponible,
    publicado = publicado,
    fotoProducto = fotoProducto
)

// ---------- Pedidos ----------

fun PedidoDto.aEntidad(): PedidoEntity = PedidoEntity(
    id = id,
    clienteId = clienteId,
    clienteNombre = clienteNombre,
    clienteCorreo = clienteCorreo,
    creadoEn = creadoEn,
    horaRetiro = horaRetiro,
    especificaciones = especificaciones ?: "",
    total = total,
    estado = estadoDesde(estado),
    estadoNotificado = estadoDesde(estadoNotificado),
    actualizadoEn = actualizadoEn,
    fotoPedido = fotoPedido
)

fun DetallePedidoDto.aEntidad(): DetallePedidoEntity? {
    val categoriaLocal = enumONulo<CategoriaProducto>(categoria) ?: return null
    return DetallePedidoEntity(
        id = id,
        pedidoId = pedidoId,
        categoria = categoriaLocal,
        productoId = productoId,
        nombreProducto = nombreProducto,
        precioUnitario = precioUnitario
    )
}

fun PedidoDto.aConDetalle(): PedidoConDetalle = PedidoConDetalle(
    pedido = aEntidad(),
    detalles = detalles.orEmpty().mapNotNull { it.aEntidad() }
)
