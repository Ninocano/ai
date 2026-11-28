package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.memory.ConversationSummary
import com.example.core.memory.MemoryItem
import com.example.core.memory.MemoryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Room foundation entity prepared in Step 1.
 */
@Entity(tableName = "assistant_foundation_records")
data class AssistantFoundationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tag: String,
    val createdAtEpochMs: Long
)

@Dao
interface AssistantFoundationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: AssistantFoundationEntity)

    @Query("DELETE FROM assistant_foundation_records")
    suspend fun clearAllRecords()
}

/**
 * STEP 6 Local Memory Room Entity (`memory_items`).
 */
@Entity(tableName = "memory_items")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val typeName: String,
    val memoryKey: String,
    val memoryValue: String,
    val importance: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String,
    val expiresAt: Long?
) {
    fun toDomain(): MemoryItem {
        val resolvedType = MemoryType.entries.firstOrNull { it.name == typeName }
            ?: MemoryType.USER_FACT
        return MemoryItem(
            id = id,
            type = resolvedType,
            key = memoryKey,
            value = memoryValue,
            importance = importance,
            createdAt = createdAt,
            updatedAt = updatedAt,
            source = source,
            expiresAt = expiresAt
        )
    }

    companion object {
        fun fromDomain(item: MemoryItem): MemoryEntity {
            return MemoryEntity(
                id = item.id,
                typeName = item.type.name,
                memoryKey = item.key,
                memoryValue = item.value,
                importance = item.importance,
                createdAt = item.createdAt,
                updatedAt = item.updatedAt,
                source = item.source,
                expiresAt = item.expiresAt
            )
        }
    }
}

/**
 * STEP 6 Conversation Summary Room Entity (`conversation_summaries`).
 */
@Entity(tableName = "conversation_summaries")
data class ConversationSummaryEntity(
    @PrimaryKey val id: String,
    val topic: String,
    val importantDecisions: String,
    val unresolvedTasks: String,
    val relevantContext: String,
    val turnCount: Int,
    val createdAt: Long
) {
    fun toDomain(): ConversationSummary {
        return ConversationSummary(
            id = id,
            topic = topic,
            importantDecisions = importantDecisions,
            unresolvedTasks = unresolvedTasks,
            relevantContext = relevantContext,
            turnCount = turnCount,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(summary: ConversationSummary): ConversationSummaryEntity {
            return ConversationSummaryEntity(
                id = summary.id,
                topic = summary.topic,
                importantDecisions = summary.importantDecisions,
                unresolvedTasks = summary.unresolvedTasks,
                relevantContext = summary.relevantContext,
                turnCount = summary.turnCount,
                createdAt = summary.createdAt
            )
        }
    }
}

/**
 * STEP 6 Room DAO for local-first Memory & Conversation Summaries.
 */
@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memory_items ORDER BY importance DESC, updatedAt DESC")
    suspend fun getAllMemories(): List<MemoryEntity>

    @Query("SELECT * FROM memory_items WHERE id = :id LIMIT 1")
    suspend fun getMemoryById(id: String): MemoryEntity?

    @Query("SELECT * FROM memory_items WHERE LOWER(memoryKey) = LOWER(:key) LIMIT 1")
    suspend fun getMemoryByKey(key: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: MemoryEntity)

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteMemoryById(id: String)

    @Query("DELETE FROM memory_items WHERE expiresAt IS NOT NULL AND expiresAt <= :nowMs")
    suspend fun deleteExpiredMemories(nowMs: Long)

    @Query("DELETE FROM memory_items")
    suspend fun clearAllMemories()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversationSummary(entity: ConversationSummaryEntity)

    @Query("SELECT * FROM conversation_summaries ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getLatestConversationSummaries(limit: Int = 3): List<ConversationSummaryEntity>

    @Query("DELETE FROM conversation_summaries")
    suspend fun clearAllConversationSummaries()
}

/**
 * Fast in-memory implementation of [MemoryDao] for deterministic unit testing
 * while sharing the exact same interface as Room.
 */
class InMemoryMemoryDao : MemoryDao {
    private val itemsFlow = MutableStateFlow<List<MemoryEntity>>(emptyList())
    private val summaries = mutableListOf<ConversationSummaryEntity>()

    override fun observeAllMemories(): Flow<List<MemoryEntity>> =
        itemsFlow.asStateFlow().map { list -> list.sortedByDescending { it.updatedAt } }

    override suspend fun getAllMemories(): List<MemoryEntity> =
        itemsFlow.value.sortedWith(
            compareByDescending<MemoryEntity> { it.importance }.thenByDescending { it.updatedAt }
        )

    override suspend fun getMemoryById(id: String): MemoryEntity? =
        itemsFlow.value.firstOrNull { it.id == id }

    override suspend fun getMemoryByKey(key: String): MemoryEntity? =
        itemsFlow.value.firstOrNull { it.memoryKey.equals(key, ignoreCase = true) }

    override suspend fun upsertMemory(entity: MemoryEntity) {
        val filtered = itemsFlow.value.filterNot { it.id == entity.id }
        itemsFlow.value = listOf(entity) + filtered
    }

    override suspend fun deleteMemoryById(id: String) {
        itemsFlow.value = itemsFlow.value.filterNot { it.id == id }
    }

    override suspend fun deleteExpiredMemories(nowMs: Long) {
        itemsFlow.value = itemsFlow.value.filterNot { entity ->
            entity.expiresAt != null && entity.expiresAt <= nowMs
        }
    }

    override suspend fun clearAllMemories() {
        itemsFlow.value = emptyList()
    }

    override suspend fun insertConversationSummary(entity: ConversationSummaryEntity) {
        summaries.removeAll { it.id == entity.id }
        summaries.add(0, entity)
    }

    override suspend fun getLatestConversationSummaries(limit: Int): List<ConversationSummaryEntity> {
        return summaries.sortedByDescending { it.createdAt }.take(limit)
    }

    override suspend fun clearAllConversationSummaries() {
        summaries.clear()
    }
}

@Database(
    entities = [
        AssistantFoundationEntity::class,
        MemoryEntity::class,
        ConversationSummaryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CapkidiDatabase : RoomDatabase() {
    abstract fun foundationDao(): AssistantFoundationDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        @Volatile
        private var INSTANCE: CapkidiDatabase? = null

        fun getInstance(context: Context): CapkidiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CapkidiDatabase::class.java,
                    "capkidi_foundation.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
