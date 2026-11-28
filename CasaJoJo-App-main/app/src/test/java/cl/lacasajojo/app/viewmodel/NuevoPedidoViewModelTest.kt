package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.CategoriaProducto.BEBIDA
import cl.lacasajojo.app.data.entity.CategoriaProducto.ENSALADA
import cl.lacasajojo.app.data.entity.CategoriaProducto.PLATO_FONDO
import cl.lacasajojo.app.data.entity.ProductoEntity
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.MenuRepository
import cl.lacasajojo.app.data.repository.PedidoRepository
import cl.lacasajojo.app.data.repository.PedidoResultado
import cl.lacasajojo.app.util.ErroresPedido
import cl.lacasajojo.app.util.Validaciones
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NuevoPedidoViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()
    private val menu = mockk<MenuRepository>()
    private val pedidos = mockk<PedidoRepository>()

    // "Ahora" fijo: 20 de mayo de 2026, 10:00 (en la zona del computador, igual que usa el ViewModel).
    private val ahora = ZonedDateTime.of(2026, 5, 20, 10, 0, 0, 0, ZoneId.systemDefault())
        .toInstant().toEpochMilli()

    private val fondo = Datos.producto(1L, "Pastel de choclo", PLATO_FONDO, 5000)
    private val ensalada = Datos.producto(2L, "Ensalada chilena", ENSALADA, 1500)
    private val bebidaAgotada = Datos.producto(3L, "Jugo", BEBIDA, 1000, disponible = false)

    private fun TestScope.crear(
        productos: List<ProductoEntity> = listOf(fondo, ensalada, bebidaAgotada)
    ): NuevoPedidoViewModel {
        every { menu.observarPublicados() } returns flowOf(productos)
        val vm = NuevoPedidoViewModel(auth, menu, pedidos, reloj = { ahora })
        recolectar(vm.ui)
        advanceUntilIdle()
        return vm
    }

    // ---------- estado inicial y menú ----------

    @Test
    fun `antes de leer el menu esta cargando`() {
        every { menu.observarPublicados() } returns flowOf(emptyList())
        val vm = NuevoPedidoViewModel(auth, menu, pedidos, reloj = { ahora })
        assertTrue(vm.ui.value.cargando)
        assertFalse(vm.ui.value.hayMenu)
    }

    @Test
    fun `el menu se agrupa por categoria`() = runTest {
        val ui = crear().ui.value
        assertFalse(ui.cargando)
        assertTrue(ui.hayMenu)
        assertEquals(listOf(fondo), ui.menu[PLATO_FONDO])
        assertEquals(listOf(ensalada), ui.menu[ENSALADA])
    }

    @Test
    fun `sin plato de fondo ni hora hay dos pendientes`() = runTest {
        val ui = crear().ui.value
        assertEquals(listOf("Elige un plato de fondo", "Elige la hora de retiro"), ui.pendientes)
        assertFalse(ui.puedeConfirmar)
        assertEquals(0, ui.total)
    }

    // ---------- selección ----------

    @Test
    fun `seleccionar productos suma el total`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        vm.seleccionar(ENSALADA, 2L)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertTrue(ui.platoDeFondoElegido)
        assertEquals(listOf(fondo, ensalada), ui.productosSeleccionados)
        assertEquals(6500, ui.total)
    }

    @Test
    fun `seleccionar con null quita la eleccion de esa categoria`() = runTest {
        val vm = crear()
        vm.seleccionar(ENSALADA, 2L)
        advanceUntilIdle()
        vm.seleccionar(ENSALADA, null)
        advanceUntilIdle()
        assertTrue(vm.ui.value.seleccion.isEmpty())
    }

    @Test
    fun `un producto no disponible se descarta de la seleccion`() = runTest {
        val vm = crear()
        vm.seleccionar(BEBIDA, 3L)
        advanceUntilIdle()
        assertFalse(vm.ui.value.seleccion.containsKey(BEBIDA))
    }

    @Test
    fun `elegir hora la guarda y completa los pendientes`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        vm.cambiarHora(LocalTime.of(13, 0))
        advanceUntilIdle()
        assertEquals(LocalTime.of(13, 0), vm.ui.value.horaRetiro)
        assertTrue(vm.ui.value.pendientes.isEmpty())
        assertTrue(vm.ui.value.puedeConfirmar)
    }

    @Test
    fun `las especificaciones se recortan al maximo permitido`() = runTest {
        val vm = crear()
        vm.cambiarEspecificaciones("x".repeat(Validaciones.MAX_ESPECIFICACIONES + 50))
        advanceUntilIdle()
        assertEquals(Validaciones.MAX_ESPECIFICACIONES, vm.ui.value.especificaciones.length)
    }

    // ---------- solicitar confirmación (validaciones) ----------

    @Test
    fun `solicitar confirmacion sin plato de fondo muestra error y no abre el resumen`() = runTest {
        val vm = crear()
        vm.cambiarHora(LocalTime.of(13, 0))
        advanceUntilIdle()
        vm.solicitarConfirmacion()
        advanceUntilIdle()
        assertEquals("Elige un plato de fondo para continuar", vm.ui.value.errorGeneral)
        assertFalse(vm.ui.value.mostrarResumen)
    }

    @Test
    fun `solicitar confirmacion sin hora muestra error de hora`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        advanceUntilIdle()
        vm.solicitarConfirmacion()
        advanceUntilIdle()
        assertEquals("Elige la hora estimada de retiro", vm.ui.value.errorHora)
        assertFalse(vm.ui.value.mostrarResumen)
    }

    @Test
    fun `solicitar confirmacion con hora pasada muestra error de hora`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        vm.cambiarHora(LocalTime.of(9, 0)) // ahora son las 10:00
        advanceUntilIdle()
        vm.solicitarConfirmacion()
        advanceUntilIdle()
        assertEquals("La hora de retiro no puede ser anterior a la hora actual", vm.ui.value.errorHora)
        assertFalse(vm.ui.value.mostrarResumen)
    }

    @Test
    fun `solicitar confirmacion correcto abre el resumen y cancelar lo cierra`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        vm.cambiarHora(LocalTime.of(13, 0))
        advanceUntilIdle()
        vm.solicitarConfirmacion()
        advanceUntilIdle()
        assertTrue(vm.ui.value.mostrarResumen)
        assertNull(vm.ui.value.errorHora)
        vm.cancelarConfirmacion()
        advanceUntilIdle()
        assertFalse(vm.ui.value.mostrarResumen)
    }

    // ---------- confirmar ----------

    private fun TestScope.prepararPedidoListo(): NuevoPedidoViewModel {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        vm.seleccionar(ENSALADA, 2L)
        vm.cambiarHora(LocalTime.of(13, 0))
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `confirmar con todo correcto crea el pedido y guarda su id`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Exito("ped-1", 6500)

        vm.confirmar()
        advanceTimeBy(1_000)
        runCurrent()
        assertTrue(vm.ui.value.enviando) // durante la pausa de 3 segundos
        advanceUntilIdle()

        assertEquals("ped-1", vm.ui.value.pedidoCreadoId)
        assertFalse(vm.ui.value.mostrarResumen)
        coVerify(exactly = 1) {
            pedidos.crearPedido(
                match {
                    it.cliente == Datos.cliente &&
                        it.seleccion == mapOf(PLATO_FONDO to 1L, ENSALADA to 2L) &&
                        it.especificaciones == ""
                }
            )
        }
    }

    @Test
    fun `confirmar varias veces seguidas crea un solo pedido`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Exito("ped-1", 6500)

        vm.confirmar()
        vm.confirmar()
        vm.confirmar()
        advanceUntilIdle()
        vm.confirmar() // ya creado: no hace nada
        advanceUntilIdle()

        coVerify(exactly = 1) { pedidos.crearPedido(any()) }
    }

    @Test
    fun `confirmar sin hora no hace nada`() = runTest {
        val vm = crear()
        vm.seleccionar(PLATO_FONDO, 1L)
        advanceUntilIdle()
        vm.confirmar()
        advanceUntilIdle()
        assertFalse(vm.ui.value.enviando)
        coVerify(exactly = 0) { pedidos.crearPedido(any()) }
    }

    @Test
    fun `confirmar sin sesion activa muestra el aviso`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(null)

        vm.confirmar()
        advanceUntilIdle()

        assertEquals("Tu sesión ya no está activa. Inicia sesión nuevamente.", vm.ui.value.errorGeneral)
        assertFalse(vm.ui.value.enviando)
        assertNull(vm.ui.value.pedidoCreadoId)
        coVerify(exactly = 0) { pedidos.crearPedido(any()) }
    }

    @Test
    fun `confirmar con pedido rechazado muestra el mensaje y permite reintentar`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Rechazado("El producto ya no está disponible")

        vm.confirmar()
        advanceUntilIdle()

        assertEquals("El producto ya no está disponible", vm.ui.value.errorGeneral)
        assertFalse(vm.ui.value.enviando)
        assertFalse(vm.ui.value.mostrarResumen)
        assertNull(vm.ui.value.pedidoCreadoId)
    }

    @Test
    fun `confirmar con pedido invalido muestra los errores del repositorio`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Invalido(
            ErroresPedido(horaRetiro = "Hora inválida")
        )

        vm.confirmar()
        advanceUntilIdle()

        assertEquals("Hora inválida", vm.ui.value.errorHora)
        assertFalse(vm.ui.value.enviando)
        assertNotNull(vm.ui.value)
    }

    @Test
    fun `cancelar confirmacion no funciona mientras se envia`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Exito("ped-1", 6500)
        vm.solicitarConfirmacion()
        advanceUntilIdle()
        assertTrue(vm.ui.value.mostrarResumen)

        vm.confirmar()
        advanceTimeBy(500)
        runCurrent()
        vm.cancelarConfirmacion() // enviando = true: se ignora
        advanceUntilIdle()

        assertEquals("ped-1", vm.ui.value.pedidoCreadoId)
    }

    @Test
    fun `solicitar confirmacion se ignora si el pedido ya fue creado`() = runTest {
        val vm = prepararPedidoListo()
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { pedidos.crearPedido(any()) } returns PedidoResultado.Exito("ped-1", 6500)
        vm.confirmar()
        advanceUntilIdle()

        vm.solicitarConfirmacion()
        advanceUntilIdle()

        assertFalse(vm.ui.value.mostrarResumen)
    }
}
