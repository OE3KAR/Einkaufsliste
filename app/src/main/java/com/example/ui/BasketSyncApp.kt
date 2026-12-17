package com.example.ui

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppLanguage
import com.example.sync.SyncStatus
import com.example.ui.screens.NextcloudConnectScreen
import com.example.ui.screens.PantryPane
import com.example.ui.screens.ShoppingListPane
import java.util.Locale

private enum class LayoutWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Composable
fun BasketSyncApp(
    viewModel: ShoppingViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val localizedContextAndConfig = remember(uiState.config.appLanguage, baseContext, baseConfig) {
        applyAppLanguage(baseContext, baseConfig, uiState.config.appLanguage)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContextAndConfig.first,
        LocalConfiguration provides localizedContextAndConfig.second,
    ) {
        BasketSyncAppContent(
            uiState = uiState,
            viewModel = viewModel,
            modifier = modifier,
        )
    }
}

private fun applyAppLanguage(
    context: Context,
    configuration: Configuration,
    language: AppLanguage,
): Pair<Context, Configuration> {
    if (language == AppLanguage.SYSTEM || language.tag.isBlank()) {
        return context to configuration
    }
    val targetLocale = Locale.forLanguageTag(language.tag)
    val updatedConfig = Configuration(configuration).apply {
        setLocale(targetLocale)
    }
    val localizedContext = context.createConfigurationContext(updatedConfig)
    return localizedContext to updatedConfig
}

