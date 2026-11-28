package cl.lacasajojo.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.lacasajojo.app.viewmodel.ClimaUiState

/**
 * Tarjeta con el clima actual en el local, obtenido de la API externa Open-Meteo.
 * Crossfade anima el paso entre "cargando", el clima y el error.
 */
@Composable
fun TarjetaClima(
    estado: ClimaUiState,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaJoJo(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "Clima en el local", style = MaterialTheme.typography.titleMedium)
            Crossfade(targetState = estado, label = "clima") { actual ->
                when (actual) {
                    ClimaUiState.Cargando -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text(text = "Consultando el clima…", style = MaterialTheme.typography.bodyMedium)
                    }

                    is ClimaUiState.Exito -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(text = actual.clima.emoji, fontSize = 36.sp)
                            Column {
                                Text(
                                    text = "${actual.clima.temperatura} °C · ${actual.clima.descripcion}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Viento ${actual.clima.viento} km/h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(text = actual.clima.sugerencia, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Fuente: Open-Meteo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is ClimaUiState.Error -> Column {
                        Text(
                            text = actual.mensaje,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = onReintentar) { Text(text = "Reintentar") }
                    }
                }
            }
        }
    }
}
