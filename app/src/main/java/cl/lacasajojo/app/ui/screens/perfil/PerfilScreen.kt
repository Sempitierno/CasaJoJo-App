package cl.lacasajojo.app.ui.screens.perfil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.lacasajojo.app.ui.components.AvatarPerfil
import cl.lacasajojo.app.ui.components.BotonPrincipal
import cl.lacasajojo.app.ui.components.CampoClave
import cl.lacasajojo.app.ui.components.CampoTexto
import cl.lacasajojo.app.ui.components.MensajeError
import cl.lacasajojo.app.ui.components.PantallaBase
import cl.lacasajojo.app.ui.components.TarjetaJoJo
import cl.lacasajojo.app.ui.components.rememberSelectorFoto
import cl.lacasajojo.app.viewmodel.PerfilViewModel

@Composable
fun PerfilScreen(
    viewModel: PerfilViewModel,
    onVolver: () -> Unit
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val abrirCamara = rememberSelectorFoto(
        prefijo = "perfil",
        onFotoLista = viewModel::guardarFoto,
        onError = viewModel::avisarError
    )

    PantallaBase(titulo = "Mi perfil", onAtras = onVolver) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ui.mensajeExito?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ui.errorGeneral?.let { MensajeError(texto = it) }

            // Sección 1: Foto y rol
            TarjetaJoJo(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvatarPerfil(
                        nombreArchivo = ui.usuario?.fotoPerfil,
                        nombre = ui.nombre.ifBlank { "Usuario" },
                        tamano = 84.dp
                    )
                    Text(
                        text = "Rol: ${ui.usuario?.rol?.etiqueta ?: ""}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(onClick = abrirCamara) {
                        Text(text = "Cambiar foto de perfil")
                    }
                }
            }

            // Sección 2: Datos personales
            TarjetaJoJo(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = "Datos personales", style = MaterialTheme.typography.titleMedium)
                    CampoTexto(
                        valor = ui.nombre,
                        onValorChange = viewModel::onNombreChange,
                        etiqueta = "Nombre completo",
                        error = ui.erroresPerfil.nombre
                    )
                    CampoTexto(
                        valor = ui.correo,
                        onValorChange = viewModel::onCorreoChange,
                        etiqueta = "Correo electrónico",
                        error = ui.erroresPerfil.correo,
                        teclado = KeyboardType.Email,
                        accionIme = ImeAction.Done
                    )
                    BotonPrincipal(
                        texto = "Guardar cambios",
                        onClick = viewModel::guardarPerfil,
                        cargando = ui.guardandoPerfil
                    )
                }
            }

            // Sección 3: Seguridad
            TarjetaJoJo(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = "Cambiar contraseña", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    CampoClave(
                        valor = ui.passwordActual,
                        onValorChange = viewModel::onPasswordActualChange,
                        etiqueta = "Contraseña actual",
                        error = ui.erroresPassword.actual
                    )
                    CampoClave(
                        valor = ui.passwordNueva,
                        onValorChange = viewModel::onPasswordNuevaChange,
                        etiqueta = "Nueva contraseña (mínimo 6 caracteres)",
                        error = ui.erroresPassword.nueva
                    )
                    CampoClave(
                        valor = ui.confirmacionPassword,
                        onValorChange = viewModel::onConfirmacionPasswordChange,
                        etiqueta = "Confirmar nueva contraseña",
                        error = ui.erroresPassword.confirmacion,
                        accionIme = ImeAction.Done
                    )
                    BotonPrincipal(
                        texto = "Actualizar contraseña",
                        onClick = viewModel::cambiarPassword,
                        cargando = ui.guardandoPassword
                    )
                }
            }
        }
    }
}