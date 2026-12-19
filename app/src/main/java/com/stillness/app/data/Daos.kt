package com.stillness.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY appLabel COLLATE NOCASE")
    fun observeAll(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules")
    suspend fun getAll(): List<RuleEntity>

    @Query("SELECT * FROM rules WHERE id = :id")
    suspend fun getById(id: Long): RuleEntity?

    @Query("SELECT * FROM rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): RuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RuleEntity): Long

    @Delete
    suspend fun delete(rule: RuleEntity)

    @Query("UPDATE rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM rules")
    suspend fun deleteAll()
}

@Dao
interface LogDao {
    @Insert
    suspend fun insert(log: BlockLogEntity)

    @Query("SELECT * FROM block_logs WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<BlockLogEntity>>

    @Query("SELECT * FROM block_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<BlockLogEntity>>

    @Query("SELECT * FROM block_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<BlockLogEntity>

    @Query("DELETE FROM block_logs WHERE timestamp < :ts")
    suspend fun deleteOlderThan(ts: Long)

    @Query("DELETE FROM block_logs")
    suspend fun deleteAll()
}

@Dao
interface UsageDao {
    @Query("SELECT * FROM daily_usage WHERE date = :date AND packageName = :pkg")
    suspend fun get(date: String, pkg: String): DailyUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(usage: DailyUsageEntity)

    @Query("SELECT * FROM daily_usage WHERE date = :date")
    fun observeDay(date: String): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage")
    suspend fun getAll(): List<DailyUsageEntity>

    @Query("DELETE FROM daily_usage WHERE date < :date")
    suspend fun deleteBefore(date: String)

    @Query("DELETE FROM daily_usage")
    suspend fun deleteAll()
}
