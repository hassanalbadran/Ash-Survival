package com.example.game

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.CameraPerspective
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class CameraTransform(
    val camX: Float,
    val camY: Float,
    val tilePx: Float
)

fun computeCamera(engine: GameEngine, widthPx: Float, heightPx: Float): CameraTransform {
    val baseTilesWide = when (engine.perspective) {
        CameraPerspective.SIDE_2D -> if (widthPx > heightPx) 24f else 13.0f
        CameraPerspective.ACTION_ZOOM -> if (widthPx > heightPx) 14.2f else 9.0f
        CameraPerspective.TOP_DOWN -> if (widthPx > heightPx) 19.5f else 11.8f
    }
    val tilePx = (widthPx / baseTilesWide).coerceIn(22f, 96f)
    val shakeAmp = engine.screenShake * tilePx * 0.48f
    val sx = if (shakeAmp > 0.5f) sin(engine.idlePhase * 32f) * shakeAmp else 0f
    val sy = if (shakeAmp > 0.5f) cos(engine.idlePhase * 38f) * shakeAmp else 0f
    return CameraTransform(
        camX = engine.smoothCamX + sx / tilePx,
        camY = engine.smoothCamY + sy / tilePx,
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

    // 1. Dynamic atmospheric sky gradient
    val nightAmt = when {
        engine.timeOfDay > 0.58f && engine.timeOfDay < 0.72f -> (engine.timeOfDay - 0.58f) / 0.14f
        engine.timeOfDay >= 0.72f || engine.timeOfDay < 0.12f -> 1f
        engine.timeOfDay in 0.12f..0.24f -> 1f - (engine.timeOfDay - 0.12f) / 0.12f
        else -> 0f
    }.coerceIn(0f, 1f)

    val topSky = lerpColor(Color(0xFF1A3244), if (engine.isBloodMoon()) Color(0xFF280811) else Color(0xFF060A10), nightAmt)
    val midSky = lerpColor(Color(0xFF3E6174), if (engine.isBloodMoon()) Color(0xFF5D1824) else Color(0xFF0E1B28), nightAmt)
    val botSky = lerpColor(Color(0xFFE07D46), if (engine.isBloodMoon()) Color(0xFF9E2630) else Color(0xFF1B2C3D), nightAmt * 0.72f + 0.08f)
    drawRect(brush = Brush.verticalGradient(listOf(topSky, midSky, botSky)), size = size)

    // Twinkling stars
    if (nightAmt > 0.2f) {
        val starCount = if (quality.enableParallax) 52 else 18
        for (i in 0 until starCount) {
            val sx = ((i * 97.3f + engine.idlePhase * 0.15f) % w)
            val sy = ((i * 53.7f) % (h * 0.44f))
            val twinkle = 0.55f + sin(engine.idlePhase * 2.2f + i * 1.7f) * 0.35f
            drawCircle(
                color = Color.White.copy(alpha = (nightAmt * twinkle * 0.75f).coerceIn(0f, 0.92f)),
                radius = if (i % 6 == 0) 2.8f else if (i % 3 == 0) 2.0f else 1.3f,
                center = Offset(sx, sy)
            )
        }
    }

    // Sun / Moon / Blood Moon with atmospheric corona
    val celestialX = w * (0.14f + engine.timeOfDay * 0.72f)
    val celestialY = h * (0.27f - sin(engine.timeOfDay * Math.PI.toFloat()) * 0.15f)
    val moonColor = if (engine.isBloodMoon()) Color(0xFFE63946) else if (nightAmt > 0.5f) Color(0xFFEBF4FA) else Color(0xFFFFC145)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(moonColor.copy(alpha = 0.58f), moonColor.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(celestialX, celestialY),
            radius = tilePx * 3.8f
        ),
        radius = tilePx * 3.8f,
        center = Offset(celestialX, celestialY)
    )
    drawCircle(moonColor, tilePx * 1.05f, Offset(celestialX, celestialY))
    if (nightAmt > 0.55f && !engine.isBloodMoon()) {
        drawCircle(topSky.copy(alpha = 0.45f), tilePx * 0.85f, Offset(celestialX + tilePx * 0.32f, celestialY - tilePx * 0.16f))
    }

    // Distant Parallax Mountains + Ruined City Skyline + Haze
    if (quality.enableParallax) {
        // Layer 1: Distant jagged ridge
        val ridgeOff = cam.camX * tilePx * 0.06f
        val ridgeColor = lerpColor(Color(0xFF284252), if (engine.isBloodMoon()) Color(0xFF311017) else Color(0xFF0A111A), nightAmt)
        val ridge = Path().apply {
            moveTo(-40f, h)
            var x = -60f
            var idx = 0
            while (x < w + 180f) {
                val peak = h * 0.56f - ((abs((idx * 47 + 13) % 130))) * (h / 1100f)
                lineTo(x - (ridgeOff % 140f), peak)
                x += 140f
                idx++
            }
            lineTo(w + 200f, h)
            close()
        }
        drawPath(ridge, ridgeColor.copy(alpha = 0.72f))

        // Layer 2: Ruined city skyscrapers with broken roofs & glowing windows
        val cityOff = cam.camX * tilePx * 0.15f
        val bColor = lerpColor(Color(0xFF1D2933), if (engine.isBloodMoon()) Color(0xFF1D090E) else Color(0xFF080D14), nightAmt)
        for (i in -2..22) {
            val bx = i * 96f - (cityOff % 96f)
            val bh = 115f + (abs(i * 41) % 165)
            val bw = 64f + (abs(i * 19) % 24)
            val topY = h * 0.70f - bh
            val building = Path().apply {
                moveTo(bx, h)
                lineTo(bx, topY + (if (i % 2 == 0) 14f else 0f))
                lineTo(bx + bw * 0.45f, topY)
                lineTo(bx + bw, topY + (if (i % 3 == 0) 20f else 6f))
                lineTo(bx + bw, h)
                close()
            }
            drawPath(building, bColor.copy(alpha = 0.80f))
            // Lit survivor windows
            if (i % 2 == 0) {
                drawRect(Color(0xFFFF9248).copy(alpha = 0.22f + nightAmt * 0.36f), Offset(bx + 12f, topY + 34f), Size(9f, 13f))
                drawRect(Color(0xFF00D9C0).copy(alpha = 0.20f + nightAmt * 0.28f), Offset(bx + bw - 22f, topY + 62f), Size(9f, 13f))
            }
            if (i % 4 == 0) {
                // Rooftop antenna
                drawLine(bColor, Offset(bx + bw * 0.5f, topY), Offset(bx + bw * 0.5f, topY - 34f), strokeWidth = 2.5f)
                val blink = if (sin(engine.idlePhase * 3f + i) > 0.2f) 0.9f else 0.25f
                drawCircle(Color(0xFFE63946).copy(alpha = blink), 3.2f, Offset(bx + bw * 0.5f, topY - 35f))
            }
        }

        // Layer 3: Ground mist horizon band
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, botSky.copy(alpha = 0.22f), Color.Transparent),
                startY = h * 0.45f,
                endY = h * 0.85f
            ),
            topLeft = Offset(0f, h * 0.45f),
            size = Size(w, h * 0.40f)
        )
    }

    // 2. Visible tiles with rich shading & ambient occlusion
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
            val hasAirAbove = ty > 0 && engine.world.get(tx, ty - 1) == TileType.AIR
            drawTile(tile, screenX, screenY, tilePx, engine.idlePhase, tx, ty, hasAirAbove)
            if (tile.emitsLight && quality.enableDynamicLights) {
                lightSources.add(Offset(screenX + tilePx * 0.5f, screenY + tilePx * 0.5f) to Color(tile.accentHex))
            }
        }
    }

    // Target reticle bracket (crisp tactile feedback for mining / building)
    if (engine.targetTileX in minX..maxX && engine.targetTileY in minY..maxY) {
        val tDist = hypot((engine.targetTileX + 0.5f) - engine.playerX, (engine.targetTileY + 0.5f) - (engine.playerY - 0.9f))
        if (tDist <= 6.2f) {
            val rx = w * 0.5f + (engine.targetTileX - cam.camX) * tilePx
            val ry = h * 0.5f + (engine.targetTileY - cam.camY) * tilePx
            val pulse = 0.72f + sin(engine.idlePhase * 7f) * 0.25f
            val rColor = if (engine.world.get(engine.targetTileX, engine.targetTileY) == TileType.AIR) Color(0xFF00D9C0) else Color(0xFFFFB703)
            drawReticleBrackets(rx, ry, tilePx, rColor.copy(alpha = pulse))
        }
    }

    // Active mining crack & progress bar overlay
    if (engine.miningX in minX..maxX && engine.miningY in minY..maxY && engine.miningProgress > 0f) {
        val mx = w * 0.5f + (engine.miningX - cam.camX) * tilePx
        val my = h * 0.5f + (engine.miningY - cam.camY) * tilePx
        val p = engine.miningProgress.coerceIn(0f, 1f)
        drawRect(Color(0xFFFFB703).copy(alpha = 0.16f + p * 0.24f), Offset(mx, my), Size(tilePx, tilePx))
        drawReticleBrackets(mx, my, tilePx, Color.White)
        // Branching crack lines
        val crackCol = Color(0xFF0D1117).copy(alpha = 0.85f)
        val cx = mx + tilePx * 0.5f
        val cy = my + tilePx * 0.5f
        drawLine(crackCol, Offset(cx, cy), Offset(cx - tilePx * 0.38f * p, cy - tilePx * 0.32f * p), 3f, StrokeCap.Round)
        if (p > 0.3f) {
            drawLine(crackCol, Offset(cx, cy), Offset(cx + tilePx * 0.42f * p, cy - tilePx * 0.18f * p), 2.8f, StrokeCap.Round)
        }
        if (p > 0.55f) {
            drawLine(crackCol, Offset(cx, cy), Offset(cx - tilePx * 0.24f * p, cy + tilePx * 0.40f * p), 2.6f, StrokeCap.Round)
            drawLine(crackCol, Offset(cx, cy), Offset(cx + tilePx * 0.34f * p, cy + tilePx * 0.38f * p), 2.6f, StrokeCap.Round)
        }
        // Thin progress bar above mined tile
        drawRoundRect(Color.Black.copy(alpha = 0.65f), Offset(mx, my - 9f), Size(tilePx, 6f), CornerRadius(3f))
        drawRoundRect(Color(0xFFFFB703), Offset(mx + 1f, my - 8f), Size((tilePx - 2f) * p, 4f), CornerRadius(2f))
    }

    // 3. Loot drops rendered with custom shaded vector icons + glow halo
    for (drop in engine.lootDrops) {
        val lx = w * 0.5f + (drop.x - cam.camX) * tilePx
        val ly = h * 0.5f + (drop.y - cam.camY) * tilePx + sin(engine.idlePhase * 3.2f + drop.x) * 4.5f
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(drop.itemId.colorHex).copy(alpha = 0.42f), Color.Transparent), Offset(lx, ly), tilePx * 0.56f),
            radius = tilePx * 0.56f,
            center = Offset(lx, ly)
        )
        drawItemIcon(drop.itemId, Offset(lx, ly), tilePx * 0.64f)
    }

    // 4. Multi-part cel-shaded Zombies
    for (z in engine.zombies) {
        val zx = w * 0.5f + (z.x - cam.camX) * tilePx
        val zy = h * 0.5f + (z.y - cam.camY) * tilePx
        if (zx < -tilePx * 3 || zx > w + tilePx * 3) continue
        drawZombie(z, zx, zy, tilePx, engine.idlePhase)
    }

    // 5. Heroine + subtle manual aim sight line
    val px = w * 0.5f + (engine.playerX - cam.camX) * tilePx
    val py = h * 0.5f + (engine.playerY - cam.camY) * tilePx
    if (engine.input.isManualAiming && hypot(engine.input.aimAxisX, engine.input.aimAxisY) > 0.2f) {
        val aimStart = Offset(px, py - tilePx * 0.95f)
        val aimEnd = Offset(aimStart.x + engine.input.aimAxisX * tilePx * 3.8f, aimStart.y + engine.input.aimAxisY * tilePx * 3.8f)
        drawLine(
            brush = Brush.linearGradient(listOf(Color(0xFF00D9C0).copy(alpha = 0.65f), Color.Transparent), aimStart, aimEnd),
            start = aimStart,
            end = aimEnd,
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawCircle(Color(0xFF00D9C0).copy(alpha = 0.85f), 5f, aimEnd)
    }

    val swingProg = if (engine.attackSwingTimer > 0f && engine.attackSwingDuration > 0f) {
        (engine.attackSwingTimer / engine.attackSwingDuration).coerceIn(0f, 1f)
    } else 0f
    drawHeroineSide(
        footCenterX = px,
        footY = py,
        unitHeight = tilePx * 1.92f,
        facingRight = engine.facingRight,
        visual = engine.visualState,
        walkPhase = engine.walkAnimPhase,
        idlePhase = engine.idlePhase,
        isMoving = abs(engine.playerVx) > 0.45f && engine.grounded,
        equippedItem = engine.currentEquippedItem(),
        swingProgress = swingProg,
        muzzleFlash = engine.muzzleFlashTimer > 0f,
        hitFlash = engine.hitFlashTimer > 0f
    )

    // 6. Projectiles, particles & floating combat numbers
    renderProjectilesAndEffects(engine, cam, w, h)

    // 7. Dynamic night darkness + warm flickering lights
    if (nightAmt > 0.12f) {
        drawRect(
            color = (if (engine.isBloodMoon()) Color(0xFF33060E) else Color(0xFF04070D)).copy(alpha = nightAmt * 0.50f),
            size = size
        )
        if (quality.enableDynamicLights) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF00D9C0).copy(alpha = 0.28f * nightAmt), Color.Transparent),
                    center = Offset(px, py - tilePx * 0.9f),
                    radius = tilePx * 5.2f
                ),
                radius = tilePx * 5.2f,
                center = Offset(px, py - tilePx * 0.9f)
            )
            for ((pos, col) in lightSources) {
                val r = tilePx * (4.0f + sin(engine.idlePhase * 5.2f + pos.x) * 0.28f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = 0.38f * nightAmt), Color.Transparent),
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
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.44f)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.66f
            ),
            size = size
        )
    }

    // Ambient ash & embers
    if (quality.enableWeatherParticles) {
        val ashCount = if (quality.maxParticles > 50) 28 else 12
        for (i in 0 until ashCount) {
            val ax = ((i * 83f + engine.idlePhase * (19f + (i % 4) * 5f)) % w)
            val ay = ((i * 41f + engine.idlePhase * 22f) % h)
            drawCircle(
                color = (if (engine.isBloodMoon()) Color(0xFFFF6B2B) else Color(0xFFE0E6EC)).copy(alpha = 0.30f),
                radius = if (i % 3 == 0) 2.8f else 1.8f,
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
                Biome.DESERT_WASTELAND -> if (checker) Color(0xFF9F7E4C) else Color(0xFF917242)
                Biome.DEAD_FOREST -> if (checker) Color(0xFF2B3E31) else Color(0xFF243529)
                Biome.CITY_RUINS -> if (checker) Color(0xFF39424B) else Color(0xFF313941)
                Biome.TOXIC_SWAMP -> if (checker) Color(0xFF2D4329) else Color(0xFF253821)
                Biome.UNDERGROUND -> if (checker) Color(0xFF232B33) else Color(0xFF1E252C)
            }
            drawRect(ground, Offset(sx, sy), Size(tilePx + 1f, tilePx + 1f))
            val hash = abs(tx * 37 + ty * 91) % 17
            // Ground micro-texture pebbles & asphalt cracks
            if (hash == 2 || hash == 9) {
                drawCircle(Color.Black.copy(alpha = 0.10f), tilePx * 0.08f, Offset(sx + tilePx * 0.3f, sy + tilePx * 0.4f))
                drawCircle(Color.White.copy(alpha = 0.06f), tilePx * 0.05f, Offset(sx + tilePx * 0.7f, sy + tilePx * 0.7f))
            }
            if (biome == Biome.CITY_RUINS && ty % 6 == 0) {
                drawRect(Color(0xFFFFB703).copy(alpha = 0.30f), Offset(sx + tilePx * 0.15f, sy + tilePx * 0.44f), Size(tilePx * 0.7f, 4f))
            }
            val tile = engine.world.get(tx, ty)
            if (tile in listOf(TileType.TORCH, TileType.CAMPFIRE, TileType.SUPPLY_CRATE, TileType.TURRET, TileType.BARRICADE, TileType.WOOD_WALL, TileType.REINFORCED_WALL)) {
                drawTile(tile, sx, sy, tilePx, engine.idlePhase, tx, ty, false)
            } else if ((tx * 17 + ty * 31) % 29 == 0) {
                val canopyColor = if (biome == Biome.DEAD_FOREST || biome == Biome.TOXIC_SWAMP) Color(0xFF1D3324) else Color(0xFF4A545E)
                val canopyHi = if (biome == Biome.DEAD_FOREST || biome == Biome.TOXIC_SWAMP) Color(0xFF2E4D37) else Color(0xFF63707C)
                drawCircle(Color.Black.copy(alpha = 0.32f), tilePx * 0.52f, Offset(sx + tilePx * 0.58f, sy + tilePx * 0.60f))
                drawCircle(canopyColor, tilePx * 0.46f, Offset(sx + tilePx * 0.5f, sy + tilePx * 0.5f))
                drawCircle(canopyHi, tilePx * 0.28f, Offset(sx + tilePx * 0.42f, sy + tilePx * 0.42f))
            }
        }
    }

    // Loot with vector icons
    for (drop in engine.lootDrops) {
        val lx = w * 0.5f + (drop.x - cam.camX) * tilePx
        val ly = h * 0.5f + (drop.y - cam.camY) * tilePx
        drawCircle(Color(drop.itemId.colorHex).copy(alpha = 0.35f), tilePx * 0.42f, Offset(lx, ly))
        drawItemIcon(drop.itemId, Offset(lx, ly), tilePx * 0.56f)
    }

    // Zombies overhead with shoulders + outstretched arms
    for (z in engine.zombies) {
        val zx = w * 0.5f + (z.x - cam.camX) * tilePx
        val zy = h * 0.5f + (z.y - cam.camY) * tilePx
        val r = tilePx * z.type.widthTiles * 0.52f
        val bodyCol = if (z.hitFlash > 0f) Color.White else Color(z.type.bodyHex)
        val dir = if (z.facingRight) 1f else -1f
        drawOval(Color.Black.copy(alpha = 0.38f), Offset(zx - r * 1.15f, zy - r * 0.5f + 5f), Size(r * 2.3f, r * 1.4f))
        // Arms reaching forward
        drawLine(bodyCol, Offset(zx, zy - r * 0.45f), Offset(zx + dir * r * 1.15f, zy - r * 0.35f), r * 0.42f, StrokeCap.Round)
        drawLine(bodyCol, Offset(zx, zy + r * 0.45f), Offset(zx + dir * r * 1.15f, zy + r * 0.35f), r * 0.42f, StrokeCap.Round)
        // Shoulders & head
        drawCircle(bodyCol, r, Offset(zx, zy))
        drawCircle(Color(0xFF0E1318), r, Offset(zx, zy), style = Stroke(2f))
        drawCircle(Color(z.type.eyeHex), r * 0.22f, Offset(zx + dir * r * 0.36f, zy - r * 0.22f))
        drawCircle(Color(z.type.eyeHex), r * 0.22f, Offset(zx + dir * r * 0.36f, zy + r * 0.22f))
        if (z.hp < z.maxHp || z.type == ZombieType.ALPHA_BOSS) {
            val bw = tilePx * 1.0f
            drawRoundRect(Color.Black.copy(alpha = 0.7f), Offset(zx - bw * 0.5f, zy - tilePx * 0.85f), Size(bw, 6f), CornerRadius(3f))
            drawRoundRect(Color(0xFFE63946), Offset(zx - bw * 0.5f, zy - tilePx * 0.85f), Size(bw * (z.hp / z.maxHp).coerceIn(0f, 1f), 6f), CornerRadius(3f))
        }
    }

    // Heroine overhead + laser aim indicator
    val px = w * 0.5f + (engine.playerX - cam.camX) * tilePx
    val py = h * 0.5f + (engine.playerY - cam.camY) * tilePx
    if (engine.input.isManualAiming && hypot(engine.input.aimAxisX, engine.input.aimAxisY) > 0.18f) {
        val end = Offset(px + engine.input.aimAxisX * tilePx * 4.5f, py + engine.input.aimAxisY * tilePx * 4.5f)
        drawLine(Brush.linearGradient(listOf(Color(0xFF00D9C0).copy(alpha = 0.7f), Color.Transparent), Offset(px, py), end), Offset(px, py), end, 3f, StrokeCap.Round)
        drawCircle(Color(0xFF00D9C0), 5f, end)
    }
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
                listOf(Color.Transparent, (if (engine.isBloodMoon()) Color(0xFF2B050D) else Color(0xFF04070D)).copy(alpha = 0.65f)),
                center = Offset(px, py),
                radius = tilePx * 6.8f
            ),
            size = size
        )
    }
}

