# Einkaufskörbchen

A clean, modern collaborative grocery & shopping list built for **Android (including AOSP devices)** and synced directly with your own **Nextcloud** server—with a companion native **Nextcloud server app** in [`nextcloud-app/`](nextcloud-app/INSTALLATION.md) so iPhone, iPad, and desktop family members can edit the exact same list simultaneously.

---

## Features

- **Nextcloud WebDAV Sync:** Stores your shopping list directly on your Nextcloud server (no third-party cloud or local offline database required).
- **Real-Time Family Collaboration:** Live polling with conflict-free merging lets multiple family members add, edit, and check off items at the same time without overwriting each other.
- **Reusable Items (Pantry):** Every grocery item you add is saved to a reusable catalog for one-tap re-adding on future shopping trips—no re-typing staples.
- **Categories & Quantities:** Smart automatic categorization (Produce, Dairy & Eggs, Bakery, Pantry, etc.) plus inline `−` / `+` quantity steppers and custom units.
- **Adaptive UI:** Designed for both phones (bottom navigation bar) and tablets/desktops (navigation rail + side-by-side shopping list and reusable pantry panes).
- **Bilingual (English & German):** Lightweight APK with only `en` and `de` resources packaged, automatic system language detection, and an in-app language switcher (**System Default**, **English**, **Deutsch**).

---

## Repository Structure

```text
.
├── app/                   # Android app (Kotlin + Jetpack Compose + Material 3)
├── nextcloud-app/         # Companion native Nextcloud server app (PHP + JS/CSS)
│   ├── basketsync/        # Copy into Nextcloud's custom_apps/ directory
│   └── INSTALLATION.md    # Setup guide for Nextcloud servers & iPhone Safari
├── README.md              # User & installation guide (this file)
└── DEVELOPER.md           # Architecture, sync protocol, and customization guide
```

---

## How to Install (Android / AOSP)

### Option 1: Install a Prebuilt APK
1. Download the `.apk` (from Google AI Studio's settings menu or your GitHub build/release).
2. Transfer the `.apk` to your Android / AOSP device.
3. Open the `.apk` on the device and tap **Install** (if prompted, allow **Install unknown apps** for your file manager or browser).
   - Or install over USB with ADB:
     ```bash
     adb install app-debug.apk
     ```

### Option 2: Build from Source
Requirements: JDK 17+ and Android SDK (API 36).

```bash
# Build debug APK
./gradlew :app:assembleDebug
```
The output APK will be generated under `app/build/outputs/apk/debug/`.

### Companion App for iPhone / iPad / Web
To let Apple family members edit the same list natively inside Nextcloud (and pin it to their iPhone home screen via Safari), follow [`nextcloud-app/INSTALLATION.md`](nextcloud-app/INSTALLATION.md).

---

## How to Use

### 1. Connect to Your Nextcloud Server
1. Open **Einkaufskörbchen** on your Android device.
2. Enter your **Nextcloud Server URL** (e.g., `https://cloud.example.com`).
3. Sign in using either:
   - **Sign in via Browser (Nextcloud):** Opens your Nextcloud login page and automatically creates an App Password, **or**
   - **Username + App Password:** Generate an App Password in Nextcloud under *Personal Settings → Security → Devices & sessions*.
4. Set your **Shared List File Path** (default: `/ShoppingList/family-groceries.json`) and **Your Name** (shown on items you add/check off).
5. Tap **Connect & Sync**.

### 2. Share with Family Members
1. Open **Nextcloud Files** in your browser and share the folder containing the list (e.g. `/ShoppingList`) with your family members (**Can edit** permission).
2. Have each family member install Einkaufskörbchen (or open the Nextcloud web app) and set the same **Shared List File Path** (e.g. `/ShoppingList/family-groceries.json`).
3. Changes appear automatically every few seconds (adjustable under **Nextcloud → Live Sync Interval**).

### 3. Daily Shopping Workflow
- **Quick Add:** Type an item name (e.g., `Oat Milk` or `Hafermilch`) and press Enter/Add—Einkaufskörbchen guesses its category automatically and saves it for future reuse.
- **Detailed Add / Edit:** Tap the tune icon next to the input (or tap any existing item) to change quantity, unit, category, or notes.
- **Check Off & Reuse:** Tap the circle next to an item to move it to **In Cart / Im Wagen**. Tap **Reuse** to uncheck all cart items for another trip, or **Clear** to remove them from the active list while keeping them in **Reusable Items**.
- **One-Tap Reuse:** Use the quick suggestion chips under the search bar or open the **Reusable Items** (*Vorrat & Favoriten*) tab/pane to star favorites and tap **Add** (`+`) to put staples right back onto the list.
- **Language:** Switch between **System Default**, **English**, and **Deutsch** anytime in the **Nextcloud** tab.
