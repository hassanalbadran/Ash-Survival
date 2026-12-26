package com.example.game

import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class WorldData(
    val width: Int,
    val height: Int,
    val seed: Long
) {
    val tiles: ByteArray = ByteArray(width * height)
    val baseTiles: ByteArray = ByteArray(width * height)
    val surfaceHeights: IntArray = IntArray(width)
    val exploredSectors: MutableSet<Int> = mutableSetOf()
    val sectorCount: Int = 18 // 18 horizontal world sectors across the explorable map

    fun inBounds(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height

    fun get(x: Int, y: Int): TileType {
        if (!inBounds(x, y)) return if (y >= height) TileType.DEEP_SLATE else TileType.AIR
        return TileType.fromId(tiles[y * width + x])
    }

    fun set(x: Int, y: Int, type: TileType) {
        if (!inBounds(x, y)) return
        tiles[y * width + x] = type.id
    }

    fun biomeAt(x: Int, y: Int): Biome {
        val sx = x.coerceIn(0, width - 1)
        if (y > surfaceHeights[sx] + 9) return Biome.UNDERGROUND
        val frac = sx.toFloat() / width.toFloat()
        return when {
            frac < 0.23f -> Biome.DESERT_WASTELAND
            frac < 0.46f -> Biome.DEAD_FOREST
            frac < 0.74f -> Biome.CITY_RUINS
            else -> Biome.TOXIC_SWAMP
        }
    }

    fun sectorForX(x: Int): Int {
        return ((x.toFloat() / width.toFloat()) * sectorCount).toInt().coerceIn(0, sectorCount - 1)
    }

    fun exploredPercent(): Int {
        return ((exploredSectors.size.toFloat() / sectorCount.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun encodeExploredCsv(): String = exploredSectors.sorted().joinToString(",")

    fun applyExploredCsv(csv: String) {
        exploredSectors.clear()
        if (csv.isBlank()) return
        csv.split(",").forEach { token ->
            token.trim().toIntOrNull()?.let { idx ->
                if (idx in 0 until sectorCount) exploredSectors.add(idx)
            }
        }
    }

    fun encodeDeltasCsv(maxBytes: Int = 160_000): String {
        val sb = StringBuilder()
        for (y in 0 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                val idx = rowOff + x
                val cur = tiles[idx]
                if (cur != baseTiles[idx]) {
                    if (sb.isNotEmpty()) sb.append(';')
                    sb.append(x).append(':').append(y).append(':').append(cur.toInt())
                    if (sb.length >= maxBytes - 16) return sb.toString()
                }
            }
        }
        return sb.toString()
    }

    fun applyDeltasCsv(csv: String) {
        if (csv.isBlank()) return
        csv.split(';').forEach { entry ->
            val p = entry.split(':')
            if (p.size == 3) {
                val x = p[0].toIntOrNull()
                val y = p[1].toIntOrNull()
                val id = p[2].toIntOrNull()?.toByte()
                if (x != null && y != null && id != null && inBounds(x, y)) {
                    tiles[y * width + x] = id
                }
            }
        }
    }
}

object WorldGenerator {
    fun generate(seed: Long, width: Int = 180, height: Int = 72): WorldData {
        val world = WorldData(width, height, seed)
        val rng = Random(seed)
        val phaseA = (seed % 997) * 0.01
        val phaseB = ((seed / 7) % 521) * 0.017

        // 1. Surface elevation and base strata
        for (x in 0 until width) {
            val base = 24.0
            val hill = sin(x * 0.055 + phaseA) * 3.8 + sin(x * 0.14 + phaseB) * 1.6
            // Keep spawn plaza gently flat around center
            val distCenter = abs(x - width / 2)
            val flatness = (distCenter / 12f).coerceIn(0f, 1f)
            val sy = (base + hill * flatness).toInt().coerceIn(18, 31)
            world.surfaceHeights[x] = sy
            val biome = world.biomeAt(x, sy)

            for (y in sy until height) {
                val depth = y - sy
                val tile = when {
                    depth == 0 -> when (biome) {
                        Biome.DESERT_WASTELAND -> TileType.SAND
                        Biome.TOXIC_SWAMP -> TileType.TOXIC_MUD
                        else -> TileType.GRASS
                    }
                    depth in 1..4 -> when (biome) {
                        Biome.DESERT_WASTELAND -> TileType.SAND
                        Biome.TOXIC_SWAMP -> if (rng.nextFloat() < 0.45f) TileType.TOXIC_MUD else TileType.DIRT
                        else -> TileType.DIRT
                    }
                    depth < 24 -> TileType.STONE
                    else -> TileType.DEEP_SLATE
                }
                world.set(x, y, tile)
            }
        }

        // 2. Underground caves (smooth horizontal tunnels + chambers)
        val caveCount = 12
        repeat(caveCount) {
            var cx = rng.nextInt(8, width - 8).toFloat()
            var cy = rng.nextInt(32, height - 10).toFloat()
            val len = rng.nextInt(14, 28)
            var dirX = if (rng.nextBoolean()) 1f else -1f
            for (step in 0 until len) {
                val r = rng.nextInt(2, 4)
                for (dy in -r..r) {
                    for (dx in -r..r) {
                        if (dx * dx + dy * dy <= r * r + 1) {
                            val tx = (cx + dx).toInt()
                            val ty = (cy + dy).toInt()
                            if (tx in 2 until width - 2 && ty in (world.surfaceHeights[tx] + 5) until height - 2) {
                                world.set(tx, ty, TileType.AIR)
                            }
                        }
                    }
                }
                cx += dirX * 1.4f
                cy += rng.nextFloat() * 1.8f - 0.9f
                if (rng.nextFloat() < 0.15f) dirX = -dirX
                cy = cy.coerceIn(30f, (height - 6).toFloat())
            }
        }

        // 3. Rich Ore Veins
        for (x in 2 until width - 2) {
            val sy = world.surfaceHeights[x]
            for (y in (sy + 4) until height - 2) {
                if (world.get(x, y) == TileType.STONE || world.get(x, y) == TileType.DEEP_SLATE) {
                    val depth = y - sy
                    val roll = rng.nextFloat()
                    when {
                        depth > 18 && roll < 0.026f -> world.set(x, y, TileType.AMBER_ORE)
                        depth > 8 && roll < 0.068f -> world.set(x, y, TileType.IRON_ORE)
                        roll < 0.095f -> world.set(x, y, TileType.SCRAP_METAL)
                        roll < 0.145f -> world.set(x, y, TileType.COAL_ORE)
                    }
                }
            }
        }

        // 4. Dead Forest & Swamp Trees
        var treeX = 8
        while (treeX < width - 8) {
            val distCenter = abs(treeX - width / 2)
            if (distCenter > 8) {
                val sy = world.surfaceHeights[treeX]
                val biome = world.biomeAt(treeX, sy)
                if ((biome == Biome.DEAD_FOREST || biome == Biome.TOXIC_SWAMP) && rng.nextFloat() < 0.55f) {
                    val trunkH = rng.nextInt(4, 7)
                    for (t in 1..trunkH) {
                        world.set(treeX, sy - t, TileType.WOOD_LOG)
                    }
                    val crownY = sy - trunkH
                    for (dy in -2..0) {
                        for (dx in -2..2) {
                            if (abs(dx) + abs(dy) <= 2 && world.get(treeX + dx, crownY + dy) == TileType.AIR) {
                                world.set(treeX + dx, crownY + dy, TileType.LEAVES)
                            }
                        }
                    }
                    treeX += rng.nextInt(5, 9)
                    continue
                }
            }
            treeX += rng.nextInt(3, 6)
        }

        // 5. Abandoned City Ruins & Supply Crates
        val ruinPositions = listOf(width / 2 - 22, width / 2 + 16, width / 2 + 34, width / 2 - 48, 22, width - 24)
        for (rx in ruinPositions) {
            if (rx !in 8 until width - 14) continue
            val sy = world.surfaceHeights[rx]
            val bw = rng.nextInt(6, 9)
            val bh = rng.nextInt(5, 8)
            for (dx in 0 until bw) {
                val bx = rx + dx
                if (dx == 0 || dx == bw - 1) {
                    for (dy in 1..bh) {
                        if (!(dx == 0 && dy in 1..2) && !(dx == bw - 1 && dy in 1..2 && rng.nextBoolean())) {
                            world.set(bx, sy - dy, TileType.RUIN_BRICK)
                        }
                    }
                }
                if (rng.nextFloat() < 0.85f) {
                    world.set(bx, sy - bh, TileType.SCRAP_METAL)
                }
                // Fill uneven ground beneath ruin
                for (fy in sy until (sy + 4).coerceAtMost(height)) {
                    if (world.get(bx, fy) == TileType.AIR) {
                        world.set(bx, fy, TileType.RUIN_BRICK)
                    }
                }
            }
            // Loot crate inside the ruin!
            world.set(rx + bw / 2, sy - 1, TileType.SUPPLY_CRATE)
            if (rng.nextBoolean()) {
                world.set(rx + bw / 2 - 1, sy - 2, TileType.TORCH)
            }
        }

        // 6. Starter Campfire & Safe Barricade near spawn center
        val cx = width / 2
        val csy = world.surfaceHeights[cx]
        world.set(cx, csy - 1, TileType.CAMPFIRE)
        world.set(cx - 2, csy - 1, TileType.TORCH)
        world.set(cx + 2, csy - 1, TileType.TORCH)
        world.set(cx - 5, csy - 1, TileType.WOOD_WALL)
        world.set(cx - 5, csy - 2, TileType.WOOD_WALL)
        world.set(cx + 5, csy - 1, TileType.WOOD_WALL)
        world.set(cx + 5, csy - 2, TileType.WOOD_WALL)
        world.set(cx + 3, csy - 1, TileType.SUPPLY_CRATE)

        // Underground extra loot crates
        repeat(8) {
            val lx = rng.nextInt(10, width - 10)
            for (y in (world.surfaceHeights[lx] + 10) until height - 4) {
                if (world.get(lx, y) == TileType.AIR && world.get(lx, y + 1).solid) {
                    world.set(lx, y, TileType.SUPPLY_CRATE)
                    break
                }
            }
        }

        // Copy generated terrain to baseTiles for compact delta saving!
        world.tiles.copyInto(world.baseTiles)
        world.exploredSectors.add(world.sectorForX(cx))
        world.exploredSectors.add((world.sectorForX(cx) + 1).coerceAtMost(world.sectorCount - 1))
        return world
    }
}
