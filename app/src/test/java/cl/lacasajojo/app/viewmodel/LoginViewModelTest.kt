package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.LoginResultado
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

class LoginViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()

    private fun crear() = LoginViewModel(auth)

    @Test
    fun `estado inicial vacio y sin cargar`() {
        val ui = crear().ui.value
        assertEquals("", ui.correo)
        assertEquals("", ui.password)
        assertFalse(ui.cargando)
        assertNull(ui.autenticado)
        assertNull(ui.errorGeneral)
    }

    @Test
    fun `escribir correo y clave actualiza el estado`() {
        val vm = crear()
        vm.onCorreoChange("ana@correo.cl")
        vm.onPasswordChange("secreto1")
        assertEquals("ana@correo.cl", vm.ui.value.correo)
        assertEquals("secreto1", vm.ui.value.password)
    }

    @Test
    fun `campos vacios muestran errores y no llaman al repositorio`() = runTest {
        val vm = crear()
        vm.iniciarSesion()
        advanceUntilIdle()
        assertNotNull(vm.ui.value.errorCorreo)
        assertNotNull(vm.ui.value.errorPassword)
        assertFalse(vm.ui.value.cargando)
        coVerify(exactly = 0) { auth.iniciarSesion(any(), any()) }
    }

    @Test
    fun `correo invalido muestra error de correo`() = runTest {
        val vm = crear()
        vm.onCorreoChange("esto-no-es-correo")
        vm.onPasswordChange("secreto1")
        vm.iniciarSesion()
        advanceUntilIdle()
        assertNotNull(vm.ui.value.errorCorreo)
        assertNull(vm.ui.value.errorPassword)
        coVerify(exactly = 0) { auth.iniciarSesion(any(), any()) }
    }

    @Test
    fun `escribir despues de un error limpia los errores`() = runTest {
        val vm = crear()
        vm.iniciarSesion()
        vm.onCorreoChange("a")
        vm.onPasswordChange("b")
        assertNull(vm.ui.value.errorCorreo)
        assertNull(vm.ui.value.errorPassword)
    }

    @Test
    fun `inicio de sesion correcto deja el rol autenticado`() = runTest {
        coEvery { auth.iniciarSesion("ana@correo.cl", "secreto1") } returns LoginResultado.Exito(Datos.cliente)
        val vm = crear()
        vm.onCorreoChange("ana@correo.cl")
        vm.onPasswordChange("secreto1")
        vm.iniciarSesion()
        assertTrue(vm.ui.value.cargando)
        advanceUntilIdle()
        assertEquals(Rol.CLIENTE, vm.ui.value.autenticado)
        assertFalse(vm.ui.value.cargando)
        coVerify(exactly = 1) { auth.iniciarSesion("ana@correo.cl", "secreto1") }
    }

    @Test
    fun `credenciales incorrectas muestran el mensaje del repositorio`() = runTest {
        coEvery { auth.iniciarSesion(any(), any()) } returns LoginResultado.Fallo("Correo o contraseña incorrectos")
        val vm = crear()
        vm.onCorreoChange("ana@correo.cl")
        vm.onPasswordChange("mala")
        vm.iniciarSesion()
        advanceUntilIdle()
        assertEquals("Correo o contraseña incorrectos", vm.ui.value.errorGeneral)
        assertNull(vm.ui.value.autenticado)
        assertFalse(vm.ui.value.cargando)
    }

    @Test
    fun `pulsar dos veces solo llama una vez al repositorio`() = runTest {
        coEvery { auth.iniciarSesion(any(), any()) } returns LoginResultado.Exito(Datos.admin)
        val vm = crear()
        vm.onCorreoChange("admin@correo.cl")
        vm.onPasswordChange("secreto1")
        vm.iniciarSesion()
        vm.iniciarSesion()
        advanceUntilIdle()
        vm.iniciarSesion() // ya autenticado: tampoco hace nada
        advanceUntilIdle()
        assertEquals(Rol.ADMINISTRADOR, vm.ui.value.autenticado)
        coVerify(exactly = 1) { auth.iniciarSesion(any(), any()) }
    }
}
