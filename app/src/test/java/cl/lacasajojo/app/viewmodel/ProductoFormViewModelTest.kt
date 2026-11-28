package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.repository.MenuRepository
import cl.lacasajojo.app.data.repository.ProductoResultado
import cl.lacasajojo.app.util.ErroresProducto
import cl.lacasajojo.app.util.Validaciones
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ProductoFormViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val menu = mockk<MenuRepository>()

    private fun crearNuevo() = ProductoFormViewModel(menu, 0L)

    private fun ProductoFormViewModel.llenarBien() {
        onNombreChange("Lomo saltado")
        onCategoriaChange(CategoriaProducto.PLATO_FONDO)
        onDescripcionChange("Con papas fritas")
        onPrecioChange("7000")
    }


    // ---------- modo "nuevo" ----------

    @Test
    fun `producto nuevo empieza sin cargar y con valores por defecto`() {
        val ui = crearNuevo().ui.value
        assertTrue(ui.esNuevo)
        assertFalse(ui.cargando)
        assertFalse(ui.noEncontrado)
        assertEquals("", ui.nombre)
        assertNull(ui.categoria)
        assertTrue(ui.disponible)
        assertTrue(ui.publicado)
    }

    @Test
    fun `los cambios de campos se reflejan en el estado`() {
        val vm = crearNuevo()
        vm.llenarBien()
        vm.onDisponibleChange(false)
        vm.onPublicadoChange(false)
        vm.onFotoChange("foto.jpg")
        val ui = vm.ui.value
        assertEquals("Lomo saltado", ui.nombre)
        assertEquals(CategoriaProducto.PLATO_FONDO, ui.categoria)
        assertEquals("Con papas fritas", ui.descripcion)
        assertEquals("7000", ui.precio)
        assertFalse(ui.disponible)
        assertFalse(ui.publicado)
        assertEquals("foto.jpg", ui.foto)
    }

    @Test
    fun `el precio solo acepta digitos y maximo 7 caracteres`() {
        val vm = crearNuevo()
        vm.onPrecioChange("12a3-4567890")
        assertEquals("1234567", vm.ui.value.precio)
    }

    @Test
    fun `nombre y descripcion se recortan a su maximo mas un margen`() {
        val vm = crearNuevo()
        vm.onNombreChange("n".repeat(200))
        vm.onDescripcionChange("d".repeat(500))
        assertEquals(Validaciones.MAX_NOMBRE_PRODUCTO + 10, vm.ui.value.nombre.length)
        assertEquals(Validaciones.MAX_DESCRIPCION + 10, vm.ui.value.descripcion.length)
    }

    @Test
    fun `un error de camara se muestra como mensaje`() {
        val vm = crearNuevo()
        vm.onErrorCamara("Sin permiso de cámara")
        assertEquals("Sin permiso de cámara", vm.ui.value.mensajeError)
    }

    // ---------- modo "editar" ----------

    @Test
    fun `editar carga los datos del producto existente`() = runTest {
        val existente = Datos.producto(7L, "Cazuela", CategoriaProducto.PLATO_FONDO, 6000, disponible = false)
        coEvery { menu.obtener(7L) } returns existente
        val vm = ProductoFormViewModel(menu, 7L)
        assertTrue(vm.ui.value.cargando)
        advanceUntilIdle()
        val ui = vm.ui.value
        assertFalse(ui.cargando)
        assertFalse(ui.esNuevo)
        assertEquals("Cazuela", ui.nombre)
        assertEquals("6000", ui.precio)
        assertFalse(ui.disponible)
    }

    @Test
    fun `editar un producto que no existe marca noEncontrado`() = runTest {
        coEvery { menu.obtener(99L) } returns null
        val vm = ProductoFormViewModel(menu, 99L)
        advanceUntilIdle()
        assertTrue(vm.ui.value.noEncontrado)
        assertFalse(vm.ui.value.cargando)
    }

    // ---------- guardar ----------

    @Test
    fun `guardar con campos vacios muestra errores y no llama al repositorio`() = runTest {
        val vm = crearNuevo()
        vm.guardar()
        advanceUntilIdle()
        val e = vm.ui.value.errores
        assertNotNull(e.nombre)
        assertNotNull(e.categoria)
        assertNotNull(e.precio)
        assertFalse(vm.ui.value.guardando)
        coVerify(exactly = 0) { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `precio cero es invalido`() = runTest {
        val vm = crearNuevo()
        vm.llenarBien()
        vm.onPrecioChange("0")
        vm.guardar()
        assertNotNull(vm.ui.value.errores.precio)
    }

    @Test
    fun `escribir en un campo limpia su error`() = runTest {
        val vm = crearNuevo()
        vm.guardar()
        vm.onNombreChange("Lomo")
        vm.onCategoriaChange(CategoriaProducto.POSTRE)
        vm.onPrecioChange("1000")
        val e = vm.ui.value.errores
        assertNull(e.nombre)
        assertNull(e.categoria)
        assertNull(e.precio)
    }

    @Test
    fun `guardar correcto marca guardado despues de la espera`() = runTest {
        coEvery { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) } returns ProductoResultado.Exito(5L)
        val vm = crearNuevo()
        vm.llenarBien()
        vm.guardar()
        assertTrue(vm.ui.value.guardando)
        advanceTimeBy(1_000)
        assertFalse(vm.ui.value.guardado)
        advanceUntilIdle()
        assertTrue(vm.ui.value.guardado)
        assertFalse(vm.ui.value.guardando)
        coVerify(exactly = 1) {
            menu.guardar(
                id = 0L,
                nombre = "Lomo saltado",
                categoria = CategoriaProducto.PLATO_FONDO,
                descripcion = "Con papas fritas",
                precioTexto = "7000",
                disponible = true,
                publicado = true,
                fotoProducto = null
            )
        }
    }

    @Test
    fun `al editar se guarda con el id del producto`() = runTest {
        coEvery { menu.obtener(7L) } returns Datos.producto(7L, "Cazuela", CategoriaProducto.PLATO_FONDO, 6000)
        coEvery { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) } returns ProductoResultado.Exito(7L)
        val vm = ProductoFormViewModel(menu, 7L)
        advanceUntilIdle()
        vm.guardar()
        advanceUntilIdle()
        assertTrue(vm.ui.value.guardado)
        coVerify(exactly = 1) { menu.guardar(7L, "Cazuela", CategoriaProducto.PLATO_FONDO, "", "6000", true, true, null) }
    }

    @Test
    fun `fallo del repositorio muestra el mensaje de error`() = runTest {
        coEvery { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) } returns
            ProductoResultado.Fallo("No se pudo guardar el producto. Intenta nuevamente.")
        val vm = crearNuevo()
        vm.llenarBien()
        vm.guardar()
        advanceUntilIdle()
        assertEquals("No se pudo guardar el producto. Intenta nuevamente.", vm.ui.value.mensajeError)
        assertFalse(vm.ui.value.guardado)
        assertFalse(vm.ui.value.guardando)
    }

    @Test
    fun `producto invalido segun el repositorio muestra sus errores`() = runTest {
        coEvery { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) } returns
            ProductoResultado.Invalido(ErroresProducto(nombre = "Nombre repetido"))
        val vm = crearNuevo()
        vm.llenarBien()
        vm.guardar()
        advanceUntilIdle()
        assertEquals("Nombre repetido", vm.ui.value.errores.nombre)
        assertFalse(vm.ui.value.guardando)
    }

    @Test
    fun `guardar dos veces seguidas solo guarda una vez`() = runTest {
        coEvery { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) } returns ProductoResultado.Exito(5L)
        val vm = crearNuevo()
        vm.llenarBien()
        vm.guardar()
        vm.guardar()
        advanceUntilIdle()
        vm.guardar() // ya guardado
        advanceUntilIdle()
        coVerify(exactly = 1) { menu.guardar(any(), any(), any(), any(), any(), any(), any(), any()) }
    }
}
