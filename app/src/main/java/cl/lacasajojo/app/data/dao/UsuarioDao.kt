package cl.lacasajojo.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import cl.lacasajojo.app.data.entity.PerfilUsuario
import cl.lacasajojo.app.data.entity.Rol
import cl.lacasajojo.app.data.entity.UsuarioEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UsuarioDao {

    /** Falla con SQLiteConstraintException si el correo ya existe (índice único NOCASE). */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(usuario: UsuarioEntity): Long

    /** El correo se compara sin distinguir mayúsculas (la columna usa collation NOCASE). */
    @Query("SELECT * FROM usuarios WHERE correo = :correo LIMIT 1")
    suspend fun buscarPorCorreo(correo: String): UsuarioEntity?

    @Query("SELECT id, nombreCompleto, correo, rol, fotoPerfil FROM usuarios WHERE id = :id LIMIT 1")
    fun observarPerfil(id: Long): Flow<PerfilUsuario?>

    @Query("SELECT id, nombreCompleto, correo, rol, fotoPerfil FROM usuarios WHERE id = :id LIMIT 1")
    suspend fun obtenerPerfil(id: Long): PerfilUsuario?

    /** Guarda (o quita, con null) la foto de perfil. Devuelve las filas modificadas. */
    @Query("UPDATE usuarios SET fotoPerfil = :foto WHERE id = :id")
    suspend fun actualizarFotoPerfil(id: Long, foto: String?): Int

    @Query("UPDATE usuarios SET claveHash = :nuevoHash WHERE id = :id")
    suspend fun actualizarClave(id: Long, nuevoHash: String): Int

    @Query("UPDATE usuarios SET nombreCompleto = :nombre, correo = :correo WHERE id = :id")
    suspend fun actualizarDatos(id: Long, nombre: String, correo: String): Int

    @Query("UPDATE usuarios SET rol = :rol WHERE id = :id")
    suspend fun actualizarRol(id: Long, rol: Rol): Int

    @Query("DELETE FROM usuarios WHERE id = :id")
    suspend fun eliminarPorId(id: Long): Int

    @Query("SELECT COUNT(*) FROM usuarios")
    suspend fun contar(): Int

    @Update
    suspend fun actualizar(usuario: UsuarioEntity)

    @Delete
    suspend fun eliminar(usuario: UsuarioEntity)

    @Query("SELECT * FROM usuarios ORDER BY id DESC")
    suspend fun obtenerUsuarios(): List<UsuarioEntity>
}