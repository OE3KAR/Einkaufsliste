package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CollaboratorPresence
import com.example.model.GroceryCategory
import com.example.sync.SyncStatus
import com.example.ui.theme.CatBakery
import com.example.ui.theme.CatBeverages
import com.example.ui.theme.CatDairy
import com.example.ui.theme.CatFrozen
import com.example.ui.theme.CatHousehold
import com.example.ui.theme.CatMeat
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatPantry
import com.example.ui.theme.CatPersonal
import com.example.ui.theme.CatProduce
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusSyncing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun GroceryCategory.icon(): ImageVector = when (this) {
    GroceryCategory.PRODUCE -> Icons.Rounded.Eco
    GroceryCategory.DAIRY -> Icons.Rounded.Egg
    GroceryCategory.BAKERY -> Icons.Rounded.BakeryDining
    GroceryCategory.MEAT -> Icons.Rounded.SetMeal
    GroceryCategory.PANTRY -> Icons.Rounded.Kitchen
    GroceryCategory.FROZEN -> Icons.Rounded.AcUnit
    GroceryCategory.BEVERAGES -> Icons.Rounded.LocalCafe
    GroceryCategory.HOUSEHOLD -> Icons.Rounded.CleaningServices
    GroceryCategory.PERSONAL -> Icons.Rounded.Spa
    GroceryCategory.OTHER -> Icons.Rounded.ShoppingBag
}

fun GroceryCategory.accentColor(): Color = when (this) {
    GroceryCategory.PRODUCE -> CatProduce
    GroceryCategory.DAIRY -> CatDairy
    GroceryCategory.BAKERY -> CatBakery
    GroceryCategory.MEAT -> CatMeat
    GroceryCategory.PANTRY -> CatPantry
    GroceryCategory.FROZEN -> CatFrozen
    GroceryCategory.BEVERAGES -> CatBeverages
    GroceryCategory.HOUSEHOLD -> CatHousehold
    GroceryCategory.PERSONAL -> CatPersonal
    GroceryCategory.OTHER -> CatOther
}

@Composable
fun CategoryFilterRow(
    selectedCategory: GroceryCategory?,
    categoryCounts: Map<GroceryCategory, Int>,
    onSelectCategory: (GroceryCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalCount = categoryCounts.values.sum()
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text(stringResource(R.string.filter_all_count, totalCount)) },
                modifier = Modifier.testTag("filter_category_all"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
        items(GroceryCategory.entries, key = { it.name }) { category ->
            val count = categoryCounts[category] ?: 0
            if (count > 0 || selectedCategory == category) {
                val accent = category.accentColor()
                val categoryLabel = stringResource(category.labelRes)
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = {
                        onSelectCategory(if (selectedCategory == category) null else category)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = category.icon(),
                            contentDescription = null,
                            tint = if (selectedCategory == category) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                accent
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(if (count > 0) "$categoryLabel ($count)" else categoryLabel)
                    },
                    modifier = Modifier.testTag("filter_category_${category.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

@Composable
fun LiveSyncStatusPill(
    syncStatus: SyncStatus,
    collaboratorCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (label, dotColor, containerColor) = when (syncStatus) {
        is SyncStatus.Disconnected -> Triple(
            stringResource(R.string.status_not_connected),
            StatusOffline,
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        )
        is SyncStatus.Syncing -> Triple(
            stringResource(R.string.status_syncing),
            StatusSyncing,
            MaterialTheme.colorScheme.secondaryContainer,
        )
        is SyncStatus.Synced -> {
            val text = if (collaboratorCount > 1) {
                stringResource(R.string.status_connected_active, collaboratorCount)
            } else {
                stringResource(R.string.status_connected)
            }
            Triple(
                text,
                StatusOnline,
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
            )
        }
        is SyncStatus.Error -> Triple(
            if (syncStatus.isAuthError) {
                stringResource(R.string.status_auth_error)
            } else {
                stringResource(R.string.status_error)
            },
            StatusOffline,
            MaterialTheme.colorScheme.errorContainer,
        )
    }

    val cdText = stringResource(R.string.cd_sync_status, label)
    val animatedContainer by animateColorAsState(targetValue = containerColor, label = "sync_pill_bg")

    Surface(
        shape = RoundedCornerShape(50),
        color = animatedContainer,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("sync_status_pill")
            .semantics { contentDescription = cdText },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            when (syncStatus) {
                is SyncStatus.Syncing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = dotColor,
                    )
                }
                is SyncStatus.Synced -> {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
                is SyncStatus.Error, SyncStatus.Disconnected -> {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun CollaboratorAvatarStrip(
    collaborators: List<CollaboratorPresence>,
    modifier: Modifier = Modifier,
) {
    if (collaborators.isEmpty()) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        collaborators.take(4).forEachIndexed { index, person ->
            val initials = person.displayName
                .trim()
                .split(Regex("\\s+"))
                .take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .joinToString("")
                .ifBlank { "?" }

            val bg = when (index % 3) {
                0 -> MaterialTheme.colorScheme.primary
                1 -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.secondary
            }
            val cdMember = stringResource(R.string.cd_active_member, person.displayName)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .semantics { contentDescription = cdMember },
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (collaborators.size > 4) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Text(
                    text = "+${collaborators.size - 4}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun formatRelativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return stringResource(R.string.time_never)
    val diff = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    return when {
        diff < 15_000L -> stringResource(R.string.time_just_now)
        diff < 60_000L -> stringResource(R.string.time_seconds_ago, (diff / 1000).toInt())
        diff < 3_600_000L -> stringResource(R.string.time_minutes_ago, (diff / 60_000).toInt())
        else -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    }
}
