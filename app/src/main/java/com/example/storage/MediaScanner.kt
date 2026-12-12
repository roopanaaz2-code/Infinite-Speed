package com.example.storage

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.model.FileCategory
import com.example.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lists the phone's media so it can be shared.
 *
 * Why files used to show on some phones and not others:
 *  - the old queries put "LIMIT n" inside the sortOrder string; several
 *    OEM MediaProviders reject that and the whole query failed silently,
 *    leaving an empty list. We now sort only and cap rows while reading.
 *  - getColumnIndexOrThrow() aborted the whole list if one column was
 *    missing on a device. Columns are now read defensively, row by row,
 *    so one bad row can never hide everything else.
 *  - caps were tiny (100 videos / 100 audio), so on phones with many files
 *    most media simply never appeared.
 */
class MediaScanner(private val context: Context) {

    companion object {
        /** Runtime permissions that make media visible, per Android version. */
        fun mediaPermissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                // Lets the user grant / extend "selected photos only" access.
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        fun hasAnyMediaAccess(context: Context): Boolean =
            mediaPermissions().any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }

        fun hasFullMediaAccess(context: Context): Boolean {
            val needed = when {
                Build.VERSION.SDK_INT >= 33 -> arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
                )
                else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            return needed.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    suspend fun queryFilesByCategory(category: FileCategory, query: String = ""): List<FileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<FileItem>()
        when (category) {
            FileCategory.ALL -> {
                results.addAll(queryPhotos())
                results.addAll(queryVideos())
                results.addAll(queryAudio())
                results.addAll(queryDocuments())
                results.addAll(queryArchives())
                results.addAll(queryInstalledApps())
            }
            FileCategory.PHOTO -> results.addAll(queryPhotos())
            FileCategory.VIDEO -> results.addAll(queryVideos())
            FileCategory.AUDIO -> results.addAll(queryAudio())
            FileCategory.DOCUMENT -> results.addAll(queryDocuments())
            FileCategory.APP -> results.addAll(queryInstalledApps())
            FileCategory.ARCHIVE -> results.addAll(queryArchives())
            FileCategory.OTHER -> results.addAll(queryDocuments())
        }

        // Same file can arrive via Files + Downloads collections: show it once.
        val deduped = results.distinctBy { it.path }
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            deduped.filter { it.name.lowercase().contains(q) }
        } else {
            deduped
        }
    }

    private fun queryPhotos() = queryMedia(
        uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        category = FileCategory.PHOTO, idPrefix = "photo",
        fallbackMime = "image/jpeg", limit = 2000
    )

    private fun queryVideos() = queryMedia(
        uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        category = FileCategory.VIDEO, idPrefix = "video",
        fallbackMime = "video/mp4", limit = 1000
    )

    private fun queryAudio() = queryMedia(
        uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        category = FileCategory.AUDIO, idPrefix = "audio",
        fallbackMime = "audio/mpeg", limit = 1000
    )

    private fun queryDocuments(): List<FileItem> {
        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE ? OR " +
                "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE ? OR " +
                "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE ? OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pdf' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.doc' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.docx' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.xls' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.xlsx' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.ppt' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pptx' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.txt'"
        val args = arrayOf("application/pdf%", "application/msword%", "text/%")
        val fromFiles = queryMedia(
            uri = MediaStore.Files.getContentUri("external"),
            category = FileCategory.DOCUMENT, idPrefix = "doc",
            fallbackMime = "application/octet-stream", limit = 1000,
            selection = selection, selectionArgs = args
        )
        return (fromFiles + queryDownloads(FileCategory.DOCUMENT, "docdl")).distinctBy { it.path }
    }

    private fun queryArchives(): List<FileItem> {
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.zip' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.rar' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.7z' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.tar' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.tar.gz' OR " +
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.apk'"
        val fromFiles = queryMedia(
            uri = MediaStore.Files.getContentUri("external"),
            category = FileCategory.ARCHIVE, idPrefix = "archive",
            fallbackMime = "application/zip", limit = 500,
            selection = selection
        )
        return (fromFiles + queryDownloads(FileCategory.ARCHIVE, "archdl")).distinctBy { it.path }
    }

    /** Downloaded files (incl. files this app received) on Android 10+. */
    private fun queryDownloads(category: FileCategory, idPrefix: String): List<FileItem> {
        if (Build.VERSION.SDK_INT < 29) return emptyList()
        val all = queryMedia(
            uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            category = category, idPrefix = idPrefix,
            fallbackMime = "application/octet-stream", limit = 500
        )
        val docExt = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt")
        val arcExt = setOf("zip", "rar", "7z", "tar", "gz", "apk")
        val wanted = if (category == FileCategory.ARCHIVE) arcExt else docExt
        return all.filter { it.name.substringAfterLast('.', "").lowercase() in wanted }
    }

    private fun queryMedia(
        uri: Uri,
        category: FileCategory,
        idPrefix: String,
        fallbackMime: String,
        limit: Int,
        selection: String? = null,
        selectionArgs: Array<String>? = null
    ): List<FileItem> {
        val list = mutableListOf<FileItem>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        // Sort only: no LIMIT in sortOrder (some OEM providers reject it and
        // return nothing). The cap is applied while reading rows instead.
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        queryCursor(uri, projection, selection, selectionArgs, sortOrder) { cursor ->
            if (list.size >= limit) return@queryCursor
            val id = cursor.longOrNull(MediaStore.MediaColumns._ID) ?: return@queryCursor
            val name = cursor.stringOrNull(MediaStore.MediaColumns.DISPLAY_NAME)
                ?.takeIf { it.isNotBlank() } ?: "${idPrefix}_$id"
            val reportedSize = cursor.longOrNull(MediaStore.MediaColumns.SIZE) ?: 0L
            val mime = cursor.stringOrNull(MediaStore.MediaColumns.MIME_TYPE)
                ?.takeIf { it.isNotBlank() } ?: fallbackMime
            val date = (cursor.longOrNull(MediaStore.MediaColumns.DATE_MODIFIED) ?: 0L) * 1000L
            val contentUri = ContentUris.withAppendedId(uri, id).toString()
            list.add(
                FileItem(
                    id = "${idPrefix}_$id",
                    name = name,
                    path = contentUri,
                    size = resolveContentSize(contentUri, reportedSize),
                    mimeType = mime,
                    category = category,
                    dateModified = date
                )
            )
        }
        return list
    }

    private fun Cursor.longOrNull(column: String): Long? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) runCatching { getLong(index) }.getOrNull() else null
    }

    private fun Cursor.stringOrNull(column: String): String? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) runCatching { getString(index) }.getOrNull() else null
    }

    private fun resolveContentSize(uriString: String, reportedSize: Long): Long {
        if (reportedSize > 0L) return reportedSize
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(uriString), "r")?.use { it.length }
        }.getOrNull()?.takeIf { it > 0L } ?: 0L
    }

    fun queryInstalledApps(): List<FileItem> {
        val pm = context.packageManager
        val apps = runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }
            .getOrDefault(emptyList())
        val list = mutableListOf<FileItem>()
        for (app in apps) {
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
            if ((!isSystem || isUpdatedSystem) && launchIntent != null) {
                val apkFile = File(app.publicSourceDir ?: app.sourceDir ?: "")
                if (apkFile.exists() && apkFile.canRead()) {
                    val label = pm.getApplicationLabel(app).toString()
                    list.add(
                        FileItem(
                            id = "app_${app.packageName}",
                            name = "$label.apk",
                            path = apkFile.absolutePath,
                            size = apkFile.length(),
                            mimeType = "application/vnd.android.package-archive",
                            category = FileCategory.APP,
                            packageName = app.packageName,
                            dateModified = apkFile.lastModified()
                        )
                    )
                }
            }
        }
        return list.sortedBy { it.name.lowercase() }
    }

    private inline fun queryCursor(
        uri: Uri,
        projection: Array<String>,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
        action: (Cursor) -> Unit
    ) {
        try {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                while (cursor.moveToNext()) {
                    // One unreadable row must not hide every other file.
                    runCatching { action(cursor) }
                }
            }
        } catch (_: Exception) {
            // Permission denied / provider unavailable on this device:
            // return what we have; the UI offers re-grant + file browser.
        }
    }

    data class StorageInfo(
        val totalBytes: Long,
        val availableBytes: Long,
        val usedBytes: Long,
        val usedPercent: Float
    ) {
        val formattedUsed: String = formatBytes(usedBytes)
        val formattedTotal: String = formatBytes(totalBytes)
        val formattedAvailable: String = formatBytes(availableBytes)

        private fun formatBytes(bytes: Long): String {
            if (bytes <= 0) return "0 GB"
            val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
            return String.format(java.util.Locale.US, "%.1f GB", gb)
        }
    }

    fun getStorageStats(): StorageInfo {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.blockCountLong * stat.blockSizeLong
            val available = stat.availableBlocksLong * stat.blockSizeLong
            val used = total - available
            val percent = if (total > 0) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
            StorageInfo(total, available, used, percent)
        } catch (_: Exception) {
            StorageInfo(64L * 1024 * 1024 * 1024, 32L * 1024 * 1024 * 1024, 32L * 1024 * 1024 * 1024, 0.5f)
        }
    }
}
