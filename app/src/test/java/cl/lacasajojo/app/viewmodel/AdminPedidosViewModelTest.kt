package cl.lacasajojo.app.viewmodel

import app.cash.turbine.test
import cl.lacasajojo.app.data.entity.EstadoPedido
import cl.lacasajojo.app.data.repository.PedidoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AdminPedidosViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val repo = mockk<PedidoRepository>()

    private val recibido = Datos.pedido("aaaaaaaa-1", EstadoPedido.RECIBIDO, horaRetiro = 3_000L)
    private val enPrep = Datos.pedido("bbbbbbbb-2", EstadoPedido.EN_PREPARACION, horaRetiro = 1_000L)
    private val listo = Datos.pedido("cccccccc-3", EstadoPedido.LISTO_RETIRO, horaRetiro = 500L)

    private fun crear(): AdminPedidosViewModel {
        every { repo.observarTodos() } returns flowOf(
            listOf(Datos.conDetalle(recibido), Datos.conDetalle(enPrep), Datos.conDetalle(listo))
        )
        every { repo.observarFotosClientes() } returns flowOf(mapOf(1L to "ana.jpg"))
        return AdminPedidosViewModel(repo)
    }

    @Test
    fun `antes de leer los datos esta cargando`() {
        val ui = crear().ui.value
        assertTrue(ui.cargando)
        assertTrue(ui.pedidos.isEmpty())
    }

    @Test
    fun `lista todos los pedidos con pendientes primero y por hora de retiro`() = runTest {
        val vm = crear()
        recolectar(vm.ui)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertFalse(ui.cargando)
        assertNull(ui.filtro)
        assertEquals(3, ui.total)
        assertEquals(listOf("bbbbbbbb-2", "aaaaaaaa-1", "cccccccc-3"), ui.pedidos.map { it.pedido.id })
    }

    @Test
    fun `cuenta los pedidos por estado y expone las fotos de clientes`() = runTest {
        val vm = crear()
        recolectar(vm.ui)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertEquals(1, ui.conteos[EstadoPedido.RECIBIDO])
        assertEquals(1, ui.conteos[EstadoPedido.EN_PREPARACION])
        assertEquals(1, ui.conteos[EstadoPedido.LISTO_RETIRO])
        assertEquals(mapOf(1L to "ana.jpg"), ui.fotosClientes)
    }

    @Test
    fun `filtrar deja solo los pedidos de ese estado y null vuelve a mostrar todos`() = runTest {
        val vm = crear()
        recolectar(vm.ui)
        advanceUntilIdle()
        vm.filtrar(EstadoPedido.LISTO_RETIRO)
        advanceUntilIdle()
        assertEquals(listOf("cccccccc-3"), vm.ui.value.pedidos.map { it.pedido.id })
        assertEquals(3, vm.ui.value.total) // el total no depende del filtro
        vm.filtrar(null)
        advanceUntilIdle()
        assertEquals(3, vm.ui.value.pedidos.size)
    }

    @Test
    fun `cambiar estado correcto avisa con el nuevo estado`() = runTest {
        coEvery { repo.cambiarEstado(any(), any()) } returns true
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarEstado(recibido, EstadoPedido.EN_PREPARACION)
            advanceUntilIdle()
            val mensaje = awaitItem()
            assertTrue(mensaje.contains("#AAAAAAAA: En preparación"))
        }
        coVerify(exactly = 1) { repo.cambiarEstado("aaaaaaaa-1", EstadoPedido.EN_PREPARACION) }
    }

    @Test
    fun `cambiar estado con error avisa que fallo`() = runTest {
        coEvery { repo.cambiarEstado(any(), any()) } returns false
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarEstado(recibido, EstadoPedido.LISTO_RETIRO)
            advanceUntilIdle()
            assertEquals("No se pudo cambiar el estado. Intenta nuevamente.", awaitItem())
        }
    }

    @Test
    fun `cambiar al mismo estado no llama al repositorio`() = runTest {
        val vm = crear()
        vm.mensajes.test {
            vm.cambiarEstado(recibido, EstadoPedido.RECIBIDO)
            advanceUntilIdle()
            expectNoEvents()
        }
        coVerify(exactly = 0) { repo.cambiarEstado(any(), any()) }
    }

    @Test
    fun `guardar foto correcto y con error avisa`() = runTest {
        coEvery { repo.asignarFoto("aaaaaaaa-1", "ok.jpg") } returns true
        coEvery { repo.asignarFoto("aaaaaaaa-1", "mala.jpg") } returns false
        val vm = crear()
        vm.mensajes.test {
            vm.guardarFoto("aaaaaaaa-1", "ok.jpg")
            advanceUntilIdle()
            assertEquals("Foto del pedido guardada.", awaitItem())
            vm.guardarFoto("aaaaaaaa-1", "mala.jpg")
            advanceUntilIdle()
            assertEquals("No se pudo guardar la foto. Intenta nuevamente.", awaitItem())
        }
    }

    @Test
    fun `avisar emite el mensaje tal cual`() = runTest {
        val vm = crear()
        vm.mensajes.test {
            vm.avisar("Hola")
            assertEquals("Hola", awaitItem())
        }
    }
}
