package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.HairStyle
import com.example.data.OutfitStyle
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.example.game.ItemId
import com.example.game.PlayerVisualState
import com.example.game.drawHeroineSide
import com.example.game.drawHeroineTopDown
import com.example.game.parseHexColor
import com.example.ui.theme.ObsidianVoid

@Composable
fun CharacterScreen(
    profile: UserProfile,
    isSaving: Boolean,
    onSave: (String, OutfitStyle, HairStyle, String, String) -> Unit
) {
    var name by remember(profile.userId) { mutableStateOf(profile.displayName) }
    var selectedOutfit by remember(profile.userId) { mutableStateOf(profile.outfit) }
    var selectedHairStyle by remember(profile.userId) { mutableStateOf(profile.hairStyle) }
    var selectedHairColor by remember(profile.userId) { mutableStateOf(profile.selectedHairColor) }
    var selectedSkinTone by remember(profile.userId) { mutableStateOf(profile.selectedSkinTone) }
    var previewTopDown by remember { mutableStateOf(false) }
    var previewWeapon by remember { mutableStateOf(ItemId.KATANA) }

    val transition = rememberInfiniteTransition(label = "heroine_preview")
    val idlePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "idle"
    )

    val visual = PlayerVisualState(
        outfit = selectedOutfit,
        hairStyle = selectedHairStyle,
        hairColorHex = selectedHairColor,
        skinToneHex = selectedSkinTone
    )
    val portraitPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_heroine_portrait_1798266096722) else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Heroine Customizer", style = MaterialTheme.typography.headlineMedium)
                    Text("Build your survivor look & tactical perks", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AsyncImage(
                    model = R.drawable.img_heroine_portrait_1798266096722,
                    contentDescription = stringResource(R.string.heroine_portrait_desc),
                    placeholder = portraitPreview,
                    error = portraitPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }

        // Live animated preview stage
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(selectedOutfit.accentHex).copy(alpha = 0.24f),
                                    Color(0xFF141C24),
                                    ObsidianVoid
                                )
                            )
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (previewTopDown) {
                            drawHeroineTopDown(
                                centerX = size.width * 0.5f,
                                centerY = size.height * 0.54f,
                                tilePx = size.height * 0.26f,
                                facingAngleRad = idlePhase * 0.4f,
                                visual = visual,
                                walkPhase = idlePhase * 2f,
                                isMoving = true,
                                equippedItem = previewWeapon,
                                muzzleFlash = false,
                                hitFlash = false
                            )
                        } else {
                            drawHeroineSide(
                                footCenterX = size.width * 0.5f,
                                footY = size.height * 0.88f,
                                unitHeight = size.height * 0.72f,
                                facingRight = true,
                                visual = visual,
                                walkPhase = idlePhase,
                                idlePhase = idlePhase,
                                isMoving = false,
                                equippedItem = previewWeapon,
                                swingProgress = 0f,
                                muzzleFlash = false,
                                hitFlash = false
                            )
                        }
                    }

                    // Preview mode toggle chips
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianVoid.copy(alpha = 0.72f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { previewTopDown = !previewTopDown }
                                .testTag("toggle_preview_angle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Text(if (previewTopDown) "Top-Down" else "Side View", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(ItemId.KATANA, ItemId.EMBER_BLADE, ItemId.SHOTGUN, ItemId.CROSSBOW).forEach { weapon ->
                            FilterChip(
                                selected = previewWeapon == weapon,
                                onClick = { previewWeapon = weapon },
                                label = { Text(weapon.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Display name
        item {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 40) name = it },
                label = { Text("Survivor Callsign") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heroine_name_input")
            )
        }

        // Outfits
        item {
            Text("Tactical Outfits", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutfitStyle.entries.forEach { outfit ->
                    val unlocked = profile.totalKills >= outfit.unlockKills && profile.bestDaySurvived >= outfit.unlockDay
                    val selected = selectedOutfit == outfit
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color(outfit.accentHex) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = unlocked) { selectedOutfit = outfit }
                            .testTag("outfit_card_${outfit.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(listOf(Color(outfit.jacketHex), Color(outfit.topHex), Color(outfit.accentHex)))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!unlocked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(20.dp))
                                } else if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(outfit.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (unlocked) outfit.perkEn else "Unlock: ${outfit.unlockKills} kills & Day ${outfit.unlockDay}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hair style
        item {
            Text("Hairstyle", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HairStyle.entries.forEach { style ->
                    FilterChip(
                        selected = selectedHairStyle == style,
                        onClick = { selectedHairStyle = style },
                        label = { Text(style.titleEn) },
                        modifier = Modifier.testTag("hairstyle_${style.name}")
                    )
                }
            }
        }

        // Hair color
        item {
            Text("Hair Color", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameCatalog.hairColors.forEach { (hex, label) ->
                    val isSel = selectedHairColor.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(if (isSel) 3.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { selectedHairColor = hex }
                            .testTag("hair_color_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) Icon(Icons.Rounded.Check, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Skin tone
        item {
            Text("Skin Tone", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameCatalog.skinTones.forEach { (hex, label) ->
                    val isSel = selectedSkinTone.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(if (isSel) 3.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { selectedSkinTone = hex }
                            .testTag("skin_tone_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) Icon(Icons.Rounded.Check, contentDescription = label, tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    onSave(name.ifBlank { "Lyra" }, selectedOutfit, selectedHairStyle, selectedHairColor, selectedSkinTone)
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_heroine_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save), style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
