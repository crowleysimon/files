package com.crowleysimon.files.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "file_operations")
data class OperationEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val destination: String?,
    val createdAt: Long,
    val state: String = OperationStatus.PENDING,
    val cancelRequested: Boolean = false,
)

@Entity(tableName = "file_operation_entries", primaryKeys = ["operation_id", "ordinal"])
data class OperationEntryEntity(
    @ColumnInfo(name = "operation_id") val operationId: String,
    val ordinal: Int,
    val source: String,
    val target: String?,
    val stage: String?,
    val directory: Boolean,
    /** Identity of the source when selected; cleanup must revalidate it. */
    val identity: String,
    val state: String = EntryStatus.PENDING,
    val error: String? = null,
    /** Per-descendant identities for directory cleanup; null records fail closed. */
    val cleanupManifest: String? = null,
    /** Identity of the staged copy, preserved by its atomic commit rename. */
    val committedIdentity: String? = null,
)

object OperationStatus {
    const val PENDING = "PENDING"
    const val RUNNING = "RUNNING"
    const val CANCELLING = "CANCELLING"
    const val DONE = "DONE"
    const val CANCELLED = "CANCELLED"
}

object EntryStatus {
    const val PENDING = "PENDING"
    const val STAGING = "STAGING"
    const val STAGED = "STAGED"
    const val COMMITTING = "COMMITTING"
    const val TARGET_COMMITTED = "TARGET_COMMITTED"
    const val SOURCE_CLEANUP = "SOURCE_CLEANUP"
    const val SUCCEEDED = "SUCCEEDED"
    const val PARTIAL = "PARTIAL"
    const val FAILED = "FAILED"
}

data class OperationWithEntries(
    val operation: OperationEntity,
    val entries: List<OperationEntryEntity>,
)

@Dao
interface OperationDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOperation(operation: OperationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntries(entries: List<OperationEntryEntity>)

    @Query("SELECT * FROM file_operations WHERE id = :id")
    suspend fun operation(id: String): OperationEntity?

    @Query("SELECT * FROM file_operation_entries WHERE operation_id = :id ORDER BY ordinal")
    suspend fun entries(id: String): List<OperationEntryEntity>

    @Query("SELECT * FROM file_operation_entries WHERE operation_id = :id ORDER BY ordinal")
    fun observeEntries(id: String): Flow<List<OperationEntryEntity>>

    @Query("SELECT * FROM file_operations WHERE id = :id")
    fun observeOperation(id: String): Flow<OperationEntity?>

    @Query("SELECT id FROM file_operations WHERE state NOT IN (:terminal)")
    suspend fun incompleteIds(terminal: List<String> = listOf(OperationStatus.DONE, OperationStatus.CANCELLED)): List<String>

    @Query("UPDATE file_operations SET state = :state WHERE id = :id")
    suspend fun updateState(id: String, state: String)

    @Query("UPDATE file_operations SET cancelRequested = 1, state = :state WHERE id = :id AND state NOT IN (:terminal)")
    suspend fun requestCancel(id: String, state: String = OperationStatus.CANCELLING, terminal: List<String> = listOf(OperationStatus.DONE, OperationStatus.CANCELLED))

    @Query("UPDATE file_operation_entries SET state = :state, error = :error WHERE operation_id = :id AND ordinal = :ordinal")
    suspend fun updateEntry(id: String, ordinal: Int, state: String, error: String? = null)

    @Query("UPDATE file_operation_entries SET state = 'COMMITTING', error = NULL, committedIdentity = :identity, cleanupManifest = :cleanupManifest WHERE operation_id = :id AND ordinal = :ordinal")
    suspend fun prepareCommit(id: String, ordinal: Int, identity: String, cleanupManifest: String?)

    @Query("DELETE FROM file_operations WHERE id = :id")
    suspend fun deleteOperation(id: String)

    @Query("DELETE FROM file_operation_entries WHERE operation_id = :id")
    suspend fun deleteEntries(id: String)

    @Transaction
    suspend fun create(operation: OperationEntity, entries: List<OperationEntryEntity>) {
        insertOperation(operation)
        insertEntries(entries)
    }

    @Transaction
    suspend fun read(id: String): OperationWithEntries? = operation(id)?.let { op ->
        OperationWithEntries(op, entries(id))
    }

    @Transaction
    suspend fun acknowledge(id: String) {
        deleteEntries(id)
        deleteOperation(id)
    }
}
