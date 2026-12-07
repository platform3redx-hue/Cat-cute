package com.example.model

enum class RoomType(
    val id: String,
    val displayName: String,
    val subtitle: String,
) {
    LIVING_ROOM("living_room", "Living Room", "Cozy Play Lounge"),
    BEDROOM("bedroom", "Bedroom", "Dreamy Nap Corner"),
    BATHROOM("bathroom", "Bathroom", "Bubbly Spa Time"),
    KITCHEN("kitchen", "Kitchen", "Yummy Treats & Milk"),
    GARDEN("garden", "Garden", "Sunny Backyard"),
    ;

    companion object {
        fun fromId(id: String): RoomType = entries.firstOrNull { it.id == id } ?: LIVING_ROOM
    }
}

enum class CatExpression {
    NEUTRAL,
    HAPPY,
    LAUGHING,
    TALKING,
    SURPRISED,
    SLEEPY,
    LOVING,
    HUNGRY,
}

enum class CatAction {
    IDLE,
    WALK,
    JUMP,
    DANCE,
    LAUGH,
    SLEEP,
    EAT,
    DRINK,
    BATH,
    BRUSH,
    POKE,
    PET_HEAD,
    PET_BELLY,
    TALK,
    MIMIC,
}

enum class GraphicsQuality(val id: String, val label: String, val segments: Int, val particleMultiplier: Float) {
    LOW("low", "Low (Battery Saver)", 10, 0.45f),
    MEDIUM("medium", "Medium (Balanced)", 16, 0.75f),
    HIGH("high", "High (Ultra Smooth)", 24, 1.0f),
    ;

    companion object {
        fun fromId(id: String): GraphicsQuality = entries.firstOrNull { it.id == id } ?: HIGH
    }
}

enum class VoiceMode {
    AI_CONVERSATION,
    REPEAT_AFTER_ME,
}

enum class SpeechLanguageHint(val label: String, val bcp47: String?) {
    AUTO("Auto", null),
    ENGLISH("English", "en-US"),
    HINDI("हिन्दी", "hi-IN"),
    BHOJPURI("भोजपुरी", "hi-IN"),
}

enum class CustomizationCategory(val label: String) {
    FUR("Fur"),
    CLOTHES("Clothes"),
    HATS("Hats"),
    GLASSES("Glasses"),
    SHOES("Shoes"),
}

data class CustomizationItem(
    val id: String,
    val name: String,
    val category: CustomizationCategory,
    val price: Int,
    val primaryColorRgb: FloatArray,
    val secondaryColorRgb: FloatArray = floatArrayOf(1f, 1f, 1f),
    val styleKey: String = id,
)

