package cl.lacasajojo.app.data.repository

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

/**
 * Patrón "caché primero" usado por los repositorios:
 *
 * 1. La pantalla observa el Flow de Room ([local]) y recibe al instante la última copia guardada.
 * 2. Mientras alguien observa, en paralelo se llama a [refrescar] (traer del servidor y guardar en
 *    Room). Room emite solo los datos nuevos y la pantalla se actualiza sola.
 * 3. Si [cadaMs] no es null, se repite cada cierto tiempo: así el cliente ve los cambios de estado
 *    que hace la cocina "en tiempo real" sin tocar nada.
 *
 * Cuando la pantalla deja de observar (el ViewModel se destruye), el refresco se cancela solo.
 */
internal fun <T> cacheConRefresco(
    local: Flow<T>,
    cadaMs: Long? = null,
    refrescar: suspend () -> Unit
): Flow<T> = channelFlow {
    launch {
        while (true) {
            refrescar()
            if (cadaMs == null) break
            delay(cadaMs)
        }
    }
    local.collect { send(it) }
}
