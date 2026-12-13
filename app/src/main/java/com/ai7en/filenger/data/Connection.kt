package com.ai7en.filenger.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

object ConnType {
    const val FTP = "FTP"
    const val FTPS = "FTPS"
    const val SMB = "SMB"
    const val SFTP = "SFTP"
    const val WEBDAV = "WEBDAV"
}

/** TODO: пароль хранится открытым текстом — перенести в Android Keystore до релиза. */
@Entity(tableName = "connections")
data class ConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val host: String,
    val port: Int,
    val user: String,
    val password: String,
    val share: String = "",
    val domain: String = "",
)

@Dao
interface ConnectionDao {
    @Query("SELECT * FROM connections ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ConnectionEntity>>

    @Query("SELECT * FROM connections WHERE id = :id")
    suspend fun get(id: Long): ConnectionEntity?

    @Upsert
    suspend fun upsert(entity: ConnectionEntity)

    @Delete
    suspend fun delete(entity: ConnectionEntity)
}

@Database(entities = [ConnectionEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun connectionDao(): ConnectionDao
}
