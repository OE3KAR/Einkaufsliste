package com.example.data

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    GERMAN("de");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: SYSTEM
    }
}

data class NextcloudConfig(
    val serverUrl: String = "",
    val username: String = "",
    val appPassword: String = "",
    val remoteFilePath: String = DEFAULT_REMOTE_PATH,
    val displayName: String = "",
    val pollIntervalSeconds: Int = DEFAULT_POLL_INTERVAL_SECONDS,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && appPassword.isNotBlank()

    val effectiveDisplayName: String
        get() = displayName.trim().ifBlank { username.trim() }

    val normalizedServerUrl: String
        get() {
            val trimmed = serverUrl.trim().trimEnd('/')
            return if (trimmed.isBlank()) {
                ""
            } else if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }

    val normalizedRemotePath: String
        get() {
            val cleaned = remoteFilePath.trim().ifBlank { DEFAULT_REMOTE_PATH }
            val withLeadingSlash = if (cleaned.startsWith("/")) cleaned else "/$cleaned"
            return if (withLeadingSlash.endsWith(".json", ignoreCase = true)) {
                withLeadingSlash
            } else {
                "$withLeadingSlash.json"
            }
        }

    companion object {
        const val DEFAULT_REMOTE_PATH = "/ShoppingList/family-groceries.json"
        const val DEFAULT_POLL_INTERVAL_SECONDS = 4
    }
}
