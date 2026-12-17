package com.example.ui

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ConfigStore
import com.example.data.NextcloudConfig
import com.example.model.CollaboratorPresence
import com.example.model.GroceryCategory
import com.example.model.GroceryUnits
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.ShoppingListDocument
import com.example.model.SmartCategoryClassifier
import com.example.sync.ConnectionTestResult
import com.example.sync.LoginFlowV2InitResponse
import com.example.sync.NextcloudWebDavClient
import com.example.sync.RemoteChangeType
import com.example.sync.ShoppingDocumentMutations
import com.example.sync.ShoppingRepository
import com.example.sync.SyncStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class AppDestination {
    LIST,
    PANTRY,
    SYNC,
}

sealed interface ConnectionTestUiState {
    data object Idle : ConnectionTestUiState
    data object Testing : ConnectionTestUiState
    data class Success(val version: String?) : ConnectionTestUiState
    data class Error(val message: String) : ConnectionTestUiState
}

sealed interface LoginFlowUiState {
    data object Idle : LoginFlowUiState
    data object Starting : LoginFlowUiState
    data class WaitingForBrowser(val loginUrl: String) : LoginFlowUiState
    data class Error(val message: String) : LoginFlowUiState
}

data class ShoppingUiState(
    val config: NextcloudConfig = NextcloudConfig(),
    val document: ShoppingListDocument = ShoppingListDocument(),
    val syncStatus: SyncStatus = SyncStatus.Disconnected,
    val selectedCategoryFilter: GroceryCategory? = null,
    val groupByCategory: Boolean = true,
    val showCheckedSection: Boolean = true,
    val quickAddQuery: String = "",
    val pantrySearchQuery: String = "",
    val pantryCategoryFilter: GroceryCategory? = null,
    val connectionTestState: ConnectionTestUiState = ConnectionTestUiState.Idle,
    val loginFlowState: LoginFlowUiState = LoginFlowUiState.Idle,
    val toastMessage: String? = null,
) {
    val activeItems: List<ShoppingItem>
        get() = document.items
            .filter { !it.deleted && !it.checked }
            .filter { selectedCategoryFilter == null || it.categoryEnum == selectedCategoryFilter }

    val checkedItems: List<ShoppingItem>
        get() = document.items
            .filter { !it.deleted && it.checked }
            .filter { selectedCategoryFilter == null || it.categoryEnum == selectedCategoryFilter }

    val quickSuggestions: List<ReusableItem>
        get() {
            val q = quickAddQuery.trim()
            val available = document.catalog.filter { !it.deleted }
            return if (q.isBlank()) {
                available.sortedWith(
                    compareByDescending<ReusableItem> { it.isFavorite }
                        .thenByDescending { it.useCount }
                        .thenBy { it.name }
                ).take(8)
            } else {
                available.filter { it.name.contains(q, ignoreCase = true) }
                    .sortedWith(
                        compareByDescending<ReusableItem> { it.name.startsWith(q, ignoreCase = true) }
                            .thenByDescending { it.useCount }
                    )
                    .take(6)
            }
        }

    val filteredPantryItems: List<ReusableItem>
        get() {
            val q = pantrySearchQuery.trim()
            return document.catalog
                .filter { !it.deleted }
                .filter { pantryCategoryFilter == null || it.categoryEnum == pantryCategoryFilter }
                .filter { q.isBlank() || it.name.contains(q, ignoreCase = true) }
                .sortedWith(
                    compareByDescending<ReusableItem> { it.isFavorite }
                        .thenByDescending { it.useCount }
                        .thenBy { it.name }
                )
        }

    val activeCollaborators: List<CollaboratorPresence>
        get() {
            val cutoff = System.currentTimeMillis() - 10L * 60L * 1000L
            return document.collaborators.values
                .sortedByDescending { it.lastSeenAt }
                .filter { it.lastSeenAt >= cutoff || it.userId == config.username }
        }

    val activeItemNamesLower: Set<String>
        get() = document.items
            .filter { !it.deleted && !it.checked }
            .map { it.name.lowercase() }
            .toSet()
}

