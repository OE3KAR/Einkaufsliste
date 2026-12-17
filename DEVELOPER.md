# Einkaufskörbchen Developer Guide

This document explains the architecture, sync protocol, data contracts, and customization points of **Einkaufskörbchen** so developers can easily modify, extend, or debug both the Android client and its companion Nextcloud server app.

---

## 1. Architecture Overview

Einkaufskörbchen uses a clean **MVVM + Repository** architecture on Android with **no local list database**—Nextcloud WebDAV is the single source of truth for list state, while **Jetpack DataStore Preferences** persists only connection settings and user preferences.

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host + BasketSyncTheme
├── data/
│   ├── NextcloudConfig.kt           # Connection config, URL/path normalization, AppLanguage
│   └── ConfigStore.kt               # DataStore Preferences wrapper
├── model/
│   └── ShoppingModels.kt            # ShoppingListDocument, ShoppingItem, ReusableItem,
│                                    # GroceryCategory, GroceryUnits, SmartCategoryClassifier
├── sync/
│   ├── NextcloudWebDavClient.kt     # OkHttp WebDAV client (PROPFIND, MKCOL, GET, PUT, Login Flow v2)
│   ├── ListMergeEngine.kt           # Deterministic CRDT / Last-Write-Wins merge engine
│   └── ShoppingRepository.kt        # Sync mutex, ETag tracking, 412 conflict retry, mutations
└── ui/
    ├── ShoppingViewModel.kt         # StateFlow composition, polling loop, localized toasts
    ├── BasketSyncApp.kt             # Adaptive layout (Compact/Medium/Expanded) + runtime locale
    ├── components/
    │   ├── CategoryUi.kt            # Category icons/colors, filter chips, live sync pill, avatars
    │   └── ItemDialogs.kt           # Add/edit dialogs for list items, pantry items, rename list
    ├── screens/
    │   ├── ShoppingListPane.kt      # Quick-add, suggestions, category grouping, cart section
    │   ├── PantryPane.kt            # Reusable item catalog search, favorites, one-tap reuse
    │   └── NextcloudConnectScreen.kt# Login Flow v2, App Password setup, language & sync settings
    └── theme/
        ├── Color.kt                 # Light/dark Fresh Market Editorial color tokens
        ├── Type.kt                  # Bundled Fraunces + Plus Jakarta Sans typography
        └── Theme.kt                 # Material 3 ColorScheme + Shapes
