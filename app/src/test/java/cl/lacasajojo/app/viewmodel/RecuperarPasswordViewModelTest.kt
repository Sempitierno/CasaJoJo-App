package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.RecuperarResultado
import cl.lacasajojo.app.data.repository.RestablecerResultado
import cl.lacasajojo.app.util.ErroresRestablecer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class RecuperarPasswordViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()

    private fun crear() = RecuperarPasswordViewModel(auth)

    /** Deja el ViewModel en el paso 2 (código ya enviado). */
    private suspend fun kotlinx.coroutines.test.TestScope.enPaso2(): RecuperarPasswordViewModel {
        coEvery { auth.solicitarRecuperacion(any()) } returns RecuperarResultado.Exito("123456")
        val vm = crear()
        vm.onCorreoChange("ana@correo.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `estado inicial en el paso 1`() {
        val ui = crear().ui.value
        assertEquals(1, ui.paso)
        assertEquals("", ui.correo)
        assertFalse(ui.cargando)
        assertFalse(ui.restablecido)
    }

    @Test
    fun `correo vacio muestra error y no llama al repositorio`() = runTest {
        val vm = crear()
        vm.solicitarCodigo()
        advanceUntilIdle()
        assertNotNull(vm.ui.value.errorCorreo)
        coVerify(exactly = 0) { auth.solicitarRecuperacion(any()) }
    }

    @Test
    fun `escribir el correo limpia el error`() {
        val vm = crear()
        vm.solicitarCodigo()
        vm.onCorreoChange("ana@correo.cl")
        assertNull(vm.ui.value.errorCorreo)
        assertEquals("ana@correo.cl", vm.ui.value.correo)
    }

    @Test
    fun `solicitud correcta pasa al paso 2 con el codigo demo`() = runTest {
        val vm = enPaso2()
        assertEquals(2, vm.ui.value.paso)
        assertEquals("123456", vm.ui.value.codigoDemo)
        assertFalse(vm.ui.value.cargando)
    }

    @Test
    fun `correo no registrado muestra el error del repositorio`() = runTest {
        coEvery { auth.solicitarRecuperacion(any()) } returns RecuperarResultado.Fallo("No existe una cuenta")
        val vm = crear()
        vm.onCorreoChange("nadie@correo.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        assertEquals(1, vm.ui.value.paso)
        assertEquals("No existe una cuenta", vm.ui.value.errorGeneral)
    }

    @Test
    fun `solicitar dos veces mientras carga llama una sola vez`() = runTest {
        coEvery { auth.solicitarRecuperacion(any()) } returns RecuperarResultado.Exito("123456")
        val vm = crear()
        vm.onCorreoChange("ana@correo.cl")
        vm.solicitarCodigo()
        vm.solicitarCodigo()
        advanceUntilIdle()
        coVerify(exactly = 1) { auth.solicitarRecuperacion(any()) }
    }

    @Test
    fun `el codigo solo acepta digitos y maximo seis`() {
        val vm = crear()
        vm.onCodigoChange("12a34-5678")
        assertEquals("123456", vm.ui.value.codigo)
    }

    @Test
    fun `paso 2 vacio muestra errores y no llama al repositorio`() = runTest {
        val vm = enPaso2()
        vm.restablecer()
        advanceUntilIdle()
        val e = vm.ui.value.erroresPaso2
        assertNotNull(e.codigo)
        assertNotNull(e.nuevaPassword)
        assertNotNull(e.confirmacion)
        coVerify(exactly = 0) { auth.restablecerPassword(any(), any(), any(), any()) }
    }

    @Test
    fun `escribir en el paso 2 limpia los errores`() = runTest {
        val vm = enPaso2()
        vm.restablecer()
        vm.onCodigoChange("1")
        vm.onNuevaPasswordChange("a")
        vm.onConfirmacionChange("b")
        val e = vm.ui.value.erroresPaso2
        assertNull(e.codigo)
        assertNull(e.nuevaPassword)
        assertNull(e.confirmacion)
    }

    @Test
    fun `restablecer correcto marca restablecido`() = runTest {
        coEvery { auth.restablecerPassword(any(), any(), any(), any()) } returns RestablecerResultado.Exito
        val vm = enPaso2()
        vm.onCodigoChange("123456")
        vm.onNuevaPasswordChange("nueva123")
        vm.onConfirmacionChange("nueva123")
        vm.restablecer()
        advanceUntilIdle()
        assertTrue(vm.ui.value.restablecido)
        coVerify(exactly = 1) { auth.restablecerPassword("ana@correo.cl", "123456", "nueva123", "nueva123") }
        vm.restablecer() // ya restablecido: no vuelve a llamar
        advanceUntilIdle()
        coVerify(exactly = 1) { auth.restablecerPassword(any(), any(), any(), any()) }
    }

    @Test
    fun `codigo incorrecto muestra el error del repositorio`() = runTest {
        coEvery { auth.restablecerPassword(any(), any(), any(), any()) } returns
            RestablecerResultado.Fallo(ErroresRestablecer(codigo = "El código ingresado no es válido o expiró"))
        val vm = enPaso2()
        vm.onCodigoChange("999999")
        vm.onNuevaPasswordChange("nueva123")
        vm.onConfirmacionChange("nueva123")
        vm.restablecer()
        advanceUntilIdle()
        assertEquals("El código ingresado no es válido o expiró", vm.ui.value.erroresPaso2.codigo)
        assertFalse(vm.ui.value.restablecido)
        assertFalse(vm.ui.value.cargando)
    }
}
