package com.example.game

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.CameraPerspective
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class CameraTransform(
    val camX: Float,
    val camY: Float,
    val tilePx: Float
)

fun computeCamera(engine: GameEngine, widthPx: Float, heightPx: Float): CameraTransform {
    val baseTilesWide = when (engine.perspective) {
        CameraPerspective.SIDE_2D -> if (widthPx > heightPx) 24f else 13.5f
        CameraPerspective.ACTION_ZOOM -> if (widthPx > heightPx) 14.5f else 9.2f
        CameraPerspective.TOP_DOWN -> if (widthPx > heightPx) 20f else 12.0f
    }
    val tilePx = (widthPx / baseTilesWide).coerceIn(22f, 92f)
    val shakeAmp = engine.screenShake * tilePx * 0.45f
    val sx = if (shakeAmp > 0.5f) sin(engine.idlePhase * 28f) * shakeAmp else 0f
    val sy = if (shakeAmp > 0.5f) cos(engine.idlePhase * 34f) * shakeAmp else 0f
    val lookLead = if (engine.perspective == CameraPerspective.ACTION_ZOOM) {
        if (engine.facingRight) 2.0f else -2.0f
    } else 0f
    return CameraTransform(
        camX = engine.playerX + lookLead + sx / tilePx,
        camY = engine.playerY - (if (engine.perspective == CameraPerspective.TOP_DOWN) 0f else 1.15f) + sy / tilePx,
        tilePx = tilePx
    )
}

fun screenToWorld(screenPos: Offset, widthPx: Float, heightPx: Float, cam: CameraTransform): Offset {
    val wx = cam.camX + (screenPos.x - widthPx * 0.5f) / cam.tilePx
    val wy = cam.camY + (screenPos.y - heightPx * 0.5f) / cam.tilePx
    return Offset(wx, wy)
}

fun DrawScope.renderGameWorld(engine: GameEngine, cam: CameraTransform) {
    if (engine.perspective == CameraPerspective.TOP_DOWN) {
        renderTopDownWorld(engine, cam)
    } else {
        renderSideViewWorld(engine, cam)
    }
}

