package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraPerspective
import com.example.data.GameWorld
import com.example.data.LocalGamePrefs
import com.example.data.UserProfile
import com.example.game.ActionMode
import com.example.game.GameEngine
import com.example.game.ItemCategory
import com.example.game.ItemIconCanvas
import com.example.game.PlayerVisualState
import com.example.game.computeCamera
import com.example.game.renderGameWorld
import com.example.game.screenToWorld
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BioTeal
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ToxicLime
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    worldModel: GameWorld,
    profile: UserProfile,
    localPrefs: LocalGamePrefs,
    onPerspectiveChanged: (CameraPerspective) -> Unit,
    onSaveWorld: (GameWorld, Long, Long, Boolean) -> Unit,
    onExitToHub: () -> Unit
) {
    val context = LocalContext.current
    val engine = remember(worldModel.id) {
        GameEngine(
            worldModel = worldModel,
            visualState = PlayerVisualState(
                outfit = profile.outfit,
                hairStyle = profile.hairStyle,
                hairColorHex = profile.selectedHairColor,
                skinToneHex = profile.selectedSkinTone
            ),
            qualityPreset = profile.quality,
            perspective = localPrefs.perspective,
            autoAimEnabled = localPrefs.autoAim,
            initialLevel = profile.level.toInt(),
            initialXp = profile.xp.toInt()
        )
    }

    var hud by remember { mutableStateOf(engine.snapshot()) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var showMap by remember { mutableStateOf(false) }
    var showCrafting by remember { mutableStateOf(false) }
    var showBackpack by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }

    DisposableEffect(localPrefs.vibration) {
        engine.onFeedbackEvent = { ev ->
            if (localPrefs.vibration) {
                triggerHaptic(context, ev == GameEngine.FeedbackEvent.PLAYER_HURT || ev == GameEngine.FeedbackEvent.BOSS_ALERT)
            }
        }
        onDispose { engine.onFeedbackEvent = null }
    }

    BackHandler {
        if (showMap || showCrafting || showBackpack) {
            showMap = false; showCrafting = false; showBackpack = false
        } else if (!showPause && !hud.isDead) {
            showPause = true
        } else {
            onSaveWorld(engine.toSaveWorld(), engine.level.toLong(), engine.xp.toLong(), false)
            onExitToHub()
        }
    }

    LaunchedEffect(showPause, showMap, showCrafting, showBackpack) {
        val paused = showPause || showMap || showCrafting || showBackpack
        if (paused) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.step(dt)
                    frameTick = nanos
                    if (nanos % 3L == 0L || hud.isDead != engine.isDead) {
                        hud = engine.snapshot()
                    }
                }
                lastNanos = nanos
            }
            if (profile.quality.targetFrameMs > 20L) {
                delay(16L)
            }
        }
    }

    LaunchedEffect(engine) {
        while (true) {
            delay(18_000L)
            if (engine.consumeDirtyFlag()) {
                onSaveWorld(engine.toSaveWorld(), engine.level.toLong(), engine.xp.toLong(), true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Live Vector World Canvas with direct tap/drag world interaction
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(engine, frameTick == 0L) {
                    detectTapGestures { offset ->
                        val cam = computeCamera(engine, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                        val worldPos = screenToWorld(offset, canvasSize.width.toFloat(), canvasSize.height.toFloat(), cam)
                        engine.setWorldTapTarget(worldPos.x, worldPos.y, isContinuousHold = false)
                        hud = engine.snapshot()
                    }
                }
                .pointerInput(engine) {
                    detectDragGestures { change, _ ->
                        val cam = computeCamera(engine, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                        val worldPos = screenToWorld(change.position, canvasSize.width.toFloat(), canvasSize.height.toFloat(), cam)
                        engine.setWorldTapTarget(worldPos.x, worldPos.y, isContinuousHold = true)
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            val cam = computeCamera(engine, size.width, size.height)
            renderGameWorld(engine, cam)
        }

        // Top Glassmorphic HUD (balanced 2-row layout — fits 320dp+ phones cleanly)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status Bars with crisp Material icons
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianVoid.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        HudStatRow(Icons.Rounded.Favorite, hud.health / hud.maxHealth, BloodCrimson, "${hud.health.toInt()}")
                        HudStatRow(Icons.Rounded.Restaurant, hud.hunger / 100f, EmberOrange, "${hud.hunger.toInt()}")
                        HudStatRow(Icons.Rounded.Bolt, hud.energy / 100f, BioTeal, "${hud.energy.toInt()}")
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Perspective Switcher & Pause (always reachable on top-right)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BioTeal.copy(alpha = 0.22f),
                        border = BorderStroke(1.2.dp, BioTeal.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                val next = engine.perspective.next()
                                engine.switchPerspective(next)
                                onPerspectiveChanged(next)
                                hud = engine.snapshot()
                            }
                            .testTag("switch_perspective_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Switch camera view", tint = BioTeal, modifier = Modifier.size(18.dp))
                            Text(hud.perspective.shortEn, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    HudIconAction(Icons.Rounded.Pause, "Pause", Color.White, "pause_game_button") { showPause = true }
                }
            }

            // Second row: Day/Biome/Stats badge + Map/Craft/Bag quick icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hud.isBloodMoon) BloodCrimson.copy(alpha = 0.88f) else ObsidianVoid.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (hud.isBloodMoon) AmberGold.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.1f))
                    ) {
                        Text(
                            text = "Day ${hud.dayCount} • ${if (hud.isBloodMoon) "BLOOD MOON" else if (hud.isNight) "Night" else "Day"} • ${hud.biome.titleEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianVoid.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Text(
                            text = "${hud.kills} K • ${hud.exploredPercent}% • ${hud.fpsEstimate} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioTeal,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudIconAction(Icons.Rounded.Explore, "Open map", BioTeal, "open_map_button") { showMap = true }
                    HudIconAction(Icons.Rounded.Build, "Open crafting", AmberGold, "open_craft_button") { showCrafting = true }
                    HudIconAction(Icons.Rounded.Inventory2, "Open backpack", Color.White, "open_bag_button") { showBackpack = true }
                }
            }

            // Active Boss HP Bar
            if (hud.activeBossHpRatio != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.88f),
                    border = BorderStroke(1.5.dp, BloodCrimson),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hud.activeBossName ?: "BOSS", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { hud.activeBossHpRatio ?: 0f },
                            color = BloodCrimson,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Event Toast Banner
            AnimatedVisibility(visible = hud.statusBanner != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.86f),
                    border = BorderStroke(1.2.dp, EmberOrange),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = hud.statusBanner ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Dual-Stick Analog Controls + Vector-Icon Hotbar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // LEFT THUMB: Smooth 360° Virtual Analog Movement Joystick
                AnalogJoystick(
                    sizeDp = 120.dp,
                    accentColor = BioTeal,
                    label = if (hud.perspective == CameraPerspective.TOP_DOWN) "MOVE" else "RUN / UP",
                    testTag = "movement_joystick",
                    onVectorChanged = { x, y, active ->
                        engine.input.moveAxisX = if (active) x else 0f
                        engine.input.moveAxisY = if (active) y else 0f
                    }
                )

                // RIGHT THUMB: Mode pill + Jump + Twin-Stick Aim/Fire Joystick
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Action Mode pill (AUTO / FIGHT / DIG / BUILD)
                    val modeIcon = when (hud.actionMode) {
                        ActionMode.AUTO -> Icons.Rounded.AutoFixHigh
                        ActionMode.COMBAT -> Icons.Rounded.GpsFixed
                        ActionMode.DIG -> Icons.Rounded.Construction
                        ActionMode.BUILD -> Icons.Rounded.Build
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.80f),
                        border = BorderStroke(1.2.dp, AmberGold.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                val modes = ActionMode.entries
                                engine.actionMode = modes[(engine.actionMode.ordinal + 1) % modes.size]
                                hud = engine.snapshot()
                            }
                            .testTag("action_mode_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(modeIcon, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                            Text(hud.actionMode.titleEn, color = AmberGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hud.perspective != CameraPerspective.TOP_DOWN) {
                            Surface(
                                shape = CircleShape,
                                color = BioTeal.copy(alpha = 0.24f),
                                border = BorderStroke(2.dp, BioTeal.copy(alpha = 0.85f)),
                                modifier = Modifier
                                    .size(58.dp)
                                    .pointerInput(engine) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            engine.input.jumpPressed = true
                                            do {
                                                val event = awaitPointerEvent()
                                            } while (event.changes.any { it.pressed })
                                        }
                                    }
                                    .testTag("jump_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Jump", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                        }

                        // Twin-Stick Aim & Action Joystick (tap = smart attack, drag = directional fire/mine)
                        AnalogJoystick(
                            sizeDp = 104.dp,
                            accentColor = EmberOrange,
                            centerIcon = Icons.Rounded.GpsFixed,
                            label = "AIM",
                            testTag = "primary_action_button",
                            onVectorChanged = { x, y, active ->
                                if (active) {
                                    val mag = hypot(x, y)
                                    engine.input.primaryActionHeld = true
                                    if (mag > 0.16f) {
                                        engine.input.isManualAiming = true
                                        engine.input.aimAxisX = x
                                        engine.input.aimAxisY = y
                                    } else {
                                        engine.input.isManualAiming = false
                                    }
                                    engine.triggerPrimaryAction(0.05f)
                                } else {
                                    engine.input.primaryActionHeld = false
                                    engine.input.isManualAiming = false
                                    engine.input.aimAxisX = 0f
                                    engine.input.aimAxisY = 0f
                                }
                            }
                        )
                    }
                }
            }

            // 8-Slot Hotbar with crisp custom vector item icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                hud.hotbar.forEachIndexed { idx, (item, qty) ->
                    val selected = idx == hud.equippedSlot
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) EmberOrange.copy(alpha = 0.28f) else ObsidianVoid.copy(alpha = 0.80f),
                        border = BorderStroke(
                            width = if (selected) 2.2.dp else 1.dp,
                            color = if (selected) EmberOrange else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clickable {
                                engine.selectHotbarSlot(idx)
                                hud = engine.snapshot()
                            }
                            .testTag("hotbar_slot_$idx")
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            ItemIconCanvas(
                                item = item,
                                modifier = Modifier
                                    .size(30.dp)
                                    .align(Alignment.TopCenter)
                            )
                            Text(
                                text = item.titleEn.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                            if (qty > 0 && item.category != ItemCategory.TOOL && item.category != ItemCategory.MELEE) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = ObsidianVoid.copy(alpha = 0.9f),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = "$qty",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                        color = ToxicLime,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMap) {
        WorldMapDialog(engine = engine, onDismiss = { showMap = false })
    }
    if (showCrafting) {
        CraftingDialog(
            inventory = hud.inventory,
            onCraft = {
                engine.craft(it)
                hud = engine.snapshot()
            },
            onDismiss = { showCrafting = false }
        )
    }
    if (showBackpack) {
        BackpackDialog(
            inventory = hud.inventory,
            onEquipItem = {
                engine.assignItemToSelectedSlot(it)
                hud = engine.snapshot()
            },
            onUseItem = {
                engine.consumeItem(it)
                hud = engine.snapshot()
            },
            onDismiss = { showBackpack = false }
        )
    }
    if (showPause || hud.isDead) {
        PauseOrDeathDialog(
            isDead = hud.isDead,
            dayCount = hud.dayCount,
            kills = hud.kills,
            score = hud.score,
            onResume = { showPause = false },
            onRespawn = {
                engine.respawn()
                hud = engine.snapshot()
            },
            onSaveAndExit = {
                onSaveWorld(engine.toSaveWorld(), engine.level.toLong(), engine.xp.toLong(), false)
                onExitToHub()
            }
        )
    }
}

@Composable
private fun HudStatRow(icon: ImageVector, progress: Float, color: Color, valueText: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, modifier = Modifier.width(26.dp))
    }
}

