package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.repository.MenuRepository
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

class ClienteMenuViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val menu = mockk<MenuRepository>()

    private fun crear(vararg productos: cl.lacasajojo.app.data.entity.ProductoEntity): ClienteMenuViewModel {
        every { menu.observarPublicados() } returns flowOf(productos.toList())
        return ClienteMenuViewModel(menu)
    }

    @Test
    fun `estado inicial cargando`() {
        val ui = crear().ui.value
        assertTrue(ui.cargando)
        assertFalse(ui.hayMenu)
        assertFalse(ui.sePuedePedir)
    }

    @Test
    fun `agrupa por categoria y permite pedir si hay plato de fondo disponible`() = runTest {
        val vm = crear(
            Datos.producto(1L, categoria = CategoriaProducto.PLATO_FONDO),
            Datos.producto(2L, "Flan", CategoriaProducto.POSTRE, 1500)
        )
        recolectar(vm.ui)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertFalse(ui.cargando)
        assertTrue(ui.hayMenu)
        assertEquals(listOf(CategoriaProducto.PLATO_FONDO, CategoriaProducto.POSTRE), ui.grupos.map { it.first })
        assertTrue(ui.sePuedePedir)
    }

    @Test
    fun `no se puede pedir si el plato de fondo esta agotado`() = runTest {
        val vm = crear(Datos.producto(1L, categoria = CategoriaProducto.PLATO_FONDO, disponible = false))
        recolectar(vm.ui)
        advanceUntilIdle()
        assertTrue(vm.ui.value.hayMenu)
        assertFalse(vm.ui.value.sePuedePedir)
    }

    @Test
    fun `no se puede pedir si solo hay postres`() = runTest {
        val vm = crear(Datos.producto(2L, "Flan", CategoriaProducto.POSTRE, 1500))
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.sePuedePedir)
    }

    @Test
    fun `menu vacio`() = runTest {
        val vm = crear()
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertFalse(vm.ui.value.hayMenu)
    }
}
