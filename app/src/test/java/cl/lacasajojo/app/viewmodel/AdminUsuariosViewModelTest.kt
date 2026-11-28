package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.dao.UsuarioDao
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.repository.AuthRepository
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AdminUsuariosViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val dao = mockk<UsuarioDao>()
    private val auth = mockk<AuthRepository>()

    private fun usuario(id: Long, rol: Rol) = UsuarioEntity(
        id = id, nombreCompleto = "Usuario $id", correo = "u$id@correo.cl",
        rol = rol, claveHash = "x", creadoEn = 0L
    )

    private val admin = usuario(2L, Rol.ADMINISTRADOR)
    private val cliente = usuario(1L, Rol.CLIENTE)

    private fun TestScope.crear(): AdminUsuariosViewModel {
        every { auth.usuarioActual } returns flowOf(Datos.admin)
        coEvery { dao.obtenerUsuarios() } returns listOf(cliente, admin)
        val vm = AdminUsuariosViewModel(dao, auth)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `empieza cargando y luego muestra los usuarios`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.admin)
        coEvery { dao.obtenerUsuarios() } returns listOf(cliente, admin)
        val vm = AdminUsuariosViewModel(dao, auth)
        assertTrue(vm.ui.value.cargando)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertEquals(listOf(cliente, admin), vm.ui.value.usuarios)
        assertEquals(2L, vm.ui.value.usuarioActualId)
    }

    @Test
    fun `cambiar rol recarga la lista`() = runTest {
        val vm = crear()
        val cocinero = cliente.copy(rol = Rol.COCINERO)
        coEvery { dao.actualizarRol(1L, Rol.COCINERO) } returns 1
        coEvery { dao.obtenerUsuarios() } returns listOf(cocinero, admin)
        vm.cambiarRol(1L, Rol.COCINERO)
        advanceUntilIdle()
        assertEquals(Rol.COCINERO, vm.ui.value.usuarios.first().rol)
    }

    @Test
    fun `si no cambia ninguna fila no recarga`() = runTest {
        val vm = crear()
        coEvery { dao.actualizarRol(any(), any()) } returns 0
        coEvery { dao.eliminarPorId(any()) } returns 0
        vm.cambiarRol(1L, Rol.CAJERO)
        vm.eliminarUsuario(1L)
        advanceUntilIdle()
        coVerify(exactly = 1) { dao.obtenerUsuarios() } // solo la carga inicial
    }

    @Test
    fun `el administrador no puede cambiar su propio rol ni eliminarse`() = runTest {
        val vm = crear()
        vm.cambiarRol(2L, Rol.CLIENTE)
        vm.eliminarUsuario(2L)
        advanceUntilIdle()
        coVerify(exactly = 0) { dao.actualizarRol(any(), any()) }
        coVerify(exactly = 0) { dao.eliminarPorId(any()) }
    }

    @Test
    fun `eliminar otro usuario recarga la lista`() = runTest {
        val vm = crear()
        coEvery { dao.eliminarPorId(1L) } returns 1
        coEvery { dao.obtenerUsuarios() } returns listOf(admin)
        vm.eliminarUsuario(1L)
        advanceUntilIdle()
        assertEquals(listOf(admin), vm.ui.value.usuarios)
    }
}
