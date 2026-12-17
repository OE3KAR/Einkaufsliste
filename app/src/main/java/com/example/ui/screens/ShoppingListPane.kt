package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GroceryCategory
import com.example.model.GroceryUnits
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.sync.SyncStatus
import com.example.ui.ShoppingUiState
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.CollaboratorAvatarStrip
import com.example.ui.components.LiveSyncStatusPill
import com.example.ui.components.RenameListDialog
import com.example.ui.components.ShoppingItemEditorDialog
import com.example.ui.components.accentColor
import com.example.ui.components.icon

@Composable
fun ShoppingListPane(
    uiState: ShoppingUiState,
    onQuickAddQueryChange: (String) -> Unit,
    onQuickAddSubmit: () -> Unit,
    onAddDetailedItem: (String, Double, String, GroceryCategory, String, Boolean) -> Unit,
    onUpdateItem: (String, String, Double, String, GroceryCategory, String, Boolean) -> Unit,
    onDeleteItem: (String) -> Unit,
    onToggleChecked: (String) -> Unit,
    onAdjustQuantity: (String, Double) -> Unit,
    onReuseSuggestion: (ReusableItem) -> Unit,
    onSelectCategoryFilter: (GroceryCategory?) -> Unit,
    onToggleGroupByCategory: () -> Unit,
    onToggleShowChecked: () -> Unit,
    onClearChecked: () -> Unit,
    onReuseAllChecked: () -> Unit,
    onRenameList: (String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSyncSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val activeItems = uiState.activeItems
    val checkedItems = uiState.checkedItems
    val allNonDeleted = remember(uiState.document.items) {
        uiState.document.items.filter { !it.deleted && !it.checked }
    }
    val categoryCounts = remember(allNonDeleted) {
        allNonDeleted.groupingBy { it.categoryEnum }.eachCount()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Editorial Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = uiState.document.listName.ifBlank { stringResource(R.string.default_list_name) },
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = { showRenameDialog = true },
                        modifier = Modifier.testTag("rename_list_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_rename_list),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiveSyncStatusPill(
                        syncStatus = uiState.syncStatus,
                        collaboratorCount = uiState.activeCollaborators.size,
                        onClick = onOpenSyncSettings,
                    )
                    CollaboratorAvatarStrip(collaborators = uiState.activeCollaborators)
                }
            }

            IconButton(
                onClick = onToggleGroupByCategory,
                modifier = Modifier.testTag("toggle_group_category_button"),
            ) {
                Icon(
                    imageVector = if (uiState.groupByCategory) Icons.Rounded.Category else Icons.Rounded.ViewList,
                    contentDescription = if (uiState.groupByCategory) {
                        stringResource(R.string.cd_grouped_view)
                    } else {
                        stringResource(R.string.cd_flat_view)
                    },
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            IconButton(
                onClick = onSyncNow,
                modifier = Modifier.testTag("sync_now_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = stringResource(R.string.action_sync_now),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Sync error banner if needed
        if (uiState.syncStatus is SyncStatus.Error) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable(onClick = onOpenSyncSettings),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = uiState.syncStatus.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_fix),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // Quick-Add Card with Reusable Autocomplete Chips
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.quickAddQuery,
                        onValueChange = onQuickAddQueryChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.hint_quick_add),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onQuickAddSubmit() },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_input"),
                    )

                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("open_detailed_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_add_detailed),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Button(
                        onClick = {
                            if (uiState.quickAddQuery.isNotBlank()) {
                                onQuickAddSubmit()
                            } else {
                                showAddDialog = true
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("quick_add_submit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Reusable Quick-Pick Suggestions
                val suggestions = uiState.quickSuggestions
                if (suggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(suggestions, key = { it.id }) { staple ->
                            val alreadyOnList = staple.name.lowercase() in uiState.activeItemNamesLower
                            SuggestionChip(
                                onClick = {
                                    onReuseSuggestion(staple)
                                    if (uiState.quickAddQuery.isNotBlank()) {
                                        onQuickAddQueryChange("")
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (alreadyOnList) Icons.Rounded.Check else staple.categoryEnum.icon(),
                                        contentDescription = null,
                                        tint = if (alreadyOnList) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            staple.categoryEnum.accentColor()
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${staple.name} • ${
                                            GroceryUnits.formatQuantity(staple.defaultQuantity, staple.defaultUnit)
                                        }",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (alreadyOnList) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                ),
                                modifier = Modifier.testTag("quick_reuse_chip_${staple.id}"),
                            )
                        }
                    }
                }
            }
        }

        // Category filter chips
        if (categoryCounts.isNotEmpty() || uiState.selectedCategoryFilter != null) {
            CategoryFilterRow(
                selectedCategory = uiState.selectedCategoryFilter,
                categoryCounts = categoryCounts,
                onSelectCategory = onSelectCategoryFilter,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }

        // Main Shopping List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("shopping_list_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activeItems.isEmpty() && checkedItems.isEmpty()) {
                item(key = "empty_state") {
                    EmptyShoppingState(onAddClick = { showAddDialog = true })
                }
            } else {
                if (activeItems.isNotEmpty()) {
                    if (uiState.groupByCategory && uiState.selectedCategoryFilter == null) {
                        val grouped = activeItems.groupBy { it.categoryEnum }
                        GroceryCategory.entries.forEach { category ->
                            val groupItems = grouped[category].orEmpty()
                            if (groupItems.isNotEmpty()) {
                                item(key = "header_${category.name}") {
                                    CategoryGroupHeader(
                                        category = category,
                                        count = groupItems.size,
                                    )
                                }
                                items(groupItems, key = { it.id }) { item ->
                                    ShoppingItemRow(
                                        item = item,
                                        showCategoryBadge = false,
                                        onToggleChecked = { onToggleChecked(item.id) },
                                        onAdjustQuantity = { delta -> onAdjustQuantity(item.id, delta) },
                                        onClick = { editingItem = item },
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "to_buy_header") {
                            Text(
                                text = "${stringResource(R.string.section_to_buy)} (${activeItems.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                            )
                        }
                        items(activeItems, key = { it.id }) { item ->
                            ShoppingItemRow(
                                item = item,
                                showCategoryBadge = true,
                                onToggleChecked = { onToggleChecked(item.id) },
                                onAdjustQuantity = { delta -> onAdjustQuantity(item.id, delta) },
                                onClick = { editingItem = item },
                            )
                        }
                    }
                }

                // In Cart / Checked Section
                if (checkedItems.isNotEmpty()) {
                    item(key = "checked_header") {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onToggleShowChecked)
                                        .padding(vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (uiState.showCheckedSection) {
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
                                        },
                                        contentDescription = stringResource(R.string.cd_toggle_checked),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${stringResource(R.string.section_in_cart)} (${checkedItems.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }

                                TextButton(
                                    onClick = onReuseAllChecked,
                                    modifier = Modifier.testTag("reuse_checked_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_reuse),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }

                                TextButton(
                                    onClick = onClearChecked,
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.tertiary,
                                    ),
                                    modifier = Modifier.testTag("clear_checked_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ClearAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_clear),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.showCheckedSection) {
                        items(checkedItems, key = { "checked_${it.id}" }) { item ->
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                ShoppingItemRow(
                                    item = item,
                                    showCategoryBadge = true,
                                    onToggleChecked = { onToggleChecked(item.id) },
                                    onAdjustQuantity = { delta -> onAdjustQuantity(item.id, delta) },
                                    onClick = { editingItem = item },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ShoppingItemEditorDialog(
            initialItem = null,
            initialNamePrefill = uiState.quickAddQuery,
            onDismiss = { showAddDialog = false },
            onSave = { name, qty, unit, cat, note, saveToReusable ->
                onAddDetailedItem(name, qty, unit, cat, note, saveToReusable)
                onQuickAddQueryChange("")
                showAddDialog = false
            },
        )
    }

    editingItem?.let { item ->
        ShoppingItemEditorDialog(
            initialItem = item,
            onDismiss = { editingItem = null },
            onSave = { name, qty, unit, cat, note, saveToReusable ->
                onUpdateItem(item.id, name, qty, unit, cat, note, saveToReusable)
                editingItem = null
            },
            onDelete = {
                onDeleteItem(item.id)
                editingItem = null
            },
        )
    }

    if (showRenameDialog) {
        RenameListDialog(
            currentName = uiState.document.listName,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenameList(newName)
                showRenameDialog = false
            },
        )
    }
}

@Composable
private fun CategoryGroupHeader(
    category: GroceryCategory,
    count: Int,
) {
    val accent = category.accentColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.14f)),
        ) {
            Icon(
                imageVector = category.icon(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(category.labelRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    showCategoryBadge: Boolean,
    onToggleChecked: () -> Unit,
    onAdjustQuantity: (Double) -> Unit,
    onClick: () -> Unit,
) {
    val accent = item.categoryEnum.accentColor()
    val categoryName = stringResource(item.categoryEnum.labelRes)
    val byAuthorText = if (item.updatedBy.isNotBlank()) {
        stringResource(R.string.label_by_author, item.updatedBy)
    } else {
        ""
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.checked) {
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.checked) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.checked) 0.72f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("shopping_item_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleChecked,
                modifier = Modifier.testTag("checkbox_${item.id}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (item.checked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                accent.copy(alpha = 0.14f)
                            },
                        ),
                ) {
                    if (item.checked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.cd_checked),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.45f)),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (item.note.isNotBlank()) add(item.note)
                    if (showCategoryBadge) add(categoryName)
                    if (byAuthorText.isNotBlank()) add(byAuthorText)
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onAdjustQuantity(-1.0) },
                    enabled = !item.checked && item.quantity > 0.5,
                    modifier = Modifier.testTag("qty_minus_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.cd_decrease_item_qty, item.name),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = GroceryUnits.formatQuantity(item.quantity, item.unit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                IconButton(
                    onClick = { onAdjustQuantity(1.0) },
                    enabled = !item.checked,
                    modifier = Modifier.testTag("qty_plus_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_increase_item_qty, item.name),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyShoppingState(onAddClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_market_banner_1797529505706),
                contentDescription = stringResource(R.string.cd_empty_basket_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_list_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_list_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
                onClick = onAddClick,
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_first_item))
            }
        }
    }
}
