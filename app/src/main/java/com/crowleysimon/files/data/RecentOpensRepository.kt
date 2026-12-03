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
        appScope.launch {
            paths.distinct().forEach { path -> dao.upsert(RecentOpenEntity(path, at)) }
        }
    }

    suspend fun recordNow(paths: List<String>, at: Long = clock.millis()) {
        paths.distinct().forEach { path -> dao.upsert(RecentOpenEntity(path, at)) }
    }

    fun all(): Flow<List<RecentOpenEntity>> = dao.allFlow()

    suspend fun rename(oldPath: String, newPath: String) {
        if (oldPath != newPath) dao.rename(oldPath, newPath)
    }

    suspend fun move(oldPrefix: String, newPrefix: String) {
        if (oldPrefix != newPrefix) dao.moveUnder(oldPrefix, newPrefix)
    }

    suspend fun forget(paths: List<String>) {
        paths.forEach { dao.delete(it) }
    }

    suspend fun forgetUnder(path: String) {
        dao.deleteUnder(path)
    }

    suspend fun clear() = dao.clear()
}
