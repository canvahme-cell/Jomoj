package com.jomoj.app.data

import android.content.Context
import com.jomoj.app.engine.CloneEngine
import com.jomoj.app.engine.EngineResult
import kotlinx.coroutines.flow.Flow

val BadgeColors = listOf(
    0xFFA78BFA, // violet
    0xFF60A5FA, // blue
    0xFF4ADE80, // green
    0xFFFBBF24, // amber
    0xFFF472B6, // pink
    0xFFF87171, // red
    0xFF22D3EE, // cyan
    0xFFFB923C, // orange
)

class CloneRepository(
    private val context: Context,
    private val dao: CloneDao,
    private val engine: CloneEngine,
) {
    val clones: Flow<List<Clone>> = dao.observeAll()
    fun clone(id: Long): Flow<Clone?> = dao.observe(id)
    suspend fun get(id: Long): Clone? = dao.get(id)

    /** The clone running as engine user [userId] of [packageName], if any. */
    suspend fun find(packageName: String, userId: Int): Clone? =
        dao.all().firstOrNull { it.packageName == packageName && it.engineUserId == userId }

    /** Creates a new, independent clone of [packageName]. There is no limit. */
    suspend fun create(packageName: String, name: String? = null): Result<Clone> {
        // Engine user ids start at 1; each clone gets its own.
        val userId = dao.maxUserId() + 1
        val number = dao.maxNumberFor(packageName) + 1
        when (val r = engine.install(packageName, userId)) {
            is EngineResult.Error -> return Result.failure(IllegalStateException(r.message))
            EngineResult.Ok -> Unit
        }
        val clone = Clone(
            packageName = packageName,
            engineUserId = userId,
            displayName = name?.takeIf { it.isNotBlank() } ?: "#$number",
            number = number,
            badgeColor = BadgeColors[(dao.all().size) % BadgeColors.size],
        )
        val id = dao.insert(clone)
        syncPolicy()
        return Result.success(clone.copy(id = id))
    }

    suspend fun update(clone: Clone) {
        dao.update(clone)
        syncPolicy()
    }

    suspend fun delete(clone: Clone) {
        engine.remove(clone.packageName, clone.engineUserId)
        dao.delete(clone)
        syncPolicy()
    }

    suspend fun markOpened(clone: Clone) = dao.update(clone.copy(lastOpenedAt = System.currentTimeMillis()))

    suspend fun syncPolicy() {
        ClonePolicyFile.write(context, dao.all()) { engine.appLabel(it) }
    }
}
