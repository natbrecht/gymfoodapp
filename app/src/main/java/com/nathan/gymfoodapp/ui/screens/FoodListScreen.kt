package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.FoodItem
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import java.util.UUID

@Composable
fun FoodListScreen(
    savedFoods: List<FoodItem>,
    onSelectFood: (FoodItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddFoodItem: (FoodItem) -> Unit,
    onDeleteFoodItem: (String) -> Unit,
    onNavigateBack: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var isDeleteModeActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterOnlyFavorites by remember { mutableStateOf(false) }

    val filteredFoods = remember(savedFoods, searchQuery, filterOnlyFavorites) {
        val q = searchQuery.trim()
        savedFoods.filter { food ->
            (q.isEmpty() || food.name.contains(q, ignoreCase = true)) &&
                (!filterOnlyFavorites || food.isFavorite)
        }
    }

    ObsidianBackdrop(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = "Saved Foods",
                subtitle = "Tap to autofill · star to pin as quick pick",
                onBackClick = onNavigateBack,
                haptics = haptics,
                trailingAction = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ObsidianIconCircle(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Mode",
                            dangerActive = isDeleteModeActive,
                            onClick = { isDeleteModeActive = !isDeleteModeActive },
                            haptics = haptics
                        )
                        ObsidianIconCircle(
                            icon = Icons.Rounded.Add,
                            contentDescription = "New Food",
                            active = true,
                            onClick = { showAddDialog = true },
                            haptics = haptics
                        )
                    }
                }
            )

            ObsidianDeleteModeBanner(
                visible = isDeleteModeActive,
                message = "Delete mode active — tap red icons to remove saved foods",
                onDone = { isDeleteModeActive = false }
            )

            if (savedFoods.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text("Search saved foods...", fontFamily = OutfitFontFamily, color = InkMuted, fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = GoldLuminous,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = InkSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = goldTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )

                    val favChipShape = RoundedCornerShape(14.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .clip(favChipShape)
                            .background(if (filterOnlyFavorites) GoldAuraBright else ObsidianSurface)
                            .border(
                                if (filterOnlyFavorites) BorderStroke(1.1.dp, GoldChampagneRimBrush) else BorderStroke(0.85.dp, ObsidianHairline),
                                favChipShape
                            )
                            .clickable {
                                filterOnlyFavorites = !filterOnlyFavorites
                                haptics?.subtleClick()
                            }
                            .padding(horizontal = 13.dp)
                    ) {
                        Icon(
                            imageVector = if (filterOnlyFavorites) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorites Only",
                            tint = if (filterOnlyFavorites) GoldLuminous else InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Fav",
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (filterOnlyFavorites) FontWeight.Bold else FontWeight.Medium,
                            color = if (filterOnlyFavorites) InkGold else InkSecondary
                        )
                    }
                }
            }

            if (savedFoods.isEmpty() || filteredFoods.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ObsidianEmptyCard(
                        icon = Icons.Rounded.Bookmarks,
                        title = if (savedFoods.isEmpty()) "No Saved Foods Yet" else "No Matches Found",
                        subtitle = if (savedFoods.isEmpty()) {
                            "Save your go-to meals here for 1-tap macro logging."
                        } else {
                            "Try clearing your search or turning off the Favorites filter."
                        },
                        actionLabel = if (savedFoods.isEmpty()) "ADD FIRST FOOD" else null,
                        onAction = if (savedFoods.isEmpty()) ({ showAddDialog = true }) else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
                ) {
                    items(
                        items = filteredFoods,
                        key = { it.id },
                        contentType = { "food_tile" }
                    ) { food ->
                        DeletableItem(
                            onDelete = { onDeleteFoodItem(food.id) },
                            showDeleteButton = isDeleteModeActive,
                            haptics = haptics
                        ) {
                            FoodTileCard(
                                food = food,
                                onClick = {
                                    haptics?.standardClick()
                                    onSelectFood(food)
                                },
                                onToggleFavorite = {
                                    haptics?.standardClick()
                                    onToggleFavorite(food.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var foodName by remember { mutableStateOf("") }
        var calText by remember { mutableStateOf("") }
        var pText by remember { mutableStateOf("") }

        ObsidianDialogShell(onDismiss = { showAddDialog = false }) {
            ObsidianEyebrow(text = "Quick Foods Library", icon = Icons.Rounded.Add)
            Text(
                text = "Add Saved Food",
                fontFamily = OutfitFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )

            OutlinedTextField(
                value = foodName,
                onValueChange = { foodName = it },
                label = { Text("Food Name", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            MathNutrientField(
                value = calText,
                onValueChange = { calText = it },
                label = "Calories (kcal)",
                unit = "kcal",
                haptics = haptics
            )

            MathNutrientField(
                value = pText,
                onValueChange = { pText = it },
                label = "Protein (g)",
                unit = "g",
                haptics = haptics
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "CANCEL",
                    onClick = { showAddDialog = false },
                    isPrimary = false,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
                GoldPrimaryButton(
                    text = "SAVE",
                    enabled = foodName.isNotBlank(),
                    height = 46.dp,
                    onClick = {
                        val cal = evalMacroInt(calText) ?: 0
                        val p = evalMacroInt(pText)?.takeIf { it > 0 }
                        if (foodName.isNotBlank()) {
                            onAddFoodItem(
                                FoodItem(
                                    id = UUID.randomUUID().toString(),
                                    name = foodName.trim(),
                                    calories = cal,
                                    protein = p
                                )
                            )
                            showAddDialog = false
                            haptics?.successBuzz()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun FoodTileCard(
    food: FoodItem,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    ObsidianSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        featured = food.isFavorite,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = food.name,
                    fontFamily = OutfitFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ObsidianPillBadge(
                        text = "${food.calories} kcal",
                        contentColor = InkPrimary
                    )
                    if (food.protein != null && food.protein > 0) {
                        ObsidianPillBadge(
                            text = "${food.protein}g protein",
                            containerColor = GoldAura,
                            borderColor = GoldLuminous.copy(alpha = 0.45f),
                            contentColor = InkGold
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (food.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (food.isFavorite) "Favorite" else "Not Favorite",
                    tint = if (food.isFavorite) GoldLuminous else InkMuted,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}
