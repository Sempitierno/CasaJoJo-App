package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.CambioPasswordResultado
import cl.lacasajojo.app.data.repository.PerfilResultado
import cl.lacasajojo.app.util.ErroresCambioPassword
import cl.lacasajojo.app.util.ErroresPerfil
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class PerfilViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()

    private fun TestScope.crear(conSesion: Boolean = true): PerfilViewModel {
        every { auth.usuarioActual } returns flowOf(if (conSesion) Datos.cliente else null)
        val vm = PerfilViewModel(auth)
        advanceUntilIdle()
        return vm
    }

    private fun PerfilViewModel.llenarClaves() {
        onPasswordActualChange("secreto1")
        onPasswordNuevaChange("nueva123")
        onConfirmacionPasswordChange("nueva123")
    }

    @Test
    fun `carga los datos del usuario con sesion`() = runTest {
        val ui = crear().ui.value
        assertEquals(Datos.cliente, ui.usuario)
        assertEquals("Ana Pérez", ui.nombre)
        assertEquals("ana@correo.cl", ui.correo)
    }

    @Test
    fun `sin sesion no hace nada al guardar`() = runTest {
        val vm = crear(conSesion = false)
        assertNull(vm.ui.value.usuario)
        vm.guardarPerfil()
        vm.cambiarPassword()
        vm.guardarFoto("foto.jpg")
        advanceUntilIdle()
        coVerify(exactly = 0) { auth.actualizarPerfil(any(), any(), any()) }
        coVerify(exactly = 0) { auth.cambiarPassword(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { auth.cambiarFotoPerfil(any(), any()) }
    }

    @Test
    fun `datos invalidos muestran errores y no llaman al repositorio`() = runTest {
        val vm = crear()
        vm.onNombreChange("")
        vm.onCorreoChange("sin-arroba")
        vm.guardarPerfil()
        advanceUntilIdle()
        assertNotNull(vm.ui.value.erroresPerfil.nombre)
        assertNotNull(vm.ui.value.erroresPerfil.correo)
        coVerify(exactly = 0) { auth.actualizarPerfil(any(), any(), any()) }
        vm.onNombreChange("Ana")
        vm.onCorreoChange("ana@correo.cl")
        assertNull(vm.ui.value.erroresPerfil.nombre)
        assertNull(vm.ui.value.erroresPerfil.correo)
    }

    @Test
    fun `guardar perfil correcto actualiza los datos y muestra exito`() = runTest {
        val nuevo = Datos.cliente.copy(nombreCompleto = "Ana María", correo = "anam@correo.cl")
        coEvery { auth.actualizarPerfil(1L, "Ana María", "anam@correo.cl") } returns PerfilResultado.Exito(nuevo)
        val vm = crear()
        vm.onNombreChange("Ana María")
        vm.onCorreoChange("anam@correo.cl")
        vm.guardarPerfil()
        advanceUntilIdle()
        val ui = vm.ui.value
        assertEquals(nuevo, ui.usuario)
        assertEquals("Datos del perfil actualizados", ui.mensajeExito)
        assertFalse(ui.guardandoPerfil)
    }

    @Test
    fun `correo duplicado muestra el error del repositorio`() = runTest {
        coEvery { auth.actualizarPerfil(any(), any(), any()) } returns
            PerfilResultado.Fallo(ErroresPerfil(correo = "Ya existe una cuenta"), "general")
        val vm = crear()
        vm.guardarPerfil()
        advanceUntilIdle()
        assertEquals("Ya existe una cuenta", vm.ui.value.erroresPerfil.correo)
        assertEquals("general", vm.ui.value.errorGeneral)
        assertFalse(vm.ui.value.guardandoPerfil)
    }

    @Test
    fun `guardar perfil dos veces seguidas llama una sola vez`() = runTest {
        coEvery { auth.actualizarPerfil(any(), any(), any()) } returns PerfilResultado.Exito(Datos.cliente)
        val vm = crear()
        vm.guardarPerfil()
        vm.guardarPerfil()
        advanceUntilIdle()
        coVerify(exactly = 1) { auth.actualizarPerfil(any(), any(), any()) }
    }

    @Test
    fun `claves vacias muestran errores y escribir los limpia`() = runTest {
        val vm = crear()
        vm.cambiarPassword()
        advanceUntilIdle()
        val e = vm.ui.value.erroresPassword
        assertNotNull(e.actual)
        assertNotNull(e.nueva)
        assertNotNull(e.confirmacion)
        coVerify(exactly = 0) { auth.cambiarPassword(any(), any(), any(), any(), any()) }
        vm.llenarClaves()
        val l = vm.ui.value.erroresPassword
        assertNull(l.actual)
        assertNull(l.nueva)
        assertNull(l.confirmacion)
    }

    @Test
    fun `cambiar clave correcto limpia los campos`() = runTest {
        coEvery { auth.cambiarPassword(any(), any(), any(), any(), any()) } returns CambioPasswordResultado.Exito
        val vm = crear()
        vm.llenarClaves()
        vm.cambiarPassword()
        vm.cambiarPassword() // segunda pulsación ignorada mientras guarda
        advanceUntilIdle()
        val ui = vm.ui.value
        assertEquals("", ui.passwordActual)
        assertEquals("", ui.passwordNueva)
        assertEquals("", ui.confirmacionPassword)
        assertEquals("Contraseña actualizada correctamente", ui.mensajeExito)
        coVerify(exactly = 1) { auth.cambiarPassword(1L, "ana@correo.cl", "secreto1", "nueva123", "nueva123") }
    }

    @Test
    fun `clave actual incorrecta muestra el error`() = runTest {
        coEvery { auth.cambiarPassword(any(), any(), any(), any(), any()) } returns
            CambioPasswordResultado.Fallo(ErroresCambioPassword(actual = "La contraseña actual no es correcta"))
        val vm = crear()
        vm.llenarClaves()
        vm.cambiarPassword()
        advanceUntilIdle()
        assertEquals("La contraseña actual no es correcta", vm.ui.value.erroresPassword.actual)
        assertFalse(vm.ui.value.guardandoPassword)
    }

    @Test
    fun `guardar foto actualiza el perfil solo si se guardo`() = runTest {
        coEvery { auth.cambiarFotoPerfil(1L, "ok.jpg") } returns true
        coEvery { auth.cambiarFotoPerfil(1L, "mal.jpg") } returns false
        val vm = crear()
        vm.guardarFoto("mal.jpg")
        advanceUntilIdle()
        assertNull(vm.ui.value.usuario?.fotoPerfil)
        vm.guardarFoto("ok.jpg")
        advanceUntilIdle()
        assertEquals("ok.jpg", vm.ui.value.usuario?.fotoPerfil)
        assertEquals("Foto de perfil actualizada", vm.ui.value.mensajeExito)
    }

    @Test
    fun `avisar error lo muestra`() = runTest {
        val vm = crear()
        vm.avisarError("Sin cámara")
        assertEquals("Sin cámara", vm.ui.value.errorGeneral)
    }
}
