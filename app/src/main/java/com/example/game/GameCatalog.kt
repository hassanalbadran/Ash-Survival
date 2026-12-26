package com.example.game

enum class Biome(val titleEn: String, val colorHex: Long) {
    DESERT_WASTELAND("Scorched Desert", 0xFFD4A35A),
    DEAD_FOREST("Dead Forest", 0xFF4F6D56),
    CITY_RUINS("City Ruins", 0xFF6B7785),
    TOXIC_SWAMP("Toxic Swamp", 0xFF567D46),
    UNDERGROUND("Deep Mines", 0xFF3E4C59)
}

enum class TileType(
    val id: Byte,
    val titleEn: String,
    val solid: Boolean,
    val hardness: Float,
    val primaryHex: Long,
    val accentHex: Long,
    val emitsLight: Boolean = false
) {
    AIR(0, "Air", false, 0f, 0x00000000, 0x00000000),
    DIRT(1, "Dirt", true, 0.45f, 0xFF6B4A35, 0xFF543827),
    GRASS(2, "Ash Grass", true, 0.45f, 0xFF6B4A35, 0xFF4E7A48),
    STONE(3, "Stone", true, 0.95f, 0xFF5A6570, 0xFF414B54),
    DEEP_SLATE(4, "Deep Slate", true, 1.6f, 0xFF2E353D, 0xFF1F252B),
    WOOD_LOG(5, "Timber", false, 0.55f, 0xFF5C3D28, 0xFF3E2819),
    LEAVES(6, "Leaves", false, 0.25f, 0xFF3A5A40, 0xFF2A4230),
    RUIN_BRICK(7, "Ruin Brick", true, 1.15f, 0xFF726B67, 0xFF4F4A46),
    SCRAP_METAL(8, "Scrap Metal", true, 1.25f, 0xFF6A7D8C, 0xFF93A8B5),
    IRON_ORE(9, "Iron Ore", true, 1.45f, 0xFF59636E, 0xFFE09F67),
    COAL_ORE(10, "Coal Ore", true, 0.95f, 0xFF555E66, 0xFF1A1E24),
    AMBER_ORE(11, "Amber Crystal", true, 1.9f, 0xFF424A56, 0xFFFFB703, emitsLight = true),
    SAND(12, "Sand", true, 0.4f, 0xFFC79D5B, 0xFFA67E43),
    TOXIC_MUD(13, "Toxic Mud", true, 0.6f, 0xFF41543A, 0xFF7AE582, emitsLight = true),
    WOOD_WALL(14, "Wood Wall", true, 0.8f, 0xFF8A5A36, 0xFF5D3A21),
    BARRICADE(15, "Barricade", true, 1.25f, 0xFF9E6D43, 0xFF6E7D8C),
    REINFORCED_WALL(16, "Reinforced Wall", true, 2.2f, 0xFF4D5D6C, 0xFF00D9C0),
    TORCH(17, "Torch", false, 0.2f, 0xFF7A4B2A, 0xFFFFB703, emitsLight = true),
    CAMPFIRE(18, "Campfire", false, 0.5f, 0xFF8A5A36, 0xFFFF6B2B, emitsLight = true),
    SUPPLY_CRATE(19, "Supply Crate", false, 0.5f, 0xFF3E5E4E, 0xFF00D9C0, emitsLight = true),
    TURRET(20, "Auto Turret", false, 0.9f, 0xFF2F3E4E, 0xFFFF6B2B, emitsLight = true);

    val dropItem: ItemId?
        get() = when (this) {
            STONE, DEEP_SLATE, RUIN_BRICK -> ItemId.STONE_BLOCK
            WOOD_LOG, LEAVES -> ItemId.WOOD
            SCRAP_METAL -> ItemId.SCRAP
            IRON_ORE -> ItemId.IRON_ORE
            COAL_ORE -> ItemId.COAL
            AMBER_ORE -> ItemId.AMBER_SHARD
            WOOD_WALL -> ItemId.WOOD_WALL
            BARRICADE -> ItemId.BARRICADE
            REINFORCED_WALL -> ItemId.REINFORCED_WALL
            TORCH -> ItemId.TORCH
            CAMPFIRE -> ItemId.CAMPFIRE
            TURRET -> ItemId.TURRET
            else -> null
        }

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: Byte): TileType = byId[id] ?: AIR
    }
}

