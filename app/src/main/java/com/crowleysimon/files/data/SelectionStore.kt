package com.crowleysimon.files.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.crowleysimon.files.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Entity(tableName = "selection_payloads")
data class SelectionEntity(@PrimaryKey val id: String, val paths: String)

@Dao
interface SelectionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: SelectionEntity)

    @Query("SELECT paths FROM selection_payloads WHERE id = :id")
    suspend fun paths(id: String): String?

    @Query("DELETE FROM selection_payloads WHERE id = :id")
    suspend fun delete(id: String)
}

@Singleton
class SelectionStore @Inject constructor(
    private val dao: SelectionDao,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun write(id: String, paths: Collection<String>) = withContext(io) {
        dao.save(SelectionEntity(id, PathPayload.encode(paths)))
    }

    suspend fun read(id: String): List<String> = withContext(io) {
        dao.paths(id)?.let { payload -> runCatching { PathPayload.decode(payload) }.getOrDefault(emptyList()) }.orEmpty()
    }
}

/** Length prefixing supports every valid filename character, including commas/newlines. */
object PathPayload {
    fun encode(paths: Collection<String>): String = buildString {
        paths.distinct().forEach { append(it.length).append(':').append(it) }
    }

    fun decode(value: String): List<String> {
        val result = mutableListOf<String>()
        var offset = 0
        while (offset < value.length) {
            val colon = value.indexOf(':', offset)
            require(colon > offset) { "Malformed path payload" }
            val length = value.substring(offset, colon).toIntOrNull()?.takeIf { it >= 0 }
                ?: error("Malformed path length")
            val start = colon + 1
            val end = start.toLong() + length.toLong()
            require(end <= value.length.toLong()) { "Truncated path payload" }
            result += value.substring(start, end.toInt())
            offset = end.toInt()
        }
        return result
    }
}
