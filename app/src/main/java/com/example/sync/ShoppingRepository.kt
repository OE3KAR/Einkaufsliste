package com.example.sync

import com.example.data.NextcloudConfig
import com.example.model.CollaboratorPresence
import com.example.model.GroceryCategory
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.ShoppingListDocument
import com.example.model.StarterCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

sealed interface SyncStatus {
    data object Disconnected : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val lastSyncedAt: Long, val remoteUpdateNote: String? = null) : SyncStatus
    data class Error(val message: String, val isAuthError: Boolean = false) : SyncStatus
}

enum class RemoteChangeType {
    REMOVED,
    CHECKED,
    UPDATED,
}

class ShoppingRepository(
    private val client: NextcloudWebDavClient = NextcloudWebDavClient(),
    private val currentLocale: () -> java.util.Locale = { java.util.Locale.getDefault() },
    private val defaultListNameProvider: () -> String = { "Family Groceries" },
    private val remoteUpdateFormatter: (RemoteChangeType, String, String) -> String = { type, author, item ->
        when (type) {
            RemoteChangeType.REMOVED -> "$author removed $item"
            RemoteChangeType.CHECKED -> "$author checked off $item"
            RemoteChangeType.UPDATED -> "$author updated $item"
        }
    },
) {
    private val syncMutex = Mutex()

    private val _document = MutableStateFlow(ShoppingListDocument())
    val document: StateFlow<ShoppingListDocument> = _document.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Disconnected)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var lastKnownEtag: String? = null
    private var hasLoadedOnce = false
    private var lastHeartbeatSentAt = 0L

    fun resetSession() {
        lastKnownEtag = null
        hasLoadedOnce = false
        lastHeartbeatSentAt = 0L
        _document.value = ShoppingListDocument()
        _syncStatus.value = SyncStatus.Disconnected
    }

    suspend fun testConnection(config: NextcloudConfig): ConnectionTestResult {
        return client.testConnection(config)
    }

    suspend fun syncFromServer(
        config: NextcloudConfig,
        forceFullFetch: Boolean = false,
    ) {
        if (!config.isConfigured) {
            _syncStatus.value = SyncStatus.Disconnected
            return
        }

        syncMutex.withLock {
            if (!hasLoadedOnce || forceFullFetch) {
                _syncStatus.value = SyncStatus.Syncing
            }

            val etagToSend = if (forceFullFetch) null else lastKnownEtag
            when (val result = client.fetchDocument(config, etagToSend)) {
                is FetchResult.NotModified -> {
                    val now = System.currentTimeMillis()
                    if (now - lastHeartbeatSentAt > HEARTBEAT_INTERVAL_MS) {
                        val withHeartbeat = withUpdatedPresence(_document.value, config, now)
                        pushWithConflictRetry(config, withHeartbeat, creatingNew = false)
                        lastHeartbeatSentAt = now
                    } else {
                        _syncStatus.value = SyncStatus.Synced(now)
                    }
                }

                is FetchResult.NotFound -> {
                    val now = System.currentTimeMillis()
                    val locale = currentLocale()
                    val initial = withUpdatedPresence(
                        ShoppingListDocument(
                            listName = defaultListNameProvider(),
                            items = emptyList(),
                            catalog = StarterCatalog.defaultStaples(now, locale),
                            lastModifiedAt = now,
                        ),
                        config,
                        now,
                    )
                    when (val upload = client.uploadDocument(config, initial, expectedEtag = null, creatingNew = true)) {
                        is UploadResult.Success -> {
                            lastKnownEtag = upload.etag
                            hasLoadedOnce = true
                            lastHeartbeatSentAt = now
                            _document.value = initial
                            _syncStatus.value = SyncStatus.Synced(now)
                        }
                        is UploadResult.Conflict -> {
                            // Another device created the file at the exact same moment
                            fetchAndAdopt(config)
                        }
                        is UploadResult.Unauthorized -> {
                            _syncStatus.value = SyncStatus.Error(upload.message, isAuthError = true)
                        }
                        is UploadResult.Error -> {
                            _syncStatus.value = SyncStatus.Error(upload.message)
                        }
                    }
                }

                is FetchResult.Success -> {
                    val now = System.currentTimeMillis()
                    val previousDoc = _document.value
                    val merged = if (hasLoadedOnce) {
                        ListMergeEngine.merge(previousDoc, result.document, now)
                    } else {
                        result.document
                    }
                    val note = if (hasLoadedOnce) detectRemoteAuthorNote(previousDoc, result.document, config) else null
                    lastKnownEtag = result.etag
                    hasLoadedOnce = true
                    _document.value = merged
                    _syncStatus.value = SyncStatus.Synced(now, remoteUpdateNote = note)
                }

                is FetchResult.Unauthorized -> {
                    _syncStatus.value = SyncStatus.Error(result.message, isAuthError = true)
                }

                is FetchResult.Error -> {
                    _syncStatus.value = SyncStatus.Error(result.message)
                }
            }
        }
    }

    suspend fun mutateAndSync(
        config: NextcloudConfig,
        transform: (ShoppingListDocument, Long) -> ShoppingListDocument,
    ) {
        if (!config.isConfigured) return

        syncMutex.withLock {
            val now = System.currentTimeMillis()
            val updated = withUpdatedPresence(transform(_document.value, now), config, now)
                .copy(lastModifiedAt = now)
            _document.value = updated
            _syncStatus.value = SyncStatus.Syncing
            lastHeartbeatSentAt = now
            pushWithConflictRetry(config, updated, creatingNew = !hasLoadedOnce && lastKnownEtag == null)
        }
    }

    private suspend fun pushWithConflictRetry(
        config: NextcloudConfig,
        initialDoc: ShoppingListDocument,
        creatingNew: Boolean,
    ) {
        var docToPush = initialDoc
        var createFlag = creatingNew

        repeat(MAX_CONFLICT_RETRIES) {
            when (val upload = client.uploadDocument(config, docToPush, lastKnownEtag, createFlag)) {
                is UploadResult.Success -> {
                    lastKnownEtag = upload.etag
                    hasLoadedOnce = true
                    _document.value = docToPush
                    _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                    return
                }

                is UploadResult.Conflict -> {
                    // Fetch latest remote, merge deterministically, and retry PUT
                    when (val latest = client.fetchDocument(config, ifNoneMatchEtag = null)) {
                        is FetchResult.Success -> {
                            lastKnownEtag = latest.etag
                            hasLoadedOnce = true
                            createFlag = false
                            val now = System.currentTimeMillis()
                            docToPush = withUpdatedPresence(
                                ListMergeEngine.merge(docToPush, latest.document, now),
                                config,
                                now,
                            )
                        }
                        is FetchResult.NotFound -> {
                            lastKnownEtag = null
                            createFlag = true
                        }
                        is FetchResult.Unauthorized -> {
                            _syncStatus.value = SyncStatus.Error(latest.message, isAuthError = true)
                            return
                        }
                        is FetchResult.Error -> {
                            _syncStatus.value = SyncStatus.Error(latest.message)
                            return
                        }
                        is FetchResult.NotModified -> Unit
                    }
                }

                is UploadResult.Unauthorized -> {
                    _syncStatus.value = SyncStatus.Error(upload.message, isAuthError = true)
                    return
                }

                is UploadResult.Error -> {
                    _syncStatus.value = SyncStatus.Error(upload.message)
                    return
                }
            }
        }

        _syncStatus.value = SyncStatus.Error("Sync conflict persisted after retries. Tap Sync to refresh.")
    }

    private suspend fun fetchAndAdopt(config: NextcloudConfig) {
        when (val latest = client.fetchDocument(config, ifNoneMatchEtag = null)) {
            is FetchResult.Success -> {
                lastKnownEtag = latest.etag
                hasLoadedOnce = true
                _document.value = latest.document
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            }
            is FetchResult.Unauthorized -> {
                _syncStatus.value = SyncStatus.Error(latest.message, isAuthError = true)
            }
            is FetchResult.Error -> {
                _syncStatus.value = SyncStatus.Error(latest.message)
            }
            else -> Unit
        }
    }

    private fun withUpdatedPresence(
        doc: ShoppingListDocument,
        config: NextcloudConfig,
        now: Long,
    ): ShoppingListDocument {
        val userKey = config.username.trim()
        if (userKey.isBlank()) return doc
        val updatedCollaborators = doc.collaborators.toMutableMap()
        updatedCollaborators[userKey] = CollaboratorPresence(
            userId = userKey,
            displayName = config.effectiveDisplayName,
            lastSeenAt = now,
        )
        return doc.copy(collaborators = updatedCollaborators)
    }

    private fun detectRemoteAuthorNote(
        previous: ShoppingListDocument,
        remote: ShoppingListDocument,
        config: NextcloudConfig,
    ): String? {
        val selfName = config.effectiveDisplayName
        val changedItem = remote.items.firstOrNull { remoteItem ->
            val prev = previous.items.firstOrNull { it.id == remoteItem.id }
            (prev == null || remoteItem.updatedAt > prev.updatedAt) &&
                remoteItem.updatedBy.isNotBlank() &&
                !remoteItem.updatedBy.equals(selfName, ignoreCase = true)
        } ?: return null

        return when {
            changedItem.deleted -> remoteUpdateFormatter(
                RemoteChangeType.REMOVED,
                changedItem.updatedBy,
                changedItem.name,
            )
            changedItem.checked -> remoteUpdateFormatter(
                RemoteChangeType.CHECKED,
                changedItem.updatedBy,
                changedItem.name,
            )
            else -> remoteUpdateFormatter(
                RemoteChangeType.UPDATED,
                changedItem.updatedBy,
                changedItem.name,
            )
        }
    }

    companion object {
        private const val MAX_CONFLICT_RETRIES = 3
        private const val HEARTBEAT_INTERVAL_MS = 25_000L
    }
}

