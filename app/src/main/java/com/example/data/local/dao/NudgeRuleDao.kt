package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.model.RelationshipCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface NudgeRuleDao {

    @Query("SELECT * FROM nudge_rules ORDER BY isPaused ASC, nextTriggerAt ASC")
    fun observeAllRules(): Flow<List<NudgeRuleEntity>>

    @Query("SELECT * FROM nudge_rules WHERE relationshipCategory = :category ORDER BY isPaused ASC, nextTriggerAt ASC")
    fun observeByCategory(category: RelationshipCategory): Flow<List<NudgeRuleEntity>>

    @Query("SELECT * FROM nudge_rules WHERE isPaused = 0 ORDER BY nextTriggerAt ASC")
    fun observeActiveRules(): Flow<List<NudgeRuleEntity>>

    @Query("SELECT * FROM nudge_rules WHERE isPaused = 0 ORDER BY nextTriggerAt ASC")
    suspend fun getActiveRulesSync(): List<NudgeRuleEntity>

    @Query("SELECT * FROM nudge_rules WHERE isPaused = 0 AND nextTriggerAt > 0 AND nextTriggerAt <= :nowMillis ORDER BY nextTriggerAt ASC")
    suspend fun getDueActiveRulesSync(nowMillis: Long): List<NudgeRuleEntity>

    @Query("SELECT * FROM nudge_rules WHERE id = :id LIMIT 1")
    suspend fun getRuleById(id: Long): NudgeRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: NudgeRuleEntity): Long

    @Update
    suspend fun update(rule: NudgeRuleEntity)

    @Query("UPDATE nudge_rules SET isPaused = :isPaused, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPaused(
        id: Long,
        isPaused: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE nudge_rules SET lastSentAt = :sentAt, nextTriggerAt = :nextTriggerAt, updatedAt = :sentAt WHERE id = :id")
    suspend fun markTriggered(
        id: Long,
        sentAt: Long,
        nextTriggerAt: Long,
    )

    @Query("DELETE FROM nudge_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM nudge_rules")
    suspend fun deleteAll()
}
