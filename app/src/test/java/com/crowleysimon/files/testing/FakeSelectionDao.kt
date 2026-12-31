package com.crowleysimon.files.testing

import com.crowleysimon.files.data.SelectionDao
import com.crowleysimon.files.data.SelectionEntity

/** In-memory payload journal for ViewModel tests; large-payload Room coverage stays in ArchitectureFixTest. */
class FakeSelectionDao : SelectionDao {
    private val rows = mutableMapOf<String, String>()
    override suspend fun save(entity: SelectionEntity) { rows[entity.id] = entity.paths }
    override suspend fun paths(id: String): String? = rows[id]
    override suspend fun delete(id: String) { rows -= id }
}
