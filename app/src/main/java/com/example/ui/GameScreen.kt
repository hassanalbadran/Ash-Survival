package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Pause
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraPerspective
import com.example.data.GameWorld
import com.example.data.LocalGamePrefs
import com.example.data.UserProfile
import com.example.game.ActionMode
import com.example.game.GameEngine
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

    // Haptics callback
    DisposableEffect(localPrefs.vibration) {
        engine.onFeedbackEvent = { ev ->
            if (localPrefs.vibration) {
                triggerHaptic(context, ev == GameEngine.FeedbackEvent.PLAYER_HURT || ev == GameEngine.FeedbackEvent.BOSS_ALERT)
            }
        }
        onDispose { engine.onFeedbackEvent = null }
    }

    // Intercept system back button to pause/save gracefully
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

    // Fixed-step frame loop scaled to device quality preset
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

    // Periodic cloud auto-save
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
        // Live World Canvas with tap & drag mining/building/shooting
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

        // Top HUD Overlay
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
                verticalAlignment = Alignment.Top
            ) {
                // Status Bars
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.width(168.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HudMiniBar("HP", hud.health / hud.maxHealth, BloodCrimson, "${hud.health.toInt()}")
                        HudMiniBar("FD", hud.hunger / 100f, EmberOrange, "${hud.hunger.toInt()}")
                        HudMiniBar("EN", hud.energy / 100f, BioTeal, "${hud.energy.toInt()}")
                    }
                }

                // Center/Right info & quick icon actions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Perspective Switcher button!
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BioTeal.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, BioTeal),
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

                    IconButton(onClick = { showMap = true }, modifier = Modifier.testTag("open_map_button")) {
                        Surface(shape = CircleShape, color = ObsidianVoid.copy(alpha = 0.72f)) {
                            Icon(Icons.Rounded.Explore, contentDescription = "Open map", tint = BioTeal, modifier = Modifier.padding(8.dp).size(20.dp))
                        }
                    }
                    IconButton(onClick = { showCrafting = true }, modifier = Modifier.testTag("open_craft_button")) {
                        Surface(shape = CircleShape, color = ObsidianVoid.copy(alpha = 0.72f)) {
                            Icon(Icons.Rounded.Build, contentDescription = "Open crafting", tint = AmberGold, modifier = Modifier.padding(8.dp).size(20.dp))
                        }
                    }
                    IconButton(onClick = { showBackpack = true }, modifier = Modifier.testTag("open_bag_button")) {
                        Surface(shape = CircleShape, color = ObsidianVoid.copy(alpha = 0.72f)) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = "Open backpack", tint = Color.White, modifier = Modifier.padding(8.dp).size(20.dp))
                        }
                    }
                    IconButton(onClick = { showPause = true }, modifier = Modifier.testTag("pause_game_button")) {
                        Surface(shape = CircleShape, color = ObsidianVoid.copy(alpha = 0.72f)) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.padding(8.dp).size(20.dp))
                        }
                    }
                }
            }

            // Day / Biome / Kills pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hud.isBloodMoon) BloodCrimson.copy(alpha = 0.85f) else ObsidianVoid.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Day ${hud.dayCount} • ${if (hud.isBloodMoon) "BLOOD MOON" else if (hud.isNight) "Night" else "Day"} • ${hud.biome.titleEn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = ObsidianVoid.copy(alpha = 0.65f)) {
                    Text(
                        text = "${hud.kills} K • ${hud.exploredPercent}% • ${hud.fpsEstimate} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = BioTeal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Boss bar if active
            if (hud.activeBossHpRatio != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, BloodCrimson),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hud.activeBossName ?: "BOSS", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { hud.activeBossHpRatio ?: 0f },
                            color = BloodCrimson,
                            trackColor = Color.DarkGray,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Status Banner
            AnimatedVisibility(visible = hud.statusBanner != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, EmberOrange),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = hud.statusBanner ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Controls + Hotbar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left Movement Controls (4-way D-Pad in Top-Down, L/R in Side/Zoom)
                if (hud.perspective == CameraPerspective.TOP_DOWN) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldPadButton(Icons.Rounded.ArrowUpward, "Move up",
                            onDown = { engine.input.moveUp = true }, onUp = { engine.input.moveUp = false })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HoldPadButton(Icons.Rounded.ArrowBack, "Move left",
                                onDown = { engine.input.moveLeft = true }, onUp = { engine.input.moveLeft = false })
                            HoldPadButton(Icons.Rounded.ArrowDownward, "Move down",
                                onDown = { engine.input.moveDown = true }, onUp = { engine.input.moveDown = false })
                            HoldPadButton(Icons.Rounded.ArrowForward, "Move right",
                                onDown = { engine.input.moveRight = true }, onUp = { engine.input.moveRight = false })
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldPadButton(Icons.Rounded.ArrowBack, "Move left",
                            onDown = { engine.input.moveLeft = true }, onUp = { engine.input.moveLeft = false })
                        HoldPadButton(Icons.Rounded.ArrowForward, "Move right",
                            onDown = { engine.input.moveRight = true }, onUp = { engine.input.moveRight = false })
                    }
                }

                // Right Action Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Action Mode toggle pill (Smart / Fight / Mine / Build)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                val modes = ActionMode.entries
                                engine.actionMode = modes[(engine.actionMode.ordinal + 1) % modes.size]
                                hud = engine.snapshot()
                            }
                            .testTag("action_mode_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(hud.actionMode.titleEn, color = AmberGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (hud.perspective != CameraPerspective.TOP_DOWN) {
                        HoldPadButton(Icons.Rounded.ArrowUpward, "Jump", tint = BioTeal,
                            onDown = { engine.input.jumpPressed = true }, onUp = {})
                    }

                    // Primary Action (Attack / Mine / Shoot / Place)
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(EmberOrange.copy(alpha = 0.88f))
                            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .pointerInput(engine) {
                                detectTapGestures(
                                    onPress = {
                                        engine.input.primaryActionHeld = true
                                        engine.triggerPrimaryAction(0.05f)
                                        tryAwaitRelease()
                                        engine.input.primaryActionHeld = false
                                    }
                                )
                            }
                            .testTag("primary_action_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FlashOn, contentDescription = "Action", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }

            // 8-Slot Hotbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                hud.hotbar.forEachIndexed { idx, (item, qty) ->
                    val selected = idx == hud.equippedSlot
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) EmberOrange.copy(alpha = 0.30f) else ObsidianVoid.copy(alpha = 0.78f),
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) EmberOrange else Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable {
                                engine.selectHotbarSlot(idx)
                                hud = engine.snapshot()
                            }
                            .testTag("hotbar_slot_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(item.colorHex))
                            )
                            Text(
                                text = item.titleEn.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (qty > 0 && item.category != com.example.game.ItemCategory.TOOL && item.category != com.example.game.ItemCategory.MELEE) {
                                Text(
                                    text = "$qty",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = ToxicLime
                                )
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
private fun HudMiniBar(label: String, progress: Float, color: Color, valueText: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.width(20.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Text(valueText, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(24.dp))
    }
}

@Composable
private fun HoldPadButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(ObsidianVoid.copy(alpha = 0.65f))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onDown()
                        tryAwaitRelease()
                        onUp()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(26.dp))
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
