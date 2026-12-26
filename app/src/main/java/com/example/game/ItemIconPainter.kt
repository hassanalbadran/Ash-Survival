package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun ItemIconCanvas(item: ItemId, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawItemIcon(item, Offset(size.width * 0.5f, size.height * 0.5f), minOf(size.width, size.height))
    }
}

fun DrawScope.drawItemIcon(item: ItemId, center: Offset, boxSize: Float) {
    val r = boxSize * 0.42f
    val cx = center.x
    val cy = center.y
    val col = Color(item.colorHex)

    when (item) {
        ItemId.KATANA, ItemId.EMBER_BLADE -> {
            val isEmber = item == ItemId.EMBER_BLADE
            val bladeGrad = Brush.linearGradient(
                colors = if (isEmber) listOf(Color(0xFFFFD166), Color(0xFFFF6B2B), Color(0xFFE63946))
                else listOf(Color.White, Color(0xFFB5F7F0), Color(0xFF00D9C0)),
                start = Offset(cx - r * 0.7f, cy + r * 0.7f),
                end = Offset(cx + r * 0.9f, cy - r * 0.9f)
            )
            // Blade
            val blade = Path().apply {
                moveTo(cx - r * 0.35f, cy + r * 0.18f)
                lineTo(cx + r * 0.85f, cy - r * 0.88f)
                lineTo(cx + r * 0.95f, cy - r * 0.55f)
                lineTo(cx - r * 0.12f, cy + r * 0.40f)
                close()
            }
            drawPath(blade, bladeGrad)
            // Guard
            drawLine(Color(0xFF2B333C), Offset(cx - r * 0.5f, cy + r * 0.05f), Offset(cx + r * 0.02f, cy + r * 0.55f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
            // Handle
            drawLine(if (isEmber) Color(0xFF4A1820) else Color(0xFF1F2730), Offset(cx - r * 0.24f, cy + r * 0.28f), Offset(cx - r * 0.78f, cy + r * 0.82f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
            drawLine(col, Offset(cx - r * 0.45f, cy + r * 0.48f), Offset(cx - r * 0.65f, cy + r * 0.68f), strokeWidth = r * 0.10f)
        }
        ItemId.BASEBALL_BAT -> {
            drawLine(Color(0xFF9C6D42), Offset(cx - r * 0.75f, cy + r * 0.75f), Offset(cx + r * 0.68f, cy - r * 0.68f), strokeWidth = r * 0.32f, cap = StrokeCap.Round)
            drawLine(Color(0xFFD9A673), Offset(cx - r * 0.2f, cy + r * 0.2f), Offset(cx + r * 0.62f, cy - r * 0.62f), strokeWidth = r * 0.14f, cap = StrokeCap.Round)
            // Spikes
            drawLine(Color(0xFFCED4DA), Offset(cx + r * 0.15f, cy - r * 0.55f), Offset(cx + r * 0.55f, cy - r * 0.15f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)
            drawLine(Color(0xFFCED4DA), Offset(cx + r * 0.42f, cy - r * 0.82f), Offset(cx + r * 0.82f, cy - r * 0.42f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)
        }
        ItemId.PICKAXE_IRON, ItemId.PICKAXE_CRYSTAL -> {
            drawLine(Color(0xFF7D5435), Offset(cx - r * 0.7f, cy + r * 0.78f), Offset(cx + r * 0.52f, cy - r * 0.46f), strokeWidth = r * 0.24f, cap = StrokeCap.Round)
            val pickPath = Path().apply {
                moveTo(cx - r * 0.38f, cy - r * 0.74f)
                quadraticTo(cx + r * 0.45f, cy - r * 0.85f, cx + r * 0.80f, cy + r * 0.12f)
                quadraticTo(cx + r * 0.42f, cy - r * 0.32f, cx - r * 0.38f, cy - r * 0.74f)
                close()
            }
            drawPath(pickPath, Brush.linearGradient(listOf(Color.White, col)))
            drawPath(pickPath, Color(0xFF14181F), style = Stroke(width = r * 0.08f))
        }
        ItemId.PISTOL -> {
            // Grip
            drawRoundRect(Color(0xFF2B3038), Offset(cx - r * 0.52f, cy - r * 0.05f), Size(r * 0.38f, r * 0.78f), CornerRadius(r * 0.12f))
            // Barrel & slide
            drawRoundRect(Color(0xFF6C7885), Offset(cx - r * 0.58f, cy - r * 0.42f), Size(r * 1.42f, r * 0.46f), CornerRadius(r * 0.10f))
            drawRect(Color(0xFFDDE5EC), Offset(cx - r * 0.52f, cy - r * 0.36f), Size(r * 1.28f, r * 0.14f))
            drawRect(Color(0xFF00D9C0), Offset(cx + r * 0.52f, cy - r * 0.50f), Size(r * 0.18f, r * 0.10f))
        }
        ItemId.SHOTGUN -> {
            drawLine(Color(0xFF8A5A36), Offset(cx - r * 0.88f, cy + r * 0.46f), Offset(cx - r * 0.22f, cy + r * 0.08f), strokeWidth = r * 0.34f, cap = StrokeCap.Round)
            drawLine(Color(0xFF343D46), Offset(cx - r * 0.35f, cy + r * 0.06f), Offset(cx + r * 0.88f, cy - r * 0.32f), strokeWidth = r * 0.24f, cap = StrokeCap.Round)
            drawLine(Color(0xFFBFC9D4), Offset(cx - r * 0.28f, cy - r * 0.05f), Offset(cx + r * 0.88f, cy - r * 0.42f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)
            drawLine(Color(0xFFE63946), Offset(cx + r * 0.02f, cy + r * 0.04f), Offset(cx + r * 0.42f, cy - r * 0.08f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
        }
        ItemId.CROSSBOW -> {
            drawLine(Color(0xFF28313A), Offset(cx - r * 0.72f, cy + r * 0.58f), Offset(cx + r * 0.72f, cy - r * 0.58f), strokeWidth = r * 0.24f, cap = StrokeCap.Round)
            drawArc(
                color = Color(0xFF7AE582),
                startAngle = -140f,
                sweepAngle = 125f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.75f, cy - r * 0.82f),
                size = Size(r * 1.48f, r * 1.48f),
                style = Stroke(width = r * 0.18f, cap = StrokeCap.Round)
            )
            drawLine(Color(0xFFB7FFBE), Offset(cx - r * 0.55f, cy - r * 0.22f), Offset(cx + r * 0.38f, cy - r * 0.65f), strokeWidth = r * 0.08f)
        }
        ItemId.TORCH -> {
            drawLine(Color(0xFF7A4B2A), Offset(cx, cy + r * 0.88f), Offset(cx, cy - r * 0.08f), strokeWidth = r * 0.32f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFFF6B2B).copy(alpha = 0.45f), r * 0.62f, Offset(cx, cy - r * 0.36f))
            val flame = Path().apply {
                moveTo(cx - r * 0.36f, cy - r * 0.08f)
                quadraticTo(cx, cy - r * 1.15f, cx + r * 0.36f, cy - r * 0.08f)
                close()
            }
            drawPath(flame, Brush.verticalGradient(listOf(Color.White, Color(0xFFFFD166), Color(0xFFFF6B2B))))
        }
        ItemId.CAMPFIRE -> {
            drawLine(Color(0xFF6B4226), Offset(cx - r * 0.72f, cy + r * 0.68f), Offset(cx + r * 0.72f, cy + r * 0.38f), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
            drawLine(Color(0xFF52321C), Offset(cx - r * 0.72f, cy + r * 0.38f), Offset(cx + r * 0.72f, cy + r * 0.68f), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
            val flame = Path().apply {
                moveTo(cx - r * 0.52f, cy + r * 0.45f)
                cubicTo(cx - r * 0.45f, cy - r * 0.35f, cx, cy - r * 1.05f, cx + r * 0.52f, cy + r * 0.45f)
                close()
            }
            drawPath(flame, Brush.verticalGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFB703), Color(0xFFFF5400))))
        }
        ItemId.TURRET -> {
            drawLine(Color(0xFF455566), Offset(cx - r * 0.55f, cy + r * 0.78f), Offset(cx, cy + r * 0.12f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
            drawLine(Color(0xFF455566), Offset(cx + r * 0.55f, cy + r * 0.78f), Offset(cx, cy + r * 0.12f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
            drawRoundRect(Color(0xFF2F3E4E), Offset(cx - r * 0.62f, cy - r * 0.42f), Size(r * 1.15f, r * 0.62f), CornerRadius(r * 0.18f))
            drawRect(Color(0xFF93A8B5), Offset(cx + r * 0.32f, cy - r * 0.24f), Size(r * 0.58f, r * 0.22f))
            drawCircle(Color(0xFFFF4D6D), r * 0.18f, Offset(cx - r * 0.18f, cy - r * 0.12f))
        }
        ItemId.BANDAGE -> {
            drawRoundRect(Color(0xFFF1F5F8), Offset(cx - r * 0.72f, cy - r * 0.34f), Size(r * 1.44f, r * 0.68f), CornerRadius(r * 0.22f))
            drawRect(Color(0xFFE63946), Offset(cx - r * 0.12f, cy - r * 0.28f), Size(r * 0.24f, r * 0.56f))
            drawRect(Color(0xFFE63946), Offset(cx - r * 0.28f, cy - r * 0.12f), Size(r * 0.56f, r * 0.24f))
        }
        ItemId.MEDKIT -> {
            drawRoundRect(Color(0xFFEDF2F4), Offset(cx - r * 0.74f, cy - r * 0.52f), Size(r * 1.48f, r * 1.12f), CornerRadius(r * 0.20f))
            drawRoundRect(Color(0xFF00B8A9), Offset(cx - r * 0.32f, cy - r * 0.76f), Size(r * 0.64f, r * 0.28f), CornerRadius(r * 0.10f), style = Stroke(width = r * 0.14f))
            drawRect(Color(0xFFE63946), Offset(cx - r * 0.14f, cy - r * 0.30f), Size(r * 0.28f, r * 0.68f))
            drawRect(Color(0xFFE63946), Offset(cx - r * 0.34f, cy - r * 0.10f), Size(r * 0.68f, r * 0.28f))
        }
        ItemId.CANNED_FOOD -> {
            drawRoundRect(Color(0xFFB5BEC7), Offset(cx - r * 0.56f, cy - r * 0.62f), Size(r * 1.12f, r * 1.24f), CornerRadius(r * 0.16f))
            drawRect(Color(0xFFFF6B2B), Offset(cx - r * 0.56f, cy - r * 0.22f), Size(r * 1.12f, r * 0.54f))
            drawOval(Color(0xFFDDE5EC), Offset(cx - r * 0.56f, cy - r * 0.68f), Size(r * 1.12f, r * 0.28f))
        }
        ItemId.ENERGY_DRINK -> {
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF00D9C0), Color(0xFF1D4E47))), Offset(cx - r * 0.44f, cy - r * 0.72f), Size(r * 0.88f, r * 1.44f), CornerRadius(r * 0.18f))
            val bolt = Path().apply {
                moveTo(cx + r * 0.12f, cy - r * 0.42f)
                lineTo(cx - r * 0.22f, cy + r * 0.04f)
                lineTo(cx + r * 0.02f, cy + r * 0.04f)
                lineTo(cx - r * 0.14f, cy + r * 0.46f)
                lineTo(cx + r * 0.24f, cy - r * 0.04f)
                lineTo(cx, cy - r * 0.04f)
                close()
            }
            drawPath(bolt, Color(0xFFFFD166))
        }
        ItemId.AMMO -> {
            for (i in -1..1) {
                val bx = cx + i * r * 0.42f
                drawRoundRect(Color(0xFFD4A017), Offset(bx - r * 0.15f, cy - r * 0.18f), Size(r * 0.30f, r * 0.86f), CornerRadius(r * 0.06f))
                val tip = Path().apply {
                    moveTo(bx - r * 0.15f, cy - r * 0.16f)
                    quadraticTo(bx, cy - r * 0.82f, bx + r * 0.15f, cy - r * 0.16f)
                    close()
                }
                drawPath(tip, Color(0xFFFF6B2B))
            }
        }
        ItemId.AMBER_SHARD -> {
            val crystal = Path().apply {
                moveTo(cx, cy - r * 0.88f)
                lineTo(cx + r * 0.56f, cy - r * 0.12f)
                lineTo(cx + r * 0.32f, cy + r * 0.82f)
                lineTo(cx - r * 0.38f, cy + r * 0.72f)
                lineTo(cx - r * 0.54f, cy - r * 0.16f)
                close()
            }
            drawPath(crystal, Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFB703), Color(0xFFD96B00))))
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx, cy - r * 0.78f), Offset(cx - r * 0.18f, cy + r * 0.32f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)
        }
        ItemId.WOOD -> {
            drawRoundRect(Color(0xFF7D502F), Offset(cx - r * 0.75f, cy - r * 0.45f), Size(r * 1.5f, r * 0.55f), CornerRadius(r * 0.14f))
            drawRoundRect(Color(0xFF5D3A21), Offset(cx - r * 0.65f, cy + r * 0.05f), Size(r * 1.35f, r * 0.52f), CornerRadius(r * 0.14f))
        }
        ItemId.SCRAP, ItemId.IRON_ORE, ItemId.COAL -> {
            val rock = Path().apply {
                moveTo(cx - r * 0.58f, cy + r * 0.32f)
                lineTo(cx - r * 0.34f, cy - r * 0.58f)
                lineTo(cx + r * 0.46f, cy - r * 0.42f)
                lineTo(cx + r * 0.68f, cy + r * 0.34f)
                lineTo(cx + r * 0.05f, cy + r * 0.68f)
                close()
            }
            drawPath(rock, Brush.linearGradient(listOf(col.copy(alpha = 0.95f), Color(0xFF212830))))
            drawCircle(Color.White.copy(alpha = 0.55f), r * 0.14f, Offset(cx - r * 0.12f, cy - r * 0.18f))
        }
        else -> {
            // Detailed beveled building blocks (Wood Wall, Stone, Barricade, Steel Wall)
            drawRoundRect(
                color = col,
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                size = Size(r * 1.44f, r * 1.44f),
                cornerRadius = CornerRadius(r * 0.18f)
            )
            drawRect(Color.White.copy(alpha = 0.28f), Offset(cx - r * 0.68f, cy - r * 0.68f), Size(r * 1.36f, r * 0.22f))
            drawRect(Color.Black.copy(alpha = 0.35f), Offset(cx - r * 0.68f, cy + r * 0.46f), Size(r * 1.36f, r * 0.22f))
            drawLine(Color.Black.copy(alpha = 0.38f), Offset(cx - r * 0.70f, cy), Offset(cx + r * 0.70f, cy), strokeWidth = r * 0.10f)
            if (item == ItemId.REINFORCED_WALL) {
                drawCircle(Color(0xFF00D9C0), r * 0.14f, Offset(cx, cy - r * 0.34f))
                drawCircle(Color(0xFF00D9C0), r * 0.14f, Offset(cx, cy + r * 0.34f))
            }
        }
    }
}