private fun DrawScope.drawReticleBrackets(x: Float, y: Float, s: Float, color: Color) {
    val len = s * 0.28f
    val st = 3.5f
    drawLine(color, Offset(x, y), Offset(x + len, y), st, StrokeCap.Round)
    drawLine(color, Offset(x, y), Offset(x, y + len), st, StrokeCap.Round)
    drawLine(color, Offset(x + s, y), Offset(x + s - len, y), st, StrokeCap.Round)
    drawLine(color, Offset(x + s, y), Offset(x + s, y + len), st, StrokeCap.Round)
    drawLine(color, Offset(x, y + s), Offset(x + len, y + s), st, StrokeCap.Round)
    drawLine(color, Offset(x, y + s), Offset(x, y + s - len), st, StrokeCap.Round)
    drawLine(color, Offset(x + s, y + s), Offset(x + s - len, y + s), st, StrokeCap.Round)
    drawLine(color, Offset(x + s, y + s), Offset(x + s, y + s - len), st, StrokeCap.Round)
}

private fun DrawScope.drawTile(
    tile: TileType,
    x: Float,
    y: Float,
    tilePx: Float,
    animTime: Float,
    tx: Int,
    ty: Int,
    hasAirAbove: Boolean
) {
    val primary = Color(tile.primaryHex)
    val accent = Color(tile.accentHex)
    val darkEdge = Color(0xFF0D1117).copy(alpha = 0.26f)
    val hiEdge = Color.White.copy(alpha = 0.14f)
    val hash = abs(tx * 19 + ty * 37)

    when (tile) {
        TileType.TORCH -> {
            drawRoundRect(Color(0xFF6B4A35), Offset(x + tilePx * 0.42f, y + tilePx * 0.34f), Size(tilePx * 0.16f, tilePx * 0.66f), CornerRadius(3f))
            val flicker = sin(animTime * 9.5f + x) * tilePx * 0.05f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = 0.55f), Color.Transparent), Offset(x + tilePx * 0.5f, y + tilePx * 0.26f), tilePx * 0.6f), tilePx * 0.6f, Offset(x + tilePx * 0.5f, y + tilePx * 0.26f))
            drawCircle(Color(0xFFFF6B2B), tilePx * 0.22f + flicker * 0.5f, Offset(x + tilePx * 0.5f, y + tilePx * 0.28f))
            drawCircle(Color(0xFFFFD166), tilePx * 0.14f, Offset(x + tilePx * 0.5f, y + tilePx * 0.30f))
            drawCircle(Color.White, tilePx * 0.07f, Offset(x + tilePx * 0.5f, y + tilePx * 0.31f))
        }
        TileType.CAMPFIRE -> {
            // Stone ring & crossed logs
            drawRoundRect(Color(0xFF5C3D28), Offset(x + tilePx * 0.08f, y + tilePx * 0.72f), Size(tilePx * 0.84f, tilePx * 0.22f), CornerRadius(6f))
            drawRoundRect(Color(0xFF3E291B), Offset(x + tilePx * 0.16f, y + tilePx * 0.78f), Size(tilePx * 0.68f, tilePx * 0.12f), CornerRadius(4f))
            val flick = sin(animTime * 11f + x) * tilePx * 0.08f
            val flame = Path().apply {
                moveTo(x + tilePx * 0.18f, y + tilePx * 0.78f)
                quadraticTo(x + tilePx * 0.50f, y + tilePx * 0.08f + flick, x + tilePx * 0.82f, y + tilePx * 0.78f)
                close()
            }
            drawPath(flame, Brush.verticalGradient(listOf(Color(0xFFFFD166), Color(0xFFFF6B2B), Color(0xFFE63946))))
            drawCircle(Color.White.copy(alpha = 0.9f), tilePx * 0.14f, Offset(x + tilePx * 0.5f, y + tilePx * 0.62f))
            // Rising ember particle
            val emberY = y + tilePx * (0.4f - ((animTime * 0.9f + tx) % 1f) * 0.9f)
            drawCircle(Color(0xFFFFB703).copy(alpha = 0.7f), 2.5f, Offset(x + tilePx * (0.5f + sin(animTime * 4f + tx) * 0.18f), emberY))
        }
        TileType.SUPPLY_CRATE -> {
            val pulse = 0.2f + abs(sin(animTime * 3.5f + tx)) * 0.25f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF00D9C0).copy(alpha = pulse), Color.Transparent), Offset(x + tilePx * 0.5f, y + tilePx * 0.55f), tilePx * 0.75f), tilePx * 0.75f, Offset(x + tilePx * 0.5f, y + tilePx * 0.55f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF345648), Color(0xFF1F342B))), Offset(x + tilePx * 0.06f, y + tilePx * 0.16f), Size(tilePx * 0.88f, tilePx * 0.84f), CornerRadius(8f))
            drawRoundRect(Color(0xFF0E1318), Offset(x + tilePx * 0.06f, y + tilePx * 0.16f), Size(tilePx * 0.88f, tilePx * 0.84f), CornerRadius(8f), style = Stroke(2f))
            drawRect(Color(0xFF00D9C0), Offset(x + tilePx * 0.06f, y + tilePx * 0.44f), Size(tilePx * 0.88f, tilePx * 0.14f))
            drawRoundRect(Color(0xFFFFB703), Offset(x + tilePx * 0.40f, y + tilePx * 0.41f), Size(tilePx * 0.20f, tilePx * 0.20f), CornerRadius(4f))
        }
        TileType.TURRET -> {
            // Armored tripod base + sensor dome + barrel
            drawRoundRect(Color(0xFF1E2832), Offset(x + tilePx * 0.20f, y + tilePx * 0.56f), Size(tilePx * 0.60f, tilePx * 0.44f), CornerRadius(6f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF5D6F80), Color(0xFF2D3944))), Offset(x + tilePx * 0.10f, y + tilePx * 0.22f), Size(tilePx * 0.80f, tilePx * 0.40f), CornerRadius(8f))
            drawRect(Color(0xFFCFD8DC), Offset(x + tilePx * 0.72f, y + tilePx * 0.34f), Size(tilePx * 0.32f, tilePx * 0.12f))
            val led = if (sin(animTime * 6f + tx) > 0f) Color(0xFF00D9C0) else Color(0xFFFF4D6D)
            drawCircle(led, tilePx * 0.11f, Offset(x + tilePx * 0.46f, y + tilePx * 0.42f))
        }
        TileType.WOOD_LOG -> {
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF422C1D), primary, Color(0xFF704E36))), Offset(x + tilePx * 0.20f, y), Size(tilePx * 0.60f, tilePx + 0.8f))
            drawRect(accent.copy(alpha = 0.6f), Offset(x + tilePx * 0.36f, y), Size(tilePx * 0.08f, tilePx + 0.8f))
            drawRect(accent.copy(alpha = 0.4f), Offset(x + tilePx * 0.58f, y), Size(tilePx * 0.06f, tilePx + 0.8f))
        }
        TileType.LEAVES -> {
            drawRoundRect(Brush.verticalGradient(listOf(accent, primary)), Offset(x - 1f, y - 1f), Size(tilePx + 2f, tilePx + 2f), CornerRadius(10f))
            drawCircle(accent.copy(alpha = 0.7f), tilePx * 0.24f, Offset(x + tilePx * 0.32f, y + tilePx * 0.32f))
            drawCircle(Color.Black.copy(alpha = 0.14f), tilePx * 0.22f, Offset(x + tilePx * 0.72f, y + tilePx * 0.72f))
        }
        else -> {
            // Base beveled block with subtle top-lit shading
            drawRect(primary, Offset(x, y), Size(tilePx + 0.8f, tilePx + 0.8f))
            if (hasAirAbove) {
                drawRect(hiEdge, Offset(x, y), Size(tilePx + 0.8f, tilePx * 0.18f))
            }
            drawRect(darkEdge, Offset(x, y + tilePx * 0.84f), Size(tilePx + 0.8f, tilePx * 0.18f))

            when (tile) {
                TileType.GRASS -> {
                    drawRect(Brush.verticalGradient(listOf(accent, Color(0xFF3E6B47))), Offset(x, y), Size(tilePx + 0.8f, tilePx * 0.30f))
                    // Waving grass blades above surface
                    if (hasAirAbove) {
                        val sway = sin(animTime * 2.4f + tx * 0.8f) * tilePx * 0.06f
                        for (b in 0..2) {
                            val bx = x + tilePx * (0.18f + b * 0.30f)
                            drawLine(accent, Offset(bx, y + 2f), Offset(bx + sway, y - tilePx * (0.14f + (hash + b) % 2 * 0.08f)), 2.8f, StrokeCap.Round)
                        }
                    }
                }
                TileType.IRON_ORE, TileType.COAL_ORE, TileType.AMBER_ORE, TileType.SCRAP_METAL -> {
                    val isAmber = tile == TileType.AMBER_ORE
                    if (isAmber) {
                        drawCircle(accent.copy(alpha = 0.28f), tilePx * 0.42f, Offset(x + tilePx * 0.5f, y + tilePx * 0.5f))
                    }
                    // Angular crystalline ore veins
                    val c1 = Path().apply {
                        moveTo(x + tilePx * 0.24f, y + tilePx * 0.20f)
                        lineTo(x + tilePx * 0.44f, y + tilePx * 0.34f)
                        lineTo(x + tilePx * 0.34f, y + tilePx * 0.52f)
                        lineTo(x + tilePx * 0.18f, y + tilePx * 0.40f)
                        close()
                    }
                    drawPath(c1, accent)
                    val c2 = Path().apply {
                        moveTo(x + tilePx * 0.62f, y + tilePx * 0.54f)
                        lineTo(x + tilePx * 0.84f, y + tilePx * 0.62f)
                        lineTo(x + tilePx * 0.74f, y + tilePx * 0.84f)
                        lineTo(x + tilePx * 0.54f, y + tilePx * 0.72f)
                        close()
                    }
                    drawPath(c2, accent)
                    if (isAmber) {
                        drawCircle(Color.White.copy(alpha = 0.8f), tilePx * 0.06f, Offset(x + tilePx * 0.30f, y + tilePx * 0.32f))
                    }
                }
                TileType.RUIN_BRICK -> {
                    // Staggered brick mortar lines
                    drawLine(darkEdge.copy(alpha = 0.55f), Offset(x, y + tilePx * 0.5f), Offset(x + tilePx, y + tilePx * 0.5f), 2f)
                    drawLine(darkEdge.copy(alpha = 0.55f), Offset(x + tilePx * 0.5f, y), Offset(x + tilePx * 0.5f, y + tilePx * 0.5f), 2f)
                    drawLine(darkEdge.copy(alpha = 0.55f), Offset(x + tilePx * 0.2f, y + tilePx * 0.5f), Offset(x + tilePx * 0.2f, y + tilePx), 2f)
                }
                TileType.REINFORCED_WALL -> {
                    // Riveted steel armor panel + teal LED
                    drawRect(Color(0xFF0E1318).copy(alpha = 0.45f), Offset(x + 2f, y + 2f), Size(tilePx - 4f, tilePx - 4f), style = Stroke(2f))
                    drawCircle(accent, 2.8f, Offset(x + tilePx * 0.18f, y + tilePx * 0.18f))
                    drawCircle(accent, 2.8f, Offset(x + tilePx * 0.82f, y + tilePx * 0.18f))
                    drawCircle(accent, 2.8f, Offset(x + tilePx * 0.18f, y + tilePx * 0.82f))
                    drawCircle(accent, 2.8f, Offset(x + tilePx * 0.82f, y + tilePx * 0.82f))
                }
                TileType.WOOD_WALL, TileType.BARRICADE -> {
                    drawLine(accent.copy(alpha = 0.65f), Offset(x, y + tilePx * 0.33f), Offset(x + tilePx, y + tilePx * 0.33f), 2f)
                    drawLine(accent.copy(alpha = 0.65f), Offset(x, y + tilePx * 0.67f), Offset(x + tilePx, y + tilePx * 0.67f), 2f)
                    if (tile == TileType.BARRICADE) {
                        drawLine(Color(0xFFCED4DA), Offset(x + tilePx * 0.12f, y + tilePx * 0.12f), Offset(x + tilePx * 0.88f, y + tilePx * 0.88f), 2.5f)
                    }
                }
                TileType.TOXIC_MUD -> {
                    val bubbleR = tilePx * (0.08f + abs(sin(animTime * 2.5f + tx)) * 0.06f)
                    drawCircle(accent.copy(alpha = 0.72f), bubbleR, Offset(x + tilePx * 0.5f, y + tilePx * 0.28f))
                }
                TileType.STONE, TileType.DIRT -> {
                    if (hash % 4 == 0) {
                        drawCircle(Color.Black.copy(alpha = 0.14f), tilePx * 0.11f, Offset(x + tilePx * 0.32f, y + tilePx * 0.38f))
                        drawCircle(Color.White.copy(alpha = 0.06f), tilePx * 0.07f, Offset(x + tilePx * 0.72f, y + tilePx * 0.66f))
                    }
                }
                else -> {}
            }
        }
    }
}

