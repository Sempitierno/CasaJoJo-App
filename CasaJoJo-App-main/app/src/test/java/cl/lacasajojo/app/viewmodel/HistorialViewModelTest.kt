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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HistorialViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()
    private val pedidos = mockk<PedidoRepository>()

    @Test
    fun `estado inicial cargando y vacio`() {
        every { auth.usuarioActual } returns flowOf(null)
        val ui = HistorialViewModel(auth, pedidos).ui.value
        assertTrue(ui.cargando)
        assertTrue(ui.pedidos.isEmpty())
    }

    @Test
    fun `sin sesion el historial queda vacio y no consulta pedidos`() = runTest {
        every { auth.usuarioActual } returns flowOf(null)
        val vm = HistorialViewModel(auth, pedidos)
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertTrue(vm.ui.value.pedidos.isEmpty())
        verify(exactly = 0) { pedidos.observarDeCliente(any()) }
    }

    @Test
    fun `con sesion muestra solo los pedidos del cliente`() = runTest {
        val lista = listOf(Datos.conDetalle(Datos.pedido("a")), Datos.conDetalle(Datos.pedido("b")))
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { pedidos.observarDeCliente(1L) } returns flowOf(lista)
        val vm = HistorialViewModel(auth, pedidos)
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertEquals(lista, vm.ui.value.pedidos)
        verify(exactly = 1) { pedidos.observarDeCliente(1L) }
    }
}
