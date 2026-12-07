package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PetDao {
    @Query("SELECT * FROM pet_state WHERE id = 1")
    fun observePetState(): Flow<PetStateEntity?>

    @Query("SELECT * FROM pet_state WHERE id = 1")
    suspend fun getPetStateOnce(): PetStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPetState(state: PetStateEntity)

    @Query("SELECT itemId FROM unlocked_items")
    fun observeUnlockedItemIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedItems(items: List<UnlockedItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedItem(item: UnlockedItemEntity)

    @Query("SELECT * FROM mini_game_scores")
    fun observeScores(): Flow<List<MiniGameScoreEntity>>

    @Query("SELECT * FROM mini_game_scores WHERE gameId = :gameId")
    suspend fun getScoreOnce(gameId: String): MiniGameScoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScore(score: MiniGameScoreEntity)
}
