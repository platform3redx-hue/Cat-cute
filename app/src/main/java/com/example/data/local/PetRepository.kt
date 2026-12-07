package com.example.data.local

import com.example.model.CatStatsUi
import com.example.model.CustomizationCategory
import com.example.model.GraphicsQuality
import com.example.model.RoomType
import com.example.model.WardrobeCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PetRepository(private val petDao: PetDao) {

    val petStatsFlow: Flow<CatStatsUi> = petDao.observePetState().map { entity ->
        if (entity == null) {
            CatStatsUi()
        } else {
            CatStatsUi(
                hunger = entity.hunger,
                happiness = entity.happiness,
                energy = entity.energy,
                hygiene = entity.hygiene,
                coins = entity.coins,
                xp = entity.xp,
                level = entity.level,
                currentRoom = RoomType.fromId(entity.currentRoom),
                furId = entity.furId,
                outfitId = entity.outfitId,
                hatId = entity.hatId,
                glassesId = entity.glassesId,
                shoesId = entity.shoesId,
                graphicsQuality = GraphicsQuality.fromId(entity.graphicsQuality),
                onlineAiEnabled = entity.onlineAiEnabled,
                isSleeping = entity.isSleeping,
            )
        }
    }

    val unlockedItemIdsFlow: Flow<Set<String>> = petDao.observeUnlockedItemIds().map { it.toSet() }

    val miniGameScoresFlow: Flow<Map<String, MiniGameScoreEntity>> =
        petDao.observeScores().map { list -> list.associateBy { it.gameId } }

    suspend fun ensureInitialized() {
        val existing = petDao.getPetStateOnce()
        if (existing == null) {
            petDao.upsertPetState(PetStateEntity())
        } else {
            // Apply gentle offline time decay (capped so the pet stays fun to play with)
            val now = System.currentTimeMillis()
            val elapsedHours = ((now - existing.lastUpdatedAt) / 3_600_000L).toInt().coerceIn(0, 6)
            if (elapsedHours > 0) {
                val energyDelta = if (existing.isSleeping) elapsedHours * 12 else -elapsedHours * 3
                petDao.upsertPetState(
                    existing.copy(
                        hunger = (existing.hunger - elapsedHours * 4).coerceIn(15, 100),
                        happiness = (existing.happiness - elapsedHours * 3).coerceIn(20, 100),
                        energy = (existing.energy + energyDelta).coerceIn(15, 100),
                        hygiene = (existing.hygiene - elapsedHours * 2).coerceIn(20, 100),
                        lastUpdatedAt = now,
                    ),
                )
            }
        }
        val starterItems = WardrobeCatalog.items
            .filter { it.price == 0 }
            .map { UnlockedItemEntity(itemId = it.id) }
        petDao.insertUnlockedItems(starterItems)
    }

    suspend fun updateStats(transform: (PetStateEntity) -> PetStateEntity) {
        val current = petDao.getPetStateOnce() ?: PetStateEntity()
        val updated = transform(current).let { s ->
            val totalXp = s.xp
            val computedLevel = 1 + (totalXp / 100)
            s.copy(
                hunger = s.hunger.coerceIn(0, 100),
                happiness = s.happiness.coerceIn(0, 100),
                energy = s.energy.coerceIn(0, 100),
                hygiene = s.hygiene.coerceIn(0, 100),
                coins = s.coins.coerceAtLeast(0),
                level = computedLevel,
                lastUpdatedAt = System.currentTimeMillis(),
            )
        }
        petDao.upsertPetState(updated)
    }

    suspend fun switchRoom(room: RoomType) {
        updateStats { it.copy(currentRoom = room.id, isSleeping = if (room != RoomType.BEDROOM) false else it.isSleeping) }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        updateStats { it.copy(graphicsQuality = quality.id) }
    }

    suspend fun setOnlineAiEnabled(enabled: Boolean) {
        updateStats { it.copy(onlineAiEnabled = enabled) }
    }

    suspend fun unlockAndEquipItem(itemId: String): Boolean {
        val item = WardrobeCatalog.byId(itemId) ?: return false
        val state = petDao.getPetStateOnce() ?: PetStateEntity()
        petDao.insertUnlockedItem(UnlockedItemEntity(itemId = itemId))
        val updatedState = when (item.category) {
            CustomizationCategory.FUR -> state.copy(furId = item.id)
            CustomizationCategory.CLOTHES -> state.copy(outfitId = item.id)
            CustomizationCategory.HATS -> state.copy(hatId = item.id)
            CustomizationCategory.GLASSES -> state.copy(glassesId = item.id)
            CustomizationCategory.SHOES -> state.copy(shoesId = item.id)
        }
        petDao.upsertPetState(updatedState.copy(lastUpdatedAt = System.currentTimeMillis()))
        return true
    }

    suspend fun purchaseAndEquipItem(itemId: String): Boolean {
        val item = WardrobeCatalog.byId(itemId) ?: return false
        val state = petDao.getPetStateOnce() ?: PetStateEntity()
        if (state.coins < item.price) return false
        petDao.insertUnlockedItem(UnlockedItemEntity(itemId = itemId))
        val updated = when (item.category) {
            CustomizationCategory.FUR -> state.copy(furId = item.id, coins = state.coins - item.price)
            CustomizationCategory.CLOTHES -> state.copy(outfitId = item.id, coins = state.coins - item.price)
            CustomizationCategory.HATS -> state.copy(hatId = item.id, coins = state.coins - item.price)
            CustomizationCategory.GLASSES -> state.copy(glassesId = item.id, coins = state.coins - item.price)
            CustomizationCategory.SHOES -> state.copy(shoesId = item.id, coins = state.coins - item.price)
        }
        petDao.upsertPetState(updated.copy(lastUpdatedAt = System.currentTimeMillis()))
        return true
    }

    suspend fun recordMiniGameResult(gameId: String, score: Int, coinsEarned: Int) {
        val existing = petDao.getScoreOnce(gameId)
        val newHigh = maxOf(existing?.highScore ?: 0, score)
        val played = (existing?.gamesPlayed ?: 0) + 1
        petDao.upsertScore(MiniGameScoreEntity(gameId = gameId, highScore = newHigh, gamesPlayed = played))
        updateStats {
            it.copy(
                coins = it.coins + coinsEarned,
                happiness = it.happiness + 10,
                energy = it.energy - 8,
                xp = it.xp + 15,
            )
        }
    }
}