object ShoppingDocumentMutations {
    fun addOrIncrementItem(
        doc: ShoppingListDocument,
        name: String,
        quantity: Double,
        unit: String,
        category: GroceryCategory,
        note: String,
        saveToReusable: Boolean,
        authorName: String,
        now: Long,
    ): ShoppingListDocument {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return doc

        val normalizedUnit = unit.trim().ifBlank { "pcs" }
        val catalogId = if (saveToReusable) {
            StarterCatalog.normalizeCatalogId(trimmedName)
        } else {
            null
        }

        val updatedItems = doc.items.toMutableList()
        val existingIndex = updatedItems.indexOfFirst {
            !it.deleted &&
                it.name.equals(trimmedName, ignoreCase = true) &&
                it.unit.equals(normalizedUnit, ignoreCase = true)
        }

        if (existingIndex >= 0) {
            val existing = updatedItems[existingIndex]
            updatedItems[existingIndex] = existing.copy(
                quantity = if (existing.checked) quantity else existing.quantity + quantity,
                checked = false,
                category = category.name,
                note = note.ifBlank { existing.note },
                catalogId = catalogId ?: existing.catalogId,
                updatedAt = now,
                updatedBy = authorName,
            )
        } else {
            updatedItems.add(
                0,
                ShoppingItem(
                    id = UUID.randomUUID().toString(),
                    name = trimmedName,
                    quantity = quantity.coerceAtLeast(0.1),
                    unit = normalizedUnit,
                    category = category.name,
                    checked = false,
                    note = note.trim(),
                    catalogId = catalogId,
                    updatedAt = now,
                    updatedBy = authorName,
                ),
            )
        }

        val updatedCatalog = if (saveToReusable && catalogId != null) {
            upsertCatalogEntry(
                catalog = doc.catalog,
                id = catalogId,
                name = trimmedName,
                quantity = quantity.coerceAtLeast(0.1),
                unit = normalizedUnit,
                category = category,
                note = note.trim(),
                now = now,
            )
        } else {
            doc.catalog
        }

        return doc.copy(items = updatedItems, catalog = updatedCatalog)
    }

