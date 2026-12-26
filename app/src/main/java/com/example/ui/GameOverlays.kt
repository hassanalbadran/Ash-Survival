package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.game.Biome
import com.example.game.CraftingRecipe
import com.example.game.GameCatalog
import com.example.game.GameEngine
import com.example.game.ItemCategory
import com.example.game.ItemId
import com.example.game.ItemIconCanvas
import com.example.game.TileType
import com.example.ui.theme.ObsidianVoid

@Composable
fun WorldMapDialog(engine: GameEngine, onDismiss: () -> Unit) {
    val world = engine.world
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text("Exploration Map", style = MaterialTheme.typography.titleLarge)
                            Text("${world.exploredPercent()}% Discovered • ${world.biomeAt(engine.playerX.toInt(), engine.playerY.toInt()).titleEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close map")
                    }
                }

                // Live terrain & fog-of-war canvas map
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianVoid,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                        val cellW = size.width / world.width.toFloat()
                        val cellH = size.height / world.height.toFloat()
                        for (x in 0 until world.width step 2) {
                            val explored = world.exploredSectors.contains(world.sectorForX(x))
                            val sx = x * cellW
                            if (!explored) {
                                drawRect(Color(0xFF0A0E12), Offset(sx, 0f), Size(cellW * 2.2f, size.height))
                                continue
                            }
                            for (y in 0 until world.height step 2) {
                                val tile = world.get(x, y)
                                if (tile != TileType.AIR) {
                                    val c = when (tile) {
                                        TileType.CAMPFIRE, TileType.TURRET -> Color(0xFFFF6B2B)
                                        TileType.SUPPLY_CRATE -> Color(0xFF00D9C0)
                                        TileType.AMBER_ORE -> Color(0xFFFFB703)
                                        else -> Color(tile.primaryHex)
                                    }
                                    drawRect(c, Offset(sx, y * cellH), Size(cellW * 2.2f, cellH * 2.2f))
                                }
                            }
                        }
                        // Campfire pin
                        val spawnX = (world.width / 2f) * cellW
                        val spawnY = world.surfaceHeights[world.width / 2] * cellH
                        drawCircle(Color(0xFFFF6B2B), 6f, Offset(spawnX, spawnY))
                        // Zombies radar dots inside explored zones
                        for (z in engine.zombies) {
                            if (world.exploredSectors.contains(world.sectorForX(z.x.toInt()))) {
                                drawCircle(Color(0xFFE63946), 4.5f, Offset(z.x * cellW, z.y * cellH))
                            }
                        }
                        // Heroine beacon
                        val px = engine.playerX * cellW
                        val py = engine.playerY * cellH
                        drawCircle(Color(0xFF00D9C0).copy(alpha = 0.4f), 11f, Offset(px, py))
                        drawCircle(Color.White, 5.5f, Offset(px, py))
                    }
                }

                // Map & Biome legend
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                        Text("You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF6B2B)))
                        Text("Camp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF00D9C0)))
                        Text("Crates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE63946)))
                        Text("Infected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Biome.entries.forEach { b ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(b.colorHex)))
                            Text(b.titleEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CraftingDialog(
    inventory: Map<ItemId, Int>,
    onCraft: (CraftingRecipe) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }
    val filtered = GameCatalog.recipes.filter {
        selectedCategory == null || it.output.category == selectedCategory
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Crafting Bench", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
                    listOf(ItemCategory.MELEE, ItemCategory.RANGED, ItemCategory.TOOL, ItemCategory.BUILD, ItemCategory.HEAL).forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.titleEn) })
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { recipe ->
                        val affordable = recipe.ingredients.all { (inventory[it.item] ?: 0) >= it.count }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (affordable) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(recipe.output.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ItemIconCanvas(recipe.output, modifier = Modifier.size(34.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${recipe.output.titleEn} x${recipe.outputCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = recipe.ingredients.joinToString(" • ") { "${it.item.titleEn} ${inventory[it.item] ?: 0}/${it.count}" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onCraft(recipe) },
                                    enabled = affordable,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("craft_${recipe.id}")
                                ) {
                                    Text("Craft")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackpackDialog(
    inventory: Map<ItemId, Int>,
    onEquipItem: (ItemId) -> Unit,
    onUseItem: (ItemId) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = inventory.entries.filter { it.value > 0 }.toList()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Backpack (${entries.size})", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.key.name }) { (item, qty) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(item.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ItemIconCanvas(item, modifier = Modifier.size(32.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.titleEn} (x$qty)", style = MaterialTheme.typography.titleMedium)
                                    Text(item.descEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (item.category == ItemCategory.HEAL) {
                                    Button(onClick = { onUseItem(item) }, shape = RoundedCornerShape(10.dp)) {
                                        Text("Use")
                                    }
                                } else if (item.category != ItemCategory.RESOURCE) {
                                    OutlinedButton(onClick = { onEquipItem(item); onDismiss() }, shape = RoundedCornerShape(10.dp)) {
                                        Text("Equip")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PauseOrDeathDialog(
    isDead: Boolean,
    dayCount: Int,
    kills: Int,
    score: Int,
    onResume: () -> Unit,
    onRespawn: () -> Unit,
    onSaveAndExit: () -> Unit
) {
    Dialog(onDismissRequest = { if (!isDead) onResume() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, if (isDead) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isDead) "YOU FELL" else "PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isDead) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text("Day $dayCount", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleMedium)
                    Text("$kills Kills", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                    Text("$score Pts", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(4.dp))
                if (isDead) {
                    Button(
                        onClick = onRespawn,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("respawn_button")
                    ) {
                        Text("Respawn at Camp")
                    }
                } else {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_button")
                    ) {
                        Text("Resume Game")
                    }
                }
                OutlinedButton(
                    onClick = onSaveAndExit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_exit_button")
                ) {
                    Text("Save & Exit to Base")
                }
            }
        }
    }
}
