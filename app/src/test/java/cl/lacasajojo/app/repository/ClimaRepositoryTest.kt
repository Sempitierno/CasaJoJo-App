package cl.lacasajojo.app.repository

import cl.lacasajojo.app.data.remote.MENSAJE_SIN_CONEXION
import cl.lacasajojo.app.data.remote.externa.ClimaActualDto
import cl.lacasajojo.app.data.remote.externa.OpenMeteoApi
import cl.lacasajojo.app.data.remote.externa.PronosticoDto
import cl.lacasajojo.app.data.repository.ClimaRepository
import cl.lacasajojo.app.data.repository.ClimaResultado
import cl.lacasajojo.app.util.Ubicacion
import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import retrofit2.Response
import java.io.IOException

class ClimaRepositoryTest {

    private val api = mockk<OpenMeteoApi>()
    private val repo = ClimaRepository(api)

    /** Respuesta real de ejemplo de Open-Meteo (recortada). */
    private val json = """
        {"latitude":-33.0,"longitude":-71.5,"timezone":"America/Santiago",
         "current_units":{"temperature_2m":"°C"},
         "current":{"time":"2026-11-28T16:30","interval":900,"temperature_2m":18.6,
                    "weather_code":2,"wind_speed_10m":14.4,"is_day":1}}
    """.trimIndent()

    @Test
    fun `el JSON de Open-Meteo se lee con los nombres correctos`() {
        val dto = Gson().fromJson(json, PronosticoDto::class.java)
        assertEquals(18.6, dto.current?.temperatura)
        assertEquals(2, dto.current?.codigo)
        assertEquals(14.4, dto.current?.viento)
        assertEquals(1, dto.current?.esDeDia)
    }

    @Test
    fun `respuesta correcta se convierte en clima`() = runTest {
        coEvery { api.climaActual(any(), any(), any(), any()) } returns
            Response.success(Gson().fromJson(json, PronosticoDto::class.java))
        val r = repo.climaDelLocal() as ClimaResultado.Exito
        assertEquals(19, r.clima.temperatura)
        assertEquals(14, r.clima.viento)
        assertEquals("Parcialmente nublado", r.clima.descripcion)
        coVerify { api.climaActual(Ubicacion.LATITUD, Ubicacion.LONGITUD, any(), any()) }
    }

    @Test
    fun `sin internet devuelve el mensaje de conexion`() = runTest {
        coEvery { api.climaActual(any(), any(), any(), any()) } throws IOException("sin red")
        assertEquals(ClimaResultado.Fallo(MENSAJE_SIN_CONEXION), repo.climaDelLocal())
    }

    @Test
    fun `error del servidor devuelve un fallo`() = runTest {
        coEvery { api.climaActual(any(), any(), any(), any()) } returns
            Response.error(500, "".toResponseBody())
        assertTrue(repo.climaDelLocal() is ClimaResultado.Fallo)
    }

    @Test
    fun `respuesta sin bloque current devuelve fallo`() = runTest {
        coEvery { api.climaActual(any(), any(), any(), any()) } returns
            Response.success(PronosticoDto(-33.0, -71.5, null))
        assertEquals(ClimaResultado.Fallo(ClimaRepository.MENSAJE_SIN_CLIMA), repo.climaDelLocal())
    }

    @Test
    fun `datos incompletos no generan clima`() {
        assertNull(ClimaRepository.aClima(ClimaActualDto(null, null, 2, 1.0, 1)))
        assertNull(ClimaRepository.aClima(ClimaActualDto(null, 15.0, null, 1.0, 1)))
        // Sin viento ni is_day: viento 0 y se asume de día
        val c = ClimaRepository.aClima(ClimaActualDto(null, 15.0, 0, null, null))!!
        assertEquals(0, c.viento)
        assertEquals("☀️", c.emoji)
    }

    @Test
    fun `codigos WMO se traducen`() {
        assertEquals("Despejado" to "☀️", ClimaRepository.describir(0, true))
        assertEquals("Despejado" to "🌙", ClimaRepository.describir(0, false))
        assertEquals("Nublado", ClimaRepository.describir(3).first)
        assertEquals("Neblina", ClimaRepository.describir(45).first)
        assertEquals("Llovizna", ClimaRepository.describir(53).first)
        assertEquals("Lluvia", ClimaRepository.describir(63).first)
        assertEquals("Lluvia", ClimaRepository.describir(81).first)
        assertEquals("Nieve", ClimaRepository.describir(73).first)
        assertEquals("Tormenta", ClimaRepository.describir(95).first)
        assertEquals("Variable", ClimaRepository.describir(4).first)
    }

    @Test
    fun `la sugerencia depende de la lluvia y la temperatura`() {
        assertTrue(ClimaRepository.sugerir(20.0, 61).startsWith("Día de lluvia"))
        assertTrue(ClimaRepository.sugerir(20.0, 96).startsWith("Día de lluvia"))
        assertTrue(ClimaRepository.sugerir(28.0, 0).startsWith("Hace calor"))
        assertTrue(ClimaRepository.sugerir(8.0, 0).startsWith("Hace frío"))
        assertTrue(ClimaRepository.sugerir(18.0, 1).startsWith("Buen día"))
    }
}