enum class ItemCategory(val titleEn: String) {
    TOOL("Tools"),
    MELEE("Melee"),
    RANGED("Guns"),
    BUILD("Build"),
    HEAL("Heal"),
    RESOURCE("Loot")
}

enum class ItemId(
    val titleEn: String,
    val descEn: String,
    val category: ItemCategory,
    val colorHex: Long,
    val damage: Float = 0f,
    val range: Float = 2.4f,
    val cooldown: Float = 0.45f,
    val miningPower: Float = 0.5f,
    val healAmount: Float = 0f,
    val hungerRestore: Float = 0f,
    val energyRestore: Float = 0f,
    val pellets: Int = 1,
    val usesAmmo: Boolean = false
) {
    PICKAXE_IRON("Iron Pickaxe", "Mines stone, scrap & iron fast", ItemCategory.TOOL, 0xFF93A8B5, damage = 14f, miningPower = 1.6f, cooldown = 0.34f),
    PICKAXE_CRYSTAL("Amber Pickaxe", "Shatters deep crystals & armor walls", ItemCategory.TOOL, 0xFFFFB703, damage = 22f, miningPower = 3.0f, cooldown = 0.28f),
    KATANA("Tactical Katana", "Fast blade with crisp crits & reach", ItemCategory.MELEE, 0xFF00D9C0, damage = 32f, range = 2.9f, cooldown = 0.32f),
    BASEBALL_BAT("Spiked Bat", "Heavy knockback against hordes", ItemCategory.MELEE, 0xFFC79D5B, damage = 24f, range = 2.6f, cooldown = 0.42f),
    EMBER_BLADE("Ember Blade", "Blazing boss-slayer greatsword", ItemCategory.MELEE, 0xFFFF6B2B, damage = 56f, range = 3.3f, cooldown = 0.28f),
    PISTOL("Survivor Pistol", "Reliable semi-auto sidearm", ItemCategory.RANGED, 0xFFADB5BD, damage = 28f, range = 12f, cooldown = 0.30f, usesAmmo = true),
    SHOTGUN("Pump Shotgun", "Fires 5 lethal pellets at close range", ItemCategory.RANGED, 0xFFE63946, damage = 19f, range = 9.5f, cooldown = 0.68f, pellets = 5, usesAmmo = true),
    CROSSBOW("Plasma Bow", "High-velocity piercing energy bolt", ItemCategory.RANGED, 0xFF7AE582, damage = 64f, range = 14f, cooldown = 0.55f, usesAmmo = true),
    WOOD_WALL("Wood Wall", "Quick shelter against night waves", ItemCategory.BUILD, 0xFF8A5A36),
    STONE_BLOCK("Stone Brick", "Durable ruin masonry", ItemCategory.BUILD, 0xFF6C757D),
    BARRICADE("Barricade", "Fortifies choke points", ItemCategory.BUILD, 0xFF9E6D43),
    REINFORCED_WALL("Steel Wall", "Heavy-duty base armor", ItemCategory.BUILD, 0xFF00D9C0),
    TORCH("Torch", "Lights up caves and dark nights", ItemCategory.BUILD, 0xFFFFB703),
    CAMPFIRE("Campfire", "Warmth & passive healing nearby", ItemCategory.BUILD, 0xFFFF6B2B),
    TURRET("Auto Turret", "Automatically targets nearby zombies", ItemCategory.BUILD, 0xFFFF4D6D),
    BANDAGE("Bandage", "Restores +35 HP immediately", ItemCategory.HEAL, 0xFF7AE582, healAmount = 35f),
    MEDKIT("Medkit", "Restores +80 HP & +25 Energy", ItemCategory.HEAL, 0xFF00D9C0, healAmount = 80f, energyRestore = 25f),
    CANNED_FOOD("Rations", "Restores +45 Hunger & +15 HP", ItemCategory.HEAL, 0xFFFF9248, healAmount = 15f, hungerRestore = 45f),
    ENERGY_DRINK("Energy Drink", "Restores +60 Energy boost", ItemCategory.HEAL, 0xFF7AE582, energyRestore = 60f),
    AMMO("Ammo", "Used by firearms & crossbow", ItemCategory.RESOURCE, 0xFFFFB703),
    WOOD("Wood", "Essential building & fuel timber", ItemCategory.RESOURCE, 0xFF8A5A36),
    SCRAP("Scrap", "Used for weapons & turrets", ItemCategory.RESOURCE, 0xFF93A8B5),
    IRON_ORE("Iron Ore", "Forges strong weapons & walls", ItemCategory.RESOURCE, 0xFFE09F67),
    COAL("Coal", "Fuel for torches & campfires", ItemCategory.RESOURCE, 0xFF495057),
    AMBER_SHARD("Amber Shard", "Rare crystal for endgame gear", ItemCategory.RESOURCE, 0xFFFFB703);

    val placeTile: TileType?
        get() = when (this) {
            WOOD_WALL -> TileType.WOOD_WALL
            STONE_BLOCK -> TileType.RUIN_BRICK
            BARRICADE -> TileType.BARRICADE
            REINFORCED_WALL -> TileType.REINFORCED_WALL
            TORCH -> TileType.TORCH
            CAMPFIRE -> TileType.CAMPFIRE
            TURRET -> TileType.TURRET
            else -> null
        }

    companion object {
        fun safeFrom(raw: String): ItemId? = entries.firstOrNull { it.name == raw }
    }
}