private fun DrawScope.renderSideViewWorld(engine: GameEngine, cam: CameraTransform) {
    val w = size.width
    val h = size.height
    val tilePx = cam.tilePx
    val quality = engine.qualityPreset

    // 1. Dynamic sky gradient (Dawn -> Day -> Sunset -> Midnight -> Blood Moon)
    val nightAmt = when {
        engine.timeOfDay > 0.58f && engine.timeOfDay < 0.72f -> (engine.timeOfDay - 0.58f) / 0.14f
        engine.timeOfDay >= 0.72f || engine.timeOfDay < 0.12f -> 1f
        engine.timeOfDay in 0.12f..0.24f -> 1f - (engine.timeOfDay - 0.12f) / 0.12f
        else -> 0f
    }.coerceIn(0f, 1f)

    val topSky = lerpColor(Color(0xFF1F384A), if (engine.isBloodMoon()) Color(0xFF280B12) else Color(0xFF070B11), nightAmt)
    val midSky = lerpColor(Color(0xFF426778), if (engine.isBloodMoon()) Color(0xFF561822) else Color(0xFF111C28), nightAmt)
    val botSky = lerpColor(Color(0xFFD97845), if (engine.isBloodMoon()) Color(0xFF8C252C) else Color(0xFF1B2B3A), nightAmt * 0.75f + 0.1f)
    drawRect(
        brush = Brush.verticalGradient(listOf(topSky, midSky, botSky)),
        size = size
    )

    // Stars at night
    if (nightAmt > 0.25f) {
        val starCount = if (quality.enableParallax) 42 else 16
        for (i in 0 until starCount) {
            val sx = ((i * 97.3f + engine.idlePhase * 0.2f) % w)
            val sy = ((i * 53.7f) % (h * 0.45f))
            drawCircle(
                color = Color.White.copy(alpha = (nightAmt * (0.35f + (i % 4) * 0.15f)).coerceAtMost(0.9f)),
                radius = if (i % 5 == 0) 2.6f else 1.5f,
                center = Offset(sx, sy)
            )
        }
    }

    // Sun / Blood Moon
    val celestialX = w * (0.15f + engine.timeOfDay * 0.7f)
    val celestialY = h * (0.28f - sin(engine.timeOfDay * Math.PI.toFloat()) * 0.16f)
    val moonColor = if (engine.isBloodMoon()) Color(0xFFE63946) else if (nightAmt > 0.5f) Color(0xFFE2ECF2) else Color(0xFFFFB703)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(moonColor.copy(alpha = 0.55f), Color.Transparent),
            center = Offset(celestialX, celestialY),
            radius = tilePx * 2.9f
        ),
        radius = tilePx * 2.9f,
        center = Offset(celestialX, celestialY)
    )
    drawCircle(moonColor, tilePx * 1.1f, Offset(celestialX, celestialY))

    // Parallax ruined skyline
    if (quality.enableParallax) {
        val offsetBack = (cam.camX * tilePx * 0.14f)
        val bColor = lerpColor(Color(0xFF212D38), Color(0xFF0A0F14), nightAmt)
        for (i in -2..20) {
            val bx = i * 98f - (offsetBack % 98f)
            val bh = 110f + ((abs(i * 37) % 145))
            drawRect(bColor.copy(alpha = 0.68f), Offset(bx, h * 0.68f - bh), Size(74f, bh + h * 0.4f))
            // Faint lit windows
            if (i % 3 == 0) {
                drawRect(Color(0xFFFF9248).copy(alpha = 0.25f + nightAmt * 0.3f), Offset(bx + 18f, h * 0.68f - bh + 24f), Size(10f, 14f))
                drawRect(Color(0xFF00D9C0).copy(alpha = 0.22f + nightAmt * 0.25f), Offset(bx + 42f, h * 0.68f - bh + 52f), Size(10f, 14f))
            }
        }
    }

    // 2. Visible tile range
    val halfTilesW = (w * 0.5f) / tilePx + 2f
    val halfTilesH = (h * 0.5f) / tilePx + 2f
    val minX = (cam.camX - halfTilesW).toInt().coerceAtLeast(0)
    val maxX = (cam.camX + halfTilesW).toInt().coerceAtMost(engine.world.width - 1)
    val minY = (cam.camY - halfTilesH).toInt().coerceAtLeast(0)
    val maxY = (cam.camY + halfTilesH).toInt().coerceAtMost(engine.world.height - 1)

    val lightSources = mutableListOf<Pair<Offset, Color>>()

    for (ty in minY..maxY) {
        val screenY = h * 0.5f + (ty - cam.camY) * tilePx
        for (tx in minX..maxX) {
            val tile = engine.world.get(tx, ty)
            if (tile == TileType.AIR) continue
            val screenX = w * 0.5f + (tx - cam.camX) * tilePx
            drawTile(tile, screenX, screenY, tilePx, engine.idlePhase)
            if (tile.emitsLight && quality.enableDynamicLights) {
                lightSources.add(Offset(screenX + tilePx * 0.5f, screenY + tilePx * 0.5f) to Color(tile.accentHex))
            }
        }
    }

    // Active mining crack overlay
    if (engine.miningX in minX..maxX && engine.miningY in minY..maxY && engine.miningProgress > 0f) {
        val mx = w * 0.5f + (engine.miningX - cam.camX) * tilePx
        val my = h * 0.5f + (engine.miningY - cam.camY) * tilePx
        drawRect(
            color = Color(0xFFFFB703).copy(alpha = 0.25f + engine.miningProgress * 0.35f),
            topLeft = Offset(mx, my),
            size = Size(tilePx, tilePx)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(mx, my),
            size = Size(tilePx, tilePx),
            style = Stroke(width = 3f)
        )
        val p = engine.miningProgress
        drawLine(Color.Black, Offset(mx + tilePx * 0.2f, my + tilePx * 0.2f), Offset(mx + tilePx * (0.2f + p * 0.6f), my + tilePx * (0.2f + p * 0.6f)), strokeWidth = 3f)
    }

    // 3. Loot drops
    for (drop in engine.lootDrops) {
        val lx = w * 0.5f + (drop.x - cam.camX) * tilePx
        val ly = h * 0.5f + (drop.y - cam.camY) * tilePx + sin(engine.idlePhase * 2f + drop.x) * 4f
        drawCircle(Color(drop.itemId.colorHex).copy(alpha = 0.28f), tilePx * 0.42f, Offset(lx, ly))
        drawRoundRect(
            color = Color(drop.itemId.colorHex),
            topLeft = Offset(lx - tilePx * 0.19f, ly - tilePx * 0.19f),
            size = Size(tilePx * 0.38f, tilePx * 0.38f),
            cornerRadius = CornerRadius(6f)
        )
    }

    // 4. Zombies
    for (z in engine.zombies) {
        val zx = w * 0.5f + (z.x - cam.camX) * tilePx
        val zy = h * 0.5f + (z.y - cam.camY) * tilePx
        if (zx < -tilePx * 3 || zx > w + tilePx * 3) continue
        drawZombie(z, zx, zy, tilePx)
    }

    // 5. Heroine
    val px = w * 0.5f + (engine.playerX - cam.camX) * tilePx
    val py = h * 0.5f + (engine.playerY - cam.camY) * tilePx
    val swingProg = if (engine.attackSwingTimer > 0f && engine.attackSwingDuration > 0f) {
        (engine.attackSwingTimer / engine.attackSwingDuration).coerceIn(0f, 1f)
    } else 0f
    drawHeroineSide(
        footCenterX = px,
        footY = py,
        unitHeight = tilePx * 1.85f,
        facingRight = engine.facingRight,
        visual = engine.visualState,
        walkPhase = engine.walkAnimPhase,
        idlePhase = engine.idlePhase,
        isMoving = abs(engine.playerVx) > 0.6f && engine.grounded,
        equippedItem = engine.currentEquippedItem(),
        swingProgress = swingProg,
        muzzleFlash = engine.muzzleFlashTimer > 0f,
        hitFlash = engine.hitFlashTimer > 0f
    )

    // 6. Projectiles, particles & floating numbers
    renderProjectilesAndEffects(engine, cam, w, h)

    // 7. Dynamic night darkness + warm light glows
    if (nightAmt > 0.12f) {
        drawRect(
            color = (if (engine.isBloodMoon()) Color(0xFF33060E) else Color(0xFF04070D)).copy(alpha = nightAmt * 0.52f),
            size = size
        )
        if (quality.enableDynamicLights) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF00D9C0).copy(alpha = 0.24f * nightAmt), Color.Transparent),
                    center = Offset(px, py - tilePx * 0.9f),
                    radius = tilePx * 4.8f
                ),
                radius = tilePx * 4.8f,
                center = Offset(px, py - tilePx * 0.9f)
            )
            for ((pos, col) in lightSources) {
                val r = tilePx * (3.6f + sin(engine.idlePhase * 5f + pos.x) * 0.2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = 0.34f * nightAmt), Color.Transparent),
                        center = pos,
                        radius = r
                    ),
                    radius = r,
                    center = pos
                )
            }
        }
    }

    // 8. Action Zoom vignette
    if (engine.perspective == CameraPerspective.ACTION_ZOOM) {
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.65f
            ),
            size = size
        )
    }

    // Ambient ash motes
    if (quality.enableWeatherParticles) {
        val ashCount = if (quality.maxParticles > 50) 24 else 10
        for (i in 0 until ashCount) {
            val ax = ((i * 83f + engine.idlePhase * (18f + (i % 4) * 5f)) % w)
            val ay = ((i * 41f + engine.idlePhase * 22f) % h)
            drawCircle(
                color = (if (engine.isBloodMoon()) Color(0xFFFF6B2B) else Color(0xFFE0E6EC)).copy(alpha = 0.28f),
                radius = 2.2f,
                center = Offset(ax, ay)
            )
        }
    }
}