object WardrobeCatalog {
    val items: List<CustomizationItem> = listOf(
        // Fur Colors
        CustomizationItem("fur_ginger", "Ginger Tabby", CustomizationCategory.FUR, 0, floatArrayOf(0.95f, 0.54f, 0.22f), floatArrayOf(1.0f, 0.87f, 0.74f)),
        CustomizationItem("fur_snow", "Snow Cloud", CustomizationCategory.FUR, 40, floatArrayOf(0.96f, 0.96f, 0.98f), floatArrayOf(1.0f, 0.82f, 0.86f)),
        CustomizationItem("fur_tuxedo", "Tuxedo Midnight", CustomizationCategory.FUR, 60, floatArrayOf(0.18f, 0.19f, 0.24f), floatArrayOf(0.96f, 0.96f, 0.98f)),
        CustomizationItem("fur_siamese", "Caramel Cream", CustomizationCategory.FUR, 80, floatArrayOf(0.92f, 0.82f, 0.68f), floatArrayOf(0.36f, 0.24f, 0.17f)),
        CustomizationItem("fur_lavender", "Dream Lavender", CustomizationCategory.FUR, 110, floatArrayOf(0.71f, 0.61f, 0.94f), floatArrayOf(0.95f, 0.91f, 1.0f)),
        CustomizationItem("fur_mint", "Mint Berry", CustomizationCategory.FUR, 140, floatArrayOf(0.34f, 0.82f, 0.76f), floatArrayOf(0.93f, 0.99f, 0.97f)),

        // Clothes / Outfits
        CustomizationItem("cloth_none", "Natural Fur", CustomizationCategory.CLOTHES, 0, floatArrayOf(0f, 0f, 0f), styleKey = "none"),
        CustomizationItem("cloth_hoodie", "Coral Hoodie", CustomizationCategory.CLOTHES, 0, floatArrayOf(1.0f, 0.42f, 0.29f), floatArrayOf(1.0f, 0.95f, 0.9f)),
        CustomizationItem("cloth_denim", "Ocean Vest", CustomizationCategory.CLOTHES, 50, floatArrayOf(0.20f, 0.49f, 0.87f), floatArrayOf(0.95f, 0.83f, 0.25f)),
        CustomizationItem("cloth_royal", "Royal Cape", CustomizationCategory.CLOTHES, 120, floatArrayOf(0.55f, 0.17f, 0.65f), floatArrayOf(1.0f, 0.80f, 0.20f)),
        CustomizationItem("cloth_astronaut", "Space Suit", CustomizationCategory.CLOTHES, 160, floatArrayOf(0.92f, 0.95f, 0.98f), floatArrayOf(0.16f, 0.65f, 0.92f)),

        // Hats
        CustomizationItem("hat_none", "No Hat", CustomizationCategory.HATS, 0, floatArrayOf(0f, 0f, 0f), styleKey = "none"),
        CustomizationItem("hat_cap", "Sporty Cap", CustomizationCategory.HATS, 35, floatArrayOf(0.14f, 0.64f, 0.93f), floatArrayOf(1f, 1f, 1f)),
        CustomizationItem("hat_crown", "Golden Crown", CustomizationCategory.HATS, 90, floatArrayOf(1.0f, 0.78f, 0.12f), floatArrayOf(0.92f, 0.18f, 0.42f)),
        CustomizationItem("hat_wizard", "Starry Wizard", CustomizationCategory.HATS, 130, floatArrayOf(0.30f, 0.22f, 0.68f), floatArrayOf(1.0f, 0.85f, 0.25f)),
        CustomizationItem("hat_beanie", "Cozy Beanie", CustomizationCategory.HATS, 55, floatArrayOf(0.92f, 0.30f, 0.47f), floatArrayOf(1.0f, 0.92f, 0.95f)),

        // Glasses
        CustomizationItem("glass_none", "No Glasses", CustomizationCategory.GLASSES, 0, floatArrayOf(0f, 0f, 0f), styleKey = "none"),
        CustomizationItem("glass_cool", "Cool Shades", CustomizationCategory.GLASSES, 45, floatArrayOf(0.10f, 0.11f, 0.15f), floatArrayOf(0.85f, 0.68f, 0.25f)),
        CustomizationItem("glass_round", "Smart Specs", CustomizationCategory.GLASSES, 65, floatArrayOf(0.24f, 0.19f, 0.16f), floatArrayOf(0.75f, 0.91f, 1.0f)),
        CustomizationItem("glass_heart", "Star Pop", CustomizationCategory.GLASSES, 100, floatArrayOf(0.94f, 0.22f, 0.50f), floatArrayOf(1.0f, 0.85f, 0.20f)),

        // Shoes
        CustomizationItem("shoe_none", "Bare Paws", CustomizationCategory.SHOES, 0, floatArrayOf(0f, 0f, 0f), styleKey = "none"),
        CustomizationItem("shoe_sneakers", "Red Sneakers", CustomizationCategory.SHOES, 40, floatArrayOf(0.91f, 0.24f, 0.24f), floatArrayOf(1f, 1f, 1f)),
        CustomizationItem("shoe_boots", "Sunny Boots", CustomizationCategory.SHOES, 75, floatArrayOf(0.98f, 0.72f, 0.12f), floatArrayOf(0.35f, 0.22f, 0.12f)),
        CustomizationItem("shoe_cyber", "Neon Kicks", CustomizationCategory.SHOES, 125, floatArrayOf(0.06f, 0.82f, 0.78f), floatArrayOf(0.15f, 0.16f, 0.24f)),
    )

    fun byId(id: String): CustomizationItem? = items.firstOrNull { it.id == id }
    fun byCategory(category: CustomizationCategory): List<CustomizationItem> = items.filter { it.category == category }
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val languageCode: String,
    val languageLabel: String,
    val isOfflineFallback: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class MiniGameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val rewardHint: String,
) {
    BALL_CATCH("ball_catch", "Yarn Catch", "Catch falling yarn & fish, dodge bombs!", "+2 coins / catch"),
    CAT_RUNNER("cat_runner", "Rooftop Runner", "Tap to jump obstacles & grab coins!", "+3 coins / coin"),
    SLIDE_PUZZLE("slide_puzzle", "Cat Tile Puzzle", "Slide tiles 1-8 in order to win!", "+35 coins bonus"),
    COIN_RUSH("coin_rush", "Garden Coin Rush", "Dash left & right for golden stars!", "+2 coins / star"),
}

data class CatStatsUi(
    val hunger: Int = 82,
    val happiness: Int = 88,
    val energy: Int = 85,
    val hygiene: Int = 90,
    val coins: Int = 120,
    val xp: Int = 20,
    val level: Int = 1,
    val currentRoom: RoomType = RoomType.LIVING_ROOM,
    val furId: String = "fur_ginger",
    val outfitId: String = "cloth_hoodie",
    val hatId: String = "hat_none",
    val glassesId: String = "glass_none",
    val shoesId: String = "shoe_none",
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val onlineAiEnabled: Boolean = true,
    val isSleeping: Boolean = false,
)
