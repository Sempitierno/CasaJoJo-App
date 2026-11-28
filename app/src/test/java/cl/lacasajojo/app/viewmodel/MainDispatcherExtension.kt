package cl.lacasajojo.app.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/**
 * Los ViewModels usan viewModelScope, que corre en Dispatchers.Main (el hilo de la pantalla).
 * En un test de JVM ese hilo no existe, así que antes de cada test lo cambiamos por un
 * dispatcher de prueba, y al terminar lo dejamos como estaba.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherExtension(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : BeforeEachCallback, AfterEachCallback {
    override fun beforeEach(context: ExtensionContext?) = Dispatchers.setMain(dispatcher)
    override fun afterEach(context: ExtensionContext?) = Dispatchers.resetMain()
}