private fun DrawScope.renderTopDownWorld(engine: GameEngine, cam: CameraTransform) {
    val w = size.width
    val h = size.height
    val tilePx = cam.tilePx
    val halfW = (w * 0.5f) / tilePx + 2f
    val halfH = (h * 0.5f) / tilePx + 2f
    val minX = (cam.camX - halfW).toInt().coerceAtLeast(0)
    val maxX = (cam.camX + halfW).toInt().coerceAtMost(engine.world.width - 1)
    val minY = (cam.camY - halfH).toInt().coerceAtLeast(0)
    val maxY = (cam.camY + halfH).toInt().coerceAtMost(engine.world.height - 1)

    drawRect(Color(0xFF141B20), size = size)

    for (ty in minY..maxY) {
        val sy = h * 0.5f + (ty - cam.camY) * tilePx
        for (tx in minX..maxX) {
            val sx = w * 0.5f + (tx - cam.camX) * tilePx
            val biome = engine.world.biomeAt(tx, engine.world.surfaceHeights[tx])
            val checker = (tx + ty) % 2 == 0
            val ground = when (biome) {
                Biome.DESERT_WASTELAND -> if (checker) Color(0xFF9F7E4C) else Color(0xFF8F7041)
                Biome.DEAD_FOREST -> if (checker) Color(0xFF2B3E31) else Color(0xFF243429)
                Biome.CITY_RUINS -> if (checker) Color(0xFF39424B) else Color(0xFF313941)
                Biome.TOXIC_SWAMP -> if (checker) Color(0xFF2D4329) else Color(0xFF253821)
                Biome.UNDERGROUND -> if (checker) Color(0xFF232B33) else Color(0xFF1E252C)
            }
            drawRect(ground, Offset(sx, sy), Size(tilePx + 1f, tilePx + 1f))
            // Subtle city street markings
            if (biome == Biome.CITY_RUINS && ty % 6 == 0) {
                drawRect(Color(0xFFFFB703).copy(alpha = 0.25f), Offset(sx + tilePx * 0.2f, sy + tilePx * 0.45f), Size(tilePx * 0.6f, 3f))
            }
            val tile = engine.world.get(tx, ty)
            if (tile in listOf(TileType.TORCH, TileType.CAMPFIRE, TileType.SUPPLY_CRATE, TileType.TURRET, TileType.BARRICADE, TileType.WOOD_WALL, TileType.REINFORCED_WALL)) {
                drawTile(tile, sx, sy, tilePx, engine.idlePhase)
            } else if ((tx * 17 + ty * 31) % 29 == 0) {
                // Atmospheric overhead ruin rubble / dead pine canopy
                val canopyColor = if (biome == Biome.DEAD_FOREST || biome == Biome.TOXIC_SWAMP) Color(0xFF1D2D22) else Color(0xFF4A525A)
                drawCircle(Color.Black.copy(alpha = 0.28f), tilePx * 0.48f, Offset(sx + tilePx * 0.56f, sy + tilePx * 0.58f))
                drawCircle(canopyColor, tilePx * 0.44f, Offset(sx + tilePx * 0.5f, sy + tilePx * 0.5f))
            }
        }
    }

    // Loot
    for (drop in engine.lootDrops) {
        val lx = w * 0.5f + (drop.x - cam.camX) * tilePx
        val ly = h * 0.5f + (drop.y - cam.camY) * tilePx
        drawCircle(Color(drop.itemId.colorHex), tilePx * 0.24f, Offset(lx, ly))
    }

    // Zombies overhead
    for (z in engine.zombies) {
        val zx = w * 0.5f + (z.x - cam.camX) * tilePx
        val zy = h * 0.5f + (z.y - cam.camY) * tilePx
        drawCircle(Color.Black.copy(alpha = 0.35f), tilePx * z.type.widthTiles * 0.58f, Offset(zx, zy + 4f))
        drawCircle(if (z.hitFlash > 0f) Color.White else Color(z.type.bodyHex), tilePx * z.type.widthTiles * 0.52f, Offset(zx, zy))
        drawCircle(Color(z.type.eyeHex), tilePx * 0.11f, Offset(zx + (if (z.facingRight) tilePx * 0.18f else -tilePx * 0.18f), zy - 3f))
        if (z.hp < z.maxHp) {
            val bw = tilePx * 0.9f
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(zx - bw * 0.5f, zy - tilePx * 0.7f), Size(bw, 5f))
            drawRect(Color(0xFFE63946), Offset(zx - bw * 0.5f, zy - tilePx * 0.7f), Size(bw * (z.hp / z.maxHp).coerceIn(0f, 1f), 5f))
        }
    }

    // Heroine overhead
    val px = w * 0.5f + (engine.playerX - cam.camX) * tilePx
    val py = h * 0.5f + (engine.playerY - cam.camY) * tilePx
    drawHeroineTopDown(
        centerX = px,
        centerY = py,
        tilePx = tilePx,
        facingAngleRad = engine.facingAngle,
        visual = engine.visualState,
        walkPhase = engine.walkAnimPhase,
        isMoving = abs(engine.playerVx) > 0.3f || abs(engine.playerVy) > 0.3f,
        equippedItem = engine.currentEquippedItem(),
        muzzleFlash = engine.muzzleFlashTimer > 0f,
        hitFlash = engine.hitFlashTimer > 0f
    )

    renderProjectilesAndEffects(engine, cam, w, h)

    if (engine.isNight() && engine.qualityPreset.enableDynamicLights) {
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.Transparent, (if (engine.isBloodMoon()) Color(0xFF2B050D) else Color(0xFF04070D)).copy(alpha = 0.68f)),
                center = Offset(px, py),
                radius = tilePx * 6.5f
            ),
            size = size
        )
    }
}

