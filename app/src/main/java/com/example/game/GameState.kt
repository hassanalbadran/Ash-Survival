package com.example.game

import com.example.data.CameraPerspective
import com.example.data.HairStyle
import com.example.data.OutfitStyle

enum class ActionMode(val titleEn: String) {
    AUTO("Smart"),
    COMBAT("Fight"),
    DIG("Mine"),
    BUILD("Build")
}

data class ZombieEntity(
    val id: Int,
    val type: ZombieType,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var hp: Float,
    var maxHp: Float,
    var facingRight: Boolean = false,
    var hitFlash: Float = 0f,
    var attackCooldown: Float = 0f,
    var spitCooldown: Float = 2.4f,
    var animPhase: Float = 0f
)

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val damage: Float,
    val fromEnemy: Boolean,
    val colorHex: Long,
    var life: Float = 1.6f,
    val radius: Float = 0.16f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val colorHex: Long,
    var life: Float,
    val maxLife: Float,
    val size: Float = 0.14f,
    val gravity: Float = 14f
)

data class FloatingText(
    var x: Float,
    var y: Float,
    val text: String,
    val colorHex: Long,
    var life: Float = 0.9f,
    val maxLife: Float = 0.9f,
    val isCrit: Boolean = false
)

data class LootDrop(
    var x: Float,
    var y: Float,
    var vy: Float = -3f,
    val itemId: ItemId,
    val count: Int,
    var life: Float = 35f
)

data class PlayerVisualState(
    val outfit: OutfitStyle = OutfitStyle.VANGUARD,
    val hairStyle: HairStyle = HairStyle.HIGH_PONYTAIL,
    val hairColorHex: String = "#261C18",
    val skinToneHex: String = "#E4B89B"
)

data class HudSnapshot(
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val hunger: Float = 100f,
    val energy: Float = 100f,
    val dayCount: Int = 1,
    val timeOfDay: Float = 0.25f,
    val isNight: Boolean = false,
    val isBloodMoon: Boolean = false,
    val kills: Int = 0,
    val score: Int = 0,
    val level: Int = 1,
    val xp: Int = 0,
    val exploredPercent: Int = 10,
    val biome: Biome = Biome.CITY_RUINS,
    val hotbar: List<Pair<ItemId, Int>> = emptyList(),
    val equippedSlot: Int = 0,
    val inventory: Map<ItemId, Int> = emptyMap(),
    val isDead: Boolean = false,
    val statusBanner: String? = null,
    val activeBossHpRatio: Float? = null,
    val activeBossName: String? = null,
    val actionMode: ActionMode = ActionMode.AUTO,
    val perspective: CameraPerspective = CameraPerspective.SIDE_2D,
    val fpsEstimate: Int = 60,
    val tickVersion: Long = 0L
)

data class ControlInput(
    var moveAxisX: Float = 0f,
    var moveAxisY: Float = 0f,
    var aimAxisX: Float = 0f,
    var aimAxisY: Float = 0f,
    var isManualAiming: Boolean = false,
    var moveLeft: Boolean = false,
    var moveRight: Boolean = false,
    var moveUp: Boolean = false,
    var moveDown: Boolean = false,
    var jumpPressed: Boolean = false,
    var sprint: Boolean = false,
    var primaryActionHeld: Boolean = false
)
