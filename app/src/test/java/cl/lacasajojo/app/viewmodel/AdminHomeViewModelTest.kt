package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.repository.MenuRepository
import cl.lacasajojo.app.data.repository.PedidoRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AdminHomeViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val menu = mockk<MenuRepository>()
    private val pedidos = mockk<PedidoRepository>()

    @Test
    fun `estado inicial cargando con ceros`() {
        every { menu.observarTodos() } returns flowOf(emptyList())
        every { pedidos.observarTodos() } returns flowOf(emptyList())
        val ui = AdminHomeViewModel(menu, pedidos).ui.value
        assertTrue(ui.cargando)
        assertEquals(0, ui.totalProductos)
    }

    @Test
    fun `calcula el resumen con productos y pedidos`() = runTest {
        every { menu.observarTodos() } returns flowOf(
            listOf(
                Datos.producto(1L, publicado = true),
                Datos.producto(2L, publicado = true),
                Datos.producto(3L, publicado = false)
            )
        )
        every { pedidos.observarTodos() } returns flowOf(
            listOf(
                Datos.conDetalle(Datos.pedido("a", EstadoPedido.RECIBIDO)),
                Datos.conDetalle(Datos.pedido("b", EstadoPedido.RECIBIDO)),
                Datos.conDetalle(Datos.pedido("c", EstadoPedido.EN_PREPARACION)),
                Datos.conDetalle(Datos.pedido("d", EstadoPedido.LISTO_RETIRO))
            )
        )
        val vm = AdminHomeViewModel(menu, pedidos)
        recolectar(vm.ui)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertFalse(ui.cargando)
        assertEquals(3, ui.totalProductos)
        assertEquals(2, ui.publicados)
        assertEquals(2, ui.recibidos)
        assertEquals(1, ui.enPreparacion)
        assertEquals(1, ui.listos)
    }
}
