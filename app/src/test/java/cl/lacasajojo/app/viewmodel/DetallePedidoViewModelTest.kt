package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.PedidoRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class DetallePedidoViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()
    private val pedidos = mockk<PedidoRepository>()

    @Test
    fun `estado inicial cargando sin pedido`() {
        every { auth.usuarioActual } returns flowOf(null)
        val ui = DetallePedidoViewModel(auth, pedidos, "p1").ui.value
        assertTrue(ui.cargando)
        assertNull(ui.pedido)
    }

    @Test
    fun `con sesion muestra el pedido propio`() = runTest {
        val pedido = Datos.conDetalle(Datos.pedido("p1"))
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarUnoDeCliente("p1", 1L) } returns flowOf(pedido)
        val vm = DetallePedidoViewModel(auth, pedidos, "p1")
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertEquals(pedido, vm.ui.value.pedido)
    }

    @Test
    fun `si el pedido no existe o es de otro cliente queda en null`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarUnoDeCliente("ajeno", 1L) } returns flowOf(null)
        val vm = DetallePedidoViewModel(auth, pedidos, "ajeno")
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertNull(vm.ui.value.pedido)
    }

    @Test
    fun `sin sesion no consulta el pedido`() = runTest {
        every { auth.usuarioActual } returns flowOf(null)
        val vm = DetallePedidoViewModel(auth, pedidos, "p1")
        recolectar(vm.ui)
        advanceUntilIdle()
        assertNull(vm.ui.value.pedido)
        verify(exactly = 0) { pedidos.observarUnoDeCliente(any(), any()) }
    }
}