data class RecipeIngredient(val item: ItemId, val count: Int)

data class CraftingRecipe(
    val id: String,
    val output: ItemId,
    val outputCount: Int,
    val ingredients: List<RecipeIngredient>
)

object GameCatalog {
    val hairColors = listOf(
        "#261C18" to "Espresso",
        "#111318" to "Jet Black",
        "#6D2E2E" to "Auburn",
        "#B07D3F" to "Honey Blonde",
        "#00B8A9" to "Neon Teal",
        "#8A4FFF" to "Violet"
    )

    val skinTones = listOf(
        "#F3D3BD" to "Fair",
        "#E4B89B" to "Warm Light",
        "#D09B76" to "Olive",
        "#B07853" to "Tan",
        "#7D5137" to "Deep"
    )

    val starterInventoryCsv = listOf(
        ItemId.PICKAXE_IRON to 1,
        ItemId.KATANA to 1,
        ItemId.PISTOL to 1,
        ItemId.AMMO to 36,
        ItemId.TORCH to 10,
        ItemId.WOOD_WALL to 12,
        ItemId.BANDAGE to 4,
        ItemId.CANNED_FOOD to 3,
        ItemId.WOOD to 10,
        ItemId.SCRAP to 6
    ).joinToString(",") { "${it.first.name}:${it.second}" }

    val defaultHotbarOrder = listOf(
        ItemId.PICKAXE_IRON,
        ItemId.KATANA,
        ItemId.PISTOL,
        ItemId.TORCH,
        ItemId.WOOD_WALL,
        ItemId.BANDAGE,
        ItemId.CANNED_FOOD,
        ItemId.CAMPFIRE
    )