private fun DrawScope.drawTile(tile: TileType, x: Float, y: Float, tilePx: Float, animTime: Float) {
    val primary = Color(tile.primaryHex)
    val accent = Color(tile.accentHex)
    when (tile) {
        TileType.TORCH -> {
            drawRect(Color(0xFF6B4A35), Offset(x + tilePx * 0.42f, y + tilePx * 0.35f), Size(tilePx * 0.16f, tilePx * 0.65f))
            val flicker = sin(animTime * 9f + x) * tilePx * 0.05f
            drawCircle(Color(0xFFFFB703), tilePx * 0.22f + flicker, Offset(x + tilePx * 0.5f, y + tilePx * 0.28f))
            drawCircle(Color.White, tilePx * 0.10f, Offset(x + tilePx * 0.5f, y + tilePx * 0.29f))
        }
        TileType.CAMPFIRE -> {
            drawRect(Color(0xFF5C3D28), Offset(x + tilePx * 0.1f, y + tilePx * 0.72f), Size(tilePx * 0.8f, tilePx * 0.22f))
            val flick = sin(animTime * 11f + x) * tilePx * 0.08f
            val flame = Path().apply {
                moveTo(x + tilePx * 0.2f, y + tilePx * 0.78f)
                quadraticTo(x + tilePx * 0.5f, y + tilePx * 0.10f + flick, x + tilePx * 0.8f, y + tilePx * 0.78f)
                close()
            }
            drawPath(flame, Color(0xFFFF6B2B))
            drawCircle(Color(0xFFFFD166), tilePx * 0.18f, Offset(x + tilePx * 0.5f, y + tilePx * 0.62f))
        }
        TileType.SUPPLY_CRATE -> {
            drawRoundRect(Color(0xFF284237), Offset(x + tilePx * 0.08f, y + tilePx * 0.18f), Size(tilePx * 0.84f, tilePx * 0.82f), CornerRadius(6f))
            drawRect(Color(0xFF00D9C0), Offset(x + tilePx * 0.08f, y + tilePx * 0.45f), Size(tilePx * 0.84f, tilePx * 0.12f))
            drawCircle(Color(0xFFFFB703), tilePx * 0.09f, Offset(x + tilePx * 0.5f, y + tilePx * 0.51f))
        }
        TileType.TURRET -> {
            drawRect(Color(0xFF263340), Offset(x + tilePx * 0.22f, y + tilePx * 0.55f), Size(tilePx * 0.56f, tilePx * 0.45f))
            drawRoundRect(Color(0xFF455566), Offset(x + tilePx * 0.12f, y + tilePx * 0.24f), Size(tilePx * 0.76f, tilePx * 0.36f), CornerRadius(6f))
            drawCircle(Color(0xFFFF4D6D), tilePx * 0.10f, Offset(x + tilePx * 0.72f, y + tilePx * 0.42f))
        }
        TileType.WOOD_LOG -> {
            drawRect(primary, Offset(x + tilePx * 0.22f, y), Size(tilePx * 0.56f, tilePx + 0.5f))
            drawRect(accent, Offset(x + tilePx * 0.34f, y), Size(tilePx * 0.12f, tilePx + 0.5f))
        }
        TileType.LEAVES -> {
            drawRoundRect(primary.copy(alpha = 0.92f), Offset(x, y), Size(tilePx + 0.5f, tilePx + 0.5f), CornerRadius(8f))
            drawCircle(accent, tilePx * 0.22f, Offset(x + tilePx * 0.3f, y + tilePx * 0.3f))
        }
        else -> {
            drawRect(primary, Offset(x, y), Size(tilePx + 0.8f, tilePx + 0.8f))
            when (tile) {
                TileType.GRASS -> drawRect(accent, Offset(x, y), Size(tilePx + 0.8f, tilePx * 0.24f))
                TileType.IRON_ORE, TileType.COAL_ORE, TileType.AMBER_ORE, TileType.SCRAP_METAL -> {
                    drawCircle(accent, tilePx * 0.14f, Offset(x + tilePx * 0.3f, y + tilePx * 0.35f))
                    drawCircle(accent, tilePx * 0.12f, Offset(x + tilePx * 0.72f, y + tilePx * 0.68f))
                }
                TileType.RUIN_BRICK, TileType.REINFORCED_WALL, TileType.BARRICADE, TileType.WOOD_WALL -> {
                    drawRect(accent.copy(alpha = 0.55f), Offset(x + 2f, y + tilePx * 0.46f), Size(tilePx - 4f, 3f))
                    drawRect(Color.Black.copy(alpha = 0.2f), Offset(x, y), Size(tilePx, tilePx), style = Stroke(1.5f))
                }
                TileType.TOXIC_MUD -> drawCircle(accent.copy(alpha = 0.65f), tilePx * 0.12f, Offset(x + tilePx * 0.5f, y + tilePx * 0.28f))
                else -> {}
            }
        }
    }
}

