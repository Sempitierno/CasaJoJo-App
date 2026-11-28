package cl.lacasajojo.app.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.ui.components.MensajeError
import cl.lacasajojo.app.ui.components.PantallaBase
import cl.lacasajojo.app.ui.components.PantallaCargando
import cl.lacasajojo.app.ui.components.TarjetaJoJo
import cl.lacasajojo.app.viewmodel.AdminUsuariosViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsuariosScreen(
    viewModel: AdminUsuariosViewModel,
    onVolver: () -> Unit
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var usuarioAEliminar by remember { mutableStateOf<UsuarioEntity?>(null) }

    PantallaBase(titulo = "Gestión de usuarios", onAtras = onVolver) { innerPadding ->
        if (ui.cargando) {
            PantallaCargando(modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ui.error?.let { mensaje ->
                    item(key = "error") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MensajeError(texto = mensaje)
                            TextButton(onClick = {
                                viewModel.descartarError()
                                viewModel.cargar()
                            }) { Text(text = "Reintentar") }
                        }
                    }
                }
                items(ui.usuarios, key = { it.id }) { usuario ->
                    val esPropio = usuario.id == ui.usuarioActualId
                    TarjetaJoJo(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (esPropio) "${usuario.nombreCompleto} (Tú)" else usuario.nombreCompleto,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = usuario.correo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!esPropio) {
                                    IconButton(onClick = { usuarioAEliminar = usuario }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Eliminar usuario",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Rol.entries.forEach { rol ->
                                    FilterChip(
                                        selected = usuario.rol == rol,
                                        onClick = {
                                            if (!esPropio && usuario.rol != rol) {
                                                viewModel.cambiarRol(usuario.id, rol)
                                            }
                                        },
                                        enabled = !esPropio,
                                        label = { Text(text = rol.etiqueta) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    usuarioAEliminar?.let { target ->
        AlertDialog(
            onDismissRequest = { usuarioAEliminar = null },
            title = { Text(text = "Eliminar usuario") },
            text = { Text(text = "¿Seguro que deseas eliminar a ${target.nombreCompleto}?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eliminarUsuario(target.id)
                    usuarioAEliminar = null
                }) {
                    Text(text = "Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { usuarioAEliminar = null }) {
                    Text(text = "Cancelar")
                }
            }
        )
    }
}