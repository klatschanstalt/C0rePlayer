package com.c0replayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.c0replayer.core.database.entity.CategoryEntity
import com.c0replayer.core.database.entity.CategoryImport
import com.c0replayer.core.model.ContentKind
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT * FROM categories WHERE kind = :kind AND (:includeHidden OR isHidden = 0)
        ORDER BY COALESCE(customSortOrder, remoteOrder), name
        """,
    )
    fun observeByKind(kind: ContentKind, includeHidden: Boolean = false): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Upsert(entity = CategoryEntity::class)
    suspend fun upsertImports(items: List<CategoryImport>)

    @Query("UPDATE categories SET customName = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String?)

    @Query("UPDATE categories SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("UPDATE categories SET isLocked = :locked WHERE id = :id")
    suspend fun setLocked(id: Long, locked: Boolean)

    @Query("UPDATE categories SET customSortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int)

    /** Übernimmt eine vom Benutzer per Drag & Drop festgelegte Reihenfolge atomar. */
    @Transaction
    suspend fun applyOrder(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { index, id -> setSortOrder(id, index) }
    }

    @Query("SELECT id FROM categories WHERE isLocked = 1")
    fun observeLockedIds(): Flow<List<Long>>

    @Query("DELETE FROM categories WHERE sourceId = :sourceId AND kind = :kind AND syncToken != :syncToken")
    suspend fun deleteStale(sourceId: Long, kind: ContentKind, syncToken: Long): Int
}
