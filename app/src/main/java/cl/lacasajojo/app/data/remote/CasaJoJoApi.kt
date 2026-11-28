package cl.lacasajojo.app.data.remote

import cl.lacasajojo.app.data.remote.dto.ActualizarPerfilRequest
import cl.lacasajojo.app.data.remote.dto.CambiarPasswordRequest
import cl.lacasajojo.app.data.remote.dto.CambiarRolRequest
import cl.lacasajojo.app.data.remote.dto.CrearPedidoRequest
import cl.lacasajojo.app.data.remote.dto.EstadoRequest
import cl.lacasajojo.app.data.remote.dto.FotoRequest
import cl.lacasajojo.app.data.remote.dto.LoginRequest
import cl.lacasajojo.app.data.remote.dto.LoginResponse
import cl.lacasajojo.app.data.remote.dto.PedidoDto
import cl.lacasajojo.app.data.remote.dto.ProductoDto
import cl.lacasajojo.app.data.remote.dto.ProductoRequest
import cl.lacasajojo.app.data.remote.dto.RecuperarRequest
import cl.lacasajojo.app.data.remote.dto.RecuperarResponse
import cl.lacasajojo.app.data.remote.dto.RegistroRequest
import cl.lacasajojo.app.data.remote.dto.RestablecerRequest
import cl.lacasajojo.app.data.remote.dto.UsuarioDto
import cl.lacasajojo.app.data.remote.dto.ValorRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato con NUESTROS microservicios (a través del gateway, puerto 8080).
 *
 * Retrofit genera la implementación de esta interfaz en tiempo de ejecución: cada función es una
 * petición HTTP. Las anotaciones dicen el método (@GET, @POST...) y la ruta; @Body es el JSON que
 * se envía, @Path reemplaza {id} en la ruta y @Query agrega ?clave=valor.
 *
 * Todas son "suspend": se llaman desde corrutinas y Retrofit las ejecuta fuera del hilo principal.
 * Devuelven Response<T> para poder leer el código HTTP (200, 400, 401...) y el cuerpo de error.
 *
 * Las rutas NO empiezan con "/" porque se concatenan a la URL base (que termina en "/").
 */
interface CasaJoJoApi {

    // ---------- ms-usuarios ----------

    @POST("api/auth/login")
    suspend fun login(@Body cuerpo: LoginRequest): Response<LoginResponse>

    @POST("api/auth/registro")
    suspend fun registrar(@Body cuerpo: RegistroRequest): Response<UsuarioDto>

    @GET("api/auth/yo")
    suspend fun yo(): Response<UsuarioDto>

    @PATCH("api/usuarios/{id}/foto")
    suspend fun cambiarFotoPerfil(@Path("id") id: Long, @Body cuerpo: FotoRequest): Response<UsuarioDto>

    /** Recuperar contraseña, paso 1: genera un código de 6 dígitos (vence en 15 minutos). */
    @POST("api/auth/recuperar")
    suspend fun recuperar(@Body cuerpo: RecuperarRequest): Response<RecuperarResponse>

    /** Recuperar contraseña, paso 2: código + contraseña nueva. */
    @POST("api/auth/restablecer")
    suspend fun restablecer(@Body cuerpo: RestablecerRequest): Response<Map<String, String>>

    /** Mi perfil: el propio usuario (o el administrador) cambia nombre y correo. */
    @PUT("api/usuarios/{id}")
    suspend fun actualizarPerfil(@Path("id") id: Long, @Body cuerpo: ActualizarPerfilRequest): Response<UsuarioDto>

    /** Mi perfil: cambiar contraseña (pide la actual). Responde 204 sin cuerpo. */
    @PUT("api/usuarios/{id}/password")
    suspend fun cambiarPassword(@Path("id") id: Long, @Body cuerpo: CambiarPasswordRequest): Response<Unit>

    /** Solo administrador: lista de usuarios. */
    @GET("api/usuarios")
    suspend fun listarUsuarios(): Response<List<UsuarioDto>>

    /** Solo administrador: asigna el rol (por ejemplo COCINERO o CAJERO). */
    @PATCH("api/usuarios/{id}/rol")
    suspend fun cambiarRol(@Path("id") id: Long, @Body cuerpo: CambiarRolRequest): Response<UsuarioDto>

    /** Solo administrador. */
    @DELETE("api/usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: Long): Response<Unit>

    // ---------- ms-productos ----------

    /** publicados = true: menú del cliente. false: menú completo (solo personal). */
    @GET("api/productos")
    suspend fun listarProductos(@Query("publicados") publicados: Boolean): Response<List<ProductoDto>>

    @POST("api/productos")
    suspend fun crearProducto(@Body cuerpo: ProductoRequest): Response<ProductoDto>

    @PUT("api/productos/{id}")
    suspend fun actualizarProducto(@Path("id") id: Long, @Body cuerpo: ProductoRequest): Response<ProductoDto>

    @PATCH("api/productos/{id}/publicado")
    suspend fun cambiarPublicado(@Path("id") id: Long, @Body cuerpo: ValorRequest): Response<ProductoDto>

    @PATCH("api/productos/{id}/disponible")
    suspend fun cambiarDisponible(@Path("id") id: Long, @Body cuerpo: ValorRequest): Response<ProductoDto>

    @DELETE("api/productos/{id}")
    suspend fun eliminarProducto(@Path("id") id: Long): Response<Unit>

    // ---------- ms-pedidos ----------

    /** El backend filtra según el token: el cliente recibe solo sus pedidos; el personal, todos. */
    @GET("api/pedidos")
    suspend fun listarPedidos(): Response<List<PedidoDto>>

    @POST("api/pedidos")
    suspend fun crearPedido(@Body cuerpo: CrearPedidoRequest): Response<PedidoDto>

    @PATCH("api/pedidos/{id}/estado")
    suspend fun cambiarEstado(@Path("id") id: String, @Body cuerpo: EstadoRequest): Response<PedidoDto>

    @PATCH("api/pedidos/{id}/notificado")
    suspend fun marcarNotificado(@Path("id") id: String, @Body cuerpo: EstadoRequest): Response<PedidoDto>

    @PATCH("api/pedidos/{id}/foto")
    suspend fun asignarFotoPedido(@Path("id") id: String, @Body cuerpo: FotoRequest): Response<PedidoDto>
}
