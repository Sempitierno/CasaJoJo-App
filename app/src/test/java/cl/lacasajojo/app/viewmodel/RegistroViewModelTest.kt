package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.AuthRepository.Companion.MENSAJE_CORREO_DUPLICADO
import cl.lacasajojo.app.data.repository.RegistroResultado
import cl.lacasajojo.app.util.ErroresRegistro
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

class RegistroViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()

    private fun crear() = RegistroViewModel(auth)

    private fun RegistroViewModel.llenarBien() {
        onNombreChange("Ana Pérez")
        onCorreoChange("ana@correo.cl")
        onPasswordChange("secreto1")
        onConfirmacionChange("secreto1")
    }

    @Test
    fun `estado inicial vacio`() {
        val ui = crear().ui.value
        assertEquals("", ui.nombre)
        assertFalse(ui.cargando)
        assertFalse(ui.registrado)
    }

    @Test
    fun `los campos se actualizan al escribir`() {
        val vm = crear()
        vm.llenarBien()
        val ui = vm.ui.value
        assertEquals("Ana Pérez", ui.nombre)
        assertEquals("ana@correo.cl", ui.correo)
        assertEquals("secreto1", ui.password)
        assertEquals("secreto1", ui.confirmacion)
    }

    @Test
    fun `formulario vacio muestra todos los errores y no llama al repositorio`() = runTest {
        val vm = crear()
        vm.registrar()
        advanceUntilIdle()
        val e = vm.ui.value.errores
        assertNotNull(e.nombre)
        assertNotNull(e.correo)
        assertNotNull(e.password)
        assertNotNull(e.confirmacion)
        assertFalse(vm.ui.value.cargando)
        coVerify(exactly = 0) { auth.registrar(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `contrasenas distintas muestran error de confirmacion`() = runTest {
        val vm = crear()
        vm.llenarBien()
        vm.onConfirmacionChange("otra-clave")
        vm.registrar()
        assertEquals("Las contraseñas no coinciden", vm.ui.value.errores.confirmacion)
        coVerify(exactly = 0) { auth.registrar(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `correo invalido muestra error de correo`() = runTest {
        val vm = crear()
        vm.llenarBien()
        vm.onCorreoChange("sin-arroba")
        vm.registrar()
        assertNotNull(vm.ui.value.errores.correo)
    }

    @Test
    fun `escribir en un campo limpia su error`() = runTest {
        val vm = crear()
        vm.registrar()
        vm.onNombreChange("Ana")
        vm.onCorreoChange("a")
        vm.onPasswordChange("b")
        vm.onConfirmacionChange("c")
        val e = vm.ui.value.errores
        assertNull(e.nombre)
        assertNull(e.correo)
        assertNull(e.password)
        assertNull(e.confirmacion)
    }

    @Test
    fun `registro correcto marca registrado despues de la espera`() = runTest {
        coEvery { auth.registrar(any(), any(), any(), any(), any()) } returns RegistroResultado.Exito(Datos.cliente)
        val vm = crear()
        vm.llenarBien()
        vm.registrar()
        assertTrue(vm.ui.value.cargando)
        advanceTimeBy(1_000)
        assertFalse(vm.ui.value.registrado) // todavía está en la pausa de 3 segundos
        advanceUntilIdle()
        assertTrue(vm.ui.value.registrado)
        assertFalse(vm.ui.value.cargando)
        coVerify(exactly = 1) {
            auth.registrar("Ana Pérez", "ana@correo.cl", "secreto1", "secreto1", Rol.CLIENTE)
        }
    }

    @Test
    fun `el registro siempre crea la cuenta como cliente`() = runTest {
        coEvery { auth.registrar(any(), any(), any(), any(), any()) } returns RegistroResultado.Exito(Datos.cliente)
        val vm = crear()
        vm.llenarBien()
        vm.registrar()
        advanceUntilIdle()
        coVerify(exactly = 0) {
            auth.registrar(any(), any(), any(), any(), neq(Rol.CLIENTE))
        }
    }

    @Test
    fun `correo duplicado muestra el error que devuelve el repositorio`() = runTest {
        coEvery { auth.registrar(any(), any(), any(), any(), any()) } returns
            RegistroResultado.Fallo(ErroresRegistro(correo = MENSAJE_CORREO_DUPLICADO))
        val vm = crear()
        vm.llenarBien()
        vm.registrar()
        advanceUntilIdle()
        assertEquals(MENSAJE_CORREO_DUPLICADO, vm.ui.value.errores.correo)
        assertFalse(vm.ui.value.registrado)
        assertFalse(vm.ui.value.cargando)
    }

    @Test
    fun `pulsar registrar dos veces solo registra una vez`() = runTest {
        coEvery { auth.registrar(any(), any(), any(), any(), any()) } returns RegistroResultado.Exito(Datos.cliente)
        val vm = crear()
        vm.llenarBien()
        vm.registrar()
        vm.registrar()
        advanceUntilIdle()
        vm.registrar() // ya registrado
        advanceUntilIdle()
        coVerify(exactly = 1) { auth.registrar(any(), any(), any(), any(), any()) }
    }
}
