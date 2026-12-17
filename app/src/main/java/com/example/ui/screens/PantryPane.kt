package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GroceryCategory
import com.example.model.GroceryUnits
import com.example.model.ReusableItem
import com.example.ui.ShoppingUiState
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.PantryItemEditorDialog
import com.example.ui.components.accentColor
import com.example.ui.components.icon

@Composable
fun PantryPane(
    uiState: ShoppingUiState,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (GroceryCategory?) -> Unit,
    onReuseItem: (ReusableItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSavePantryItem: (String?, String, Double, String, GroceryCategory, String, Boolean) -> Unit,
    onDeletePantryItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingPantryItem by remember { mutableStateOf<ReusableItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val allCatalog = remember(uiState.document.catalog) {
        uiState.document.catalog.filter { !it.deleted }
    }
    val categoryCounts = remember(allCatalog) {
        allCatalog.groupingBy { it.categoryEnum }.eachCount()
    }
    val filteredItems = uiState.filteredPantryItems

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_pantry),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.pantry_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("new_pantry_item_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_new))
            }
        }

        OutlinedTextField(
            value = uiState.pantrySearchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(stringResource(R.string.hint_search_pantry)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("pantry_search_input"),
        )

        if (categoryCounts.isNotEmpty() || uiState.pantryCategoryFilter != null) {
            CategoryFilterRow(
                selectedCategory = uiState.pantryCategoryFilter,
                categoryCounts = categoryCounts,
                onSelectCategory = onCategoryFilterChange,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("pantry_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (filteredItems.isEmpty()) {
                item(key = "pantry_empty") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = stringResource(R.string.empty_pantry_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_pantry_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { staple ->
                    val onList = staple.name.lowercase() in uiState.activeItemNamesLower
                    ReusableItemCard(
                        item = staple,
                        isAlreadyOnList = onList,
                        onAddToList = { onReuseItem(staple) },
                        onToggleFavorite = { onToggleFavorite(staple.id) },
                        onEdit = { editingPantryItem = staple },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        PantryItemEditorDialog(
            initialItem = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, qty, unit, cat, note, fav ->
                onSavePantryItem(null, name, qty, unit, cat, note, fav)
                showCreateDialog = false
            },
        )
    }

    editingPantryItem?.let { item ->
        PantryItemEditorDialog(
            initialItem = item,
            onDismiss = { editingPantryItem = null },
            onSave = { name, qty, unit, cat, note, fav ->
                onSavePantryItem(item.id, name, qty, unit, cat, note, fav)
                editingPantryItem = null
            },
            onDelete = {
                onDeletePantryItem(item.id)
                editingPantryItem = null
            },
        )
    }
}

@Composable
private fun ReusableItemCard(
    item: ReusableItem,
    isAlreadyOnList: Boolean,
    onAddToList: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
) {
    val accent = item.categoryEnum.accentColor()
    val categoryName = stringResource(item.categoryEnum.labelRes)
    val usedCountText = stringResource(R.string.pantry_used_count, item.useCount)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pantry_item_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("pantry_fav_${item.id}"),
            ) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (item.isFavorite) {
                        stringResource(R.string.cd_unfavorite_item, item.name)
                    } else {
                        stringResource(R.string.cd_favorite_item, item.name)
                    },
                    tint = if (item.isFavorite) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = item.categoryEnum.icon(),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val qtyLabel = GroceryUnits.formatQuantity(item.defaultQuantity, item.defaultUnit)
                val usedLabel = if (item.useCount > 0) " • $usedCountText" else ""
                Text(
                    text = "$qtyLabel • $categoryName$usedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.cd_edit_item, item.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            Button(
                onClick = onAddToList,
                shape = RoundedCornerShape(12.dp),
                colors = if (isAlreadyOnList) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .testTag("pantry_reuse_button_${item.id}"),
            ) {
                Icon(
                    imageVector = if (isAlreadyOnList) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isAlreadyOnList) "+1" else stringResource(R.string.action_add),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