    fun reuseCatalogItem(
        doc: ShoppingListDocument,
        reusable: ReusableItem,
        authorName: String,
        now: Long,
    ): ShoppingListDocument {
        val updatedItems = doc.items.toMutableList()
        val existingIndex = updatedItems.indexOfFirst {
            !it.deleted &&
                (it.catalogId == reusable.id || it.name.equals(reusable.name, ignoreCase = true))
        }

        if (existingIndex >= 0) {
            val existing = updatedItems[existingIndex]
            updatedItems[existingIndex] = existing.copy(
                quantity = if (existing.checked) reusable.defaultQuantity else existing.quantity + reusable.defaultQuantity,
                unit = reusable.defaultUnit,
                category = reusable.category,
                checked = false,
                catalogId = reusable.id,
                updatedAt = now,
                updatedBy = authorName,
            )
        } else {
            updatedItems.add(
                0,
                ShoppingItem(
                    id = UUID.randomUUID().toString(),
                    name = reusable.name,
                    quantity = reusable.defaultQuantity,
                    unit = reusable.defaultUnit,
                    category = reusable.category,
                    checked = false,
                    note = reusable.defaultNote,
                    catalogId = reusable.id,
                    updatedAt = now,
                    updatedBy = authorName,
                ),
            )
        }

        val updatedCatalog = doc.catalog.map { entry ->
            if (entry.id == reusable.id) {
                entry.copy(
                    useCount = entry.useCount + 1,
                    lastUsedAt = now,
                    updatedAt = now,
                )
            } else {
                entry
            }
        }

        return doc.copy(items = updatedItems, catalog = updatedCatalog)
    }

    private fun upsertCatalogEntry(
        catalog: List<ReusableItem>,
        id: String,
        name: String,
        quantity: Double,
        unit: String,
        category: GroceryCategory,
        note: String,
        now: Long,
    ): List<ReusableItem> {
        val list = catalog.toMutableList()
        val idx = list.indexOfFirst { it.id == id || it.name.equals(name, ignoreCase = true) }
        if (idx >= 0) {
            val existing = list[idx]
            list[idx] = existing.copy(
                name = name,
                defaultQuantity = quantity,
                defaultUnit = unit,
                category = category.name,
                defaultNote = note.ifBlank { existing.defaultNote },
                useCount = existing.useCount + 1,
                lastUsedAt = now,
                updatedAt = now,
                deleted = false,
            )
        } else {
            list.add(
                ReusableItem(
                    id = id,
                    name = name,
                    defaultQuantity = quantity,
                    defaultUnit = unit,
                    category = category.name,
                    defaultNote = note,
                    isFavorite = false,
                    useCount = 1,
                    lastUsedAt = now,
                    updatedAt = now,
                ),
            )
        }
        return list
    }
}