@Composable
private fun HudIconAction(icon: ImageVector, contentDescription: String, tint: Color, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Surface(
            shape = CircleShape,
            color = ObsidianVoid.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.padding(8.dp).size(20.dp))
        }
    }
}

@Composable
private fun AnalogJoystick(
    sizeDp: Dp,
    accentColor: Color,
    label: String,
    testTag: String,
    centerIcon: ImageVector? = null,
    onVectorChanged: (x: Float, y: Float, active: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (sizeDp * 0.34f).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isActive by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            accentColor.copy(alpha = if (isActive) 0.24f else 0.10f),
                            ObsidianVoid.copy(alpha = 0.56f)
                        )
                    )
                )
                .border(
                    width = if (isActive) 2.2.dp else 1.4.dp,
                    color = accentColor.copy(alpha = if (isActive) 0.9f else 0.45f),
                    shape = CircleShape
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        isActive = true
                        fun push(pos: Offset) {
                            val raw = pos - center
                            val dist = hypot(raw.x, raw.y)
                            val clamped = if (dist > radiusPx) raw * (radiusPx / dist) else raw
                            knobOffset = clamped
                            onVectorChanged(clamped.x / radiusPx, clamped.y / radiusPx, true)
                        }
                        push(down.position)
                        do {
                            val event = awaitPointerEvent()
                            val activePointer = event.changes.firstOrNull { it.id == down.id }
                            if (activePointer != null && activePointer.pressed) {
                                push(activePointer.position)
                                activePointer.consume()
                            } else {
                                break
                            }
                        } while (true)
                        knobOffset = Offset.Zero
                        isActive = false
                        onVectorChanged(0f, 0f, false)
                    }
                }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            // Inner crosshair ticks
            Box(Modifier.size(sizeDp * 0.46f).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape))
            // Movable thumb puck
            Box(
                modifier = Modifier
                    .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                    .size(sizeDp * 0.42f)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accentColor.copy(alpha = if (isActive) 0.95f else 0.72f),
                                accentColor.copy(alpha = 0.48f)
                            )
                        )
                    )
                    .border(2.dp, Color.White.copy(alpha = if (isActive) 0.95f else 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (centerIcon != null) {
                    Icon(centerIcon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp), color = Color.White.copy(alpha = 0.65f))
    }
}

private fun triggerHaptic(context: Context, strong: Boolean) {
    try {
        val ms = if (strong) 45L else 18L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v?.vibrate(ms)
            }
        }
    } catch (_: Exception) {
    }
}
