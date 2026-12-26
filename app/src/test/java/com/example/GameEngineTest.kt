package com.example

import com.example.data.CameraPerspective
import com.example.data.GameWorld
import com.example.data.HairStyle
import com.example.data.OutfitStyle
import com.example.data.QualityPreset
import com.example.game.ActionMode
import com.example.game.Biome
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.ItemId
import com.example.game.PlayerVisualState
import com.example.game.TileType
import com.example.game.WorldGenerator
import com.example.game.ZombieEntity
import com.example.game.ZombieType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    private fun createEngine(
        seed: Long = 42L,
        quality: QualityPreset = QualityPreset.BALANCED,
        perspective: CameraPerspective = CameraPerspective.SIDE_2D
    ): GameEngine {
        val worldModel = GameWorld(
            id = "test_world",
            name = "Dead City",
            seed = seed,
            width = 128L,
            height = 72L,
            playerX = 64.0,
            playerY = 20.0,
            health = 100.0,
            maxHealth = 100.0,
            hunger = 100.0,
            energy = 100.0,
            dayCount = 1L,
            timeOfDay = 0.28,
            inventoryCsv = GameCatalog.starterInventoryCsv
        )
        return GameEngine(
            worldModel = worldModel,
            visualState = PlayerVisualState(
                outfit = OutfitStyle.VANGUARD,
                hairStyle = HairStyle.HIGH_PONYTAIL,
                hairColorHex = "#261C18",
                skinToneHex = "#E4B89B"
            ),
            qualityPreset = quality,
            perspective = perspective,
            autoAimEnabled = true,
            initialLevel = 1,
            initialXp = 0
        )
    }

    @Test
    fun worldGenerator_isDeterministicAndContainsBiomes() {
        val w1 = WorldGenerator.generate(seed = 777L, width = 200, height = 80)
        val w2 = WorldGenerator.generate(seed = 777L, width = 200, height = 80)
        assertEquals(w1.surfaceHeights.toList(), w2.surfaceHeights.toList())
        assertEquals(w1.get(50, w1.surfaceHeights[50]), w2.get(50, w2.surfaceHeights[50]))

        val biomes = (0 until w1.width step 8).map { w1.biomeAt(it, w1.surfaceHeights[it]) }.toSet()
        assertTrue("Expected multiple biomes, got $biomes", biomes.size >= 3)
        assertTrue(biomes.contains(Biome.CITY_RUINS) || biomes.contains(Biome.DEAD_FOREST) || biomes.contains(Biome.DESERT_WASTELAND))
    }

    @Test
    fun worldDeltaCsv_roundTripsEditsAndExploration() {
        val world = WorldGenerator.generate(seed = 101L, width = 128, height = 72)
        val tx = 64
        val ty = world.surfaceHeights[tx]
        world.set(tx, ty, TileType.REINFORCED_WALL)
        world.exploredSectors.add(world.sectorForX(tx))
        val deltaCsv = world.encodeDeltasCsv()
        val exploredCsv = world.encodeExploredCsv()

        val restored = WorldGenerator.generate(seed = 101L, width = 128, height = 72)
        restored.applyDeltasCsv(deltaCsv)
        restored.applyExploredCsv(exploredCsv)
        assertEquals(TileType.REINFORCED_WALL, restored.get(tx, ty))
        assertTrue(restored.exploredSectors.contains(restored.sectorForX(tx)))
    }

    @Test
    fun sideView_analogMovementAndSwipeUpJumpWork() {
        val engine = createEngine(perspective = CameraPerspective.SIDE_2D)
        val startX = engine.playerX
        // Settle onto ground
        repeat(40) { engine.step(0.03f) }
        assertTrue("Player should be grounded", engine.grounded)

        // Analog right run
        engine.input.moveAxisX = 1.0f
        repeat(20) { engine.step(0.03f) }
        assertTrue("Player should move right with analog axis", engine.playerX > startX + 1.0f)
        assertTrue(engine.facingRight)

        // Swipe up triggers jump in Side View
        val groundY = engine.playerY
        engine.input.moveAxisX = 0f
        engine.input.moveAxisY = -0.9f
        engine.step(0.03f)
        engine.step(0.03f)
        engine.step(0.03f)
        assertTrue("Swipe-up on joystick should jump upward", engine.playerY < groundY - 0.1f)
    }

    @Test
    fun topDown_full360AnalogMovementWorks() {
        val engine = createEngine(perspective = CameraPerspective.TOP_DOWN)
        val startX = engine.playerX
        val startY = engine.playerY
        engine.input.moveAxisX = 0.7f
        engine.input.moveAxisY = -0.7f
        repeat(15) { engine.step(0.03f) }
        assertTrue("Top-down diagonal X should increase", engine.playerX > startX + 0.5f)
        assertTrue("Top-down diagonal Y should decrease", engine.playerY < startY - 0.5f)
    }

    @Test
    fun perspectiveSwitchingCyclesAllThreeModes() {
        val engine = createEngine(perspective = CameraPerspective.SIDE_2D)
        val p1 = engine.perspective.next()
        engine.switchPerspective(p1)
        assertEquals(CameraPerspective.TOP_DOWN, engine.perspective)

        val p2 = engine.perspective.next()
        engine.switchPerspective(p2)
        assertEquals(CameraPerspective.ACTION_ZOOM, engine.perspective)

        val p3 = engine.perspective.next()
        engine.switchPerspective(p3)
        assertEquals(CameraPerspective.SIDE_2D, engine.perspective)
    }

    @Test
    fun miningBlock_breaksTileDropsLootAndRecordsDelta() {
        val engine = createEngine()
        val tx = engine.playerX.toInt() + 1
        val ty = (engine.world.surfaceHeights[tx] + 2).coerceIn(4, engine.world.height - 4)
        engine.world.baseTiles[ty * engine.world.width + tx] = TileType.IRON_ORE.id
        engine.world.set(tx, ty, TileType.IRON_ORE)
        val initialDrops = engine.lootDrops.size

        repeat(80) { engine.mineBlockStep(tx, ty, 0.08f) }
        assertEquals(TileType.AIR, engine.world.get(tx, ty))
        assertTrue("Breaking iron ore should spawn loot drop", engine.lootDrops.size > initialDrops)
        assertTrue("Delta CSV should contain mined block", engine.world.encodeDeltasCsv().isNotEmpty())
    }

    @Test
    fun placingBlock_succeedsInAirAndPreventsSelfEntrapment() {
        val engine = createEngine()
        engine.addItem(ItemId.WOOD_WALL, 5)
        val beforeCount = engine.inventory[ItemId.WOOD_WALL] ?: 0

        // Cannot place inside player hitbox
        val blocked = engine.tryPlaceBlock(engine.playerX.toInt(), (engine.playerY - 0.5f).toInt(), ItemId.WOOD_WALL)
        assertFalse("Should not trap player inside placed solid block", blocked)

        // Can place cleanly nearby in air
        val tx = engine.playerX.toInt() + 3
        val ty = (engine.playerY - 2f).toInt()
        engine.world.set(tx, ty, TileType.AIR)
        val placed = engine.tryPlaceBlock(tx, ty, ItemId.WOOD_WALL)
        assertTrue(placed)
        assertEquals(TileType.WOOD_WALL, engine.world.get(tx, ty))
        assertEquals(beforeCount - 1, engine.inventory[ItemId.WOOD_WALL])
    }

    @Test
    fun combat_manualAimRangedFiresProjectileAndConsumesAmmo() {
        val engine = createEngine()
        engine.addItem(ItemId.AMMO, 10)
        val startAmmo = engine.inventory[ItemId.AMMO] ?: 0
        val pistolIdx = engine.hotbarSlots.indexOf(ItemId.PISTOL).takeIf { it >= 0 } ?: run {
            engine.hotbarSlots[0] = ItemId.PISTOL
            0
        }
        engine.selectHotbarSlot(pistolIdx)
        engine.input.isManualAiming = true
        engine.input.aimAxisX = 1f
        engine.input.aimAxisY = 0f

        engine.triggerPrimaryAction(0.05f)
        assertTrue("Ranged fire should spawn projectile", engine.projectiles.isNotEmpty())
        assertEquals(startAmmo - 1, engine.inventory[ItemId.AMMO])
    }

    @Test
    fun crafting_deductsIngredientsAndGrantsOutput() {
        val engine = createEngine()
        val recipe = GameCatalog.recipes.first { it.output == ItemId.TORCH }
        recipe.ingredients.forEach { engine.addItem(it.item, it.count + 5) }
        val beforeTorches = engine.inventory[ItemId.TORCH] ?: 0

        assertTrue(engine.canCraft(recipe))
        val ok = engine.craft(recipe)
        assertTrue(ok)
        assertEquals(beforeTorches + recipe.outputCount, engine.inventory[ItemId.TORCH])
    }

    @Test
    fun consumables_restoreHealthAndHunger() {
        val engine = createEngine()
        engine.health = 40f
        engine.hunger = 50f
        engine.addItem(ItemId.MEDKIT, 1)
        engine.addItem(ItemId.CANNED_FOOD, 1)

        assertTrue(engine.consumeItem(ItemId.MEDKIT))
        assertTrue("Medkit should heal HP", engine.health > 40f)
        assertTrue(engine.consumeItem(ItemId.CANNED_FOOD))
        assertTrue("Food should restore hunger", engine.hunger > 50f)
    }

    @Test
    fun bloodMoonAndRespawnWorkProperly() {
        val engine = createEngine()
        engine.dayCount = 3
        engine.timeOfDay = 0.85f
        assertTrue("Day 3 night should be a Blood Moon", engine.isBloodMoon())

        engine.health = 0f
        engine.isDead = true
        engine.respawn()
        assertFalse(engine.isDead)
        assertTrue(engine.health > 0f)
    }

    @Test
    fun zombieKill_grantsScoreAndXp() {
        val engine = createEngine()
        val initialScore = engine.score
        val initialKills = engine.kills
        val zombie = ZombieEntity(
            id = 999,
            type = ZombieType.WALKER,
            x = engine.playerX + 1.1f,
            y = engine.playerY,
            hp = 5f,
            maxHp = 40f
        )
        engine.zombies.add(zombie)
        engine.hotbarSlots[0] = ItemId.KATANA
        engine.selectHotbarSlot(0)
        engine.actionMode = ActionMode.COMBAT
        engine.attackCooldown = 0f
        engine.triggerPrimaryAction(0.05f)
        engine.step(0.03f)

        assertTrue("Killing zombie should increment kills", engine.kills > initialKills)
        assertTrue("Killing zombie should increase score", engine.score > initialScore)
    }

    @Test
    fun toSaveWorld_serializesStateCleanly() {
        val engine = createEngine()
        engine.dayCount = 4
        engine.kills = 17
        engine.score = 320
        val saved = engine.toSaveWorld()
        assertEquals(4L, saved.dayCount)
        assertEquals(17L, saved.kills)
        assertEquals(320L, saved.score)
        assertNotNull(saved.inventoryCsv)
        assertNotEquals("", saved.inventoryCsv)
    }

    @Test
    fun qualityPresets_scaleBudgetsAppropriately() {
        assertTrue(QualityPreset.LOW.maxParticles < QualityPreset.BALANCED.maxParticles)
        assertTrue(QualityPreset.BALANCED.maxParticles < QualityPreset.ULTRA.maxParticles)
        assertTrue(QualityPreset.LOW.maxZombies <= QualityPreset.ULTRA.maxZombies)
    }
}
