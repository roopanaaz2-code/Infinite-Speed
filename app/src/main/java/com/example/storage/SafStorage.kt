package com.example.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream

/**
 * Writing received files into a user-chosen SAF folder (phone storage,
 * SD card or any folder picked with OpenDocumentTree), recreating the
 * shared folder structure inside it. Uses only platform DocumentsContract
 * APIs, no extra dependency.
 */
object SafStorage {

    /** Returns the created document uri, or null if the folder is not writable. */
    fun writeFile(
        context: Context,
        treeUri: Uri,
        relativePath: String?,
        fileName: String,
        mimeType: String,
        input: InputStream
    ): Uri? {
        return try {
            val resolver = context.contentResolver
            var parentDocId = DocumentsContract.getTreeDocumentId(treeUri)

            // Recreate sub-folders from the relative path (already sanitized).
            val folders = relativePath
                ?.substringBeforeLast("/", "")
                ?.split("/")
                ?.filter { it.isNotBlank() && it != "." && it != ".." }
                ?: emptyList()
            for (folder in folders) {
                parentDocId = findOrCreateDir(context, treeUri, parentDocId, folder) ?: return null
            }

            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val uniqueName = uniqueChildName(context, treeUri, parentDocId, fileName)
            val docUri = DocumentsContract.createDocument(
                resolver, parentUri,
                mimeType.ifBlank { "application/octet-stream" },
                uniqueName
            ) ?: return null

            resolver.openOutputStream(docUri)?.use { out ->
                input.copyTo(out, 128 * 1024)
            } ?: return null
            docUri
        } catch (_: Exception) {
            null
        }
    }

    private fun findOrCreateDir(context: Context, treeUri: Uri, parentDocId: String, name: String): String? {
        findChild(context, treeUri, parentDocId, name)?.let { return it }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(
            context.contentResolver, parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR, name
        ) ?: return null
        return DocumentsContract.getDocumentId(created)
    }

    private fun findChild(context: Context, treeUri: Uri, parentDocId: String, name: String): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        return try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == name) return@use cursor.getString(0)
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun uniqueChildName(context: Context, treeUri: Uri, parentDocId: String, fileName: String): String {
        if (findChild(context, treeUri, parentDocId, fileName) == null) return fileName
        val base = fileName.substringBeforeLast(".")
        val ext = if (fileName.contains(".")) ".${fileName.substringAfterLast(".")}" else ""
        var counter = 1
        while (findChild(context, treeUri, parentDocId, "${base}_$counter$ext") != null) counter++
        return "${base}_$counter$ext"
    }
}
