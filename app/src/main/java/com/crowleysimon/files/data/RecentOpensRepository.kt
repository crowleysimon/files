package com.crowleysimon.files.data

import com.crowleysimon.files.di.ApplicationScope
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Singleton
class RecentOpensRepository @Inject constructor(
    private val dao: RecentOpenDao,
    private val clock: Clock,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    fun recordInBackground(paths: List<String>) {
        if (paths.isEmpty()) return
        val at = clock.millis()
        appScope.launch { dao.upsertBatch(paths.distinct().mapIndexed { index, path -> RecentOpenEntity(path, at + index) }) }
    }

    suspend fun recordNow(paths: List<String>, at: Long = clock.millis()) {
        dao.upsertBatch(paths.distinct().mapIndexed { index, path -> RecentOpenEntity(path, at + index) })
    }

    /** Sole writer for open history to serialize bounded retention operations. */
    suspend fun recordOpens(entries: Map<String, Long>) {
        dao.upsertBatch(entries.toList().map { (path, at) -> RecentOpenEntity(path, at) })
    }

    fun all(): Flow<List<RecentOpenEntity>> = dao.allFlow()

    suspend fun reconcileAfterOperation(
        kind: String,
        destination: String?,
        sources: List<String>,
        succeeded: List<String>,
        partial: List<String> = emptyList(),
    ) {
        val time = clock.millis()
        when (kind) {
            "DELETE" -> sources.intersect((succeeded + partial).toSet()).forEach { dao.deleteUnder(it) }
            "MOVE", "COPY" -> {
                val dir = destination ?: return
                val entries = sources.filter { it in succeeded || it in partial }.associate { source ->
                    val target = java.io.File(dir, java.io.File(source).name).absolutePath
                    if (kind == "MOVE") dao.moveUnder(source, target)
                    target to time
                }
                dao.upsertBatch(entries.map { (path, at) -> RecentOpenEntity(path, at) })
            }
        }
    }

    suspend fun move(oldPrefix: String, newPrefix: String) {
        if (oldPrefix != newPrefix) dao.moveUnder(oldPrefix, newPrefix)
    }

    suspend fun rename(oldPath: String, newPath: String) { if (oldPath != newPath) dao.rename(oldPath, newPath) }
    suspend fun forget(paths: List<String>) { paths.forEach { dao.delete(it) } }
    suspend fun forgetUnder(path: String) { dao.deleteUnder(path) }
    suspend fun clear() = dao.clear()
}
