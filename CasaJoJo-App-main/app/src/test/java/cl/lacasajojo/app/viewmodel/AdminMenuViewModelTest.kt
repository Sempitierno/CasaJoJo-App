package cl.lacasajojo.app.viewmodel

import app.cash.turbine.test
import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.repository.MenuRepository
import io.mockk.coEvery
import io.mockk.coVerify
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

class AdminMenuViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val menu = mockk<MenuRepository>()
    private val fondo = Datos.producto(1L, "Pastel de choclo", CategoriaProducto.PLATO_FONDO)
    private val postre = Datos.producto(2L, "Leche asada", CategoriaProducto.POSTRE, 2000)

    private fun crear(productos: List<cl.lacasajojo.app.data.entity.ProductoEntity> = listOf(postre, fondo)): AdminMenuViewModel {
        every { menu.observarTodos() } returns flowOf(productos)
        return AdminMenuViewModel(menu)
    }

    @Test
    fun `estado inicial cargando y sin productos`() {
        val ui = crear().ui.value
        assertTrue(ui.cargando)
        assertFalse(ui.hayProductos)
    }

    @Test
    fun `agrupa los productos por categoria en orden de menu`() = runTest {
        val vm = crear()
        recolectar(vm.ui)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertFalse(ui.cargando)
        assertTrue(ui.hayProductos)
        assertEquals(listOf(CategoriaProducto.PLATO_FONDO, CategoriaProducto.POSTRE), ui.grupos.map { it.first })
    }

    @Test
    fun `menu vacio no tiene productos`() = runTest {
        val vm = crear(emptyList())
        recolectar(vm.ui)
        advanceUntilIdle()
        assertFalse(vm.ui.value.hayProductos)
        assertFalse(vm.ui.value.cargando)
    }

    @Test
    fun `cambiar publicado correcto no muestra mensaje`() = runTest {
        coEvery { menu.cambiarPublicado(1L, false) } returns true
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarPublicado(fondo, false)
            advanceUntilIdle()
            expectNoEvents()
        }
        coVerify(exactly = 1) { menu.cambiarPublicado(1L, false) }
    }

    @Test
    fun `cambiar publicado con error muestra mensaje`() = runTest {
        coEvery { menu.cambiarPublicado(any(), any()) } returns false
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarPublicado(fondo, true)
            advanceUntilIdle()
            assertEquals("No se pudo actualizar la publicación. Intenta nuevamente.", awaitItem())
        }
    }

    @Test
    fun `cambiar disponible correcto y con error`() = runTest {
        coEvery { menu.cambiarDisponible(1L, false) } returns true
        coEvery { menu.cambiarDisponible(2L, false) } returns false
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarDisponible(fondo, false)
            advanceUntilIdle()
            expectNoEvents()
            vm.cambiarDisponible(postre, false)
            advanceUntilIdle()
            assertEquals("No se pudo actualizar la disponibilidad. Intenta nuevamente.", awaitItem())
        }
    }

    @Test
    fun `eliminar correcto y con error avisa`() = runTest {
        coEvery { menu.eliminar(1L) } returns true
        coEvery { menu.eliminar(2L) } returns false
        val vm = crear()
        vm.mensajes.test {
            vm.eliminar(fondo)
            advanceUntilIdle()
            assertEquals("«Pastel de choclo» fue eliminado del menú.", awaitItem())
            vm.eliminar(postre)
            advanceUntilIdle()
            assertEquals("No se pudo eliminar el producto. Intenta nuevamente.", awaitItem())
        }
    }

    @Test
    fun `cargar demostracion informa segun el resultado`() = runTest {
        coEvery { menu.cargarMenuDemostracion() } returnsMany listOf(12, 0, null)
        val vm = crear()
        vm.mensajes.test {
            vm.cargarDemostracion()
            advanceUntilIdle()
            assertEquals("Se cargaron 12 productos de ejemplo (datos ficticios).", awaitItem())
            vm.cargarDemostracion()
            advanceUntilIdle()
            assertEquals("Ya existen productos en el menú.", awaitItem())
            vm.cargarDemostracion()
            advanceUntilIdle()
            assertEquals("No se pudo cargar el menú de ejemplo.", awaitItem())
        }
    }
}
