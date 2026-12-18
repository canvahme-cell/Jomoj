package com.jomoj.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CloneDao {
    @Query("SELECT * FROM clones ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<Clone>>

    @Query("SELECT * FROM clones")
    suspend fun all(): List<Clone>

    @Query("SELECT * FROM clones WHERE id = :id")
    fun observe(id: Long): Flow<Clone?>

    @Query("SELECT * FROM clones WHERE id = :id")
    suspend fun get(id: Long): Clone?

    @Query("SELECT COALESCE(MAX(engineUserId), 0) FROM clones")
    suspend fun maxUserId(): Int

    @Query("SELECT COALESCE(MAX(number), 0) FROM clones WHERE packageName = :pkg")
    suspend fun maxNumberFor(pkg: String): Int

    @Insert
    suspend fun insert(clone: Clone): Long

    @Update
    suspend fun update(clone: Clone)

    @Delete
    suspend fun delete(clone: Clone)
}
