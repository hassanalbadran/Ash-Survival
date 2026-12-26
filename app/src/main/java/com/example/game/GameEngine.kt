package com.example.game

import com.example.data.CameraPerspective
import com.example.data.GameWorld
import com.example.data.OutfitStyle
import com.example.data.QualityPreset
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    val worldModel: GameWorld,
    var visualState: PlayerVisualState,
    var qualityPreset: QualityPreset,
    var perspective: CameraPerspective = CameraPerspective.SIDE_2D,
    var autoAimEnabled: Boolean = true,
    var initialLevel: Int = 1,
    var initialXp: Int = 0
) {
    val world: WorldData = WorldGenerator.generate(
        seed = worldModel.seed,
        width = worldModel.width.toInt().coerceIn(64, 512),
        height = worldModel.height.toInt().coerceIn(48, 192)
    ).apply {
        applyDeltasCsv(worldModel.worldDeltasCsv)
        applyExploredCsv(worldModel.exploredZonesCsv)
    }

    var playerX: Float = worldModel.playerX.toFloat().coerceIn(2f, world.width - 3f)
    var playerY: Float = worldModel.playerY.toFloat().coerceIn(2f, world.height - 4f)
    var smoothCamX: Float = playerX
    var smoothCamY: Float = playerY - 1.15f
    var playerVx: Float = 0f
    var playerVy: Float = 0f
    var facingRight: Boolean = true
    var facingAngle: Float = 0f
    var grounded: Boolean = false
    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var walkAnimPhase: Float = 0f
    var idlePhase: Float = 0f
    var attackSwingTimer: Float = 0f
    var attackSwingDuration: Float = 0.28f
    var attackCooldown: Float = 0f
    var muzzleFlashTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var hitStopTimer: Float = 0f
    var screenShake: Float = 0f

    var health: Float = worldModel.health.toFloat().coerceIn(1f, 250f)
    var maxHealth: Float = worldModel.maxHealth.toFloat().coerceIn(100f, 250f)
    var hunger: Float = worldModel.hunger.toFloat().coerceIn(0f, 100f)
    var energy: Float = worldModel.energy.toFloat().coerceIn(0f, 100f)
    var dayCount: Int = worldModel.dayCount.toInt().coerceAtLeast(1)
    var timeOfDay: Float = worldModel.timeOfDay.toFloat().coerceIn(0f, 1f)
    var kills: Int = worldModel.kills.toInt().coerceAtLeast(0)
    var score: Int = worldModel.score.toInt().coerceAtLeast(0)
    var level: Int = initialLevel.coerceAtLeast(1)
    var xp: Int = initialXp.coerceAtLeast(0)
    var equippedSlot: Int = worldModel.equippedSlot.toInt().coerceIn(0, 7)
    var isDead: Boolean = false

    val inventory: LinkedHashMap<ItemId, Int> = GameCatalog.parseInventory(worldModel.inventoryCsv).ifEmpty {
        GameCatalog.parseInventory(GameCatalog.starterInventoryCsv)
    }
    val hotbarSlots: MutableList<ItemId> = MutableList(8) { idx ->
        GameCatalog.defaultHotbarOrder.getOrElse(idx) { ItemId.WOOD_WALL }
    }
    val unlockedOutfits: MutableSet<String> = worldModel.unlockedOutfitsCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toMutableSet()
        .apply { add(OutfitStyle.VANGUARD.name); add(OutfitStyle.CRIMSON.name) }

    var actionMode: ActionMode = ActionMode.AUTO
    val input = ControlInput()

    var miningX: Int = -1
    var miningY: Int = -1
    var miningProgress: Float = 0f
    var targetTileX: Int = -1
    var targetTileY: Int = -1
    var aimTargetX: Float? = null
    var aimTargetY: Float? = null

    val zombies = mutableListOf<ZombieEntity>()
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()
    val lootDrops = mutableListOf<LootDrop>()
    private var nextZombieId = 1
    private var spawnTimer = 2.0f
    private var turretTimer = 0f
    private var bossSpawnedThisNight = false
    private var bannerTimer = 0f
    var statusBanner: String? = null
    private var dirtyForSave = false
    private var tickCounter = 0L
    private var smoothedFps = 60f
    private val rng = Random(worldModel.seed + 1337L)

    var onFeedbackEvent: ((FeedbackEvent) -> Unit)? = null

    enum class FeedbackEvent { HIT_ENEMY, MINE_BREAK, PLAYER_HURT, LEVEL_UP, BOSS_ALERT, CRATE_OPEN }

    init {
        resolveSpawnSafety()
        smoothCamX = playerX
        smoothCamY = playerY - 1.15f
        spawnZombieNearEdge(forceWalker = true)
    }

    private fun resolveSpawnSafety() {
        val tx = playerX.toInt().coerceIn(2, world.width - 3)
        var ty = playerY.toInt().coerceIn(2, world.height - 4)
        while (ty > 4 && (world.get(tx, ty).solid || world.get(tx, ty - 1).solid)) {
            ty--
        }
        if (world.get(tx, ty + 1) == TileType.AIR) {
            while (ty < world.height - 5 && !world.get(tx, ty + 1).solid) {
                ty++
            }
        }
        playerX = tx + 0.5f
        playerY = ty + 0.99f
    }

    fun switchPerspective(next: CameraPerspective) {
        perspective = next
        if (next == CameraPerspective.TOP_DOWN) {
            playerVy = 0f
            showBanner("Camera: Top-Down Tactical")
        } else if (next == CameraPerspective.ACTION_ZOOM) {
            showBanner("Camera: Close Action Cam")
        } else {
            showBanner("Camera: Side-View Sandbox")
        }
    }

    fun isNight(): Boolean = timeOfDay > 0.62f || timeOfDay < 0.14f
    fun isBloodMoon(): Boolean = isNight() && (dayCount % 3 == 0)

    fun currentEquippedItem(): ItemId = hotbarSlots.getOrElse(equippedSlot) { ItemId.KATANA }

    fun selectHotbarSlot(index: Int) {
        equippedSlot = index.coerceIn(0, 7)
        dirtyForSave = true
    }

    fun assignItemToSelectedSlot(itemId: ItemId) {
        hotbarSlots[equippedSlot] = itemId
        dirtyForSave = true
    }

    fun consumeItem(itemId: ItemId): Boolean {
        val count = inventory[itemId] ?: 0
        if (count <= 0) return false
        if (itemId.healAmount <= 0f && itemId.hungerRestore <= 0f && itemId.energyRestore <= 0f) return false
        inventory[itemId] = count - 1
        if (inventory[itemId] == 0) inventory.remove(itemId)
        health = (health + itemId.healAmount).coerceAtMost(maxHealth)
        hunger = (hunger + itemId.hungerRestore).coerceAtMost(100f)
        energy = (energy + itemId.energyRestore).coerceAtMost(100f)
        val label = if (itemId.healAmount > 0) "+${itemId.healAmount.toInt()} HP" else "+${itemId.titleEn}"
        addFloatingText(playerX, playerY - 2.1f, label, 0xFF7AE582)
        spawnBurst(playerX, playerY - 1f, 0xFF7AE582, 10)
        dirtyForSave = true
        return true
    }

    fun canCraft(recipe: CraftingRecipe): Boolean =
        recipe.ingredients.all { (inventory[it.item] ?: 0) >= it.count }

    fun craft(recipe: CraftingRecipe): Boolean {
        if (!canCraft(recipe)) return false
        recipe.ingredients.forEach { ing ->
            val left = (inventory[ing.item] ?: 0) - ing.count
            if (left <= 0) inventory.remove(ing.item) else inventory[ing.item] = left
        }
        addItem(recipe.output, recipe.outputCount)
        score += 15
        grantXp(12)
        showBanner("Crafted ${recipe.output.titleEn}!")
        onFeedbackEvent?.invoke(FeedbackEvent.CRATE_OPEN)
        if (recipe.output.category in listOf(ItemCategory.MELEE, ItemCategory.RANGED, ItemCategory.TOOL)) {
            if (!hotbarSlots.contains(recipe.output)) {
                hotbarSlots[equippedSlot] = recipe.output
            }
        }
        dirtyForSave = true
        return true
    }

    fun addItem(item: ItemId, count: Int) {
        inventory[item] = (inventory[item] ?: 0) + count
        dirtyForSave = true
    }

    fun setWorldTapTarget(worldX: Float, worldY: Float, isContinuousHold: Boolean) {
        aimTargetX = worldX
        aimTargetY = worldY
        val tx = worldX.toInt()
        val ty = worldY.toInt()
        if (!world.inBounds(tx, ty)) return
        targetTileX = tx
        targetTileY = ty
        if (isDead) return

        facingRight = worldX >= playerX
        facingAngle = atan2((worldY - playerY).toDouble(), (worldX - playerX).toDouble()).toFloat()

        val dist = hypot(worldX - playerX, worldY - (playerY - 0.9f))
        val tappedTile = world.get(tx, ty)
        val tappedZombie = zombies.firstOrNull {
            abs(worldX - it.x) < it.type.widthTiles * 1.3f &&
                worldY in (it.y - it.type.heightTiles - 0.6f)..(it.y + 0.6f)
        }
        val item = currentEquippedItem()

        if (item.category == ItemCategory.HEAL && !isContinuousHold && dist < 3.0f && tappedZombie == null) {
            consumeItem(item)
            return
        }

        if (tappedZombie != null || actionMode == ActionMode.COMBAT || (item.category == ItemCategory.RANGED && actionMode == ActionMode.AUTO)) {
            performAttackToward(worldX, worldY)
            return
        }

        if (tappedTile == TileType.SUPPLY_CRATE && dist <= 5.8f) {
            openSupplyCrate(tx, ty)
            return
        }

        val canPlace = item.placeTile != null && (inventory[item] ?: 0) > 0
        if ((actionMode == ActionMode.BUILD || (actionMode == ActionMode.AUTO && canPlace && tappedTile == TileType.AIR)) && dist <= 5.8f) {
            tryPlaceBlock(tx, ty, item)
            return
        }

        if ((actionMode == ActionMode.DIG || actionMode == ActionMode.AUTO) && tappedTile != TileType.AIR && dist <= 5.8f) {
            mineBlockStep(tx, ty, if (isContinuousHold) 0.045f else 0.16f)
            return
        }

        performAttackToward(worldX, worldY)
    }

    fun triggerPrimaryAction(dt: Float) {
        if (isDead) return
        val item = currentEquippedItem()
        if (item.category == ItemCategory.HEAL) {
            consumeItem(item)
            input.primaryActionHeld = false
            return
        }

        // Manual twin-stick aim vector takes highest priority!
        if (input.isManualAiming && hypot(input.aimAxisX, input.aimAxisY) > 0.18f) {
            val ax = input.aimAxisX
            val ay = input.aimAxisY
            facingAngle = atan2(ay.toDouble(), ax.toDouble()).toFloat()
            if (abs(ax) > 0.1f) facingRight = ax > 0f
            val tx = playerX + ax * 6f
            val ty = (playerY - if (perspective == CameraPerspective.TOP_DOWN) 0.1f else 0.95f) + ay * 6f
            if (actionMode == ActionMode.DIG || item.category == ItemCategory.TOOL) {
                val mtx = (playerX + ax * 1.6f).toInt()
                val mty = ((playerY - 0.8f) + ay * 1.6f).toInt()
                targetTileX = mtx
                targetTileY = mty
                if (world.get(mtx, mty) != TileType.AIR) {
                    mineBlockStep(mtx, mty, dt)
                    return
                }
            }
            performAttackToward(tx, ty)
            return
        }

        if (item.category == ItemCategory.RANGED || actionMode == ActionMode.COMBAT) {
            val target = if (autoAimEnabled) findNearestZombie(item.range + 2f) else null
            if (target != null) {
                facingRight = target.x >= playerX
                performAttackToward(target.x, target.y - target.type.heightTiles * 0.55f)
            } else {
                val dx = if (perspective == CameraPerspective.TOP_DOWN) cos(facingAngle) * 8f else if (facingRight) 8f else -8f
                val dy = if (perspective == CameraPerspective.TOP_DOWN) sin(facingAngle) * 8f else 0f
                performAttackToward(playerX + dx, playerY - 0.9f + dy)
            }
            return
        }
        if (item.category == ItemCategory.MELEE) {
            val target = findNearestZombie(item.range + 1.4f)
            if (target != null) {
                facingRight = target.x >= playerX
                performAttackToward(target.x, target.y - target.type.heightTiles * 0.55f)
            } else {
                val frontX = (playerX + (if (facingRight) 1.3f else -1.3f)).toInt()
                val frontY = (playerY - 0.8f).toInt()
                if (actionMode == ActionMode.AUTO && world.get(frontX, frontY).solid) {
                    mineBlockStep(frontX, frontY, dt)
                } else {
                    performAttackToward(playerX + (if (facingRight) 2.5f else -2.5f), playerY - 0.9f)
                }
            }
            return
        }
        if (item.category == ItemCategory.TOOL) {
            val dir = if (facingRight) 1 else -1
            val candidates = listOf(
                playerX.toInt() + dir to (playerY - 1.0f).toInt(),
                playerX.toInt() + dir to (playerY - 0.1f).toInt(),
                playerX.toInt() + dir to (playerY - 2.0f).toInt(),
                playerX.toInt() to (playerY + 0.5f).toInt()
            )
            val hit = candidates.firstOrNull { world.inBounds(it.first, it.second) && world.get(it.first, it.second) != TileType.AIR }
            if (hit != null) {
                targetTileX = hit.first
                targetTileY = hit.second
                mineBlockStep(hit.first, hit.second, dt)
            } else {
                performAttackToward(playerX + dir * 2.3f, playerY - 0.9f)
            }
            return
        }
        if (item.placeTile != null) {
            val tx = (playerX + if (facingRight) 1.6f else -1.6f).toInt()
            val ty = (playerY - 0.6f).toInt()
            targetTileX = tx
            targetTileY = ty
            tryPlaceBlock(tx, ty, item)
        }
    }

    fun tryPlaceBlock(tx: Int, ty: Int, item: ItemId): Boolean {
        val tile = item.placeTile ?: return false
        if ((inventory[item] ?: 0) <= 0) return false
        if (!world.inBounds(tx, ty)) return false
        if (world.get(tx, ty) != TileType.AIR) return false
        if (tile.solid && abs(tx + 0.5f - playerX) < 0.72f && ty.toFloat() in (playerY - 1.75f)..(playerY + 0.05f)) {
            return false
        }
        world.set(tx, ty, tile)
        inventory[item] = (inventory[item] ?: 1) - 1
        if ((inventory[item] ?: 0) <= 0) inventory.remove(item)
        spawnBurst(tx + 0.5f, ty + 0.5f, tile.accentHex, 7)
        score += 4
        dirtyForSave = true
        return true
    }

    fun mineBlockStep(tx: Int, ty: Int, dt: Float) {
        val tile = world.get(tx, ty)
        if (tile == TileType.AIR) return
        if (tile == TileType.SUPPLY_CRATE) {
            openSupplyCrate(tx, ty)
            return
        }
        if (miningX != tx || miningY != ty) {
            miningX = tx
            miningY = ty
            miningProgress = 0f
        }
        val power = currentEquippedItem().miningPower.coerceAtLeast(0.6f)
        miningProgress += (dt * power) / tile.hardness.coerceAtLeast(0.25f)
        attackSwingTimer = 0.16f
        attackSwingDuration = 0.16f
        if (rng.nextFloat() < 0.3f) {
            spawnBurst(tx + 0.5f, ty + 0.5f, tile.primaryHex, 2)
        }
        if (miningProgress >= 1f) {
            world.set(tx, ty, TileType.AIR)
            miningProgress = 0f
            miningX = -1
            miningY = -1
            screenShake = 0.14f
            spawnBurst(tx + 0.5f, ty + 0.5f, tile.accentHex, 12)
            tile.dropItem?.let { drop ->
                lootDrops.add(LootDrop(tx + 0.5f, ty + 0.5f, -3.5f, drop, 1))
            }
            if ((tile == TileType.DIRT || tile == TileType.GRASS || tile == TileType.SAND) && rng.nextFloat() < 0.18f) {
                lootDrops.add(LootDrop(tx + 0.5f, ty + 0.5f, -3.5f, ItemId.SCRAP, 1))
            }
            score += 6
            grantXp(5)
            onFeedbackEvent?.invoke(FeedbackEvent.MINE_BREAK)
            dirtyForSave = true
        }
    }

    private fun openSupplyCrate(tx: Int, ty: Int) {
        world.set(tx, ty, TileType.AIR)
        spawnBurst(tx + 0.5f, ty + 0.5f, 0xFF00D9C0, 18)
        lootDrops.add(LootDrop(tx + 0.4f, ty + 0.3f, -4.5f, ItemId.AMMO, rng.nextInt(10, 22)))
        lootDrops.add(LootDrop(tx + 0.6f, ty + 0.3f, -4.0f, if (rng.nextBoolean()) ItemId.MEDKIT else ItemId.BANDAGE, if (rng.nextBoolean()) 1 else 2))
        lootDrops.add(LootDrop(tx + 0.5f, ty + 0.2f, -5.0f, ItemId.AMBER_SHARD, rng.nextInt(1, 3)))
        lootDrops.add(LootDrop(tx + 0.3f, ty + 0.2f, -3.8f, ItemId.CANNED_FOOD, 1))
        score += 80
        grantXp(45)
        showBanner("Supply crate looted!")
        onFeedbackEvent?.invoke(FeedbackEvent.CRATE_OPEN)
        dirtyForSave = true
    }

    private fun performAttackToward(targetX: Float, targetY: Float) {
        if (attackCooldown > 0f) return
        val item = currentEquippedItem()
        val outfitDmgMult = 1f + visualState.outfit.damageBonus + (level - 1) * 0.04f
        val baseDmg = if (item.damage > 0f) item.damage else 14f
        val dmg = baseDmg * outfitDmgMult
        val cd = item.cooldown.coerceAtLeast(0.18f)
        attackCooldown = cd
        attackSwingTimer = 0.24f
        attackSwingDuration = 0.24f
        energy = (energy - if (item.usesAmmo) 0.9f else 2.0f).coerceAtLeast(0f)

        if (item.usesAmmo) {
            val ammo = inventory[ItemId.AMMO] ?: 0
            if (ammo <= 0) {
                showBanner("Out of ammo! Craft ammo or equip Katana")
                return
            }
            inventory[ItemId.AMMO] = ammo - 1
            if (inventory[ItemId.AMMO] == 0) inventory.remove(ItemId.AMMO)
            muzzleFlashTimer = 0.09f
            screenShake = if (item == ItemId.SHOTGUN) 0.26f else 0.13f
            val dx = targetX - playerX
            val dy = targetY - (playerY - if (perspective == CameraPerspective.TOP_DOWN) 0.2f else 1.05f)
            val speed = 23f
            facingAngle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
            repeat(item.pellets) { i ->
                val spread = if (item.pellets > 1) (i - item.pellets / 2) * 0.085f else (rng.nextFloat() - 0.5f) * 0.035f
                val angle = facingAngle + spread
                projectiles.add(
                    Projectile(
                        x = playerX + cos(angle) * 0.58f,
                        y = (playerY - if (perspective == CameraPerspective.TOP_DOWN) 0.2f else 1.05f) + sin(angle) * 0.58f,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        damage = dmg,
                        fromEnemy = false,
                        colorHex = item.colorHex,
                        life = item.range / speed
                    )
                )
            }
            dirtyForSave = true
        } else {
            val reach = item.range.coerceAtLeast(2.5f)
            var hitAny = false
            val snapshot = zombies.toList()
            for (z in snapshot) {
                val dx = z.x - playerX
                val dy = (z.y - z.type.heightTiles * 0.5f) - (playerY - 0.9f)
                val dist = hypot(dx, dy)
                val inRange = if (perspective == CameraPerspective.TOP_DOWN) {
                    dist <= reach + 0.9f
                } else {
                    dist <= reach && (if (facingRight) dx >= -0.6f else dx <= 0.6f)
                }
                if (inRange) {
                    val isCrit = rng.nextFloat() < 0.22f
                    val finalDmg = if (isCrit) dmg * 1.65f else dmg
                    damageZombie(z, finalDmg, isCrit, if (dx >= 0) 5.0f else -5.0f)
                    hitAny = true
                }
            }
            if (hitAny) {
                screenShake = 0.16f
                onFeedbackEvent?.invoke(FeedbackEvent.HIT_ENEMY)
            }
        }
    }

    private fun damageZombie(z: ZombieEntity, damage: Float, isCrit: Boolean, knockbackX: Float) {
        z.hp -= damage
        z.vx = knockbackX
        if (perspective != CameraPerspective.TOP_DOWN) z.vy = -3.6f
        z.hitFlash = 0.14f
        if (isCrit) hitStopTimer = 0.025f
        addFloatingText(
            z.x,
            z.y - z.type.heightTiles - 0.2f,
            if (isCrit) "CRIT ${damage.toInt()}!" else "-${damage.toInt()}",
            if (isCrit) 0xFFFFB703 else 0xFFF1F5F8,
            isCrit = isCrit
        )
        spawnBurst(z.x, z.y - z.type.heightTiles * 0.5f, if (isCrit) 0xFFFFB703 else 0xFFE63946, if (isCrit) 12 else 7)
        if (z.hp <= 0f) {
            zombies.remove(z)
            kills++
            score += z.type.scoreValue
            grantXp(z.type.xpValue)
            when (z.type) {
                ZombieType.ALPHA_BOSS -> {
                    lootDrops.add(LootDrop(z.x, z.y - 0.8f, -5f, ItemId.AMBER_SHARD, 5))
                    lootDrops.add(LootDrop(z.x + 0.4f, z.y - 0.8f, -4.5f, ItemId.MEDKIT, 2))
                    lootDrops.add(LootDrop(z.x - 0.4f, z.y - 0.8f, -4.2f, ItemId.AMMO, 30))
                    showBanner("Alpha Boss defeated! +350")
                }
                else -> {
                    if (rng.nextFloat() < 0.55f) lootDrops.add(LootDrop(z.x, z.y - 0.6f, -3.4f, ItemId.SCRAP, rng.nextInt(1, 3)))
                    if (rng.nextFloat() < 0.35f) lootDrops.add(LootDrop(z.x, z.y - 0.6f, -3.8f, ItemId.AMMO, rng.nextInt(4, 9)))
                    if (rng.nextFloat() < 0.20f) lootDrops.add(LootDrop(z.x, z.y - 0.6f, -3.6f, ItemId.BANDAGE, 1))
                    if (rng.nextFloat() < 0.14f) lootDrops.add(LootDrop(z.x, z.y - 0.6f, -4.0f, ItemId.AMBER_SHARD, 1))
                }
            }
            checkOutfitUnlocks()
            dirtyForSave = true
        }
    }

    private fun grantXp(amount: Int) {
        xp += amount
        val req = level * 120
        if (xp >= req) {
            xp -= req
            level++
            maxHealth = (maxHealth + 10f).coerceAtMost(200f)
            health = maxHealth
            energy = 100f
            showBanner("LEVEL UP! Level $level (+10 Max HP)")
            spawnBurst(playerX, playerY - 1.0f, 0xFFFFB703, 24)
            onFeedbackEvent?.invoke(FeedbackEvent.LEVEL_UP)
        }
    }

    private fun checkOutfitUnlocks() {
        OutfitStyle.entries.forEach { outfit ->
            if (!unlockedOutfits.contains(outfit.name) && kills >= outfit.unlockKills && dayCount >= outfit.unlockDay) {
                unlockedOutfits.add(outfit.name)
                showBanner("Unlocked Outfit: ${outfit.titleEn}!")
            }
        }
    }

    private fun findNearestZombie(maxDist: Float): ZombieEntity? =
        zombies.filter { hypot(it.x - playerX, it.y - playerY) <= maxDist }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            return
        }
        if (rawDt > 0f) {
            smoothedFps = smoothedFps * 0.9f + (1f / rawDt).coerceIn(10f, 120f) * 0.1f
        }
        tickCounter++
        idlePhase += dt * 3.0f
        if (attackCooldown > 0f) attackCooldown -= dt
        if (attackSwingTimer > 0f) attackSwingTimer -= dt
        if (muzzleFlashTimer > 0f) muzzleFlashTimer -= dt
        if (hitFlashTimer > 0f) hitFlashTimer -= dt
        if (screenShake > 0f) screenShake = (screenShake - dt * 1.4f).coerceAtLeast(0f)
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) statusBanner = null
        }

        val prevNight = isNight()
        timeOfDay += dt / 150f
        if (timeOfDay >= 1f) {
            timeOfDay -= 1f
            dayCount++
            bossSpawnedThisNight = false
            score += 50
            showBanner("Day $dayCount Dawn")
            checkOutfitUnlocks()
            dirtyForSave = true
        }
        val nowNight = isNight()
        if (!prevNight && nowNight) {
            if (isBloodMoon()) {
                showBanner("BLOOD MOON RISES — Hordes Incoming!")
                onFeedbackEvent?.invoke(FeedbackEvent.BOSS_ALERT)
            } else {
                showBanner("Nightfall — Stay near the fire!")
            }
        }

        if (!isDead) {
            if (perspective == CameraPerspective.TOP_DOWN) {
                updatePlayerTopDown(dt)
            } else {
                updatePlayerSideView(dt)
            }
            if (input.primaryActionHeld) triggerPrimaryAction(dt)
        }
        updateZombies(dt)
        updateTurrets(dt)
        updateProjectiles(dt)
        updateLoot(dt)
        updateParticlesAndTexts(dt)

        // Smooth camera interpolation with action lead
        val lead = if (perspective == CameraPerspective.ACTION_ZOOM) (if (facingRight) 1.8f else -1.8f) else 0f
        val targetCamX = playerX + lead
        val targetCamY = playerY - (if (perspective == CameraPerspective.TOP_DOWN) 0f else 1.25f)
        val lerpRate = (dt * 8.5f).coerceIn(0f, 1f)
        smoothCamX += (targetCamX - smoothCamX) * lerpRate
        smoothCamY += (targetCamY - smoothCamY) * lerpRate

        val px = playerX.toInt()
        val py = (playerY - 0.5f).toInt()
        if (!isDead) {
            for (dy in -2..2) {
                for (dx in -3..3) {
                    if (world.get(px + dx, py + dy) == TileType.CAMPFIRE && health < maxHealth) {
                        health = (health + dt * 4.5f).coerceAtMost(maxHealth)
                    }
                }
            }
        }
    }

    private fun updatePlayerTopDown(dt: Float) {
        val speedBoost = 1f + visualState.outfit.speedBonus + (if (input.sprint && energy > 5f) 0.42f else 0f)
        val moveSpeed = 8.4f * speedBoost
        var ix = input.moveAxisX
        var iy = input.moveAxisY
        if (abs(ix) < 0.08f && abs(iy) < 0.08f) {
            ix = (if (input.moveRight) 1f else 0f) - (if (input.moveLeft) 1f else 0f)
            iy = (if (input.moveDown) 1f else 0f) - (if (input.moveUp || input.jumpPressed) 1f else 0f)
            input.jumpPressed = false
        }
        val mag = hypot(ix, iy).coerceAtMost(1f)
        if (mag > 0.08f) {
            val nx = ix / hypot(ix, iy)
            val ny = iy / hypot(ix, iy)
            if (!input.isManualAiming) {
                facingAngle = atan2(ny.toDouble(), nx.toDouble()).toFloat()
                if (abs(nx) > 0.1f) facingRight = nx > 0f
            }
            walkAnimPhase += dt * moveSpeed * mag * 1.45f
            playerVx = nx * moveSpeed * mag
            playerVy = ny * moveSpeed * mag
        } else {
            playerVx *= 0.80f
            playerVy *= 0.80f
        }
        playerX = (playerX + playerVx * dt).coerceIn(2f, world.width - 2f)
        playerY = (playerY + playerVy * dt).coerceIn(4f, world.height - 3f)
        grounded = true
        updateSurvivalDrain(dt, moving = mag > 0.15f)
        world.exploredSectors.add(world.sectorForX(playerX.toInt()))
    }

    private fun updatePlayerSideView(dt: Float) {
        val speedBoost = 1f + visualState.outfit.speedBonus + (if (input.sprint && energy > 5f) 0.42f else 0f)
        val moveSpeed = 7.6f * speedBoost
        val axisX = if (abs(input.moveAxisX) > 0.1f) input.moveAxisX.coerceIn(-1f, 1f)
        else ((if (input.moveRight) 1f else 0f) - (if (input.moveLeft) 1f else 0f))

        val targetVx = axisX * moveSpeed
        if (axisX < -0.1f) {
            if (!input.isManualAiming) { facingRight = false; facingAngle = Math.PI.toFloat() }
        } else if (axisX > 0.1f) {
            if (!input.isManualAiming) { facingRight = true; facingAngle = 0f }
        }

        // Swipe up on joystick triggers jump smoothly!
        if (input.moveAxisY < -0.58f && grounded) {
            input.jumpPressed = true
        }

        val accel = if (grounded) 48f else 28f
        playerVx += ((targetVx - playerVx) * (accel * dt).coerceAtMost(1f))
        if (abs(playerVx) > 0.4f && grounded) {
            walkAnimPhase += dt * (abs(playerVx) * 1.7f)
        }

        updateSurvivalDrain(dt, moving = abs(playerVx) > 2f)

        if (grounded) coyoteTimer = 0.12f else coyoteTimer -= dt
        if (input.jumpPressed) {
            jumpBufferTimer = 0.13f
            input.jumpPressed = false
        } else {
            jumpBufferTimer -= dt
        }
        if (jumpBufferTimer > 0f && coyoteTimer > 0f && energy >= 4f) {
            playerVy = -12.1f - (visualState.outfit.speedBonus * 3.5f)
            grounded = false
            coyoteTimer = 0f
            jumpBufferTimer = 0f
            energy = (energy - 3.5f).coerceAtLeast(0f)
            spawnBurst(playerX, playerY, 0xFFB0BEC5, 5)
        }

        playerVy = (playerVy + 28f * dt).coerceAtMost(18f)

        val halfW = 0.34f
        val nextX = (playerX + playerVx * dt).coerceIn(1.5f, world.width - 1.5f)
        val footY = (playerY - 0.12f).toInt()
        val headY = (playerY - 1.58f).toInt()
        val checkSideX = (nextX + if (playerVx > 0) halfW else -halfW).toInt()
        if (world.get(checkSideX, headY).solid) {
            playerVx = 0f
        } else if (world.get(checkSideX, footY).solid) {
            val aboveFoot = (playerY - 1.12f).toInt()
            if (grounded && !world.get(checkSideX, aboveFoot).solid && !world.get(checkSideX, aboveFoot - 1).solid) {
                playerY = footY.toFloat() - 0.01f
                playerX = nextX
            } else {
                playerVx = 0f
            }
        } else {
            playerX = nextX
        }

        val nextY = playerY + playerVy * dt
        if (playerVy >= 0f) {
            val fy = nextY.toInt()
            val leftSolid = world.get((playerX - halfW * 0.85f).toInt(), fy).solid
            val rightSolid = world.get((playerX + halfW * 0.85f).toInt(), fy).solid
            if (leftSolid || rightSolid) {
                if (!grounded && playerVy > 6f) spawnBurst(playerX, fy.toFloat(), 0xFFB0BEC5, 4)
                playerY = fy.toFloat() - 0.001f
                playerVy = 0f
                grounded = true
            } else {
                playerY = nextY
                grounded = false
            }
        } else {
            val hy = (nextY - 1.72f).toInt()
            val leftSolid = world.get((playerX - halfW * 0.85f).toInt(), hy).solid
            val rightSolid = world.get((playerX + halfW * 0.85f).toInt(), hy).solid
            if (leftSolid || rightSolid) {
                playerY = (hy + 1) + 1.73f
                playerVy = 0f
            } else {
                playerY = nextY
                grounded = false
            }
        }
        world.exploredSectors.add(world.sectorForX(playerX.toInt()))
    }

    private fun updateSurvivalDrain(dt: Float, moving: Boolean) {
        val hungerDrain = if (visualState.outfit == OutfitStyle.DESERT_NOMAD) 0.16f else 0.25f
        hunger = (hunger - dt * hungerDrain).coerceAtLeast(0f)
        if (input.sprint && moving) {
            energy = (energy - dt * 11f).coerceAtLeast(0f)
        } else {
            val regen = if (hunger > 30f) 14f else 6f
            energy = (energy + dt * regen).coerceAtMost(100f)
        }
        if (hunger <= 0f) {
            health = (health - dt * 2.2f).coerceAtLeast(0f)
            if (health <= 0f) triggerDeath()
        }
    }

    private fun updateZombies(dt: Float) {
        val maxZ = qualityPreset.maxZombies
        spawnTimer -= dt
        val spawnInterval = if (isBloodMoon()) 2.8f else if (isNight()) 4.4f else 8.5f
        if (spawnTimer <= 0f && zombies.size < maxZ) {
            spawnTimer = spawnInterval
            spawnZombieNearEdge(forceWalker = !isNight() && dayCount == 1)
        }
        if (isBloodMoon() && !bossSpawnedThisNight && zombies.none { it.type == ZombieType.ALPHA_BOSS }) {
            bossSpawnedThisNight = true
            spawnZombieNearEdge(forceType = ZombieType.ALPHA_BOSS)
            showBanner("ALPHA BOSS SPAWNED!")
            onFeedbackEvent?.invoke(FeedbackEvent.BOSS_ALERT)
        }

        val snapshot = zombies.toList()
        for (z in snapshot) {
            if (z.hitFlash > 0f) z.hitFlash -= dt
            if (z.attackCooldown > 0f) z.attackCooldown -= dt
            z.animPhase += dt * z.type.speed * 2.2f

            val dx = playerX - z.x
            val dy = playerY - z.y
            val absDx = abs(dx)
            z.facingRight = dx >= 0f

            if (perspective == CameraPerspective.TOP_DOWN) {
                val dist = hypot(dx, dy).coerceAtLeast(0.01f)
                if (dist in 0.7f..28f) {
                    z.vx += (((dx / dist) * z.type.speed) - z.vx) * (dt * 5f).coerceAtMost(1f)
                    z.vy += (((dy / dist) * z.type.speed) - z.vy) * (dt * 5f).coerceAtMost(1f)
                }
                z.x = (z.x + z.vx * dt).coerceIn(2f, world.width - 2f)
                z.y = (z.y + z.vy * dt).coerceIn(4f, world.height - 3f)
            } else {
                if (absDx > 0.7f && absDx < 26f) {
                    val desiredVx = (if (dx > 0) 1f else -1f) * z.type.speed
                    z.vx += (desiredVx - z.vx) * (dt * 6f).coerceAtMost(1f)
                } else {
                    z.vx *= 0.9f
                }
                z.vy = (z.vy + 26f * dt).coerceAtMost(16f)
                val nx = (z.x + z.vx * dt).coerceIn(2f, world.width - 2f)
                val checkX = (nx + if (z.vx >= 0) 0.4f else -0.4f).toInt()
                val fy = (z.y - 0.15f).toInt()
                if (world.get(checkX, fy).solid) {
                    if (z.vy == 0f) z.vy = -8.8f
                    val blockedTile = world.get(checkX, fy)
                    if ((blockedTile == TileType.BARRICADE || blockedTile == TileType.WOOD_WALL) && z.attackCooldown <= 0f) {
                        z.attackCooldown = 1.2f
                        if (rng.nextFloat() < 0.25f) {
                            world.set(checkX, fy, TileType.AIR)
                            spawnBurst(checkX + 0.5f, fy + 0.5f, blockedTile.primaryHex, 8)
                        }
                    }
                } else {
                    z.x = nx
                }
                val ny = z.y + z.vy * dt
                val footTile = world.get(z.x.toInt(), ny.toInt())
                if (z.vy >= 0f && footTile.solid) {
                    z.y = ny.toInt().toFloat() - 0.001f
                    z.vy = 0f
                } else {
                    z.y = ny
                }
            }

            if (z.type == ZombieType.SPITTER && hypot(dx, dy) in 3.5f..11f && !isDead) {
                z.spitCooldown -= dt
                if (z.spitCooldown <= 0f) {
                    z.spitCooldown = 2.8f
                    val len = hypot(dx, dy).coerceAtLeast(0.1f)
                    projectiles.add(
                        Projectile(
                            x = z.x,
                            y = z.y - if (perspective == CameraPerspective.TOP_DOWN) 0.2f else 1.1f,
                            vx = (dx / len) * 9.5f,
                            vy = (dy / len) * 9.5f,
                            damage = z.type.damage,
                            fromEnemy = true,
                            colorHex = 0xFF7AE582,
                            life = 1.7f,
                            radius = 0.22f
                        )
                    )
                }
            }

            if (!isDead && absDx < z.type.widthTiles * 0.95f && abs(playerY - z.y) < 1.55f && z.attackCooldown <= 0f) {
                z.attackCooldown = 1.05f
                hurtPlayer(z.type.damage)
            }
        }
    }

    fun spawnZombieNearEdge(forceWalker: Boolean = false, forceType: ZombieType? = null) {
        val side = if (rng.nextBoolean()) 1 else -1
        val sx = (playerX + side * rng.nextInt(11, 18)).toInt().coerceIn(3, world.width - 4)
        val sy = if (perspective == CameraPerspective.TOP_DOWN) {
            (playerY + rng.nextInt(-8, 9)).coerceIn(5f, (world.height - 5).toFloat())
        } else {
            world.surfaceHeights[sx].toFloat() - 0.1f
        }
        val type = forceType ?: when {
            forceWalker -> ZombieType.WALKER
            isBloodMoon() -> listOf(ZombieType.RUNNER, ZombieType.BRUTE, ZombieType.SPITTER).random(rng)
            isNight() -> {
                val r = rng.nextFloat()
                when {
                    r < 0.35f -> ZombieType.RUNNER
                    r < 0.58f -> ZombieType.SPITTER
                    r < 0.78f -> ZombieType.BRUTE
                    else -> ZombieType.WALKER
                }
            }
            else -> if (rng.nextFloat() < 0.22f) ZombieType.RUNNER else ZombieType.WALKER
        }
        val hpScale = 1f + (dayCount - 1) * 0.14f
        zombies.add(
            ZombieEntity(
                id = nextZombieId++,
                type = type,
                x = sx + 0.5f,
                y = sy,
                hp = type.maxHp * hpScale,
                maxHp = type.maxHp * hpScale
            )
        )
    }

    private fun updateTurrets(dt: Float) {
        turretTimer -= dt
        if (turretTimer > 0f || zombies.isEmpty()) return
        turretTimer = 0.55f
        val px = playerX.toInt()
        val py = playerY.toInt()
        for (y in (py - 10).coerceAtLeast(1)..(py + 10).coerceAtMost(world.height - 2)) {
            for (x in (px - 18).coerceAtLeast(1)..(px + 18).coerceAtMost(world.width - 2)) {
                if (world.get(x, y) == TileType.TURRET) {
                    val target = zombies.minByOrNull { hypot(it.x - (x + 0.5f), it.y - (y + 0.5f)) }
                    if (target != null && hypot(target.x - (x + 0.5f), target.y - (y + 0.5f)) < 12f) {
                        val dx = target.x - (x + 0.5f)
                        val dy = (target.y - target.type.heightTiles * 0.5f) - (y + 0.4f)
                        val len = hypot(dx, dy).coerceAtLeast(0.1f)
                        projectiles.add(
                            Projectile(
                                x = x + 0.5f,
                                y = y + 0.4f,
                                vx = (dx / len) * 19f,
                                vy = (dy / len) * 19f,
                                damage = 22f,
                                fromEnemy = false,
                                colorHex = 0xFFFF6B2B,
                                life = 0.85f
                            )
                        )
                    }
                }
            }
        }
    }

    private fun hurtPlayer(rawDmg: Float) {
        val dmg = rawDmg * (1f - visualState.outfit.armorBonus).coerceAtLeast(0.5f)
        health = (health - dmg).coerceAtLeast(0f)
        hitFlashTimer = 0.2f
        screenShake = 0.26f
        addFloatingText(playerX, playerY - 2.1f, "-${dmg.toInt()}", 0xFFE63946)
        spawnBurst(playerX, playerY - 1.0f, 0xFFE63946, 8)
        onFeedbackEvent?.invoke(FeedbackEvent.PLAYER_HURT)
        if (health <= 0f) triggerDeath()
    }

    private fun triggerDeath() {
        isDead = true
        input.moveAxisX = 0f
        input.moveAxisY = 0f
        input.moveLeft = false
        input.moveRight = false
        input.moveUp = false
        input.moveDown = false
        input.primaryActionHeld = false
    }

    fun respawn() {
        isDead = false
        health = maxHealth
        hunger = 85f
        energy = 100f
        playerX = world.width / 2f + 0.5f
        playerY = world.surfaceHeights[world.width / 2].toFloat() - 0.1f
        playerVx = 0f
        playerVy = 0f
        smoothCamX = playerX
        smoothCamY = playerY - 1.25f
        zombies.clear()
        showBanner("Respawned at camp!")
        dirtyForSave = true
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            val hitWall = perspective != CameraPerspective.TOP_DOWN && world.get(p.x.toInt(), p.y.toInt()).solid
            if (p.life <= 0f || hitWall) {
                spawnBurst(p.x, p.y, p.colorHex, 3)
                it.remove()
                continue
            }
            if (p.fromEnemy) {
                if (!isDead && abs(p.x - playerX) < 0.65f && abs(p.y - (playerY - if (perspective == CameraPerspective.TOP_DOWN) 0.1f else 0.9f)) < 1.0f) {
                    hurtPlayer(p.damage)
                    it.remove()
                }
            } else {
                val hitZ = zombies.firstOrNull { z ->
                    abs(p.x - z.x) < z.type.widthTiles * 0.72f &&
                        abs(p.y - (z.y - if (perspective == CameraPerspective.TOP_DOWN) 0.1f else z.type.heightTiles * 0.5f)) < (if (perspective == CameraPerspective.TOP_DOWN) 0.9f else z.type.heightTiles * 0.7f)
                }
                if (hitZ != null) {
                    val crit = rng.nextFloat() < 0.18f
                    damageZombie(hitZ, if (crit) p.damage * 1.5f else p.damage, crit, if (p.vx >= 0) 3.2f else -3.2f)
                    onFeedbackEvent?.invoke(FeedbackEvent.HIT_ENEMY)
                    it.remove()
                }
            }
        }
    }

    private fun updateLoot(dt: Float) {
        val it = lootDrops.iterator()
        while (it.hasNext()) {
            val l = it.next()
            l.life -= dt
            if (perspective != CameraPerspective.TOP_DOWN) {
                l.vy = (l.vy + 16f * dt).coerceAtMost(8f)
                val ny = l.y + l.vy * dt
                if (world.get(l.x.toInt(), (ny + 0.2f).toInt()).solid) l.vy = 0f else l.y = ny
            }
            if (!isDead && hypot(l.x - playerX, l.y - (playerY - 0.8f)) < 2.4f) {
                addItem(l.itemId, l.count)
                addFloatingText(l.x, l.y - 0.5f, "+${l.count} ${l.itemId.titleEn}", l.itemId.colorHex)
                it.remove()
                continue
            }
            if (l.life <= 0f) it.remove()
        }
    }

    private fun updateParticlesAndTexts(dt: Float) {
        val pit = particles.iterator()
        while (pit.hasNext()) {
            val pt = pit.next()
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            if (perspective != CameraPerspective.TOP_DOWN) pt.vy += pt.gravity * dt
            pt.life -= dt
            if (pt.life <= 0f) pit.remove()
        }
        val fit = floatingTexts.iterator()
        while (fit.hasNext()) {
            val ft = fit.next()
            ft.y -= dt * 1.35f
            ft.life -= dt
            if (ft.life <= 0f) fit.remove()
        }
    }

    private fun spawnBurst(x: Float, y: Float, colorHex: Long, count: Int) {
        val cap = qualityPreset.maxParticles
        if (particles.size >= cap) return
        val allowed = count.coerceAtMost(cap - particles.size)
        repeat(allowed) {
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = (rng.nextFloat() - 0.5f) * 5.6f,
                    vy = (if (perspective == CameraPerspective.TOP_DOWN) (rng.nextFloat() - 0.5f) * 5.6f else -rng.nextFloat() * 4.6f - 0.6f),
                    colorHex = colorHex,
                    life = rng.nextFloat() * 0.35f + 0.18f,
                    maxLife = 0.55f,
                    size = rng.nextFloat() * 0.12f + 0.08f
                )
            )
        }
    }

    private fun addFloatingText(x: Float, y: Float, text: String, colorHex: Long, isCrit: Boolean = false) {
        floatingTexts.add(FloatingText(x, y, text, colorHex, isCrit = isCrit))
    }

    private fun showBanner(message: String) {
        statusBanner = message
        bannerTimer = 3.2f
    }

    fun consumeDirtyFlag(): Boolean {
        val was = dirtyForSave
        dirtyForSave = false
        return was
    }

    fun toSaveWorld(): GameWorld = worldModel.copy(
        dayCount = dayCount.toLong(),
        timeOfDay = timeOfDay.toDouble(),
        playerX = playerX.toDouble(),
        playerY = playerY.toDouble(),
        health = health.toDouble(),
        maxHealth = maxHealth.toDouble(),
        hunger = hunger.toDouble(),
        energy = energy.toDouble(),
        kills = kills.toLong(),
        score = score.toLong(),
        inventoryCsv = GameCatalog.serializeInventory(inventory),
        equippedSlot = equippedSlot.toLong(),
        unlockedOutfitsCsv = unlockedOutfits.joinToString(","),
        exploredZonesCsv = world.encodeExploredCsv(),
        worldDeltasCsv = world.encodeDeltasCsv()
    )

    fun snapshot(): HudSnapshot {
        val boss = zombies.firstOrNull { it.type == ZombieType.ALPHA_BOSS }
        return HudSnapshot(
            health = health,
            maxHealth = maxHealth,
            hunger = hunger,
            energy = energy,
            dayCount = dayCount,
            timeOfDay = timeOfDay,
            isNight = isNight(),
            isBloodMoon = isBloodMoon(),
            kills = kills,
            score = score,
            level = level,
            xp = xp,
            exploredPercent = world.exploredPercent(),
            biome = world.biomeAt(playerX.toInt(), playerY.toInt()),
            hotbar = hotbarSlots.map { it to (inventory[it] ?: 0) },
            equippedSlot = equippedSlot,
            inventory = inventory.toMap(),
            isDead = isDead,
            statusBanner = statusBanner,
            activeBossHpRatio = boss?.let { (it.hp / it.maxHp).coerceIn(0f, 1f) },
            activeBossName = boss?.type?.titleEn,
            actionMode = actionMode,
            perspective = perspective,
            fpsEstimate = smoothedFps.toInt(),
            tickVersion = tickCounter
        )
    }
}
