package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY sortOrder ASC, isDefault DESC, displayName ASC")
    fun getActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY sortOrder ASC, isDefault DESC, displayName ASC")
    suspend fun getActiveOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, isDefault DESC, displayName ASC")
    fun getAllCategoriesIncludingArchived(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, isDefault DESC, displayName ASC")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, isDefault DESC, displayName ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET isArchived = 1 WHERE name = :name AND isDefault = 0")
    suspend fun archive(name: String)

    @Query("UPDATE categories SET isArchived = 0 WHERE name = :name")
    suspend fun unarchive(name: String)

    @Query("UPDATE categories SET isArchived = 1 WHERE name = :name AND isDefault = 0")
    suspend fun delete(name: String)
}