class ShoppingViewModel(application: Application) : AndroidViewModel(application) {
    private val configStore = ConfigStore(application.applicationContext)
    private val webDavClient = NextcloudWebDavClient()
    private val repository = ShoppingRepository(
        client = webDavClient,
        currentLocale = { activeLocale() },
        defaultListNameProvider = { localizedString(R.string.default_list_name) },
        remoteUpdateFormatter = { type, author, item ->
            val resId = when (type) {
                RemoteChangeType.REMOVED -> R.string.remote_removed_item
                RemoteChangeType.CHECKED -> R.string.remote_checked_item
                RemoteChangeType.UPDATED -> R.string.remote_updated_item
            }
            localizedString(resId, author, item)
        },
    )

    private var currentConfig = NextcloudConfig()

    private fun activeLocale(): Locale {
        val tag = currentConfig.appLanguage.tag
        return if (tag.isBlank()) Locale.getDefault() else Locale.forLanguageTag(tag)
    }

    private fun localizedContext(): Context {
        val app = getApplication<Application>()
        val tag = currentConfig.appLanguage.tag
        if (tag.isBlank()) return app
        val config = Configuration(app.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return app.createConfigurationContext(config)
    }

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String {
        val ctx = localizedContext()
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    private val _selectedCategory = MutableStateFlow<GroceryCategory?>(null)
    private val _groupByCategory = MutableStateFlow(true)
    private val _showChecked = MutableStateFlow(true)
    private val _quickAddQuery = MutableStateFlow("")
    private val _pantrySearch = MutableStateFlow("")
    private val _pantryCategory = MutableStateFlow<GroceryCategory?>(null)
    private val _connectionTest = MutableStateFlow<ConnectionTestUiState>(ConnectionTestUiState.Idle)
    private val _loginFlow = MutableStateFlow<LoginFlowUiState>(LoginFlowUiState.Idle)
    private val _toastMessage = MutableStateFlow<String?>(null)

    private var pollingJob: Job? = null
    private var loginPollJob: Job? = null

    val uiState: StateFlow<ShoppingUiState> = combine(
        configStore.configFlow,
        repository.document,
        repository.syncStatus,
        _selectedCategory,
        _groupByCategory,
        _showChecked,
        _quickAddQuery,
        _pantrySearch,
        _pantryCategory,
        _connectionTest,
        _loginFlow,
        _toastMessage,
    ) { values ->
        val config = values[0] as NextcloudConfig
        val doc = values[1] as ShoppingListDocument
        val sync = values[2] as SyncStatus
        val cat = values[3] as GroceryCategory?
        val group = values[4] as Boolean
        val showChecked = values[5] as Boolean
        val quickAdd = values[6] as String
        val pantrySearch = values[7] as String
        val pantryCat = values[8] as GroceryCategory?
        val testState = values[9] as ConnectionTestUiState
        val loginState = values[10] as LoginFlowUiState
        val toast = values[11] as String?

        ShoppingUiState(
            config = config,
            document = doc,
            syncStatus = sync,
            selectedCategoryFilter = cat,
            groupByCategory = group,
            showCheckedSection = showChecked,
            quickAddQuery = quickAdd,
            pantrySearchQuery = pantrySearch,
            pantryCategoryFilter = pantryCat,
            connectionTestState = testState,
            loginFlowState = loginState,
            toastMessage = toast,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState(),
    )

    init {
        viewModelScope.launch {
            configStore.configFlow.collect { config ->
                val changed = config != currentConfig
                currentConfig = config
                if (config.isConfigured) {
                    if (changed) {
                        restartPolling(config)
                    }
                } else {
                    pollingJob?.cancel()
                    repository.resetSession()
                }
            }
        }
    }

    private fun restartPolling(config: NextcloudConfig) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            repository.syncFromServer(config, forceFullFetch = true)
            while (isActive) {
                delay(config.pollIntervalSeconds.coerceIn(2, 60) * 1000L)
                repository.syncFromServer(config, forceFullFetch = false)
            }
        }
    }

    fun syncNow() {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.syncFromServer(config, forceFullFetch = true)
        }
    }

