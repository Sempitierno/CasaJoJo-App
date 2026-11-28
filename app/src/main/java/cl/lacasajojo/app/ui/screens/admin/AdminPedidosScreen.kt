package cl.lacasajojo.app.ui.screens.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.entity.PedidoConDetalle
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.ui.components.AvatarPerfil
import cl.lacasajojo.app.ui.components.BotonPrincipal
import cl.lacasajojo.app.ui.components.EstadoVacio
import cl.lacasajojo.app.ui.components.EtiquetaEstado
import cl.lacasajojo.app.ui.components.FotoPedido
import cl.lacasajojo.app.ui.components.LineaResumen
import cl.lacasajojo.app.ui.components.LineaTotal
import cl.lacasajojo.app.ui.components.PantallaBase
import cl.lacasajojo.app.ui.components.PantallaCargando
import cl.lacasajojo.app.ui.components.TarjetaJoJo
import cl.lacasajojo.app.ui.components.colorAcentoEstado
import cl.lacasajojo.app.ui.components.rememberSelectorFoto
import cl.lacasajojo.app.util.Formato
import cl.lacasajojo.app.util.codigo
import cl.lacasajojo.app.util.detalleDe
import cl.lacasajojo.app.viewmodel.AdminPedidosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPedidosScreen(
    viewModel: AdminPedidosViewModel,
    rol: Rol = Rol.ADMINISTRADOR,
    onVolver: () -> Unit,
    onIrAPerfil: (() -> Unit)? = null,
    onCerrarSesion: (() -> Unit)? = null
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pedidoParaFoto by rememberSaveable { mutableStateOf<String?>(null) }
    val abrirCamara = rememberSelectorFoto(
        prefijo = "pedido",
        onFotoLista = { nombre -> pedidoParaFoto?.let { id -> viewModel.guardarFoto(id, nombre) } },
        onError = viewModel::avisar
    )

    // Filtro inicial según rol (Cajero entra directo a Listos para retiro).
    LaunchedEffect(rol) {
        if (rol == Rol.CAJERO) {
            viewModel.filtrar(EstadoPedido.LISTO_RETIRO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.mensajes.collect { mensaje -> snackbarHostState.showSnackbar(mensaje) }
    }

    val tituloPantalla = when (rol) {
        Rol.COCINERO -> "Cocina · Comandas"
        Rol.CAJERO -> "Caja · Retiros"
        else -> "Comandas"
    }

    val estadosVisibles = when (rol) {
        Rol.COCINERO -> listOf(EstadoPedido.RECIBIDO, EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO_RETIRO)
        Rol.CAJERO -> listOf(EstadoPedido.LISTO_RETIRO, EstadoPedido.ENTREGADO)
        else -> EstadoPedido.entries
    }

    val pedidosVisibles = remember(ui.pedidos, rol) {
        when (rol) {
            Rol.COCINERO -> ui.pedidos.filter { it.pedido.estado != EstadoPedido.ENTREGADO }
            Rol.CAJERO -> ui.pedidos.filter {
                it.pedido.estado == EstadoPedido.LISTO_RETIRO || it.pedido.estado == EstadoPedido.ENTREGADO
            }
            else -> ui.pedidos
        }
    }

    PantallaBase(
        titulo = tituloPantalla,
        onAtras = if (rol == Rol.ADMINISTRADOR) onVolver else null,
        snackbarHostState = snackbarHostState
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Barra superior rápida para Cocinero/Cajero (Mi perfil y Cerrar sesión).
            if (rol == Rol.COCINERO || rol == Rol.CAJERO) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    onIrAPerfil?.let {
                        TextButton(onClick = it) { Text(text = "Mi perfil") }
                    }
                    onCerrarSesion?.let {
                        TextButton(onClick = it) { Text(text = "Cerrar sesión") }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (rol != Rol.CAJERO) {
                    FilterChip(
                        selected = ui.filtro == null,
                        onClick = { viewModel.filtrar(null) },
                        label = { Text(text = "Todos (${ui.total})") }
                    )
                }
                estadosVisibles.forEach { estado ->
                    FilterChip(
                        selected = ui.filtro == estado,
                        onClick = { viewModel.filtrar(estado) },
                        label = { Text(text = "${estado.etiqueta} (${ui.conteos[estado] ?: 0})") }
                    )
                }
            }

            when {
                ui.cargando -> PantallaCargando()
                pedidosVisibles.isEmpty() -> EstadoVacio(
                    titulo = "No hay pedidos en esta vista",
                    mensaje = "Los pedidos aparecerán aquí según su estado actual.",
                    icono = Icons.AutoMirrored.Filled.List
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(pedidosVisibles, key = { item -> item.pedido.id }) { item ->
                        TarjetaComanda(
                            item = item,
                            rol = rol,
                            fotoCliente = ui.fotosClientes[item.pedido.clienteId],
                            onCambiarEstado = { nuevo -> viewModel.cambiarEstado(item.pedido, nuevo) },
                            onTomarFoto = {
                                pedidoParaFoto = item.pedido.id
                                abrirCamara()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaComanda(
    item: PedidoConDetalle,
    rol: Rol,
    fotoCliente: String?,
    onCambiarEstado: (EstadoPedido) -> Unit,
    onTomarFoto: () -> Unit
) {
    val pedido = item.pedido
    val acento = colorAcentoEstado(pedido.estado)

    TarjetaJoJo(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(color = acento, size = Size(width = 6.dp.toPx(), height = size.height))
                }
                .padding(start = 22.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Pedido ${pedido.codigo}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Creado ${Formato.fechaHora(pedido.creadoEn)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                EtiquetaEstado(estado = pedido.estado)
            }

            Text(
                text = "Retiro a las ${Formato.hora(pedido.horaRetiro)}",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarPerfil(
                    nombreArchivo = fotoCliente,
                    nombre = pedido.clienteNombre,
                    tamano = 56.dp
                )
                Column {
                    Text(text = pedido.clienteNombre, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = pedido.clienteCorreo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            CategoriaProducto.entries.forEach { categoria ->
                val detalle = item.detalleDe(categoria)
                LineaResumen(
                    categoria = categoria.etiqueta,
                    nombre = detalle?.nombreProducto ?: "—",
                    precio = detalle?.let { Formato.precio(it.precioUnitario) }
                )
            }

            if (pedido.especificaciones.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Especificaciones o restricciones",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = pedido.especificaciones,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            HorizontalDivider()

            LineaTotal(total = Formato.precio(pedido.total))

            FotoPedido(
                nombreArchivo = pedido.fotoPedido,
                contentDescription = "Foto del pedido ${pedido.codigo}",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )

            if (rol != Rol.CAJERO) {
                OutlinedButton(onClick = onTomarFoto, modifier = Modifier.fillMaxWidth()) {
                    Text(text = if (pedido.fotoPedido == null) "Agregar foto del pedido" else "Cambiar foto del pedido")
                }
            }

            AccionesEstado(estado = pedido.estado, rol = rol, onCambiarEstado = onCambiarEstado)
        }
    }
}

/** Botón para avanzar al siguiente estado respetando los permisos del rol. */
@Composable
private fun AccionesEstado(
    estado: EstadoPedido,
    rol: Rol,
    onCambiarEstado: (EstadoPedido) -> Unit
) {
    val siguiente = estado.siguiente()
    val anterior = estado.anterior()

    val puedeAvanzar = when (rol) {
        Rol.COCINERO -> siguiente != null && siguiente != EstadoPedido.ENTREGADO
        Rol.CAJERO -> estado == EstadoPedido.LISTO_RETIRO && siguiente == EstadoPedido.ENTREGADO
        else -> siguiente != null
    }

    val puedeRetroceder = when (rol) {
        Rol.COCINERO -> anterior != null && estado != EstadoPedido.ENTREGADO
        Rol.CAJERO -> false
        else -> anterior != null
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (puedeAvanzar && siguiente != null) {
            BotonPrincipal(
                texto = textoAccion(siguiente),
                onClick = { onCambiarEstado(siguiente) }
            )
        } else if (estado == EstadoPedido.LISTO_RETIRO && rol == Rol.COCINERO) {
            Text(
                text = "Listo para retiro. Pendiente de entrega en caja.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (estado == EstadoPedido.ENTREGADO) {
            Text(
                text = "Pedido entregado al cliente.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (puedeRetroceder && anterior != null) {
            TextButton(onClick = { onCambiarEstado(anterior) }) {
                Text(text = "Volver a «${anterior.etiqueta}»")
            }
        }
    }
}

private fun textoAccion(destino: EstadoPedido): String = when (destino) {
    EstadoPedido.RECIBIDO -> "Marcar como recibido"
    EstadoPedido.EN_PREPARACION -> "Iniciar preparación"
    EstadoPedido.LISTO_RETIRO -> "Marcar listo para retiro"
    EstadoPedido.ENTREGADO -> "Marcar como entregado"
}