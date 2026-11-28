package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.repository.AuthRepository
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class SesionViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val auth = mockk<AuthRepository>()

    @Test
    fun `al abrir esta cargando y luego resuelve sin sesion`() = runTest {
        every { auth.usuarioActual } returns flowOf(null)
        val vm = SesionViewModel(auth)
        assertEquals(EstadoSesion.Cargando, vm.estado.value)
        advanceUntilIdle()
        assertEquals(EstadoSesion.SinSesion, vm.estado.value)
    }

    @Test
    fun `con usuario guardado la sesion queda activa`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        val vm = SesionViewModel(auth)
        advanceUntilIdle()
        assertEquals(EstadoSesion.Activa(Datos.cliente), vm.estado.value)
    }

    @Test
    fun `guardar foto de perfil con sesion activa llama al repositorio`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        coEvery { auth.cambiarFotoPerfil(1L, "foto.jpg") } returns true
        val vm = SesionViewModel(auth)
        advanceUntilIdle()
        vm.guardarFotoPerfil("foto.jpg")
        advanceUntilIdle()
        coVerify(exactly = 1) { auth.cambiarFotoPerfil(1L, "foto.jpg") }
    }

    @Test
    fun `guardar foto sin sesion no hace nada`() = runTest {
        every { auth.usuarioActual } returns flowOf(null)
        val vm = SesionViewModel(auth)
        advanceUntilIdle()
        vm.guardarFotoPerfil("foto.jpg")
        advanceUntilIdle()
        coVerify(exactly = 0) { auth.cambiarFotoPerfil(any(), any()) }
    }

    @Test
    fun `cerrar sesion delega en el repositorio`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.cliente)
        every { auth.cerrarSesion() } just Runs
        val vm = SesionViewModel(auth)
        vm.cerrarSesion()
        verify(exactly = 1) { auth.cerrarSesion() }
    }
}