    fun setQuickAddQuery(query: String) {
        _quickAddQuery.value = query
    }

    fun setCategoryFilter(category: GroceryCategory?) {
        _selectedCategory.value = category
    }

    fun toggleGroupByCategory() {
        _groupByCategory.value = !_groupByCategory.value
    }

    fun toggleShowChecked() {
        _showChecked.value = !_showChecked.value
    }

    fun setPantrySearchQuery(query: String) {
        _pantrySearch.value = query
    }

    fun setPantryCategoryFilter(category: GroceryCategory?) {
        _pantryCategory.value = category
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun quickAddItem(nameOverride: String? = null) {
        val raw = (nameOverride ?: _quickAddQuery.value).trim()
        if (raw.isBlank()) return
        val guessedCategory = SmartCategoryClassifier.guessCategory(raw)
        addItem(
            name = raw,
            quantity = 1.0,
            unit = GroceryUnits.defaultPieceUnit(activeLocale()),
            category = guessedCategory,
            note = "",
            saveToReusable = true,
        )
        if (nameOverride == null) {
            _quickAddQuery.value = ""
        }
    }

    fun addItem(
        name: String,
        quantity: Double,
        unit: String,
        category: GroceryCategory,
        note: String,
        saveToReusable: Boolean,
    ) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                ShoppingDocumentMutations.addOrIncrementItem(
                    doc = doc,
                    name = name,
                    quantity = quantity,
                    unit = unit,
                    category = category,
                    note = note,
                    saveToReusable = saveToReusable,
                    authorName = config.effectiveDisplayName,
                    now = now,
                )
            }
        }
    }

    fun updateItem(
        itemId: String,
        name: String,
        quantity: Double,
        unit: String,
        category: GroceryCategory,
        note: String,
        saveToReusable: Boolean,
    ) {
        val config = currentConfig
        if (!config.isConfigured || name.isBlank()) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                val updatedItems = doc.items.map { item ->
                    if (item.id == itemId) {
                        item.copy(
                            name = name.trim(),
                            quantity = quantity.coerceAtLeast(0.1),
                            unit = unit.trim().ifBlank { "pcs" },
                            category = category.name,
                            note = note.trim(),
                            updatedAt = now,
                            updatedBy = config.effectiveDisplayName,
                        )
                    } else {
                        item
                    }
                }
                if (saveToReusable) {
                    val catalogId = doc.items.firstOrNull { it.id == itemId }?.catalogId
                        ?: com.example.model.StarterCatalog.normalizeCatalogId(name)
                    val existingIdx = doc.catalog.indexOfFirst { it.id == catalogId }
                    val updatedCatalog = if (existingIdx >= 0) {
                        doc.catalog.mapIndexed { idx, entry ->
                            if (idx == existingIdx) {
                                entry.copy(
                                    name = name.trim(),
                                    defaultQuantity = quantity.coerceAtLeast(0.1),
                                    defaultUnit = unit.trim().ifBlank { "pcs" },
                                    category = category.name,
                                    defaultNote = note.trim(),
                                    updatedAt = now,
                                    deleted = false,
                                )
                            } else entry
                        }
                    } else {
                        doc.catalog + ReusableItem(
                            id = catalogId,
                            name = name.trim(),
                            defaultQuantity = quantity.coerceAtLeast(0.1),
                            defaultUnit = unit.trim().ifBlank { "pcs" },
                            category = category.name,
                            defaultNote = note.trim(),
                            useCount = 1,
                            lastUsedAt = now,
                            updatedAt = now,
                        )
                    }
                    doc.copy(items = updatedItems, catalog = updatedCatalog)
                } else {
                    doc.copy(items = updatedItems)
                }
            }
        }
    }

    fun toggleItemChecked(itemId: String) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    items = doc.items.map { item ->
                        if (item.id == itemId) {
                            item.copy(
                                checked = !item.checked,
                                updatedAt = now,
                                updatedBy = config.effectiveDisplayName,
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun adjustItemQuantity(itemId: String, delta: Double) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    items = doc.items.map { item ->
                        if (item.id == itemId) {
                            val nextQty = (item.quantity + delta).coerceAtLeast(0.5)
                            item.copy(
                                quantity = nextQty,
                                updatedAt = now,
                                updatedBy = config.effectiveDisplayName,
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun deleteItem(itemId: String) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    items = doc.items.map { item ->
                        if (item.id == itemId) {
                            item.copy(
                                deleted = true,
                                updatedAt = now,
                                updatedBy = config.effectiveDisplayName,
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun clearCheckedItems() {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    items = doc.items.map { item ->
                        if (item.checked && !item.deleted) {
                            item.copy(
                                deleted = true,
                                updatedAt = now,
                                updatedBy = config.effectiveDisplayName,
                            )
                        } else {
                            item
                        }
                    }
                )
            }
            _toastMessage.value = localizedString(R.string.toast_cleared_checked)
        }
    }

    fun reuseAllCheckedItems() {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    items = doc.items.map { item ->
                        if (item.checked && !item.deleted) {
                            item.copy(
                                checked = false,
                                updatedAt = now,
                                updatedBy = config.effectiveDisplayName,
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun reuseFromCatalog(reusable: ReusableItem) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                ShoppingDocumentMutations.reuseCatalogItem(
                    doc = doc,
                    reusable = reusable,
                    authorName = config.effectiveDisplayName,
                    now = now,
                )
            }
            _toastMessage.value = localizedString(R.string.toast_added_to_list, reusable.name)
        }
    }

    fun toggleCatalogFavorite(reusableId: String) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    catalog = doc.catalog.map { entry ->
                        if (entry.id == reusableId) {
                            entry.copy(isFavorite = !entry.isFavorite, updatedAt = now)
                        } else {
                            entry
                        }
                    }
                )
            }
        }
    }

    fun saveCatalogItem(
        existingId: String?,
        name: String,
        defaultQuantity: Double,
        defaultUnit: String,
        category: GroceryCategory,
        defaultNote: String,
        isFavorite: Boolean,
    ) {
        val config = currentConfig
        if (!config.isConfigured || name.isBlank()) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                val targetId = existingId ?: com.example.model.StarterCatalog.normalizeCatalogId(name)
                val exists = doc.catalog.any { it.id == targetId }
                val updatedCatalog = if (exists) {
                    doc.catalog.map { entry ->
                        if (entry.id == targetId) {
                            entry.copy(
                                name = name.trim(),
                                defaultQuantity = defaultQuantity.coerceAtLeast(0.1),
                                defaultUnit = defaultUnit.trim().ifBlank { "pcs" },
                                category = category.name,
                                defaultNote = defaultNote.trim(),
                                isFavorite = isFavorite,
                                updatedAt = now,
                                deleted = false,
                            )
                        } else {
                            entry
                        }
                    }
                } else {
                    doc.catalog + ReusableItem(
                        id = targetId,
                        name = name.trim(),
                        defaultQuantity = defaultQuantity.coerceAtLeast(0.1),
                        defaultUnit = defaultUnit.trim().ifBlank { "pcs" },
                        category = category.name,
                        defaultNote = defaultNote.trim(),
                        isFavorite = isFavorite,
                        useCount = 0,
                        lastUsedAt = now,
                        updatedAt = now,
                    )
                }
                doc.copy(catalog = updatedCatalog)
            }
        }
    }

    fun deleteCatalogItem(reusableId: String) {
        val config = currentConfig
        if (!config.isConfigured) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(
                    catalog = doc.catalog.map { entry ->
                        if (entry.id == reusableId) {
                            entry.copy(deleted = true, updatedAt = now)
                        } else {
                            entry
                        }
                    }
                )
            }
        }
    }

    fun renameList(newName: String) {
        val config = currentConfig
        val trimmed = newName.trim()
        if (!config.isConfigured || trimmed.isBlank()) return
        viewModelScope.launch {
            repository.mutateAndSync(config) { doc, now ->
                doc.copy(listName = trimmed, lastModifiedAt = now)
            }
        }
    }

    fun testNextcloudConnection(candidate: NextcloudConfig) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestUiState.Testing
            when (val res = repository.testConnection(candidate)) {
                is ConnectionTestResult.Success -> {
                    _connectionTest.value = ConnectionTestUiState.Success(res.serverVersion)
                }
                is ConnectionTestResult.Failure -> {
                    _connectionTest.value = ConnectionTestUiState.Error(res.message)
                }
            }
        }
    }

    fun saveAndConnect(candidate: NextcloudConfig) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestUiState.Testing
            when (val res = repository.testConnection(candidate)) {
                is ConnectionTestResult.Success -> {
                    _connectionTest.value = ConnectionTestUiState.Success(res.serverVersion)
                    configStore.saveConfig(candidate)
                    _toastMessage.value = localizedString(R.string.toast_connected)
                }
                is ConnectionTestResult.Failure -> {
                    _connectionTest.value = ConnectionTestUiState.Error(res.message)
                }
            }
        }
    }

    fun updateSyncPreferences(
        remoteFilePath: String,
        displayName: String,
        pollIntervalSeconds: Int,
        appLanguage: AppLanguage,
    ) {
        viewModelScope.launch {
            val updated = currentConfig.copy(
                remoteFilePath = remoteFilePath,
                displayName = displayName,
                pollIntervalSeconds = pollIntervalSeconds,
                appLanguage = appLanguage,
            )
            configStore.saveConfig(updated)
            _toastMessage.value = localizedString(R.string.toast_sync_updated)
        }
    }

    fun setAppLanguage(appLanguage: AppLanguage) {
        viewModelScope.launch {
            configStore.saveLanguage(appLanguage)
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            pollingJob?.cancel()
            loginPollJob?.cancel()
            configStore.clearCredentials()
            repository.resetSession()
            _connectionTest.value = ConnectionTestUiState.Idle
            _loginFlow.value = LoginFlowUiState.Idle
        }
    }

    fun startBrowserLoginFlow(
        serverUrl: String,
        remoteFilePath: String,
        displayName: String,
        onOpenBrowserUrl: (String) -> Unit,
    ) {
        loginPollJob?.cancel()
        viewModelScope.launch {
            _loginFlow.value = LoginFlowUiState.Starting
            val result = webDavClient.startLoginFlowV2(serverUrl)
            result.fold(
                onSuccess = { init ->
                    _loginFlow.value = LoginFlowUiState.WaitingForBrowser(init.login)
                    onOpenBrowserUrl(init.login)
                    pollForLoginCompletion(init, remoteFilePath, displayName)
                },
                onFailure = { err ->
                    _loginFlow.value = LoginFlowUiState.Error(
                        err.localizedMessage ?: "Failed to start Nextcloud browser sign-in."
                    )
                },
            )
        }
    }

    private fun pollForLoginCompletion(
        init: LoginFlowV2InitResponse,
        remoteFilePath: String,
        displayName: String,
    ) {
        loginPollJob = viewModelScope.launch {
            repeat(90) { // up to ~3 minutes
                delay(2_000L)
                val creds = webDavClient.pollLoginFlowV2(init.poll.endpoint, init.poll.token)
                if (creds != null) {
                    val newConfig = NextcloudConfig(
                        serverUrl = creds.server,
                        username = creds.loginName,
                        appPassword = creds.appPassword,
                        remoteFilePath = remoteFilePath.ifBlank { NextcloudConfig.DEFAULT_REMOTE_PATH },
                        displayName = displayName.ifBlank { creds.loginName },
                    )
                    configStore.saveConfig(newConfig)
                    _loginFlow.value = LoginFlowUiState.Idle
                    _connectionTest.value = ConnectionTestUiState.Success(null)
                    _toastMessage.value = localizedString(R.string.toast_signed_in_as, creds.loginName)
                    return@launch
                }
            }
            _loginFlow.value = LoginFlowUiState.Error("Browser sign-in timed out. Try again or use an App Password.")
        }
    }

    fun cancelBrowserLoginFlow() {
        loginPollJob?.cancel()
        _loginFlow.value = LoginFlowUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
        loginPollJob?.cancel()
    }
}