private fun DrawScope.drawZombie(z: ZombieEntity, cx: Float, footY: Float, tilePx: Float, animTime: Float) {
    val zh = z.type.heightTiles * tilePx
    val zw = z.type.widthTiles * tilePx
    val bob = sin(z.animPhase) * zh * 0.045f
    val stride = sin(z.animPhase) * zw * 0.18f
    val baseBody = if (z.hitFlash > 0f) Color.White else Color(z.type.bodyHex)
    val darkBody = Color(baseBody.red * 0.62f, baseBody.green * 0.62f, baseBody.blue * 0.62f, 1f)
    val eyeColor = Color(z.type.eyeHex)
    val outline = Color(0xFF0B0E12)
    val dir = if (z.facingRight) 1f else -1f

    // Boss flaming crimson aura
    if (z.type == ZombieType.ALPHA_BOSS) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFE63946).copy(alpha = 0.52f + sin(animTime * 4f) * 0.12f), Color.Transparent),
                center = Offset(cx, footY - zh * 0.52f),
                radius = zh * 0.96f
            ),
            radius = zh * 0.96f,
            center = Offset(cx, footY - zh * 0.52f)
        )
    }

    // Contact shadow
    drawOval(Color.Black.copy(alpha = 0.42f), Offset(cx - zw * 0.55f, footY - 6f), Size(zw * 1.1f, 12f))

    // Striding legs with tattered pants
    drawRoundRect(darkBody, Offset(cx - zw * 0.30f - stride * 0.6f, footY - zh * 0.36f), Size(zw * 0.24f, zh * 0.36f), CornerRadius(5f))
    drawRoundRect(baseBody, Offset(cx + zw * 0.06f + stride * 0.6f, footY - zh * 0.36f), Size(zw * 0.24f, zh * 0.36f), CornerRadius(5f))

    // Hunched torso & tattered armor/rags
    val torsoTop = footY - zh * 0.78f + bob
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(baseBody, darkBody)),
        topLeft = Offset(cx - zw * 0.42f, torsoTop),
        size = Size(zw * 0.84f, zh * 0.46f),
        cornerRadius = CornerRadius(10f)
    )
    drawRoundRect(outline, Offset(cx - zw * 0.42f, torsoTop), Size(zw * 0.84f, zh * 0.46f), CornerRadius(10f), style = Stroke(2f))

    // Type-specific silhouettes!
    if (z.type == ZombieType.BRUTE || z.type == ZombieType.ALPHA_BOSS) {
        // Armored spiked shoulder pad
        drawRoundRect(Color(0xFF39424B), Offset(cx - zw * 0.50f, torsoTop - 4f), Size(zw * 0.42f, zh * 0.16f), CornerRadius(6f))
        drawRoundRect(Color(0xFF39424B), Offset(cx + zw * 0.08f, torsoTop - 4f), Size(zw * 0.42f, zh * 0.16f), CornerRadius(6f))
    }
    if (z.type == ZombieType.SPITTER) {
        // Glowing toxic acid sac on back
        drawCircle(Color(0xFF7AE582).copy(alpha = 0.85f), zw * 0.24f, Offset(cx - dir * zw * 0.38f, torsoTop + zh * 0.18f))
    }

    // Exposed ribs / tattered stripe
    drawLine(Color(0xFF1F242A).copy(alpha = 0.55f), Offset(cx - zw * 0.20f, torsoTop + zh * 0.16f), Offset(cx + zw * 0.20f, torsoTop + zh * 0.18f), 3f)
    drawLine(Color(0xFF1F242A).copy(alpha = 0.55f), Offset(cx - zw * 0.18f, torsoTop + zh * 0.26f), Offset(cx + zw * 0.18f, torsoTop + zh * 0.28f), 3f)

    // Outstretched lunging zombie arms
    drawLine(outline, Offset(cx, torsoTop + zh * 0.14f), Offset(cx + dir * zw * 0.80f, torsoTop + zh * 0.18f), zw * 0.25f, StrokeCap.Round)
    drawLine(baseBody, Offset(cx, torsoTop + zh * 0.14f), Offset(cx + dir * zw * 0.78f, torsoTop + zh * 0.18f), zw * 0.18f, StrokeCap.Round)

    // Head with jaw + glowing menacing eye
    val headCenter = Offset(cx + dir * zw * 0.10f, footY - zh * 0.88f + bob)
    drawCircle(baseBody, zw * 0.36f, headCenter)
    drawCircle(outline, zw * 0.36f, headCenter, style = Stroke(2f))

    // Alpha Boss horned crown
    if (z.type == ZombieType.ALPHA_BOSS) {
        val leftHorn = Path().apply {
            moveTo(headCenter.x - zw * 0.22f, headCenter.y - zw * 0.22f)
            lineTo(headCenter.x - zw * 0.42f, headCenter.y - zw * 0.65f)
            lineTo(headCenter.x - zw * 0.05f, headCenter.y - zw * 0.30f)
            close()
        }
        val rightHorn = Path().apply {
            moveTo(headCenter.x + zw * 0.22f, headCenter.y - zw * 0.22f)
            lineTo(headCenter.x + zw * 0.42f, headCenter.y - zw * 0.65f)
            lineTo(headCenter.x + zw * 0.05f, headCenter.y - zw * 0.30f)
            close()
        }
        drawPath(leftHorn, Color(0xFFFFB703))
        drawPath(rightHorn, Color(0xFFFFB703))
    }

    // Glowing eye bloom
    val eyePos = Offset(headCenter.x + dir * zw * 0.18f, headCenter.y - zw * 0.04f)
    drawCircle(eyeColor.copy(alpha = 0.45f), zw * 0.18f, eyePos)
    drawCircle(eyeColor, zw * 0.09f, eyePos)
    drawCircle(Color.White, zw * 0.04f, eyePos)

    // Health bar above damaged enemies or Boss
    if (z.hp < z.maxHp || z.type == ZombieType.ALPHA_BOSS) {
        val bw = zw * 1.35f
        val ratio = (z.hp / z.maxHp).coerceIn(0f, 1f)
        drawRoundRect(Color.Black.copy(alpha = 0.72f), Offset(cx - bw * 0.5f, footY - zh - 20f), Size(bw, 7f), CornerRadius(3.5f))
        drawRoundRect(if (z.type == ZombieType.ALPHA_BOSS) Color(0xFFFFB703) else Color(0xFFE63946), Offset(cx - bw * 0.5f + 1f, footY - zh - 19f), Size((bw - 2f) * ratio, 5f), CornerRadius(2.5f))
    }
}

