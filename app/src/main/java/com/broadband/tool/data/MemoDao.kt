package com.broadband.tool.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoDao {

    @Query("SELECT * FROM memos ORDER BY is_done ASC, updated_at DESC")
    fun getAllMemos(): Flow<List<MemoEntity>>

    @Query("SELECT * FROM memos WHERE is_done = 0 ORDER BY updated_at DESC")
    fun getActiveMemos(): Flow<List<MemoEntity>>

    @Query("SELECT * FROM memos WHERE is_done = 1 ORDER BY updated_at DESC")
    fun getDoneMemos(): Flow<List<MemoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memo: MemoEntity): Long

    @Update
    suspend fun update(memo: MemoEntity)

    @Delete
    suspend fun delete(memo: MemoEntity)

    @Query("DELETE FROM memos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memos WHERE is_done = 1")
    suspend fun deleteAllDone()

    @Query("SELECT COUNT(*) FROM memos")
    fun getCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM memos WHERE is_done = 0")
    fun getActiveCount(): Flow<Int>
}