```

---

## 2. Shared JSON Document Contract (`schemaVersion: 1`)

Both the Android app and `nextcloud-app/basketsync` read and write the exact same JSON file on Nextcloud (default `/ShoppingList/family-groceries.json`):

```json
{
  "schemaVersion": 1,
  "listName": "Family Groceries",
  "items": [
    {
      "id": "uuid-string",
      "name": "Oat Milk",
      "quantity": 2.0,
      "unit": "L",
      "category": "DAIRY",
      "checked": false,
      "note": "Barista",
      "catalogId": "item_oat_milk",
      "updatedAt": 1797529500000,
      "updatedBy": "Alex",
      "deleted": false
    }
  ],
  "catalog": [
    {
      "id": "item_oat_milk",
      "name": "Oat Milk",
      "defaultQuantity": 2.0,
      "defaultUnit": "L",
      "category": "DAIRY",
      "defaultNote": "Barista",
      "isFavorite": true,
      "useCount": 5,
      "lastUsedAt": 1797529500000,
      "updatedAt": 1797529500000,
      "deleted": false
    }
  ],
  "collaborators": {
    "alex": {
      "userId": "alex",
      "displayName": "Alex",
      "lastSeenAt": 1797529500000
    }
  },
  "lastModifiedAt": 1797529500000
}
```

### Important Design Invariants
- **Soft Deletes (Tombstones):** Deleting an item sets `deleted = true` and updates `updatedAt`. Do **not** immediately remove deleted items from `items`/`catalog`, otherwise another offline or concurrently polling client would re-introduce the deleted item on merge. `ListMergeEngine` (and `ListMergeService.php`) automatically prune tombstones older than **30 days**.
- **Catalog IDs:** Reusable items use deterministic IDs (`StarterCatalog.normalizeCatalogId`) so adding `"Oat Milk"` on two devices maps to the same catalog entry.

---

## 3. Real-Time Sync & Concurrency Protocol

1. **Efficient Polling (`NextcloudWebDavClient.fetchDocument`):**
   - `ShoppingViewModel` polls every `pollIntervalSeconds` (default `4s`).
   - Requests include `If-None-Match: <lastKnownEtag>`. If unchanged on Nextcloud, the server replies `304 Not Modified` with zero JSON payload.
   - If the remote file does not exist (`404 Not Found`), `ShoppingRepository` creates parent directories via WebDAV `MKCOL` and uploads a starter document with `If-None-Match: *`.
2. **Optimistic Local Updates + Atomic Write (`ShoppingRepository.mutateAndSync`):**
   - User taps immediately update `_document` in memory so the UI feels instant.
   - A `Mutex` (`syncMutex`) serializes uploads and polls.
   - `PUT` sends `If-Match: <lastKnownEtag>`.
   - If another family member wrote to Nextcloud first, Nextcloud returns **`412 Precondition Failed`**. `ShoppingRepository` automatically fetches the latest remote JSON, merges local and remote documents via `ListMergeEngine.merge()`, and retries `PUT` (up to 3 times).
3. **Deterministic Merge Rules (`ListMergeEngine.kt`):**
   - `items`: Matched by `id`. Higher `updatedAt` wins. On equal timestamps, `deleted = true` and `checked = true` break ties deterministically so states never oscillate.
   - `catalog`: Matched by `id`. Newer `updatedAt` wins for metadata, while `useCount` and `lastUsedAt` take `max(...)` across both copies.
   - `collaborators`: Matched by `userId`, keeping the latest `lastSeenAt`.
4. **Authentication:**
   - Supports **Nextcloud Login Flow v2** (`POST /index.php/login/v2` + polling) and manual **Username + App Password** over HTTP Basic Auth.
   - Connection checks use WebDAV `PROPFIND` (`Depth: 0`) on `/remote.php/dav/files/<username>/`.

---

## 4. How to Tweak & Extend the App

### Add or Edit Categories & Auto-Classification
1. Add/update the enum entry in `GroceryCategory` inside `app/src/main/java/com/example/model/ShoppingModels.kt`.
2. Add its display string to `app/src/main/res/values/strings.xml` and `values-de/strings.xml`.
3. Map its icon and color in `CategoryUi.kt` (`icon()`, `accentColor()`) and `Color.kt`.
4. Add keywords (English & German) to `SmartCategoryClassifier.rules`. *(Note: keywords of 3 characters or fewer are matched by whole word token to avoid substring collisions such as `"ei"` inside `"Sauerteig"`.)*
5. Mirror the category key/keywords in `nextcloud-app/basketsync/js/basketsync.js` (`CATEGORY_ORDER`, `CATEGORY_RULES`, `I18N`).

### Customize Theme, Colors, or Fonts
- **Palette:** Edit `app/src/main/java/com/example/ui/theme/Color.kt` and `Theme.kt`.
- **Fonts:** Bundled `.ttf` files live in `app/src/main/res/font/` (`fraunces.ttf` and `plus_jakarta_sans.ttf`) and are wired in `Type.kt`.
- **Adaptive Breakpoints:** `BasketSyncApp.kt` switches layouts based on container `maxWidth`:
  - `< 600.dp`: `COMPACT` (bottom `NavigationBar`)
  - `600.dp .. 839.dp`: `MEDIUM` (side `NavigationRail`)
  - `>= 840.dp`: `EXPANDED` (side `NavigationRail` + two-pane Shopping List & Reusable Items)

### Add Another Language
1. Add the locale code to `androidResources.localeFilters` in `app/build.gradle.kts` (currently `listOf("en", "de")` to keep APK size small).
2. Register it in `app/src/main/res/xml/locales_config.xml`.
3. Add `app/src/main/res/values-<lang>/strings.xml`.
4. Add the enum value to `AppLanguage` in `NextcloudConfig.kt` and a chip in `NextcloudConnectScreen.kt`.

---

## 5. Testing

All unit and Compose UI tests run locally on the JVM (no Android Emulator or ADB required) using JUnit 4 and Robolectric:

```bash
./gradlew :app:testDebugUnitTest
```

Test suites in `app/src/test/java/com/example/`:
- `ShoppingSyncTests.kt`: `ListMergeEngine` conflict resolution, `ShoppingDocumentMutations` catalog reuse, `SmartCategoryClassifier` (English & German), and WebDAV URL normalization.
- `ShoppingUiRobolectricTest.kt`: Compose UI tests for `ShoppingListPane` and `PantryPane`, including `@Config(sdk = [36], qualifiers = "de")` German locale verification.
- `ExampleRobolectricTest.kt`: Basic resource sanity check.