private fun DrawScope.drawZombie(z: ZombieEntity, cx: Float, footY: Float, tilePx: Float) {
    val zh = z.type.heightTiles * tilePx
    val zw = z.type.widthTiles * tilePx
    val bob = sin(z.animPhase) * zh * 0.04f
    val bodyColor = if (z.hitFlash > 0f) Color.White else Color(z.type.bodyHex)
    val eyeColor = Color(z.type.eyeHex)
    val dir = if (z.facingRight) 1f else -1f

    // Boss aura
    if (z.type == ZombieType.ALPHA_BOSS) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFE63946).copy(alpha = 0.45f), Color.Transparent),
                center = Offset(cx, footY - zh * 0.5f),
                radius = zh * 0.9f
            ),
            radius = zh * 0.9f,
            center = Offset(cx, footY - zh * 0.5f)
        )
    }

    drawOval(Color.Black.copy(alpha = 0.35f), Offset(cx - zw * 0.5f, footY - 6f), Size(zw, 12f))
    // Legs
    drawRect(bodyColor.copy(alpha = 0.8f), Offset(cx - zw * 0.28f, footY - zh * 0.35f), Size(zw * 0.22f, zh * 0.35f))
    drawRect(bodyColor, Offset(cx + zw * 0.06f, footY - zh * 0.35f), Size(zw * 0.22f, zh * 0.35f))
    // Torso hunched forward
    drawRoundRect(bodyColor, Offset(cx - zw * 0.4f, footY - zh * 0.78f + bob), Size(zw * 0.8f, zh * 0.46f), CornerRadius(8f))
    // Outstretched zombie arm
    drawLine(bodyColor, Offset(cx, footY - zh * 0.66f + bob), Offset(cx + dir * zw * 0.75f, footY - zh * 0.62f + bob), strokeWidth = zw * 0.20f, cap = StrokeCap.Round)
    // Head & glowing eyes
    drawCircle(bodyColor, zw * 0.36f, Offset(cx + dir * zw * 0.08f, footY - zh * 0.88f + bob))
    drawCircle(eyeColor, zw * 0.09f, Offset(cx + dir * zw * 0.24f, footY - zh * 0.90f + bob))

    // HP bar if damaged or Boss
    if (z.hp < z.maxHp || z.type == ZombieType.ALPHA_BOSS) {
        val bw = zw * 1.3f
        val ratio = (z.hp / z.maxHp).coerceIn(0f, 1f)
        drawRect(Color.Black.copy(alpha = 0.65f), Offset(cx - bw * 0.5f, footY - zh - 16f), Size(bw, 7f))
        drawRect(if (z.type == ZombieType.ALPHA_BOSS) Color(0xFFFFB703) else Color(0xFFE63946), Offset(cx - bw * 0.5f, footY - zh - 16f), Size(bw * ratio, 7f))
    }
}

