package cl.lacasajojo.app.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.lacasajojo.app.ui.components.BotonPrincipal
import cl.lacasajojo.app.ui.components.CampoClave
import cl.lacasajojo.app.ui.components.CampoTexto
import cl.lacasajojo.app.ui.components.MensajeError
import cl.lacasajojo.app.ui.components.PantallaBase
import cl.lacasajojo.app.viewmodel.RecuperarPasswordViewModel

@Composable
fun RecuperarPasswordScreen(
    viewModel: RecuperarPasswordViewModel,
    onVolver: () -> Unit,
    onRestablecido: () -> Unit
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    PantallaBase(titulo = "Recuperar contraseña", onAtras = onVolver) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (ui.paso == 1) {
                Text(
                    text = "Paso 1 de 2: Solicitar código",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Ingresa el correo asociado a tu cuenta para generar un código de verificación.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CampoTexto(
                    valor = ui.correo,
                    onValorChange = viewModel::onCorreoChange,
                    etiqueta = "Correo electrónico",
                    error = ui.errorCorreo,
                    teclado = KeyboardType.Email,
                    accionIme = ImeAction.Done
                )

                ui.errorGeneral?.let { MensajeError(texto = it) }

                BotonPrincipal(
                    texto = "Enviar código",
                    onClick = viewModel::solicitarCodigo,
                    cargando = ui.cargando
                )
            } else {
                Text(
                    text = "Paso 2 de 2: Nueva contraseña",
                    style = MaterialTheme.typography.titleMedium
                )

                ui.codigoDemo?.let { demo ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.Info, contentDescription = null)
                            Column {
                                Text(
                                    text = "Código de prueba: $demo",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "En producción este código se envía a ${ui.correo}.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                CampoTexto(
                    valor = ui.codigo,
                    onValorChange = viewModel::onCodigoChange,
                    etiqueta = "Código de 6 dígitos",
                    error = ui.erroresPaso2.codigo,
                    teclado = KeyboardType.Number
                )
                CampoClave(
                    valor = ui.nuevaPassword,
                    onValorChange = viewModel::onNuevaPasswordChange,
                    etiqueta = "Nueva contraseña (mínimo 6 caracteres)",
                    error = ui.erroresPaso2.nuevaPassword
                )
                CampoClave(
                    valor = ui.confirmacion,
                    onValorChange = viewModel::onConfirmacionChange,
                    etiqueta = "Confirmar nueva contraseña",
                    error = ui.erroresPaso2.confirmacion,
                    accionIme = ImeAction.Done
                )

                ui.errorGeneral?.let { MensajeError(texto = it) }

                BotonPrincipal(
                    texto = "Restablecer contraseña",
                    onClick = viewModel::restablecer,
                    cargando = ui.cargando
                )
            }
        }
    }

    if (ui.restablecido) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = "Contraseña actualizada") },
            text = { Text(text = "Tu contraseña se restableció correctamente. Ya puedes iniciar sesión.") },
            confirmButton = {
                TextButton(onClick = onRestablecido) {
                    Text(text = "Ir a iniciar sesión")
                }
            }
        )
    }
}