package cl.lacasajojo.app.data.repository

import cl.lacasajojo.app.data.DatosDemostracion
import cl.lacasajojo.app.data.dao.ProductoDao
import cl.lacasajojo.app.data.entity.CategoriaProducto
import cl.lacasajojo.app.data.entity.ProductoEntity
import cl.lacasajojo.app.data.remote.ApiResultado
import cl.lacasajojo.app.data.remote.CasaJoJoApi
import cl.lacasajojo.app.data.remote.aEntidad
import cl.lacasajojo.app.data.remote.aRequest
import cl.lacasajojo.app.data.remote.dto.ProductoDto
import cl.lacasajojo.app.data.remote.dto.ValorRequest
import cl.lacasajojo.app.data.remote.llamarApi
import cl.lacasajojo.app.data.remote.mensajeError
import cl.lacasajojo.app.util.ErroresProducto
import cl.lacasajojo.app.util.Validaciones
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Menú del día. Fuente de verdad: ms-productos. Room guarda la última copia (caché) para que el menú
 * se vea al instante y también sin conexión.
 *
 * Lectura: las pantallas observan Room y, mientras están abiertas, se refresca desde el servidor.
 * Escritura: primero el servidor; si responde OK, se actualiza Room (la pantalla cambia sola).
 */
class MenuRepository(
    private val productoDao: ProductoDao,
    private val api: CasaJoJoApi
) {

    private val _errorSincronizacion = MutableStateFlow<String?>(null)

    /** Último error al traer el menú del servidor (null si la última vez salió bien). */
    val errorSincronizacion: StateFlow<String?> = _errorSincronizacion.asStateFlow()

    /** Todos los productos, ordenados por categoría. Vista del administrador. */
    fun observarTodos(): Flow<List<ProductoEntity>> =
        cacheConRefresco(productoDao.observarTodos().map { ordenarPorCategoria(it) }) {
            refrescar(soloPublicados = false)
        }

    /** Solo los productos publicados. Vista del cliente: se refresca cada 30 s (cambios de stock). */
    fun observarPublicados(): Flow<List<ProductoEntity>> =
        cacheConRefresco(productoDao.observarPublicados().map { ordenarPorCategoria(it) }, cadaMs = 30_000) {
            refrescar(soloPublicados = true)
        }

    /** Trae el menú del servidor y reemplaza el caché. Devuelve true si funcionó. */
    suspend fun refrescar(soloPublicados: Boolean): Boolean {
        val r = llamarApi { api.listarProductos(publicados = soloPublicados) }
        _errorSincronizacion.value = r.mensajeError()
        if (r !is ApiResultado.Exito) return false
        productoDao.reemplazarTodos(r.datos.orEmpty().mapNotNull { it.aEntidad() })
        return true
    }

    suspend fun obtener(id: Long): ProductoEntity? = productoDao.obtenerPorId(id)

    /** Crea el producto (id = 0) o actualiza el existente, validando primero en el teléfono. */
    suspend fun guardar(
        id: Long,
        nombre: String,
        categoria: CategoriaProducto?,
        descripcion: String,
        precioTexto: String,
        disponible: Boolean,
        publicado: Boolean,
        fotoProducto: String? = null
    ): ProductoResultado {
        val errores = Validaciones.validarProducto(nombre, categoria, descripcion, precioTexto)
        val precio = precioTexto.trim().toIntOrNull()
        if (errores.hayErrores || categoria == null || precio == null) {
            return ProductoResultado.Invalido(errores)
        }
        val cuerpo = ProductoEntity(
            id = id,
            nombre = nombre.trim(),
            categoria = categoria,
            descripcion = descripcion.trim(),
            precio = precio,
            disponible = disponible,
            publicado = publicado,
            fotoProducto = fotoProducto
        ).aRequest()

        val r = llamarApi {
            if (id == 0L) api.crearProducto(cuerpo) else api.actualizarProducto(id, cuerpo)
        }
        return when (r) {
            is ApiResultado.Exito -> {
                guardarEnCache(r.datos)
                ProductoResultado.Exito(r.datos.id)
            }
            is ApiResultado.ErrorHttp ->
                if (r.codigo == 400 && r.errores.isNotEmpty()) {
                    ProductoResultado.Invalido(
                        ErroresProducto(
                            nombre = r.errores["nombre"],
                            categoria = r.errores["categoria"],
                            descripcion = r.errores["descripcion"],
                            precio = r.errores["precio"]
                        )
                    )
                } else {
                    ProductoResultado.Fallo(r.mensaje)
                }
            ApiResultado.SinConexion -> ProductoResultado.Fallo(r.mensajeError()!!)
        }
    }

    /** Elimina un producto del menú. Los pedidos anteriores NO se alteran (guardan su propia copia). */
    suspend fun eliminar(id: Long): Boolean {
        val r = llamarApi { api.eliminarProducto(id) }
        // 404: ya no existía en el servidor; igual se quita del caché.
        val ok = r is ApiResultado.Exito || (r is ApiResultado.ErrorHttp && r.codigo == 404)
        if (ok) productoDao.eliminarPorId(id)
        return ok
    }

    suspend fun cambiarPublicado(id: Long, publicado: Boolean): Boolean =
        actualizarCon(llamarApi { api.cambiarPublicado(id, ValorRequest(publicado)) })

    suspend fun cambiarDisponible(id: Long, disponible: Boolean): Boolean =
        actualizarCon(llamarApi { api.cambiarDisponible(id, ValorRequest(disponible)) })

    /**
     * Si el servidor no tiene productos, sube el menú de demostración.
     * Devuelve cuántos agregó (0 si ya había) o null si hubo un error.
     */
    suspend fun cargarMenuDemostracion(): Int? {
        val actual = llamarApi { api.listarProductos(publicados = false) }
        if (actual !is ApiResultado.Exito) return null
        if (actual.datos.orEmpty().isNotEmpty()) return 0
        var agregados = 0
        for (producto in DatosDemostracion.productos) {
            val r = llamarApi { api.crearProducto(producto.aRequest()) }
            if (r is ApiResultado.Exito) agregados++
        }
        refrescar(soloPublicados = false)
        return agregados
    }

    private suspend fun actualizarCon(r: ApiResultado<ProductoDto>): Boolean {
        if (r !is ApiResultado.Exito) return false
        guardarEnCache(r.datos)
        return true
    }

    private suspend fun guardarEnCache(dto: ProductoDto?) {
        dto?.aEntidad()?.let { productoDao.guardar(it) }
    }

    companion object {
        /** Orden de la minuta: por categoría y luego por nombre. */
        fun ordenarPorCategoria(productos: List<ProductoEntity>): List<ProductoEntity> =
            productos.sortedWith(
                compareBy<ProductoEntity>({ it.categoria.ordinal }, { it.nombre.lowercase() })
            )
    }
}
