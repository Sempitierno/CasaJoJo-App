package cl.lacasajojo.app.viewmodel

import cl.lacasajojo.app.data.repository.Clima
import cl.lacasajojo.app.data.repository.ClimaRepository
import cl.lacasajojo.app.data.repository.ClimaResultado
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ClimaViewModelTest {

    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val repo = mockk<ClimaRepository>()
    private val clima = Clima(18, 12, "Despejado", "☀️", "Buen día para retirar tu almuerzo en el local.")

    @Test
    fun `empieza cargando y luego muestra el clima`() = runTest {
        coEvery { repo.climaDelLocal() } returns ClimaResultado.Exito(clima)
        val vm = ClimaViewModel(repo)
        assertEquals(ClimaUiState.Cargando, vm.ui.value)
        advanceUntilIdle()
        assertEquals(ClimaUiState.Exito(clima), vm.ui.value)
    }

    @Test
    fun `si falla muestra el mensaje y reintentar vuelve a consultar`() = runTest {
        coEvery { repo.climaDelLocal() } returns ClimaResultado.Fallo("Sin conexión")
        val vm = ClimaViewModel(repo)
        advanceUntilIdle()
        assertEquals(ClimaUiState.Error("Sin conexión"), vm.ui.value)

        coEvery { repo.climaDelLocal() } returns ClimaResultado.Exito(clima)
        vm.cargar()
        assertEquals(ClimaUiState.Cargando, vm.ui.value)
        advanceUntilIdle()
        assertEquals(ClimaUiState.Exito(clima), vm.ui.value)
        coVerify(exactly = 2) { repo.climaDelLocal() }
    }
}
