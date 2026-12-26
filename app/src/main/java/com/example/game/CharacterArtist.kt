package com.example.game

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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.data.HairStyle
import kotlin.math.sin

fun parseHexColor(hex: String, fallback: Color = Color(0xFF261C18)): Color {
    return try {
        val clean = hex.removePrefix("#")
        Color(("FF$clean").toLong(16))
    } catch (_: Exception) {
        fallback
    }
}

private fun shadeColor(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)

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
    val breathe = sin(idlePhase * 1.4f) * unitHeight * 0.014f
    val legSwing = if (isMoving) sin(walkPhase) * 28f else 0f
    val bobY = if (isMoving) -kotlin.math.abs(sin(walkPhase)) * unitHeight * 0.025f else 0f
    val hairColor = parseHexColor(visual.hairColorHex, Color(0xFF261C18))
    val hairDark = shadeColor(hairColor, 0.62f)
    val hairHi = shadeColor(hairColor, 1.38f)
    val skinColor = parseHexColor(visual.skinToneHex, Color(0xFFE4B89B))
    val skinShade = shadeColor(skinColor, 0.84f)
    val jacketColor = Color(visual.outfit.jacketHex)
    val jacketDark = shadeColor(jacketColor, 0.65f)
    val jacketHi = shadeColor(jacketColor, 1.25f)
    val topColor = Color(visual.outfit.topHex)
    val topShade = shadeColor(topColor, 0.72f)
    val pantsColor = Color(visual.outfit.pantsHex)
    val pantsShade = shadeColor(pantsColor, 0.68f)
    val accentColor = Color(visual.outfit.accentHex)
    val outlineColor = Color(0xFF0E1318)
    val strokeW = (unitHeight * 0.016f).coerceAtLeast(1.2f)

    // Subtle rim blink cycle for expressive eyes
    val isBlinking = (idlePhase % 4.6f) > 4.46f

    withTransform({
        translate(left = footCenterX, top = footY + bobY)
        scale(scaleX = dir, scaleY = 1f, pivot = Offset.Zero)
    }) {
        // Soft grounded contact shadow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent),
                center = Offset(0f, -bobY),
                radius = unitHeight * 0.30f
            ),
            topLeft = Offset(-unitHeight * 0.30f, -bobY - unitHeight * 0.05f),
            size = Size(unitHeight * 0.60f, unitHeight * 0.11f)
        )

        val hipY = -unitHeight * 0.43f + breathe * 0.45f
        val shoulderY = -unitHeight * 0.72f + breathe
        val headY = -unitHeight * 0.875f + breathe
        val hairSway = sin(idlePhase * 1.5f + walkPhase * 0.45f) * unitHeight * 0.032f - (if (isMoving) unitHeight * 0.075f else 0f)

        // Back fluttering scarf ribbon (behind shoulders)
        val backScarf = Path().apply {
            moveTo(-unitHeight * 0.05f, shoulderY + unitHeight * 0.01f)
            cubicTo(
                -unitHeight * 0.19f + hairSway * 0.9f, shoulderY + unitHeight * 0.02f,
                -unitHeight * 0.30f + hairSway * 1.5f, shoulderY + unitHeight * 0.10f,
                -unitHeight * 0.34f + hairSway * 1.85f, shoulderY + unitHeight * 0.18f
            )
            cubicTo(
                -unitHeight * 0.25f + hairSway * 1.3f, shoulderY + unitHeight * 0.17f,
                -unitHeight * 0.16f + hairSway * 0.7f, shoulderY + unitHeight * 0.12f,
                -unitHeight * 0.04f, shoulderY + unitHeight * 0.06f
            )
            close()
        }
        drawPath(
            backScarf,
            brush = Brush.linearGradient(
                colors = listOf(accentColor, shadeColor(accentColor, 0.7f)),
                start = Offset(-unitHeight * 0.05f, shoulderY),
                end = Offset(-unitHeight * 0.34f + hairSway, shoulderY + unitHeight * 0.18f)
            )
        )
        drawPath(backScarf, outlineColor.copy(alpha = 0.65f), style = Stroke(strokeW * 0.8f, join = StrokeJoin.Round))

        // Back hair layer with cel gradient and specular band
        val hairBrush = Brush.linearGradient(
            colors = listOf(hairHi, hairColor, hairDark),
            start = Offset(0f, headY - unitHeight * 0.14f),
            end = Offset(-unitHeight * 0.20f, headY + unitHeight * 0.26f)
        )
        when (visual.hairStyle) {
            HairStyle.HIGH_PONYTAIL -> {
                val tail = Path().apply {
                    moveTo(-unitHeight * 0.075f, headY - unitHeight * 0.085f)
                    cubicTo(
                        -unitHeight * 0.27f, headY - unitHeight * 0.16f,
                        -unitHeight * 0.36f + hairSway, headY + unitHeight * 0.02f,
                        -unitHeight * 0.23f + hairSway * 1.1f, headY + unitHeight * 0.25f
                    )
                    cubicTo(
                        -unitHeight * 0.22f + hairSway * 0.7f, headY + unitHeight * 0.11f,
                        -unitHeight * 0.15f, headY + unitHeight * 0.01f,
                        -unitHeight * 0.05f, headY - unitHeight * 0.02f
                    )
                    close()
                }
                drawPath(tail, brush = hairBrush)
                drawPath(tail, outlineColor, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))
                // Specular highlight arc on ponytail
                drawArc(
                    color = Color.White.copy(alpha = 0.32f),
                    startAngle = -140f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(-unitHeight * 0.28f + hairSway * 0.3f, headY - unitHeight * 0.11f),
                    size = Size(unitHeight * 0.18f, unitHeight * 0.12f),
                    style = Stroke(strokeW * 1.1f, cap = StrokeCap.Round)
                )
                // Tactical ribbon tie
                drawCircle(accentColor, unitHeight * 0.036f, Offset(-unitHeight * 0.092f, headY - unitHeight * 0.078f))
                drawCircle(outlineColor, unitHeight * 0.036f, Offset(-unitHeight * 0.092f, headY - unitHeight * 0.078f), style = Stroke(strokeW * 0.7f))
            }
            HairStyle.COMBAT_BRAID -> {
                val braid = Path().apply {
                    moveTo(-unitHeight * 0.07f, headY - unitHeight * 0.04f)
                    quadraticTo(-unitHeight * 0.22f + hairSway, headY + unitHeight * 0.14f, -unitHeight * 0.14f + hairSway, headY + unitHeight * 0.32f)
                }
                drawPath(braid, color = outlineColor, style = Stroke(width = unitHeight * 0.088f, cap = StrokeCap.Round))
                drawPath(braid, brush = hairBrush, style = Stroke(width = unitHeight * 0.064f, cap = StrokeCap.Round))
                // Braid bands
                drawCircle(accentColor, unitHeight * 0.022f, Offset(-unitHeight * 0.13f + hairSway * 0.55f, headY + unitHeight * 0.13f))
                drawCircle(accentColor, unitHeight * 0.028f, Offset(-unitHeight * 0.14f + hairSway, headY + unitHeight * 0.30f))
            }
            HairStyle.LONG_FLOW -> {
                val flow = Path().apply {
                    moveTo(-unitHeight * 0.085f, headY - unitHeight * 0.10f)
                    cubicTo(
                        -unitHeight * 0.24f, headY + unitHeight * 0.05f,
                        -unitHeight * 0.26f + hairSway, headY + unitHeight * 0.27f,
                        -unitHeight * 0.10f + hairSway, headY + unitHeight * 0.36f
                    )
                    lineTo(unitHeight * 0.04f, headY + unitHeight * 0.17f)
                    close()
                }
                drawPath(flow, brush = hairBrush)
                drawPath(flow, outlineColor, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))
            }
            HairStyle.WAVY_BOB -> {
                val bob = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(Offset(-unitHeight * 0.15f, headY - unitHeight * 0.13f), Size(unitHeight * 0.28f, unitHeight * 0.25f)))
                }
                drawPath(bob, brush = hairBrush)
                drawPath(bob, outlineColor, style = Stroke(strokeW * 0.9f))
            }
        }

        // Back leg + shaded combat boot
        rotate(degrees = -legSwing, pivot = Offset(-unitHeight * 0.04f, hipY)) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(pantsShade, shadeColor(pantsColor, 0.85f))),
                topLeft = Offset(-unitHeight * 0.095f, hipY),
                size = Size(unitHeight * 0.10f, unitHeight * 0.31f),
                cornerRadius = CornerRadius(unitHeight * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(-unitHeight * 0.095f, hipY), Size(unitHeight * 0.10f, unitHeight * 0.31f), CornerRadius(unitHeight * 0.04f), style = Stroke(strokeW * 0.85f))
            // Knee boot
            drawRoundRect(Color(0xFF14181E), Offset(-unitHeight * 0.10f, -unitHeight * 0.17f), Size(unitHeight * 0.12f, unitHeight * 0.165f), CornerRadius(unitHeight * 0.03f))
            drawRoundRect(Color(0xFF28313A), Offset(-unitHeight * 0.095f, -unitHeight * 0.06f), Size(unitHeight * 0.165f, unitHeight * 0.06f), CornerRadius(unitHeight * 0.025f))
            drawLine(accentColor.copy(alpha = 0.7f), Offset(-unitHeight * 0.095f, -unitHeight * 0.15f), Offset(unitHeight * 0.02f, -unitHeight * 0.15f), strokeW * 1.1f)
        }

        // Front leg + tactical strap + kneepads + combat boot
        rotate(degrees = legSwing, pivot = Offset(unitHeight * 0.035f, hipY)) {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(pantsShade, pantsColor, shadeColor(pantsColor, 1.18f))),
                topLeft = Offset(-unitHeight * 0.02f, hipY),
                size = Size(unitHeight * 0.105f, unitHeight * 0.31f),
                cornerRadius = CornerRadius(unitHeight * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(-unitHeight * 0.02f, hipY), Size(unitHeight * 0.105f, unitHeight * 0.31f), CornerRadius(unitHeight * 0.04f), style = Stroke(strokeW * 0.85f))
            // Holster strap & buckle
            drawRect(accentColor, Offset(-unitHeight * 0.024f, hipY + unitHeight * 0.08f), Size(unitHeight * 0.115f, unitHeight * 0.03f))
            drawRect(Color(0xFF2B323C), Offset(unitHeight * 0.015f, hipY + unitHeight * 0.065f), Size(unitHeight * 0.055f, unitHeight * 0.065f))
            // Knee pad
            drawRoundRect(Color(0xFF252D36), Offset(unitHeight * 0.035f, -unitHeight * 0.21f), Size(unitHeight * 0.06f, unitHeight * 0.06f), CornerRadius(unitHeight * 0.02f))
            // Boot with cel highlight
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF14181E), Color(0xFF262E38), Color(0xFF323C47))),
                topLeft = Offset(-unitHeight * 0.025f, -unitHeight * 0.175f),
                size = Size(unitHeight * 0.12f, unitHeight * 0.17f),
                cornerRadius = CornerRadius(unitHeight * 0.03f)
            )
            drawRoundRect(outlineColor, Offset(-unitHeight * 0.025f, -unitHeight * 0.175f), Size(unitHeight * 0.12f, unitHeight * 0.17f), CornerRadius(unitHeight * 0.03f), style = Stroke(strokeW * 0.85f))
            drawRoundRect(Color(0xFF323C47), Offset(-unitHeight * 0.02f, -unitHeight * 0.06f), Size(unitHeight * 0.175f, unitHeight * 0.06f), CornerRadius(unitHeight * 0.025f))
            drawRect(Color(0xFF101418), Offset(-unitHeight * 0.02f, -unitHeight * 0.018f), Size(unitHeight * 0.175f, unitHeight * 0.018f))
            drawLine(accentColor, Offset(-unitHeight * 0.02f, -unitHeight * 0.155f), Offset(unitHeight * 0.09f, -unitHeight * 0.155f), strokeW * 1.2f)
        }

        // Back arm (slightly shaded behind torso)
        val backArmAngle = if (isMoving) -legSwing * 0.6f else -8f
        rotate(degrees = backArmAngle, pivot = Offset(-unitHeight * 0.06f, shoulderY + unitHeight * 0.04f)) {
            drawRoundRect(jacketDark, Offset(-unitHeight * 0.09f, shoulderY + unitHeight * 0.02f), Size(unitHeight * 0.072f, unitHeight * 0.175f), CornerRadius(unitHeight * 0.03f))
            drawCircle(skinShade, unitHeight * 0.032f, Offset(-unitHeight * 0.055f, shoulderY + unitHeight * 0.21f))
        }

        // Athletic sculpted torso & fitted top
        val torso = Path().apply {
            moveTo(-unitHeight * 0.118f, shoulderY)
            lineTo(unitHeight * 0.13f, shoulderY)
            cubicTo(unitHeight * 0.11f, shoulderY + unitHeight * 0.10f, unitHeight * 0.095f, hipY - unitHeight * 0.09f, unitHeight * 0.088f, hipY - unitHeight * 0.05f)
            lineTo(unitHeight * 0.118f, hipY + unitHeight * 0.035f)
            lineTo(-unitHeight * 0.108f, hipY + unitHeight * 0.035f)
            lineTo(-unitHeight * 0.084f, hipY - unitHeight * 0.05f)
            close()
        }
        drawPath(
            torso,
            brush = Brush.horizontalGradient(
                colors = listOf(topShade, topColor, shadeColor(topColor, 1.18f)),
                startX = -unitHeight * 0.12f,
                endX = unitHeight * 0.13f
            )
        )
        drawPath(torso, outlineColor, style = Stroke(strokeW, join = StrokeJoin.Round))

        // Cropped tactical jacket panels with rim highlight
        val leftJacket = Path().apply {
            moveTo(-unitHeight * 0.128f, shoulderY - unitHeight * 0.01f)
            lineTo(unitHeight * 0.005f, shoulderY - unitHeight * 0.01f)
            lineTo(-unitHeight * 0.005f, shoulderY + unitHeight * 0.205f)
            lineTo(-unitHeight * 0.122f, shoulderY + unitHeight * 0.185f)
            close()
        }
        drawPath(leftJacket, brush = Brush.linearGradient(listOf(jacketHi, jacketColor, jacketDark)))
        drawPath(leftJacket, outlineColor, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))

        val rightJacket = Path().apply {
            moveTo(unitHeight * 0.06f, shoulderY - unitHeight * 0.01f)
            lineTo(unitHeight * 0.145f, shoulderY + unitHeight * 0.005f)
            lineTo(unitHeight * 0.13f, shoulderY + unitHeight * 0.18f)
            lineTo(unitHeight * 0.055f, shoulderY + unitHeight * 0.185f)
            close()
        }
        drawPath(rightJacket, brush = Brush.linearGradient(listOf(jacketHi, jacketColor)))
        drawPath(rightJacket, outlineColor, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))
        // Glowing accent collar trim
        drawLine(accentColor, Offset(-unitHeight * 0.08f, shoulderY + unitHeight * 0.005f), Offset(unitHeight * 0.12f, shoulderY + unitHeight * 0.005f), strokeW * 1.6f, StrokeCap.Round)

        // Utility belt & brass/neon buckle
        drawRoundRect(Color(0xFF1F252C), Offset(-unitHeight * 0.118f, hipY - unitHeight * 0.036f), Size(unitHeight * 0.238f, unitHeight * 0.06f), CornerRadius(unitHeight * 0.016f))
        drawRoundRect(accentColor, Offset(-unitHeight * 0.012f, hipY - unitHeight * 0.032f), Size(unitHeight * 0.06f, unitHeight * 0.052f), CornerRadius(unitHeight * 0.01f))
        drawRoundRect(outlineColor, Offset(-unitHeight * 0.118f, hipY - unitHeight * 0.036f), Size(unitHeight * 0.238f, unitHeight * 0.06f), CornerRadius(unitHeight * 0.016f), style = Stroke(strokeW * 0.75f))

        // Neck with soft jaw shadow
        drawRect(skinColor, Offset(-unitHeight * 0.038f, shoulderY - unitHeight * 0.072f), Size(unitHeight * 0.086f, unitHeight * 0.085f))
        drawRect(skinShade, Offset(-unitHeight * 0.038f, shoulderY - unitHeight * 0.072f), Size(unitHeight * 0.086f, unitHeight * 0.03f))

        // Head with cel-shaded gradient
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(shadeColor(skinColor, 1.12f), skinColor, skinShade),
                center = Offset(unitHeight * 0.035f, headY - unitHeight * 0.03f),
                radius = unitHeight * 0.14f
            ),
            radius = unitHeight * 0.115f,
            center = Offset(unitHeight * 0.012f, headY)
        )
        drawCircle(outlineColor, unitHeight * 0.115f, Offset(unitHeight * 0.012f, headY), style = Stroke(strokeW))

        // Subtle rosy cheek highlight
        drawOval(Color(0xFFE07A7A).copy(alpha = 0.28f), Offset(unitHeight * 0.045f, headY + unitHeight * 0.025f), Size(unitHeight * 0.048f, unitHeight * 0.026f))

        // Expressive eye (with blink animation)
        val eyeCenter = Offset(unitHeight * 0.070f, headY - unitHeight * 0.004f)
        if (isBlinking) {
            drawLine(outlineColor, Offset(eyeCenter.x - unitHeight * 0.024f, eyeCenter.y), Offset(eyeCenter.x + unitHeight * 0.024f, eyeCenter.y), strokeW * 1.4f, StrokeCap.Round)
        } else {
            // Sclera
            drawOval(Color.White, Offset(eyeCenter.x - unitHeight * 0.026f, eyeCenter.y - unitHeight * 0.026f), Size(unitHeight * 0.052f, unitHeight * 0.052f))
            // Iris tinted with outfit accent
            drawCircle(shadeColor(accentColor, 0.85f), unitHeight * 0.020f, Offset(eyeCenter.x + unitHeight * 0.006f, eyeCenter.y))
            // Pupil
            drawCircle(Color(0xFF0D1117), unitHeight * 0.012f, Offset(eyeCenter.x + unitHeight * 0.008f, eyeCenter.y))
            // Catchlight sparkle
            drawCircle(Color.White, unitHeight * 0.008f, Offset(eyeCenter.x + unitHeight * 0.014f, eyeCenter.y - unitHeight * 0.012f))
            // Eyelash wing
            drawLine(outlineColor, Offset(eyeCenter.x - unitHeight * 0.028f, eyeCenter.y - unitHeight * 0.024f), Offset(eyeCenter.x + unitHeight * 0.032f, eyeCenter.y - unitHeight * 0.022f), strokeW * 1.45f, StrokeCap.Round)
        }
        // Determined brow
        drawLine(hairDark, Offset(unitHeight * 0.044f, headY - unitHeight * 0.046f), Offset(unitHeight * 0.102f, headY - unitHeight * 0.036f), strokeW * 1.3f, StrokeCap.Round)

        // Front hair bangs + sheen highlight
        val bangs = Path().apply {
            moveTo(-unitHeight * 0.115f, headY - unitHeight * 0.012f)
            cubicTo(
                -unitHeight * 0.10f, headY - unitHeight * 0.155f,
                unitHeight * 0.135f, headY - unitHeight * 0.15f,
                unitHeight * 0.138f, headY - unitHeight * 0.025f
            )
            lineTo(unitHeight * 0.088f, headY - unitHeight * 0.055f)
            lineTo(unitHeight * 0.045f, headY - unitHeight * 0.032f)
            lineTo(unitHeight * 0.01f, headY - unitHeight * 0.055f)
            lineTo(-unitHeight * 0.035f, headY + unitHeight * 0.018f)
            lineTo(-unitHeight * 0.068f, headY - unitHeight * 0.022f)
            close()
        }
        drawPath(bangs, brush = hairBrush)
        drawPath(bangs, outlineColor, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))
        // Specular hair sheen halo
        drawArc(
            color = Color.White.copy(alpha = 0.36f),
            startAngle = -150f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = Offset(-unitHeight * 0.068f, headY - unitHeight * 0.112f),
            size = Size(unitHeight * 0.155f, unitHeight * 0.095f),
            style = Stroke(strokeW * 1.6f, cap = StrokeCap.Round)
        )

        // Weapon arm & detailed cel-shaded weapons
        val swingAngle = when {
            swingProgress > 0f && equippedItem.usesAmmo -> -14f * swingProgress
            swingProgress > 0f -> -78f + (1f - swingProgress) * 165f
            equippedItem.usesAmmo -> -2f
            else -> sin(idlePhase * 0.9f) * 4.5f - 10f
        }
        rotate(degrees = swingAngle, pivot = Offset(unitHeight * 0.03f, shoulderY + unitHeight * 0.04f)) {
            // Forearm jacket sleeve + fingerless glove
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(jacketHi, jacketColor, jacketDark)),
                topLeft = Offset(-unitHeight * 0.01f, shoulderY + unitHeight * 0.008f),
                size = Size(unitHeight * 0.195f, unitHeight * 0.078f),
                cornerRadius = CornerRadius(unitHeight * 0.035f)
            )
            drawRoundRect(outlineColor, Offset(-unitHeight * 0.01f, shoulderY + unitHeight * 0.008f), Size(unitHeight * 0.195f, unitHeight * 0.078f), CornerRadius(unitHeight * 0.035f), style = Stroke(strokeW * 0.85f))
            val handX = unitHeight * 0.195f
            val handY = shoulderY + unitHeight * 0.047f
            drawCircle(skinColor, unitHeight * 0.038f, Offset(handX, handY))
            drawCircle(Color(0xFF1F262E), unitHeight * 0.028f, Offset(handX - unitHeight * 0.006f, handY))

            when {
                equippedItem == ItemId.KATANA || equippedItem == ItemId.EMBER_BLADE -> {
                    val isEmber = equippedItem == ItemId.EMBER_BLADE
                    val bladeStart = Offset(handX + unitHeight * 0.035f, handY - unitHeight * 0.01f)
                    val bladeEnd = Offset(handX + unitHeight * 0.62f, handY - unitHeight * 0.22f)
                    val glowCol = if (isEmber) Color(0xFFFF6B2B) else Color(0xFF00D9C0)
                    // Subtle blade glow aura
                    drawLine(glowCol.copy(alpha = 0.28f), bladeStart, bladeEnd, strokeWidth = unitHeight * 0.095f, cap = StrokeCap.Round)
                    // Hilt & guard
                    drawLine(Color(0xFF1F262E), Offset(handX - unitHeight * 0.07f, handY + unitHeight * 0.026f), bladeStart, strokeWidth = unitHeight * 0.042f, cap = StrokeCap.Round)
                    drawLine(if (isEmber) Color(0xFFFFB703) else Color(0xFFDDE5EC), Offset(handX + unitHeight * 0.015f, handY - unitHeight * 0.065f), Offset(handX + unitHeight * 0.055f, handY + unitHeight * 0.04f), strokeWidth = unitHeight * 0.028f, cap = StrokeCap.Round)
                    // Main edge + bright spine highlight
                    drawLine(if (isEmber) Color(0xFFFF6B2B) else Color(0xFFB5F7F0), bladeStart, bladeEnd, strokeWidth = unitHeight * 0.044f, cap = StrokeCap.Round)
                    drawLine(Color.White, bladeStart, bladeEnd, strokeWidth = unitHeight * 0.018f, cap = StrokeCap.Round)
                    if (swingProgress > 0.15f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(Color.Transparent, glowCol.copy(alpha = 0.65f), Color.White.copy(alpha = 0.85f), Color.Transparent),
                                center = Offset(0f, -unitHeight * 0.62f)
                            ),
                            startAngle = -72f,
                            sweepAngle = 118f,
                            useCenter = false,
                            topLeft = Offset(-unitHeight * 0.28f, -unitHeight * 1.15f),
                            size = Size(unitHeight * 1.05f, unitHeight * 1.05f),
                            style = Stroke(width = unitHeight * 0.11f * swingProgress, cap = StrokeCap.Round)
                        )
                    }
                }
                equippedItem == ItemId.BASEBALL_BAT -> {
                    drawLine(Color(0xFF7D5435), Offset(handX - unitHeight * 0.04f, handY + unitHeight * 0.015f), Offset(handX + unitHeight * 0.44f, handY - unitHeight * 0.17f), strokeWidth = unitHeight * 0.066f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFD9A673), Offset(handX + unitHeight * 0.1f, handY - unitHeight * 0.04f), Offset(handX + unitHeight * 0.42f, handY - unitHeight * 0.16f), strokeWidth = unitHeight * 0.025f, cap = StrokeCap.Round)
                }
                equippedItem == ItemId.PICKAXE_IRON || equippedItem == ItemId.PICKAXE_CRYSTAL -> {
                    val headColor = Color(equippedItem.colorHex)
                    drawLine(Color(0xFF6B4A35), Offset(handX - unitHeight * 0.02f, handY + unitHeight * 0.05f), Offset(handX + unitHeight * 0.30f, handY - unitHeight * 0.23f), strokeWidth = unitHeight * 0.044f, cap = StrokeCap.Round)
                    drawArc(
                        brush = Brush.linearGradient(listOf(Color.White, headColor)),
                        startAngle = -142f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = Offset(handX + unitHeight * 0.10f, handY - unitHeight * 0.36f),
                        size = Size(unitHeight * 0.30f, unitHeight * 0.30f),
                        style = Stroke(width = unitHeight * 0.062f, cap = StrokeCap.Round)
                    )
                }
                equippedItem.usesAmmo -> {
                    val len = when (equippedItem) {
                        ItemId.SHOTGUN -> unitHeight * 0.40f
                        ItemId.CROSSBOW -> unitHeight * 0.34f
                        else -> unitHeight * 0.25f
                    }
                    // Weapon chassis
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF5D6B78), Color(0xFF28313A), Color(0xFF171D23))),
                        topLeft = Offset(handX - unitHeight * 0.03f, handY - unitHeight * 0.052f),
                        size = Size(len, unitHeight * 0.078f),
                        cornerRadius = CornerRadius(unitHeight * 0.02f)
                    )
                    drawRoundRect(outlineColor, Offset(handX - unitHeight * 0.03f, handY - unitHeight * 0.052f), Size(len, unitHeight * 0.078f), CornerRadius(unitHeight * 0.02f), style = Stroke(strokeW * 0.7f))
                    // Accent energy/steel rail
                    drawRect(Color(equippedItem.colorHex), Offset(handX + unitHeight * 0.04f, handY - unitHeight * 0.042f), Size(len * 0.68f, unitHeight * 0.024f))
                    if (equippedItem == ItemId.CROSSBOW) {
                        drawArc(Color(0xFF7AE582), -100f, 200f, false, Offset(handX + len - unitHeight * 0.12f, handY - unitHeight * 0.16f), Size(unitHeight * 0.12f, unitHeight * 0.29f), style = Stroke(unitHeight * 0.026f, cap = StrokeCap.Round))
                    }
                    if (muzzleFlash) {
                        val mc = Offset(handX + len + unitHeight * 0.06f, handY - unitHeight * 0.012f)
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color.White, Color(0xFFFFD166), Color(0xFFFF6B2B).copy(alpha = 0.5f), Color.Transparent), mc, unitHeight * 0.24f),
                            radius = unitHeight * 0.24f,
                            center = mc
                        )
                    }
                }
                equippedItem == ItemId.TORCH -> {
                    drawLine(Color(0xFF6B4A35), Offset(handX, handY + unitHeight * 0.06f), Offset(handX + unitHeight * 0.06f, handY - unitHeight * 0.20f), strokeWidth = unitHeight * 0.046f, cap = StrokeCap.Round)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, Color(0xFFFFD166), Color(0xFFFF6B2B), Color.Transparent), Offset(handX + unitHeight * 0.06f, handY - unitHeight * 0.24f), unitHeight * 0.16f),
                        radius = unitHeight * 0.16f,
                        center = Offset(handX + unitHeight * 0.06f, handY - unitHeight * 0.24f)
                    )
                }
                else -> {
                    drawItemIcon(equippedItem, Offset(handX + unitHeight * 0.08f, handY - unitHeight * 0.02f), unitHeight * 0.22f)
                }
            }
        }

        if (hitFlash) {
            drawOval(
                brush = Brush.radialGradient(listOf(Color(0xFFE63946).copy(alpha = 0.55f), Color.Transparent), Offset(0f, -unitHeight * 0.5f), unitHeight * 0.5f),
                topLeft = Offset(-unitHeight * 0.26f, -unitHeight * 1.05f),
                size = Size(unitHeight * 0.52f, unitHeight * 1.05f)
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
    val hairDark = shadeColor(hairColor, 0.65f)
    val skinColor = parseHexColor(visual.skinToneHex, Color(0xFFE4B89B))
    val jacketColor = Color(visual.outfit.jacketHex)
    val jacketDark = shadeColor(jacketColor, 0.65f)
    val accentColor = Color(visual.outfit.accentHex)
    val outlineColor = Color(0xFF0E1318)
    val deg = Math.toDegrees(facingAngleRad.toDouble()).toFloat()

    // Soft grounded shadow
    drawOval(
        brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), Offset(centerX, centerY + tilePx * 0.14f), tilePx * 0.62f),
        topLeft = Offset(centerX - tilePx * 0.58f, centerY - tilePx * 0.30f),
        size = Size(tilePx * 1.16f, tilePx * 0.85f)
    )

    rotate(degrees = deg, pivot = Offset(centerX, centerY)) {
        val bob = if (isMoving) sin(walkPhase) * tilePx * 0.07f else 0f

        // Fluttering scarf behind shoulders
        val scarf = Path().apply {
            moveTo(centerX - tilePx * 0.16f, centerY - tilePx * 0.12f)
            quadraticTo(centerX - tilePx * 0.56f, centerY + bob * 1.6f, centerX - tilePx * 0.72f, centerY + tilePx * 0.18f + bob)
            lineTo(centerX - tilePx * 0.58f, centerY + tilePx * 0.28f + bob)
            lineTo(centerX - tilePx * 0.16f, centerY + tilePx * 0.12f)
            close()
        }
        drawPath(scarf, accentColor.copy(alpha = 0.9f))

        // Shoulders & tactical jacket
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(shadeColor(jacketColor, 1.2f), jacketColor, jacketDark)),
            topLeft = Offset(centerX - tilePx * 0.29f, centerY - tilePx * 0.48f + bob * 0.4f),
            size = Size(tilePx * 0.56f, tilePx * 0.96f),
            cornerRadius = CornerRadius(tilePx * 0.24f)
        )
        drawRoundRect(outlineColor, Offset(centerX - tilePx * 0.29f, centerY - tilePx * 0.48f + bob * 0.4f), Size(tilePx * 0.56f, tilePx * 0.96f), CornerRadius(tilePx * 0.24f), style = Stroke(tilePx * 0.045f))

        // Weapon extending forward on right arm
        val weaponLen = if (equippedItem.usesAmmo) 1.05f else 1.25f
        val weaponColor = if (equippedItem.usesAmmo) Color(0xFFCFD8DC) else Color(equippedItem.colorHex)
        drawLine(outlineColor, Offset(centerX + tilePx * 0.14f, centerY + tilePx * 0.28f), Offset(centerX + tilePx * weaponLen, centerY + tilePx * 0.28f), strokeWidth = tilePx * 0.16f, cap = StrokeCap.Round)
        drawLine(weaponColor, Offset(centerX + tilePx * 0.14f, centerY + tilePx * 0.28f), Offset(centerX + tilePx * weaponLen, centerY + tilePx * 0.28f), strokeWidth = tilePx * 0.095f, cap = StrokeCap.Round)
        if (equippedItem == ItemId.KATANA || equippedItem == ItemId.EMBER_BLADE) {
            drawLine(Color.White, Offset(centerX + tilePx * 0.25f, centerY + tilePx * 0.28f), Offset(centerX + tilePx * weaponLen, centerY + tilePx * 0.28f), strokeWidth = tilePx * 0.035f, cap = StrokeCap.Round)
        }
        if (muzzleFlash) {
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, Color(0xFFFFD166), Color.Transparent), Offset(centerX + tilePx * 1.15f, centerY + tilePx * 0.28f), tilePx * 0.42f),
                radius = tilePx * 0.42f,
                center = Offset(centerX + tilePx * 1.15f, centerY + tilePx * 0.28f)
            )
        }

        // Head & hair cap
        drawCircle(skinColor, tilePx * 0.27f, Offset(centerX + tilePx * 0.07f, centerY))
        drawCircle(outlineColor, tilePx * 0.27f, Offset(centerX + tilePx * 0.07f, centerY), style = Stroke(tilePx * 0.04f))
        drawCircle(
            brush = Brush.radialGradient(listOf(shadeColor(hairColor, 1.35f), hairColor, hairDark), Offset(centerX - tilePx * 0.02f, centerY - tilePx * 0.06f), tilePx * 0.34f),
            radius = tilePx * 0.28f,
            center = Offset(centerX - tilePx * 0.04f, centerY)
        )
        // Flowing ponytail
        drawOval(hairColor, Offset(centerX - tilePx * 0.66f, centerY - tilePx * 0.16f + bob), Size(tilePx * 0.50f, tilePx * 0.32f))
        drawOval(outlineColor, Offset(centerX - tilePx * 0.66f, centerY - tilePx * 0.16f + bob), Size(tilePx * 0.50f, tilePx * 0.32f), style = Stroke(tilePx * 0.035f))
        drawCircle(accentColor, tilePx * 0.085f, Offset(centerX - tilePx * 0.22f, centerY))
        if (hitFlash) {
            drawCircle(Color(0xFFE63946).copy(alpha = 0.52f), tilePx * 0.58f, Offset(centerX, centerY))
        }
    }
}