@Composable
private fun BasketSyncAppContent(
    uiState: ShoppingUiState,
    viewModel: ShoppingViewModel,
    modifier: Modifier = Modifier,
) {
    var destination by rememberSaveable { mutableStateOf(AppDestination.LIST) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    val remoteUpdateNote = (uiState.syncStatus as? SyncStatus.Synced)?.remoteUpdateNote
    LaunchedEffect(remoteUpdateNote) {
        if (!remoteUpdateNote.isNullOrBlank()) {
            snackbarHostState.showSnackbar(remoteUpdateNote)
        }
    }

    if (!uiState.config.isConfigured) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            NextcloudConnectScreen(
                uiState = uiState,
                onTestConnection = viewModel::testNextcloudConnection,
                onSaveAndConnect = viewModel::saveAndConnect,
                onUpdatePreferences = viewModel::updateSyncPreferences,
                onSelectLanguage = viewModel::setAppLanguage,
                onStartBrowserLogin = viewModel::startBrowserLoginFlow,
                onCancelBrowserLogin = viewModel::cancelBrowserLoginFlow,
                onSyncNow = viewModel::syncNow,
                onDisconnect = viewModel::disconnect,
                modifier = Modifier
                    .padding(innerPadding)
                    .imePadding(),
            )
        }
        return
    }

    BackHandler(enabled = destination != AppDestination.LIST) {
        destination = AppDestination.LIST
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthClass = when {
            maxWidth >= 840.dp -> LayoutWidthClass.EXPANDED
            maxWidth >= 600.dp -> LayoutWidthClass.MEDIUM
            else -> LayoutWidthClass.COMPACT
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (widthClass == LayoutWidthClass.COMPACT) {
                    NavigationBar(modifier = Modifier.testTag("bottom_navigation_bar")) {
                        NavigationBarItem(
                            selected = destination == AppDestination.LIST,
                            onClick = { destination = AppDestination.LIST },
                            icon = {
                                Icon(
                                    imageVector = if (destination == AppDestination.LIST) {
                                        Icons.Rounded.ShoppingBasket
                                    } else {
                                        Icons.Outlined.ShoppingBasket
                                    },
                                    contentDescription = stringResource(R.string.nav_list),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_list)) },
                            modifier = Modifier.testTag("nav_item_list"),
                        )
                        NavigationBarItem(
                            selected = destination == AppDestination.PANTRY,
                            onClick = { destination = AppDestination.PANTRY },
                            icon = {
                                Icon(
                                    imageVector = if (destination == AppDestination.PANTRY) {
                                        Icons.Rounded.Inventory2
                                    } else {
                                        Icons.Outlined.Inventory2
                                    },
                                    contentDescription = stringResource(R.string.nav_pantry),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_pantry)) },
                            modifier = Modifier.testTag("nav_item_pantry"),
                        )
                        NavigationBarItem(
                            selected = destination == AppDestination.SYNC,
                            onClick = { destination = AppDestination.SYNC },
                            icon = {
                                Icon(
                                    imageVector = if (destination == AppDestination.SYNC) {
                                        Icons.Rounded.CloudSync
                                    } else {
                                        Icons.Outlined.CloudSync
                                    },
                                    contentDescription = stringResource(R.string.nav_sync),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_sync)) },
                            modifier = Modifier.testTag("nav_item_sync"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            ) {
                if (widthClass != LayoutWidthClass.COMPACT) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.testTag("desktop_navigation_rail"),
                    ) {
                        NavigationRailItem(
                            selected = destination == AppDestination.LIST,
                            onClick = { destination = AppDestination.LIST },
                            icon = {
                                Icon(
                                    imageVector = if (destination == AppDestination.LIST) {
                                        Icons.Rounded.ShoppingBasket
                                    } else {
                                        Icons.Outlined.ShoppingBasket
                                    },
                                    contentDescription = stringResource(R.string.nav_list),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rail_list)) },
                            modifier = Modifier.testTag("rail_item_list"),
                        )
                        if (widthClass == LayoutWidthClass.MEDIUM) {
                            NavigationRailItem(
                                selected = destination == AppDestination.PANTRY,
                                onClick = { destination = AppDestination.PANTRY },
                                icon = {
                                    Icon(
                                        imageVector = if (destination == AppDestination.PANTRY) {
                                            Icons.Rounded.Inventory2
                                        } else {
                                            Icons.Outlined.Inventory2
                                        },
                                        contentDescription = stringResource(R.string.nav_pantry),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_rail_pantry)) },
                                modifier = Modifier.testTag("rail_item_pantry"),
                            )
                        }
                        NavigationRailItem(
                            selected = destination == AppDestination.SYNC,
                            onClick = { destination = AppDestination.SYNC },
                            icon = {
                                Icon(
                                    imageVector = if (destination == AppDestination.SYNC) {
                                        Icons.Rounded.CloudSync
                                    } else {
                                        Icons.Outlined.CloudSync
                                    },
                                    contentDescription = stringResource(R.string.nav_sync),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rail_sync)) },
                            modifier = Modifier.testTag("rail_item_sync"),
                        )
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                when (widthClass) {
                    LayoutWidthClass.EXPANDED -> {
                        if (destination == AppDestination.SYNC) {
                            NextcloudConnectScreen(
                                uiState = uiState,
                                onTestConnection = viewModel::testNextcloudConnection,
                                onSaveAndConnect = viewModel::saveAndConnect,
                                onUpdatePreferences = viewModel::updateSyncPreferences,
                                onSelectLanguage = viewModel::setAppLanguage,
                                onStartBrowserLogin = viewModel::startBrowserLoginFlow,
                                onCancelBrowserLogin = viewModel::cancelBrowserLoginFlow,
                                onSyncNow = viewModel::syncNow,
                                onDisconnect = viewModel::disconnect,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            ShoppingListPane(
                                uiState = uiState,
                                onQuickAddQueryChange = viewModel::setQuickAddQuery,
                                onQuickAddSubmit = { viewModel.quickAddItem() },
                                onAddDetailedItem = viewModel::addItem,
                                onUpdateItem = viewModel::updateItem,
                                onDeleteItem = viewModel::deleteItem,
                                onToggleChecked = viewModel::toggleItemChecked,
                                onAdjustQuantity = viewModel::adjustItemQuantity,
                                onReuseSuggestion = viewModel::reuseFromCatalog,
                                onSelectCategoryFilter = viewModel::setCategoryFilter,
                                onToggleGroupByCategory = viewModel::toggleGroupByCategory,
                                onToggleShowChecked = viewModel::toggleShowChecked,
                                onClearChecked = viewModel::clearCheckedItems,
                                onReuseAllChecked = viewModel::reuseAllCheckedItems,
                                onRenameList = viewModel::renameList,
                                onSyncNow = viewModel::syncNow,
                                onOpenSyncSettings = { destination = AppDestination.SYNC },
                                modifier = Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight(),
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PantryPane(
                                uiState = uiState,
                                onSearchQueryChange = viewModel::setPantrySearchQuery,
                                onCategoryFilterChange = viewModel::setPantryCategoryFilter,
                                onReuseItem = viewModel::reuseFromCatalog,
                                onToggleFavorite = viewModel::toggleCatalogFavorite,
                                onSavePantryItem = viewModel::saveCatalogItem,
                                onDeletePantryItem = viewModel::deleteCatalogItem,
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            )
                        }
                    }

                    LayoutWidthClass.MEDIUM, LayoutWidthClass.COMPACT -> {
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            val paneModifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                            when (destination) {
                                AppDestination.LIST -> {
                                    ShoppingListPane(
                                        uiState = uiState,
                                        onQuickAddQueryChange = viewModel::setQuickAddQuery,
                                        onQuickAddSubmit = { viewModel.quickAddItem() },
                                        onAddDetailedItem = viewModel::addItem,
                                        onUpdateItem = viewModel::updateItem,
                                        onDeleteItem = viewModel::deleteItem,
                                        onToggleChecked = viewModel::toggleItemChecked,
                                        onAdjustQuantity = viewModel::adjustItemQuantity,
                                        onReuseSuggestion = viewModel::reuseFromCatalog,
                                        onSelectCategoryFilter = viewModel::setCategoryFilter,
                                        onToggleGroupByCategory = viewModel::toggleGroupByCategory,
                                        onToggleShowChecked = viewModel::toggleShowChecked,
                                        onClearChecked = viewModel::clearCheckedItems,
                                        onReuseAllChecked = viewModel::reuseAllCheckedItems,
                                        onRenameList = viewModel::renameList,
                                        onSyncNow = viewModel::syncNow,
                                        onOpenSyncSettings = { destination = AppDestination.SYNC },
                                        modifier = paneModifier,
                                    )
                                }
                                AppDestination.PANTRY -> {
                                    PantryPane(
                                        uiState = uiState,
                                        onSearchQueryChange = viewModel::setPantrySearchQuery,
                                        onCategoryFilterChange = viewModel::setPantryCategoryFilter,
                                        onReuseItem = viewModel::reuseFromCatalog,
                                        onToggleFavorite = viewModel::toggleCatalogFavorite,
                                        onSavePantryItem = viewModel::saveCatalogItem,
                                        onDeletePantryItem = viewModel::deleteCatalogItem,
                                        modifier = paneModifier,
                                    )
                                }
                                AppDestination.SYNC -> {
                                    NextcloudConnectScreen(
                                        uiState = uiState,
                                        onTestConnection = viewModel::testNextcloudConnection,
                                        onSaveAndConnect = viewModel::saveAndConnect,
                                        onUpdatePreferences = viewModel::updateSyncPreferences,
                                        onSelectLanguage = viewModel::setAppLanguage,
                                        onStartBrowserLogin = viewModel::startBrowserLoginFlow,
                                        onCancelBrowserLogin = viewModel::cancelBrowserLoginFlow,
                                        onSyncNow = viewModel::syncNow,
                                        onDisconnect = viewModel::disconnect,
                                        modifier = paneModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
