package com.example.storage

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Small persisted settings (profile + save location) backed by
 * SharedPreferences. No extra dependency needed.
 */
object AppSettings {
    private const val PREFS = "infinite_speed_settings"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_SAVE_TREE_URI = "save_tree_uri"
    private const val KEY_SAVE_LABEL = "save_label"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun deviceName(context: Context): String? =
        prefs(context).getString(KEY_DEVICE_NAME, null)?.takeIf { it.isNotBlank() }

    fun setDeviceName(context: Context, name: String) {
        prefs(context).edit().putString(KEY_DEVICE_NAME, name.trim()).apply()
    }

    fun avatarFile(context: Context): File = File(context.filesDir, "avatar.jpg")
    fun avatarThumbFile(context: Context): File = File(context.filesDir, "avatar_thumb.jpg")
    fun hasAvatar(context: Context): Boolean = avatarThumbFile(context).exists()

    /** User-chosen save folder (SAF tree uri), e.g. on an SD card. */
    fun saveTreeUri(context: Context): Uri? =
        prefs(context).getString(KEY_SAVE_TREE_URI, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun saveLabel(context: Context): String =
        prefs(context).getString(KEY_SAVE_LABEL, null) ?: "Downloads/InfiniteSpeed (default)"

    fun setSaveLocation(context: Context, treeUri: Uri?, label: String) {
        prefs(context).edit()
            .putString(KEY_SAVE_TREE_URI, treeUri?.toString())
            .putString(KEY_SAVE_LABEL, label)
            .apply()
    }
}
