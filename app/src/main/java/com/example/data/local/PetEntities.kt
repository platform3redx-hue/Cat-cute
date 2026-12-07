package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pet_state")
data class PetStateEntity(
    @PrimaryKey val id: Int = 1,
    val hunger: Int = 82,
    val happiness: Int = 88,
    val energy: Int = 85,
    val hygiene: Int = 90,
    val coins: Int = 120,
    val xp: Int = 20,
    val level: Int = 1,
    val currentRoom: String = "living_room",
    val furId: String = "fur_ginger",
    val outfitId: String = "cloth_hoodie",
    val hatId: String = "hat_none",
    val glassesId: String = "glass_none",
    val shoesId: String = "shoe_none",
    val graphicsQuality: String = "high",
    val onlineAiEnabled: Boolean = true,
    val isSleeping: Boolean = false,
    val lastUpdatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "unlocked_items")
data class UnlockedItemEntity(
    @PrimaryKey val itemId: String,
    val unlockedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "mini_game_scores")
data class MiniGameScoreEntity(
    @PrimaryKey val gameId: String,
    val highScore: Int = 0,
    val gamesPlayed: Int = 0,
)
