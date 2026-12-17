# Einkaufskörbchen — Native Nextcloud App Installation Guide

This folder (`nextcloud-app/basketsync/`) contains the native **Nextcloud Server App** for Einkaufskörbchen.
It reads and writes the exact same JSON file (`/ShoppingList/family-groceries.json` by default) as the Einkaufskörbchen Android app, using the same conflict-free merge rules—so **Android**, **iPhone/iPad (Safari)**, and **Desktop browsers** all stay in real-time sync without needing an iOS App Store release or sideloading.

---

## Why keep this in the same GitHub repository?

Keeping `nextcloud-app/` inside this repository alongside the Android app is recommended because:
1. Both apps share the exact same JSON schema (`schemaVersion: 1`) and merge logic.
2. You can push everything to GitHub in one click directly from AI Studio.
3. No build step (`npm` or `composer`) is required for the Nextcloud app—just copy the `basketsync/` folder onto your Nextcloud server.

---

## Step 1: Copy `basketsync` to your Nextcloud Server

### Option A: Standard Linux / Bare-Metal Nextcloud
Replace `/var/www/nextcloud` with your Nextcloud installation path:

```bash
# Clone the repo on your server (or copy the folder via scp/rsync)
git clone <YOUR_GITHUB_REPO_URL> basketsync-repo
sudo cp -r basketsync-repo/nextcloud-app/basketsync /var/www/nextcloud/custom_apps/basketsync

# Set web-server ownership (www-data on Debian/Ubuntu, http on Arch, nginx on Alpine)
sudo chown -R www-data:www-data /var/www/nextcloud/custom_apps/basketsync
```

### Option B: Docker (`nextcloud` container)
Copy the `basketsync` folder into your container's `custom_apps` volume (or directly into the running container):

```bash
docker cp nextcloud-app/basketsync <nextcloud-container-name>:/var/www/html/custom_apps/basketsync
docker exec -u 0 <nextcloud-container-name> chown -R www-data:www-data /var/www/html/custom_apps/basketsync
```

*(For Nextcloud AIO, copy into the `nextcloud_aio_nextcloud` container's `/var/www/html/custom_apps/basketsync` or bind-mount `custom_apps`.)*

---

## Step 2: Enable the App in Nextcloud

Either run `occ`:

```bash
# Bare-metal:
sudo -u www-data php /var/www/nextcloud/occ app:enable basketsync

# Or Docker:
docker exec -u www-data <nextcloud-container-name> php occ app:enable basketsync
```

Or open Nextcloud in your browser as an administrator, go to **Apps → Organization** (or **Disabled apps**), and click **Enable** next to **Einkaufskörbchen**.

> **Note:** If Nextcloud warns that the app is not digitally signed (because it is self-hosted from GitHub), you can allow local custom apps or inspect/sign it with your own Nextcloud app certificate.

---

## Step 3: Family Sharing (Android + iPhone / iPad)

1. In Nextcloud **Files**, create a shared folder (for example `/ShoppingList`) and share it with your family members (with **Can edit** permission).
2. Make sure every family member uses the **same file path** (e.g. `/ShoppingList/family-groceries.json`):
   - **On Android (Einkaufskörbchen app):** Set *Shared List File Path* in the **Nextcloud** tab.
   - **On iPhone / iPad / Desktop (Nextcloud Einkaufskörbchen app):** Click **Settings** in the Einkaufskörbchen top bar and verify the same path.

---

## Step 4: Use like a Native App on iPhone / iPad (No App Store Needed)

1. Open your Nextcloud server in **Safari** on the iPhone or iPad and log in.
2. Tap the **Einkaufskörbchen** icon in the Nextcloud top navigation bar.
3. Tap the Safari **Share** button (`□↑`) → **Add to Home Screen**.
4. Einkaufskörbchen now launches from the iPhone home screen with full touch support, English/German language switching, and real-time sync with your Android devices.
