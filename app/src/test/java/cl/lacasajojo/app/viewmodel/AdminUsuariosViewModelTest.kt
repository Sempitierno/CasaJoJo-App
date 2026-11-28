package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import cl.lacasajojo.app.data.repository.AuthRepository
import cl.lacasajojo.app.data.repository.UsuarioRepository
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AdminUsuariosViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val repo = mockk<UsuarioRepository>()
    private val auth = mockk<AuthRepository>()

    private fun usuario(id: Long, rol: Rol) = UsuarioEntity(
        id = id, nombreCompleto = "Usuario $id", correo = "u$id@correo.cl",
        rol = rol, claveHash = "x", creadoEn = 0L
    )

    private val admin = usuario(2L, Rol.ADMINISTRADOR)
    private val cliente = usuario(1L, Rol.CLIENTE)

    private fun TestScope.crear(): AdminUsuariosViewModel {
        every { auth.usuarioActual } returns flowOf(Datos.admin)
        coEvery { repo.obtenerUsuarios() } returns (listOf(cliente, admin) to null)
        val vm = AdminUsuariosViewModel(repo, auth)
        advanceUntilIdle()
        return vm
    }

    @Test
    fun `empieza cargando y luego muestra los usuarios`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.admin)
        coEvery { repo.obtenerUsuarios() } returns (listOf(cliente, admin) to null)
        val vm = AdminUsuariosViewModel(repo, auth)
        assertTrue(vm.ui.value.cargando)
        advanceUntilIdle()
        assertFalse(vm.ui.value.cargando)
        assertEquals(listOf(cliente, admin), vm.ui.value.usuarios)
        assertEquals(2L, vm.ui.value.usuarioActualId)
        assertNull(vm.ui.value.error)
    }

    @Test
    fun `si la lista falla muestra el error y reintentar lo limpia`() = runTest {
        every { auth.usuarioActual } returns flowOf(Datos.admin)
        coEvery { repo.obtenerUsuarios() } returns (emptyList<UsuarioEntity>() to "Sin conexión")
        val vm = AdminUsuariosViewModel(repo, auth)
        advanceUntilIdle()
        assertEquals("Sin conexión", vm.ui.value.error)
        vm.descartarError()
        assertNull(vm.ui.value.error)
    }

    @Test
    fun `cambiar rol recarga la lista`() = runTest {
        val vm = crear()
        val cocinero = cliente.copy(rol = Rol.COCINERO)
        coEvery { repo.cambiarRol(1L, Rol.COCINERO) } returns null
        coEvery { repo.obtenerUsuarios() } returns (listOf(cocinero, admin) to null)
        vm.cambiarRol(1L, Rol.COCINERO)
        advanceUntilIdle()
        assertEquals(Rol.COCINERO, vm.ui.value.usuarios.first().rol)
    }

    @Test
    fun `si el servidor rechaza el cambio muestra el error y no recarga`() = runTest {
        val vm = crear()
        coEvery { repo.cambiarRol(any(), any()) } returns "Debe quedar al menos un administrador"
        coEvery { repo.eliminarPorId(any()) } returns "No se puede eliminar un usuario que tiene pedidos registrados"
        vm.cambiarRol(1L, Rol.CAJERO)
        advanceUntilIdle()
        assertEquals("Debe quedar al menos un administrador", vm.ui.value.error)
        vm.eliminarUsuario(1L)
        advanceUntilIdle()
        assertEquals("No se puede eliminar un usuario que tiene pedidos registrados", vm.ui.value.error)
        coVerify(exactly = 1) { repo.obtenerUsuarios() } // solo la carga inicial
    }

    @Test
    fun `si la recarga falla conserva la lista anterior`() = runTest {
        val vm = crear()
        coEvery { repo.eliminarPorId(1L) } returns null
        coEvery { repo.obtenerUsuarios() } returns (emptyList<UsuarioEntity>() to "Sin conexión")
        vm.eliminarUsuario(1L)
        advanceUntilIdle()
        assertEquals(listOf(cliente, admin), vm.ui.value.usuarios)
        assertEquals("Sin conexión", vm.ui.value.error)
    }

    @Test
    fun `el administrador no puede cambiar su propio rol ni eliminarse`() = runTest {
        val vm = crear()
        vm.cambiarRol(2L, Rol.CLIENTE)
        vm.eliminarUsuario(2L)
        advanceUntilIdle()
        coVerify(exactly = 0) { repo.cambiarRol(any(), any()) }
        coVerify(exactly = 0) { repo.eliminarPorId(any()) }
    }

    @Test
    fun `eliminar otro usuario recarga la lista`() = runTest {
        val vm = crear()
        coEvery { repo.eliminarPorId(1L) } returns null
        coEvery { repo.obtenerUsuarios() } returns (listOf(admin) to null)
        vm.eliminarUsuario(1L)
        advanceUntilIdle()
        assertEquals(listOf(admin), vm.ui.value.usuarios)
    }
}
