package com.example.sync

import com.example.model.CollaboratorPresence
import com.example.model.ReusableItem
import com.example.model.ShoppingItem
import com.example.model.ShoppingListDocument

/**
 * Deterministic CRDT / Last-Write-Wins merge engine for concurrent family edits over Nextcloud WebDAV.
 */
object ListMergeEngine {
    private const val TOMBSTONE_TTL_MS = 30L * 24L * 60L * 60L * 1000L

    fun merge(
        local: ShoppingListDocument,
        remote: ShoppingListDocument,
        now: Long = System.currentTimeMillis(),
    ): ShoppingListDocument {
        val mergedItems = mergeItems(local.items, remote.items, now)
        val mergedCatalog = mergeCatalog(local.catalog, remote.catalog, now)
        val mergedCollaborators = mergeCollaborators(local.collaborators, remote.collaborators)

        val listName = when {
            remote.lastModifiedAt > local.lastModifiedAt && remote.listName.isNotBlank() -> remote.listName
            local.listName.isNotBlank() -> local.listName
            else -> remote.listName.ifBlank { "Family Groceries" }
        }

        return ShoppingListDocument(
            schemaVersion = maxOf(local.schemaVersion, remote.schemaVersion, 1),
            listName = listName,
            items = mergedItems,
            catalog = mergedCatalog,
            collaborators = mergedCollaborators,
            lastModifiedAt = maxOf(local.lastModifiedAt, remote.lastModifiedAt, now),
        )
    }

    private fun mergeItems(
        local: List<ShoppingItem>,
        remote: List<ShoppingItem>,
        now: Long,
    ): List<ShoppingItem> {
        val byId = LinkedHashMap<String, ShoppingItem>()
        for (item in remote) {
            byId[item.id] = item
        }
        for (localItem in local) {
            val remoteItem = byId[localItem.id]
            byId[localItem.id] = if (remoteItem == null) {
                localItem
            } else {
                pickWinnerItem(localItem, remoteItem)
            }
        }
        return byId.values.filter { !it.deleted || (now - it.updatedAt) < TOMBSTONE_TTL_MS }
    }

    private fun pickWinnerItem(a: ShoppingItem, b: ShoppingItem): ShoppingItem {
        return when {
            a.updatedAt > b.updatedAt -> a
            b.updatedAt > a.updatedAt -> b
            a.deleted != b.deleted -> if (a.deleted) a else b
            a.checked != b.checked -> if (a.checked) a else b
            else -> a
        }
    }

    private fun mergeCatalog(
        local: List<ReusableItem>,
        remote: List<ReusableItem>,
        now: Long,
    ): List<ReusableItem> {
        val byId = LinkedHashMap<String, ReusableItem>()
        for (entry in remote) {
            byId[entry.id] = entry
        }
        for (localEntry in local) {
            val remoteEntry = byId[localEntry.id]
            byId[localEntry.id] = if (remoteEntry == null) {
                localEntry
            } else {
                val newer = when {
                    localEntry.updatedAt > remoteEntry.updatedAt -> localEntry
                    remoteEntry.updatedAt > localEntry.updatedAt -> remoteEntry
                    localEntry.deleted != remoteEntry.deleted -> if (localEntry.deleted) localEntry else remoteEntry
                    else -> localEntry
                }
                newer.copy(
                    useCount = maxOf(localEntry.useCount, remoteEntry.useCount),
                    lastUsedAt = maxOf(localEntry.lastUsedAt, remoteEntry.lastUsedAt),
                )
            }
        }
        return byId.values.filter { !it.deleted || (now - it.updatedAt) < TOMBSTONE_TTL_MS }
    }

    private fun mergeCollaborators(
        local: Map<String, CollaboratorPresence>,
        remote: Map<String, CollaboratorPresence>,
    ): Map<String, CollaboratorPresence> {
        val merged = LinkedHashMap<String, CollaboratorPresence>(remote)
        for ((key, value) in local) {
            val existing = merged[key]
            if (existing == null || value.lastSeenAt >= existing.lastSeenAt) {
                merged[key] = value
            }
        }
        return merged
    }
}