private fun DrawScope.renderProjectilesAndEffects(engine: GameEngine, cam: CameraTransform, w: Float, h: Float) {
    val tilePx = cam.tilePx
    for (p in engine.projectiles) {
        val sx = w * 0.5f + (p.x - cam.camX) * tilePx
        val sy = h * 0.5f + (p.y - cam.camY) * tilePx
        drawCircle(Color(p.colorHex), p.radius * tilePx, Offset(sx, sy))
        drawLine(Color(p.colorHex).copy(alpha = 0.6f), Offset(sx, sy), Offset(sx - p.vx * 1.4f, sy - p.vy * 1.4f), strokeWidth = 4f)
    }
    for (pt in engine.particles) {
        val sx = w * 0.5f + (pt.x - cam.camX) * tilePx
        val sy = h * 0.5f + (pt.y - cam.camY) * tilePx
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(Color(pt.colorHex).copy(alpha = alpha), pt.size * tilePx, Offset(sx, sy))
    }
    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    for (ft in engine.floatingTexts) {
        val sx = w * 0.5f + (ft.x - cam.camX) * tilePx
        val sy = h * 0.5f + (ft.y - cam.camY) * tilePx
        val alpha = ((ft.life / ft.maxLife) * 255).toInt().coerceIn(0, 255)
        paint.textSize = if (ft.isCrit) 36f else 28f
        paint.color = android.graphics.Color.argb(alpha, 0, 0, 0)
        drawContext.canvas.nativeCanvas.drawText(ft.text, sx + 2f, sy + 2f, paint)
        val c = Color(ft.colorHex)
        paint.color = android.graphics.Color.argb(alpha, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
        drawContext.canvas.nativeCanvas.drawText(ft.text, sx, sy, paint)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c
    )
}
