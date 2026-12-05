package com.example.core.common

enum class SyncStatus(val label: String) {
    LOCAL_ONLY("Saved locally"),
    PENDING_SYNC("Sync pending"),
    SYNCED("Synced"),
    SYNC_FAILED("Sync failed");

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: LOCAL_ONLY
    }
}
