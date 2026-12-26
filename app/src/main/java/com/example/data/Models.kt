package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OutfitStyle(
    val titleEn: String,
    val perkEn: String,
    val unlockKills: Int,
    val unlockDay: Int,
    val jacketHex: Long,
    val topHex: Long,
    val pantsHex: Long,
    val accentHex: Long,
    val damageBonus: Float,
    val speedBonus: Float,
    val armorBonus: Float
) {
    VANGUARD(
        titleEn = "Ash Vanguard",
        perkEn = "Balanced • +5% Move Speed",
        unlockKills = 0,
        unlockDay = 1,
        jacketHex = 0xFF283038,
        topHex = 0xFF00B8A9,
        pantsHex = 0xFF1F262C,
        accentHex = 0xFFFF6B2B,
        damageBonus = 0f,
        speedBonus = 0.05f,
        armorBonus = 0f
    ),
    CRIMSON(
        titleEn = "Crimson Hunter",
        perkEn = "+18% Weapon Damage",
        unlockKills = 0,
        unlockDay = 1,
        jacketHex = 0xFF4A1820,
        topHex = 0xFFE63946,
        pantsHex = 0xFF221A1D,
        accentHex = 0xFFFFB703,
        damageBonus = 0.18f,
        speedBonus = 0f,
        armorBonus = 0f
    ),
    NEON_SCOUT(
        titleEn = "Neon Scout",
        perkEn = "+20% Speed & Jump",
        unlockKills = 12,
        unlockDay = 1,
        jacketHex = 0xFF18263A,
        topHex = 0xFF00E5CC,
        pantsHex = 0xFF151C26,
        accentHex = 0xFF7AE582,
        damageBonus = 0.05f,
        speedBonus = 0.20f,
        armorBonus = 0.05f
    ),
    DESERT_NOMAD(
        titleEn = "Desert Nomad",
        perkEn = "+20% Armor • Slower Hunger",
        unlockKills = 25,
        unlockDay = 2,
        jacketHex = 0xFF6B4E37,
        topHex = 0xFFE0A458,
        pantsHex = 0xFF3E3024,
        accentHex = 0xFF00D9C0,
        damageBonus = 0.08f,
        speedBonus = 0.08f,
        armorBonus = 0.20f
    ),
    SHADOW_VIPER(
        titleEn = "Shadow Viper",
        perkEn = "+28% Damage • +15% Armor",
        unlockKills = 50,
        unlockDay = 3,
        jacketHex = 0xFF171321,
        topHex = 0xFF8A4FFF,
        pantsHex = 0xFF110E18,
        accentHex = 0xFFFF4D6D,
        damageBonus = 0.28f,
        speedBonus = 0.12f,
        armorBonus = 0.15f
    );

    companion object {
        fun safeFrom(raw: String?): OutfitStyle =
            entries.firstOrNull { it.name == raw } ?: VANGUARD
    }
}

enum class HairStyle(val titleEn: String) {
    HIGH_PONYTAIL("High Ponytail"),
    WAVY_BOB("Wavy Bob"),
    COMBAT_BRAID("Combat Braid"),
    LONG_FLOW("Long Flow");

    companion object {
        fun safeFrom(raw: String?): HairStyle =
            entries.firstOrNull { it.name == raw } ?: HIGH_PONYTAIL
    }
}

enum class QualityPreset(
    val titleEn: String,
    val subtitleEn: String,
    val enableDynamicLights: Boolean,
    val enableParallax: Boolean,
    val enableWeatherParticles: Boolean,
    val maxParticles: Int,
    val maxZombies: Int,
    val targetFrameMs: Long
) {
    LOW(
        titleEn = "Low",
        subtitleEn = "Best for older devices • low battery & steady FPS",
        enableDynamicLights = false,
        enableParallax = false,
        enableWeatherParticles = false,
        maxParticles = 18,
        maxZombies = 7,
        targetFrameMs = 33L
    ),
    BALANCED(
        titleEn = "Balanced",
        subtitleEn = "Great mix of atmosphere and smooth performance",
        enableDynamicLights = true,
        enableParallax = true,
        enableWeatherParticles = true,
        maxParticles = 45,
        maxZombies = 13,
        targetFrameMs = 16L
    ),
    ULTRA(
        titleEn = "Ultra",
        subtitleEn = "Full dynamic lights, rich particles & max hordes",
        enableDynamicLights = true,
        enableParallax = true,
        enableWeatherParticles = true,
        maxParticles = 95,
        maxZombies = 22,
        targetFrameMs = 16L
    );

    companion object {
        fun safeFrom(raw: String?): QualityPreset =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Lyra",
    val selectedOutfit: String = OutfitStyle.VANGUARD.name,
    val selectedHairStyle: String = HairStyle.HIGH_PONYTAIL.name,
    val selectedHairColor: String = "#261C18",
    val selectedSkinTone: String = "#E4B89B",
    val qualityPreset: String = QualityPreset.BALANCED.name,
    val totalKills: Long = 0L,
    val bestDaySurvived: Long = 1L,
    val level: Long = 1L,
    val xp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val outfit: OutfitStyle get() = OutfitStyle.safeFrom(selectedOutfit)
    val hairStyle: HairStyle get() = HairStyle.safeFrom(selectedHairStyle)
    val quality: QualityPreset get() = QualityPreset.safeFrom(qualityPreset)
}

@Keep
@IgnoreExtraProperties
data class GameWorld(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Dead City",
    val seed: Long = 1001L,
    val width: Long = 180L,
    val height: Long = 72L,
    val dayCount: Long = 1L,
    val timeOfDay: Double = 0.25,
    val playerX: Double = 90.0,
    val playerY: Double = 20.0,
    val health: Double = 100.0,
    val maxHealth: Double = 100.0,
    val hunger: Double = 100.0,
    val energy: Double = 100.0,
    val kills: Long = 0L,
    val score: Long = 0L,
    val inventoryCsv: String = "",
    val equippedSlot: Long = 0L,
    val unlockedOutfitsCsv: String = "VANGUARD,CRIMSON",
    val exploredZonesCsv: String = "",
    val worldDeltasCsv: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
