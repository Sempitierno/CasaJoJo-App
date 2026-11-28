package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.PedidoRepository
import cl.lacasajojo.app.util.NotificadorPedidos
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ClienteHomeViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()
    private val pedidos = mockk<PedidoRepository>()
    private val notificador = mockk<NotificadorPedidos>()

    private val pendiente = Datos.pedido("p1", EstadoPedido.EN_PREPARACION)

    private fun crear() = ClienteHomeViewModel(auth, pedidos, notificador)

    @Test
    fun `sin sesion no se notifica nada`() = runTest {
        every { auth.usuarioActual } returns flowOf(null)
        every { notificador.puedeNotificar() } returns true
        crear()
        advanceUntilIdle()
        verify(exactly = 0) { notificador.notificarCambioEstado(any()) }
    }

    @Test
    fun `con pedidos pendientes notifica y los marca como notificados`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarPendientesDeNotificar(1L) } returns flowOf(listOf(pendiente))
        every { notificador.puedeNotificar() } returns true
        every { notificador.notificarCambioEstado(pendiente) } returns true
        coEvery { pedidos.marcarNotificado(any(), any()) } just Runs

        crear()
        advanceUntilIdle()

        verify(exactly = 1) { notificador.notificarCambioEstado(pendiente) }
        coVerify(exactly = 1) { pedidos.marcarNotificado("p1", EstadoPedido.EN_PREPARACION) }
    }

    @Test
    fun `si no hay permiso no notifica`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarPendientesDeNotificar(1L) } returns flowOf(listOf(pendiente))
        every { notificador.puedeNotificar() } returns false

        crear()
        advanceUntilIdle()

        verify(exactly = 0) { notificador.notificarCambioEstado(any()) }
        coVerify(exactly = 0) { pedidos.marcarNotificado(any(), any()) }
    }

    @Test
    fun `si la notificacion no se pudo mostrar no se marca como notificado`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarPendientesDeNotificar(1L) } returns flowOf(listOf(pendiente))
        every { notificador.puedeNotificar() } returns true
        every { notificador.notificarCambioEstado(any()) } returns false

        crear()
        advanceUntilIdle()

        coVerify(exactly = 0) { pedidos.marcarNotificado(any(), any()) }
    }

    @Test
    fun `lista vacia no consulta el permiso`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarPendientesDeNotificar(1L) } returns flowOf(emptyList())
        every { notificador.puedeNotificar() } returns true

        crear()
        advanceUntilIdle()

        verify(exactly = 0) { notificador.notificarCambioEstado(any()) }
    }

    @Test
    fun `reintentar despues de conceder el permiso notifica`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarPendientesDeNotificar(1L) } returns flowOf(listOf(pendiente))
        every { notificador.puedeNotificar() } returnsMany listOf(false, true)
        every { notificador.notificarCambioEstado(any()) } returns true
        coEvery { pedidos.marcarNotificado(any(), any()) } just Runs

        val vm = crear()
        advanceUntilIdle()
        verify(exactly = 0) { notificador.notificarCambioEstado(any()) }

        vm.reintentarNotificaciones()
        advanceUntilIdle()

        verify(exactly = 1) { notificador.notificarCambioEstado(pendiente) }
        coVerify(exactly = 1) { pedidos.marcarNotificado("p1", EstadoPedido.EN_PREPARACION) }
    }
}