private val floatingTextPaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    isFakeBoldText = true
}

private fun DrawScope.renderProjectilesAndEffects(engine: GameEngine, cam: CameraTransform, w: Float, h: Float) {
    val tilePx = cam.tilePx
    for (p in engine.projectiles) {
        val sx = w * 0.5f + (p.x - cam.camX) * tilePx
        val sy = h * 0.5f + (p.y - cam.camY) * tilePx
        drawLine(Color(p.colorHex).copy(alpha = 0.35f), Offset(sx, sy), Offset(sx - p.vx * 2.2f, sy - p.vy * 2.2f), strokeWidth = p.radius * tilePx * 2.2f, cap = StrokeCap.Round)
        drawLine(Color(p.colorHex), Offset(sx, sy), Offset(sx - p.vx * 1.3f, sy - p.vy * 1.3f), strokeWidth = p.radius * tilePx * 1.2f, cap = StrokeCap.Round)
        drawCircle(Color.White, p.radius * tilePx * 0.75f, Offset(sx, sy))
    }
    for (pt in engine.particles) {
        val sx = w * 0.5f + (pt.x - cam.camX) * tilePx
        val sy = h * 0.5f + (pt.y - cam.camY) * tilePx
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(Color(pt.colorHex).copy(alpha = alpha), pt.size * tilePx, Offset(sx, sy))
    }
    if (engine.floatingTexts.isEmpty()) return
    val paint = floatingTextPaint
    val nativeCanvas = drawContext.canvas.nativeCanvas
    for (ft in engine.floatingTexts) {
        val sx = w * 0.5f + (ft.x - cam.camX) * tilePx
        val sy = h * 0.5f + (ft.y - cam.camY) * tilePx
        val alpha = ((ft.life / ft.maxLife) * 255).toInt().coerceIn(0, 255)
        paint.textSize = if (ft.isCrit) 38f else 28f
        paint.color = android.graphics.Color.argb(alpha, 0, 0, 0)
        nativeCanvas.drawText(ft.text, sx + 2f, sy + 2f, paint)
        val c = Color(ft.colorHex)
        paint.color = android.graphics.Color.argb(alpha, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
        nativeCanvas.drawText(ft.text, sx, sy, paint)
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
