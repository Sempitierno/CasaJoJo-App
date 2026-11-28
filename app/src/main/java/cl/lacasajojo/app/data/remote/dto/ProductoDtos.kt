package cl.lacasajojo.app.data.remote.dto

/** Producto tal como lo devuelve ms-productos (GET /api/productos). */
data class ProductoDto(
    val id: Long,
    val nombre: String,
    val categoria: String,
    val descripcion: String?,
    val precio: Int,
    val disponible: Boolean,
    val publicado: Boolean,
    val fotoProducto: String?
)

/** Cuerpo de POST /api/productos (crear) y PUT /api/productos/{id} (editar). */
data class ProductoRequest(
    val nombre: String,
    val categoria: String,
    val descripcion: String,
    val precio: Int,
    val disponible: Boolean,
    val publicado: Boolean,
    val fotoProducto: String?
)

/** Cuerpo de PATCH /api/productos/{id}/publicado y /disponible: {"valor": true} */
data class ValorRequest(
    val valor: Boolean
)
