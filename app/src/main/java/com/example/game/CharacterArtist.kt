package com.example.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.data.HairStyle
import kotlin.math.cos
import kotlin.math.sin

fun parseHexColor(hex: String, fallback: Color = Color(0xFF261C18)): Color {
    return try {
        val clean = hex.removePrefix("#")
        Color(("FF$clean").toLong(16))
    } catch (_: Exception) {
        fallback
    }
}

fun DrawScope.drawHeroineSide(
    footCenterX: Float,
    footY: Float,
    unitHeight: Float,
    facingRight: Boolean,
    visual: PlayerVisualState,
    walkPhase: Float,
    idlePhase: Float,
    isMoving: Boolean,
    equippedItem: ItemId,
    swingProgress: Float, // 0 = idle, >0..1 active swing
    muzzleFlash: Boolean,
    hitFlash: Boolean
) {
    val dir = if (facingRight) 1f else -1f
    val breathe = sin(idlePhase) * unitHeight * 0.014f
    val legSwing = if (isMoving) sin(walkPhase) * 26f else 0f
    val hairColor = parseHexColor(visual.hairColorHex, Color(0xFF261C18))
    val skinColor = parseHexColor(visual.skinToneHex, Color(0xFFE4B89B))
    val jacketColor = Color(visual.outfit.jacketHex)
    val topColor = Color(visual.outfit.topHex)
    val pantsColor = Color(visual.outfit.pantsHex)
    val accentColor = Color(visual.outfit.accentHex)

    withTransform({
        translate(left = footCenterX, top = footY)
        scale(scaleX = dir, scaleY = 1f, pivot = Offset.Zero)
    }) {
        // Ground contact shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(-unitHeight * 0.25f, -unitHeight * 0.04f),
            size = Size(unitHeight * 0.50f, unitHeight * 0.09f)
        )

        val hipY = -unitHeight * 0.44f + breathe * 0.4f
        val shoulderY = -unitHeight * 0.72f + breathe
        val headY = -unitHeight * 0.87f + breathe

        // Back hair layer (ponytail / braid / long flow)
        val hairSway = sin(idlePhase * 1.3f + walkPhase * 0.5f) * unitHeight * 0.03f - (if (isMoving) unitHeight * 0.05f else 0f)
        when (visual.hairStyle) {
            HairStyle.HIGH_PONYTAIL -> {
                val tail = Path().apply {
                    moveTo(-unitHeight * 0.08f, headY - unitHeight * 0.08f)
                    cubicTo(
                        -unitHeight * 0.26f, headY - unitHeight * 0.14f,
                        -unitHeight * 0.32f + hairSway, headY + unitHeight * 0.04f,
                        -unitHeight * 0.22f + hairSway, headY + unitHeight * 0.22f
                    )
                    cubicTo(
                        -unitHeight * 0.17f + hairSway * 0.6f, headY + unitHeight * 0.08f,
                        -unitHeight * 0.12f, headY,
                        -unitHeight * 0.05f, headY - unitHeight * 0.03f
                    )
                    close()
                }
                drawPath(tail, color = hairColor)
                // Red/accent tactical ribbon
                drawCircle(
                    color = accentColor,
                    radius = unitHeight * 0.032f,
                    center = Offset(-unitHeight * 0.095f, headY - unitHeight * 0.075f)
                )
            }
            HairStyle.COMBAT_BRAID -> {
                val braid = Path().apply {
                    moveTo(-unitHeight * 0.07f, headY - unitHeight * 0.04f)
                    quadraticTo(
                        -unitHeight * 0.20f + hairSway, headY + unitHeight * 0.14f,
                        -unitHeight * 0.14f + hairSway, headY + unitHeight * 0.30f
                    )
                }
                drawPath(braid, color = hairColor, style = Stroke(width = unitHeight * 0.065f, cap = StrokeCap.Round))
                drawCircle(accentColor, unitHeight * 0.025f, Offset(-unitHeight * 0.14f + hairSway, headY + unitHeight * 0.29f))
            }
            HairStyle.LONG_FLOW -> {
                val flow = Path().apply {
                    moveTo(-unitHeight * 0.09f, headY - unitHeight * 0.09f)
                    cubicTo(
                        -unitHeight * 0.22f, headY + unitHeight * 0.06f,
                        -unitHeight * 0.24f + hairSway, headY + unitHeight * 0.26f,
                        -unitHeight * 0.10f + hairSway, headY + unitHeight * 0.34f
                    )
                    lineTo(unitHeight * 0.04f, headY + unitHeight * 0.16f)
                    close()
                }
                drawPath(flow, color = hairColor)
            }
            HairStyle.WAVY_BOB -> {
                drawOval(
                    color = hairColor,
                    topLeft = Offset(-unitHeight * 0.14f, headY - unitHeight * 0.12f),
                    size = Size(unitHeight * 0.26f, unitHeight * 0.24f)
                )
            }
        }

        // Back leg + combat boot
        rotate(degrees = -legSwing, pivot = Offset(-unitHeight * 0.04f, hipY)) {
            drawRoundRect(
                color = pantsColor.copy(alpha = 0.85f),
                topLeft = Offset(-unitHeight * 0.09f, hipY),
                size = Size(unitHeight * 0.095f, unitHeight * 0.30f),
                cornerRadius = CornerRadius(unitHeight * 0.04f)
            )
            // Knee-high combat boot
            drawRoundRect(
                color = Color(0xFF181A1E),
                topLeft = Offset(-unitHeight * 0.095f, -unitHeight * 0.17f),
                size = Size(unitHeight * 0.115f, unitHeight * 0.17f),
                cornerRadius = CornerRadius(unitHeight * 0.03f)
            )
            drawRoundRect(
                color = Color(0xFF282D34),
                topLeft = Offset(-unitHeight * 0.09f, -unitHeight * 0.055f),
                size = Size(unitHeight * 0.155f, unitHeight * 0.055f),
                cornerRadius = CornerRadius(unitHeight * 0.025f)
            )
        }

        // Front leg + combat boot
        rotate(degrees = legSwing, pivot = Offset(unitHeight * 0.04f, hipY)) {
            drawRoundRect(
                color = pantsColor,
                topLeft = Offset(-unitHeight * 0.015f, hipY),
                size = Size(unitHeight * 0.10f, unitHeight * 0.30f),
                cornerRadius = CornerRadius(unitHeight * 0.04f)
            )
            // Thigh holster strap
            drawRect(
                color = accentColor,
                topLeft = Offset(-unitHeight * 0.02f, hipY + unitHeight * 0.08f),
                size = Size(unitHeight * 0.11f, unitHeight * 0.028f)
            )
            // Front boot
            drawRoundRect(
                color = Color(0xFF1A1E24),
                topLeft = Offset(-unitHeight * 0.02f, -unitHeight * 0.17f),
                size = Size(unitHeight * 0.115f, unitHeight * 0.17f),
                cornerRadius = CornerRadius(unitHeight * 0.03f)
            )
            drawRoundRect(
                color = Color(0xFF2E343D),
                topLeft = Offset(-unitHeight * 0.015f, -unitHeight * 0.055f),
                size = Size(unitHeight * 0.16f, unitHeight * 0.055f),
                cornerRadius = CornerRadius(unitHeight * 0.025f)
            )
        }

        // Sculpted athletic waist & fitted top
        val torso = Path().apply {
            moveTo(-unitHeight * 0.115f, shoulderY)
            lineTo(unitHeight * 0.125f, shoulderY)
            lineTo(unitHeight * 0.092f, hipY - unitHeight * 0.06f)
            lineTo(unitHeight * 0.11f, hipY + unitHeight * 0.03f)
            lineTo(-unitHeight * 0.105f, hipY + unitHeight * 0.03f)
            lineTo(-unitHeight * 0.085f, hipY - unitHeight * 0.06f)
            close()
        }
        drawPath(torso, color = topColor)

        // Tactical cropped jacket over shoulders
        drawRoundRect(
            color = jacketColor,
            topLeft = Offset(-unitHeight * 0.125f, shoulderY - unitHeight * 0.01f),
            size = Size(unitHeight * 0.125f, unitHeight * 0.21f),
            cornerRadius = CornerRadius(unitHeight * 0.04f)
        )
        drawRoundRect(
            color = jacketColor,
            topLeft = Offset(unitHeight * 0.05f, shoulderY - unitHeight * 0.01f),
            size = Size(unitHeight * 0.09f, unitHeight * 0.19f),
            cornerRadius = CornerRadius(unitHeight * 0.035f)
        )
        // Utility belt & ammo pouch
        drawRoundRect(
            color = Color(0xFF242930),
            topLeft = Offset(-unitHeight * 0.115f, hipY - unitHeight * 0.035f),
            size = Size(unitHeight * 0.23f, unitHeight * 0.058f),
            cornerRadius = CornerRadius(unitHeight * 0.015f)
        )
        drawRect(
            color = accentColor,
            topLeft = Offset(-unitHeight * 0.01f, hipY - unitHeight * 0.03f),
            size = Size(unitHeight * 0.055f, unitHeight * 0.046f)
        )
        // Fluttering scarf tail
        val scarfPath = Path().apply {
            moveTo(-unitHeight * 0.06f, shoulderY)
            quadraticTo(
                -unitHeight * 0.22f + hairSway * 1.2f, shoulderY + unitHeight * 0.04f,
                -unitHeight * 0.28f + hairSway * 1.6f, shoulderY + unitHeight * 0.13f
            )
            lineTo(-unitHeight * 0.20f + hairSway * 1.1f, shoulderY + unitHeight * 0.15f)
            close()
        }
        drawPath(scarfPath, color = accentColor.copy(alpha = 0.92f))

        // Neck & head
        drawRect(
            color = skinColor,
            topLeft = Offset(-unitHeight * 0.038f, shoulderY - unitHeight * 0.07f),
            size = Size(unitHeight * 0.085f, unitHeight * 0.08f)
        )
        drawCircle(
            color = skinColor,
            radius = unitHeight * 0.112f,
            center = Offset(unitHeight * 0.01f, headY)
        )
        // Front hair bangs
        val bangs = Path().apply {
            moveTo(-unitHeight * 0.11f, headY - unitHeight * 0.02f)
            cubicTo(
                -unitHeight * 0.09f, headY - unitHeight * 0.14f,
                unitHeight * 0.12f, headY - unitHeight * 0.14f,
                unitHeight * 0.13f, headY - unitHeight * 0.02f
            )
            lineTo(unitHeight * 0.05f, headY - unitHeight * 0.045f)
            lineTo(-unitHeight * 0.02f, headY - unitHeight * 0.02f)
            close()
        }
        drawPath(bangs, color = hairColor)

        // Expressive eye & brow
        drawCircle(Color(0xFF14181F), unitHeight * 0.022f, Offset(unitHeight * 0.068f, headY - unitHeight * 0.005f))
        drawCircle(Color.White, unitHeight * 0.008f, Offset(unitHeight * 0.074f, headY - unitHeight * 0.012f))
        drawLine(
            color = hairColor,
            start = Offset(unitHeight * 0.045f, headY - unitHeight * 0.042f),
            end = Offset(unitHeight * 0.095f, headY - unitHeight * 0.033f),
            strokeWidth = unitHeight * 0.014f,
            cap = StrokeCap.Round
        )

        // Weapon arm & held weapon
        val swingAngle = when {
            swingProgress > 0f && equippedItem.usesAmmo -> -12f * swingProgress
            swingProgress > 0f -> -65f + (1f - swingProgress) * 145f
            equippedItem.usesAmmo -> 0f
            else -> sin(idlePhase * 0.9f) * 5f - 10f
        }
        rotate(degrees = swingAngle, pivot = Offset(unitHeight * 0.03f, shoulderY + unitHeight * 0.04f)) {
            // Forearm + fingerless glove
            drawRoundRect(
                color = jacketColor,
                topLeft = Offset(0f, shoulderY + unitHeight * 0.01f),
                size = Size(unitHeight * 0.18f, unitHeight * 0.075f),
                cornerRadius = CornerRadius(unitHeight * 0.035f)
            )
            drawCircle(skinColor, unitHeight * 0.038f, Offset(unitHeight * 0.19f, shoulderY + unitHeight * 0.047f))

            val handX = unitHeight * 0.19f
            val handY = shoulderY + unitHeight * 0.047f
            when {
                equippedItem == ItemId.KATANA || equippedItem == ItemId.EMBER_BLADE -> {
                    val bladeColor = if (equippedItem == ItemId.EMBER_BLADE) Color(0xFFFF6B2B) else Color(0xFFD9F7F4)
                    drawLine(Color(0xFF2B3038), Offset(handX - unitHeight * 0.05f, handY + unitHeight * 0.02f), Offset(handX + unitHeight * 0.05f, handY - unitHeight * 0.01f), strokeWidth = unitHeight * 0.04f)
                    drawLine(bladeColor, Offset(handX + unitHeight * 0.04f, handY - unitHeight * 0.01f), Offset(handX + unitHeight * 0.56f, handY - unitHeight * 0.20f), strokeWidth = unitHeight * 0.038f, cap = StrokeCap.Round)
                    if (swingProgress > 0.25f) {
                        drawArc(
                            color = bladeColor.copy(alpha = 0.55f),
                            startAngle = -55f,
                            sweepAngle = 95f,
                            useCenter = false,
                            topLeft = Offset(-unitHeight * 0.25f, -unitHeight * 1.1f),
                            size = Size(unitHeight * 0.95f, unitHeight * 0.95f),
                            style = Stroke(width = unitHeight * 0.08f, cap = StrokeCap.Round)
                        )
                    }
                }
                equippedItem == ItemId.BASEBALL_BAT -> {
                    drawLine(Color(0xFFB5895A), Offset(handX, handY), Offset(handX + unitHeight * 0.42f, handY - unitHeight * 0.16f), strokeWidth = unitHeight * 0.058f, cap = StrokeCap.Round)
                }
                equippedItem == ItemId.PICKAXE_IRON || equippedItem == ItemId.PICKAXE_CRYSTAL -> {
                    val headColor = Color(equippedItem.colorHex)
                    drawLine(Color(0xFF6B4A35), Offset(handX, handY + unitHeight * 0.04f), Offset(handX + unitHeight * 0.28f, handY - unitHeight * 0.22f), strokeWidth = unitHeight * 0.036f)
                    drawArc(
                        color = headColor,
                        startAngle = -140f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(handX + unitHeight * 0.10f, handY - unitHeight * 0.34f),
                        size = Size(unitHeight * 0.28f, unitHeight * 0.28f),
                        style = Stroke(width = unitHeight * 0.055f, cap = StrokeCap.Round)
                    )
                }
                equippedItem.usesAmmo -> {
                    val len = when (equippedItem) {
                        ItemId.SHOTGUN -> unitHeight * 0.36f
                        ItemId.CROSSBOW -> unitHeight * 0.32f
                        else -> unitHeight * 0.22f
                    }
                    drawRoundRect(
                        color = Color(0xFF2B343D),
                        topLeft = Offset(handX - unitHeight * 0.02f, handY - unitHeight * 0.045f),
                        size = Size(len, unitHeight * 0.07f),
                        cornerRadius = CornerRadius(unitHeight * 0.02f)
                    )
                    drawRect(Color(equippedItem.colorHex), Offset(handX + unitHeight * 0.04f, handY - unitHeight * 0.035f), Size(len * 0.65f, unitHeight * 0.022f))
                    if (muzzleFlash) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color(0xFFFFB703), Color.Transparent),
                                center = Offset(handX + len + unitHeight * 0.05f, handY - unitHeight * 0.01f),
                                radius = unitHeight * 0.19f
                            ),
                            radius = unitHeight * 0.19f,
                            center = Offset(handX + len + unitHeight * 0.05f, handY - unitHeight * 0.01f)
                        )
                    }
                }
                equippedItem == ItemId.TORCH -> {
                    drawLine(Color(0xFF6B4A35), Offset(handX, handY + unitHeight * 0.06f), Offset(handX + unitHeight * 0.06f, handY - unitHeight * 0.18f), strokeWidth = unitHeight * 0.04f)
                    drawCircle(Color(0xFFFFB703), unitHeight * 0.065f, Offset(handX + unitHeight * 0.06f, handY - unitHeight * 0.22f))
                }
                else -> {
                    drawRoundRect(
                        color = Color(equippedItem.colorHex),
                        topLeft = Offset(handX, handY - unitHeight * 0.07f),
                        size = Size(unitHeight * 0.13f, unitHeight * 0.13f),
                        cornerRadius = CornerRadius(unitHeight * 0.02f)
                    )
                }
            }
        }

        if (hitFlash) {
            drawOval(
                color = Color(0xFFE63946).copy(alpha = 0.45f),
                topLeft = Offset(-unitHeight * 0.22f, -unitHeight * 1.02f),
                size = Size(unitHeight * 0.44f, unitHeight * 1.02f)
            )
        }
    }
}