    val recipes = listOf(
        CraftingRecipe("torch", ItemId.TORCH, 4, listOf(RecipeIngredient(ItemId.WOOD, 2), RecipeIngredient(ItemId.COAL, 1))),
        CraftingRecipe("wood_wall", ItemId.WOOD_WALL, 4, listOf(RecipeIngredient(ItemId.WOOD, 2))),
        CraftingRecipe("barricade", ItemId.BARRICADE, 2, listOf(RecipeIngredient(ItemId.WOOD, 3), RecipeIngredient(ItemId.SCRAP, 2))),
        CraftingRecipe("campfire", ItemId.CAMPFIRE, 1, listOf(RecipeIngredient(ItemId.WOOD, 4), RecipeIngredient(ItemId.COAL, 2))),
        CraftingRecipe("reinforced_wall", ItemId.REINFORCED_WALL, 3, listOf(RecipeIngredient(ItemId.STONE_BLOCK, 3), RecipeIngredient(ItemId.IRON_ORE, 2))),
        CraftingRecipe("ammo", ItemId.AMMO, 12, listOf(RecipeIngredient(ItemId.SCRAP, 2), RecipeIngredient(ItemId.COAL, 1))),
        CraftingRecipe("bandage", ItemId.BANDAGE, 2, listOf(RecipeIngredient(ItemId.WOOD, 2), RecipeIngredient(ItemId.SCRAP, 1))),
        CraftingRecipe("medkit", ItemId.MEDKIT, 1, listOf(RecipeIngredient(ItemId.BANDAGE, 2), RecipeIngredient(ItemId.AMBER_SHARD, 1))),
        CraftingRecipe("bat", ItemId.BASEBALL_BAT, 1, listOf(RecipeIngredient(ItemId.WOOD, 5), RecipeIngredient(ItemId.SCRAP, 4))),
        CraftingRecipe("shotgun", ItemId.SHOTGUN, 1, listOf(RecipeIngredient(ItemId.SCRAP, 8), RecipeIngredient(ItemId.IRON_ORE, 6), RecipeIngredient(ItemId.WOOD, 4))),
        CraftingRecipe("pickaxe_crystal", ItemId.PICKAXE_CRYSTAL, 1, listOf(RecipeIngredient(ItemId.IRON_ORE, 6), RecipeIngredient(ItemId.AMBER_SHARD, 3))),
        CraftingRecipe("turret", ItemId.TURRET, 1, listOf(RecipeIngredient(ItemId.SCRAP, 10), RecipeIngredient(ItemId.IRON_ORE, 6), RecipeIngredient(ItemId.AMBER_SHARD, 2))),
        CraftingRecipe("crossbow", ItemId.CROSSBOW, 1, listOf(RecipeIngredient(ItemId.IRON_ORE, 8), RecipeIngredient(ItemId.AMBER_SHARD, 4), RecipeIngredient(ItemId.SCRAP, 6))),
        CraftingRecipe("ember_blade", ItemId.EMBER_BLADE, 1, listOf(RecipeIngredient(ItemId.IRON_ORE, 10), RecipeIngredient(ItemId.AMBER_SHARD, 6), RecipeIngredient(ItemId.COAL, 6)))
    )

    fun parseInventory(csv: String): LinkedHashMap<ItemId, Int> {
        val map = LinkedHashMap<ItemId, Int>()
        if (csv.isBlank()) return map
        csv.split(",").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val id = ItemId.safeFrom(parts[0].trim())
                val qty = parts[1].trim().toIntOrNull() ?: 0
                if (id != null && qty > 0) {
                    map[id] = (map[id] ?: 0) + qty
                }
            }
        }
        return map
    }

    fun serializeInventory(map: Map<ItemId, Int>): String {
        return map.entries
            .filter { it.value > 0 }
            .joinToString(",") { "${it.key.name}:${it.value}" }
            .take(2000)
    }
}

enum class ZombieType(
    val titleEn: String,
    val maxHp: Float,
    val speed: Float,
    val damage: Float,
    val scoreValue: Int,
    val xpValue: Int,
    val bodyHex: Long,
    val eyeHex: Long,
    val widthTiles: Float,
    val heightTiles: Float
) {
    WALKER("Shambler", 55f, 2.2f, 11f, 25, 18, 0xFF4A6B53, 0xFFFFB703, 0.72f, 1.72f),
    RUNNER("Night Runner", 42f, 4.3f, 14f, 45, 28, 0xFF5D465E, 0xFFFF4D6D, 0.68f, 1.66f),
    BRUTE("Armored Brute", 140f, 1.65f, 22f, 90, 55, 0xFF3A444D, 0xFFFF6B2B, 0.98f, 2.08f),
    SPITTER("Acid Spitter", 62f, 2.4f, 12f, 65, 40, 0xFF3B663B, 0xFF7AE582, 0.74f, 1.70f),
    ALPHA_BOSS("Blood Moon Alpha", 420f, 2.75f, 28f, 350, 180, 0xFF3B131D, 0xFFFF2E4C, 1.38f, 2.55f)
}
