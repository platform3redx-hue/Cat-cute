package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PetRepository
import com.example.model.MiniGameType
import com.example.model.RoomType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PetRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PetRepository(db.petDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches AI Talking Cat`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AI Talking Cat", appName)
    }

    @Test
    fun `pet repository initializes switches rooms and unlocks wardrobe items`() = runTest {
        repository.ensureInitialized()
        val initial = repository.petStatsFlow.first()
        assertEquals(RoomType.LIVING_ROOM, initial.currentRoom)
        assertEquals(120, initial.coins)

        repository.switchRoom(RoomType.KITCHEN)
        assertEquals(RoomType.KITCHEN, repository.petStatsFlow.first().currentRoom)

        val boughtCrown = repository.purchaseAndEquipItem("hat_crown")
        assertTrue(boughtCrown)
        val afterCrown = repository.petStatsFlow.first()
        assertEquals("hat_crown", afterCrown.hatId)
        assertEquals(30, afterCrown.coins)

        val tooExpensive = repository.purchaseAndEquipItem("cloth_astronaut")
        assertFalse(tooExpensive)

        repository.recordMiniGameResult(MiniGameType.BALL_CATCH.id, score = 150, coinsEarned = 25)
        val afterGame = repository.petStatsFlow.first()
        assertEquals(55, afterGame.coins)
    }
}