fun DrawScope.drawHeroineTopDown(
    centerX: Float,
    centerY: Float,
    tilePx: Float,
    facingAngleRad: Float,
    visual: PlayerVisualState,
    walkPhase: Float,
    isMoving: Boolean,
    equippedItem: ItemId,
    muzzleFlash: Boolean,
    hitFlash: Boolean
) {
    val hairColor = parseHexColor(visual.hairColorHex, Color(0xFF261C18))
    val skinColor = parseHexColor(visual.skinToneHex, Color(0xFFE4B89B))
    val jacketColor = Color(visual.outfit.jacketHex)
    val accentColor = Color(visual.outfit.accentHex)
    val deg = Math.toDegrees(facingAngleRad.toDouble()).toFloat()

    // Drop shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(centerX - tilePx * 0.50f, centerY - tilePx * 0.22f),
        size = Size(tilePx * 1.0f, tilePx * 0.65f)
    )

    rotate(degrees = deg, pivot = Offset(centerX, centerY)) {
        val bob = if (isMoving) sin(walkPhase) * tilePx * 0.06f else 0f
        // Shoulders & jacket
        drawRoundRect(
            color = jacketColor,
            topLeft = Offset(centerX - tilePx * 0.28f, centerY - tilePx * 0.46f + bob * 0.5f),
            size = Size(tilePx * 0.52f, tilePx * 0.92f),
            cornerRadius = CornerRadius(tilePx * 0.22f)
        )
        // Accent scarf
        drawRect(accentColor, Offset(centerX - tilePx * 0.34f, centerY - tilePx * 0.14f), Size(tilePx * 0.26f, tilePx * 0.28f))
        // Weapon extending forward
        drawLine(
            color = if (equippedItem.usesAmmo) Color(0xFFCFD8DC) else Color(equippedItem.colorHex),
            start = Offset(centerX + tilePx * 0.15f, centerY + tilePx * 0.26f),
            end = Offset(centerX + tilePx * (if (equippedItem.usesAmmo) 0.95f else 1.15f), centerY + tilePx * 0.26f),
            strokeWidth = tilePx * 0.11f,
            cap = StrokeCap.Round
        )
        if (muzzleFlash) {
            drawCircle(
                Color(0xFFFFD166),
                radius = tilePx * 0.30f,
                center = Offset(centerX + tilePx * 1.05f, centerY + tilePx * 0.26f)
            )
        }
        // Head
        drawCircle(skinColor, tilePx * 0.26f, Offset(centerX + tilePx * 0.05f, centerY))
        // Hair cap & flowing ponytail behind
        drawCircle(hairColor, tilePx * 0.26f, Offset(centerX - tilePx * 0.05f, centerY))
        drawOval(
            color = hairColor,
            topLeft = Offset(centerX - tilePx * 0.62f, centerY - tilePx * 0.16f + bob),
            size = Size(tilePx * 0.48f, tilePx * 0.32f)
        )
        drawCircle(accentColor, tilePx * 0.075f, Offset(centerX - tilePx * 0.22f, centerY))
        if (hitFlash) {
            drawCircle(Color(0xFFE63946).copy(alpha = 0.5f), tilePx * 0.55f, Offset(centerX, centerY))
        }
    }
}
