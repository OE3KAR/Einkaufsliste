package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GroceryCategory
import com.example.model.GroceryUnits
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.SmartCategoryClassifier

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingItemEditorDialog(
    initialItem: ShoppingItem?,
    initialNamePrefill: String = "",
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        quantity: Double,
        unit: String,
        category: GroceryCategory,
        note: String,
        saveToReusable: Boolean,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val activeLocale = LocalConfiguration.current.locales[0]
    val unitsList = remember(activeLocale) { GroceryUnits.unitsForLocale(activeLocale) }
    val defaultUnit = remember(activeLocale) { GroceryUnits.defaultPieceUnit(activeLocale) }

    var name by remember { mutableStateOf(initialItem?.name ?: initialNamePrefill) }
    var quantityText by remember {
        val q = initialItem?.quantity ?: 1.0
        mutableStateOf(if (q % 1.0 == 0.0) q.toInt().toString() else q.toString())
    }
    var unit by remember { mutableStateOf(initialItem?.unit ?: defaultUnit) }
    var category by remember {
        mutableStateOf(
            initialItem?.categoryEnum
                ?: SmartCategoryClassifier.guessCategory(initialNamePrefill),
        )
    }
    var categoryManuallyPicked by remember { mutableStateOf(initialItem != null) }
    var note by remember { mutableStateOf(initialItem?.note ?: "") }
    var saveToReusable by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialItem == null) {
                    stringResource(R.string.title_add_item)
                } else {
                    stringResource(R.string.title_edit_item)
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { updated ->
                        name = updated
                        if (!categoryManuallyPicked) {
                            category = SmartCategoryClassifier.guessCategory(updated)
                        }
                    },
                    label = { Text(stringResource(R.string.label_item_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_item_name_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            val current = quantityText.replace(',', '.').toDoubleOrNull() ?: 1.0
                            val next = (current - 1.0).coerceAtLeast(0.5)
                            quantityText = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                        },
                        modifier = Modifier.testTag("dialog_qty_minus"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_qty))
                    }

                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text(stringResource(R.string.label_quantity)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_qty_input"),
                    )

                    IconButton(
                        onClick = {
                            val current = quantityText.replace(',', '.').toDoubleOrNull() ?: 1.0
                            val next = current + 1.0
                            quantityText = if (next % 1.0 == 0.0) next.toInt().toString() else next.toString()
                        },
                        modifier = Modifier.testTag("dialog_qty_plus"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_increase_qty))
                    }
                }

                Text(
                    text = stringResource(R.string.label_unit),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    unitsList.forEach { u ->
                        FilterChip(
                            selected = unit.equals(u, ignoreCase = true),
                            onClick = { unit = u },
                            label = { Text(u) },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.label_category),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GroceryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                categoryManuallyPicked = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon(),
                                    contentDescription = null,
                                    tint = cat.accentColor(),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(cat.labelRes)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.label_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.label_save_to_reusable),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = saveToReusable,
                        onCheckedChange = { saveToReusable = it },
                    )
                }

                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
                    onSave(name.trim(), qty, unit, category, note.trim(), saveToReusable)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("dialog_save_item_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantryItemEditorDialog(
    initialItem: ReusableItem?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        defaultQuantity: Double,
        defaultUnit: String,
        category: GroceryCategory,
        defaultNote: String,
        isFavorite: Boolean,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val activeLocale = LocalConfiguration.current.locales[0]
    val unitsList = remember(activeLocale) { GroceryUnits.unitsForLocale(activeLocale) }
    val defaultUnit = remember(activeLocale) { GroceryUnits.defaultPieceUnit(activeLocale) }

    var name by remember { mutableStateOf(initialItem?.name ?: "") }
    var quantityText by remember {
        val q = initialItem?.defaultQuantity ?: 1.0
        mutableStateOf(if (q % 1.0 == 0.0) q.toInt().toString() else q.toString())
    }
    var unit by remember { mutableStateOf(initialItem?.defaultUnit ?: defaultUnit) }
    var category by remember { mutableStateOf(initialItem?.categoryEnum ?: GroceryCategory.OTHER) }
    var categoryManuallyPicked by remember { mutableStateOf(initialItem != null) }
    var note by remember { mutableStateOf(initialItem?.defaultNote ?: "") }
    var isFavorite by remember { mutableStateOf(initialItem?.isFavorite ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (initialItem == null) {
                        stringResource(R.string.title_new_pantry_item)
                    } else {
                        stringResource(R.string.title_edit_pantry_item)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { isFavorite = !isFavorite }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (isFavorite) {
                            stringResource(R.string.cd_remove_favorite)
                        } else {
                            stringResource(R.string.cd_mark_favorite)
                        },
                        tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { updated ->
                        name = updated
                        if (!categoryManuallyPicked) {
                            category = SmartCategoryClassifier.guessCategory(updated)
                        }
                    },
                    label = { Text(stringResource(R.string.label_item_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text(stringResource(R.string.label_default_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(text = stringResource(R.string.label_unit), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    unitsList.forEach { u ->
                        FilterChip(
                            selected = unit.equals(u, ignoreCase = true),
                            onClick = { unit = u },
                            label = { Text(u) },
                        )
                    }
                }

                Text(text = stringResource(R.string.label_category), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GroceryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                categoryManuallyPicked = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon(),
                                    contentDescription = null,
                                    tint = cat.accentColor(),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(cat.labelRes)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.label_default_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_remove_reusable),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
                    onSave(name.trim(), qty, unit, category, note.trim(), isFavorite)
                },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun RenameListDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.title_rename_list), style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.label_list_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
