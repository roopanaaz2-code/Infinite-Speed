package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import com.example.storage.MediaScanner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.FileCategory
import com.example.model.FileItem
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.SortOption
import com.example.ui.theme.BlueNeon
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DarkNavyCard
import com.example.ui.theme.DarkNavySurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun SendFilePickerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentCategory by viewModel.currentCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val browserFiles by viewModel.browserFiles.collectAsState()
    val isLoading by viewModel.isLoadingFiles.collectAsState()
    val selectedFiles by viewModel.selectedFiles.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Re-scan every time this screen opens (permission may have just been
    // granted, or new files may have arrived since the app started).
    LaunchedEffect(Unit) { viewModel.refreshFiles() }

    var permissionTick by remember { mutableIntStateOf(0) }
    val hasFullMediaAccess = remember(permissionTick) { MediaScanner.hasFullMediaAccess(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionTick++
        viewModel.refreshFiles()
    }
    // System file browser: works on every phone and Android version, even
    // with no media permission at all. Selected files go straight to the cart.
    val browseLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        val items = uris.mapNotNull { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            var name = uri.lastPathSegment ?: "file"
            var size = 0L
            runCatching {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val ni = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0) cursor.getString(ni)?.takeIf { it.isNotBlank() }?.let { name = it }
                        if (si >= 0 && !cursor.isNull(si)) size = cursor.getLong(si)
                    }
                }
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val category = when {
                mime.startsWith("image/") -> FileCategory.PHOTO
                mime.startsWith("video/") -> FileCategory.VIDEO
                mime.startsWith("audio/") -> FileCategory.AUDIO
                mime == "application/vnd.android.package-archive" -> FileCategory.APP
                else -> FileCategory.DOCUMENT
            }
            FileItem(
                id = "browse_${uri.hashCode()}_$name",
                name = name, path = uri.toString(), size = size,
                mimeType = mime, category = category, isSelected = true
            )
        }
        viewModel.addExternalFiles(items)
    }
    // Folder sharing: pick a whole folder, structure is preserved on the
    // receiving phone (relative paths are sent with each file).
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val items = enumerateFolder(context, treeUri)
            viewModel.addExternalFiles(items)
        }
    }

    val categories = listOf(
        FileCategory.ALL,
        FileCategory.PHOTO,
        FileCategory.VIDEO,
        FileCategory.AUDIO,
        FileCategory.DOCUMENT,
        FileCategory.APP,
        FileCategory.ARCHIVE
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navigation & Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Select Files to Send",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row {
                    IconButton(onClick = { viewModel.selectAllFiles() }) {
                        Icon(
                            imageVector = Icons.Default.SelectAll,
                            contentDescription = "Select All",
                            tint = CyanElectric
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Sort",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Date (Newest First)") },
                                onClick = {
                                    viewModel.setSortOption(SortOption.DATE_DESC)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Size (Largest First)") },
                                onClick = {
                                    viewModel.setSortOption(SortOption.SIZE_DESC)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Name (A to Z)") },
                                onClick = {
                                    viewModel.setSortOption(SortOption.NAME_ASC)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("file_search_input"),
                placeholder = { Text("Search files, videos, APKs...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanElectric,
                    unfocusedBorderColor = Color(0xFF2D3E66),
                    focusedContainerColor = DarkNavyCard,
                    unfocusedContainerColor = DarkNavyCard
                ),
                singleLine = true
            )

            // Media permission help + universal file browser.
            // Without full access Android hides most photos/videos/audio,
            // which is why lists looked empty on some phones.
            if (!hasFullMediaAccess) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Allow photo, video & audio access so all your files show here on this phone.",
                            fontSize = 13.sp, color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { permissionLauncher.launch(MediaScanner.mediaPermissions()) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Allow Access", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Button(
                                onClick = { browseLauncher.launch(arrayOf("*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkNavySurfaceVariant),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Browse Files", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Button(
                                onClick = { folderLauncher.launch(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkNavySurfaceVariant),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Send Folder", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Button(
                        onClick = { folderLauncher.launch(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkNavySurfaceVariant),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Send Folder", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = { browseLauncher.launch(arrayOf("*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkNavySurfaceVariant),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Browse Files", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            // Category Tab Row
            ScrollableTabRow(
                selectedTabIndex = categories.indexOf(currentCategory).coerceAtLeast(0),
                edgePadding = 16.dp,
                containerColor = Color.Transparent,
                contentColor = CyanElectric,
                divider = {}
            ) {
                categories.forEach { cat ->
                    val selected = cat == currentCategory
                    Tab(
                        selected = selected,
                        onClick = { viewModel.setCategory(cat) },
                        text = {
                            Text(
                                text = cat.displayName,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) CyanElectric else TextMuted
                            )
                        }
                    )
                }
            }

            // File items list
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CyanElectric)
                }
            } else if (browserFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No files found in ${currentCategory.displayName}",
                            color = TextMuted,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { browseLauncher.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Browse Files on this Phone", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp)
                ) {
                    items(browserFiles, key = { it.id }) { file ->
                        val isSelected = selectedFiles.containsKey(file.id)
                        FileItemRow(
                            file = file,
                            isSelected = isSelected,
                            onToggle = { viewModel.toggleFileSelection(file) }
                        )
                    }
                }
            }
        }

        // Floating Bottom Cart / Send Action Bar
        if (selectedFiles.isNotEmpty()) {
            val totalBytes = selectedFiles.values.sumOf { it.size }
            val formattedTotal = formatBytes(totalBytes)

            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(CyanElectric, BlueNeon)))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${selectedFiles.size} selected",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextWhite
                        )
                        Text(
                            text = "Total: $formattedTotal",
                            fontSize = 12.sp,
                            color = CyanElectric
                        )
                    }

                    Button(
                        onClick = { viewModel.navigateTo(Screen.RADAR_DISCOVERY) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("proceed_send_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Next",
                                color = Color(0xFF080D1A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color(0xFF080D1A),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileItemRow(
    file: FileItem,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("file_item_${file.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF1E2E4E) else DarkNavyCard
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Thumbnail or Category Icon
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DarkNavySurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (file.category == FileCategory.PHOTO || file.category == FileCategory.VIDEO) {
                        AsyncImage(
                            model = file.path,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = getCategoryIcon(file.category),
                            contentDescription = null,
                            tint = getCategoryColor(file.category),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = file.name,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${file.formattedSize} • ${file.category.displayName}",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = CyanElectric,
                    checkmarkColor = Color(0xFF080D1A),
                    uncheckedColor = TextMuted
                )
            )
        }
    }
}

fun getCategoryIcon(category: FileCategory): ImageVector {
    return when (category) {
        FileCategory.PHOTO -> Icons.Default.Image
        FileCategory.VIDEO -> Icons.Default.Videocam
        FileCategory.AUDIO -> Icons.Default.Audiotrack
        FileCategory.DOCUMENT -> Icons.Default.Description
        FileCategory.APP -> Icons.Default.PhoneAndroid
        FileCategory.ARCHIVE -> Icons.Default.FolderZip
        else -> Icons.Default.Description
    }
}

fun getCategoryColor(category: FileCategory): Color {
    return when (category) {
        FileCategory.PHOTO -> Color(0xFFFF5252)
        FileCategory.VIDEO -> Color(0xFFFF9100)
        FileCategory.AUDIO -> Color(0xFF00E676)
        FileCategory.DOCUMENT -> Color(0xFF2979FF)
        FileCategory.APP -> Color(0xFF00E5FF)
        FileCategory.ARCHIVE -> Color(0xFF7C4DFF)
        else -> CyanElectric
    }
}

fun formatBytes(bytes: Long): String = com.example.util.FormatUtils.formatBytes(bytes)


/** Recursively list a SAF folder, keeping each file's relative path. */
private fun enumerateFolder(context: android.content.Context, treeUri: Uri): List<FileItem> {
    val results = mutableListOf<FileItem>()
    val rootDocId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (_: Exception) {
        return emptyList()
    }
    val rootName = documentName(context, treeUri, rootDocId) ?: "Folder"

    fun walk(parentDocId: String, prefix: String, depth: Int) {
        if (depth > 10 || results.size >= 500) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext() && results.size < 500) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: "application/octet-stream"
                    val size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                    val relative = "$prefix/$name"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(docId, relative, depth + 1)
                    } else {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val category = when {
                            mime.startsWith("image/") -> FileCategory.PHOTO
                            mime.startsWith("video/") -> FileCategory.VIDEO
                            mime.startsWith("audio/") -> FileCategory.AUDIO
                            mime == "application/vnd.android.package-archive" -> FileCategory.APP
                            else -> FileCategory.DOCUMENT
                        }
                        results.add(
                            FileItem(
                                id = "folder_${docUri.hashCode()}_$relative",
                                name = name,
                                path = docUri.toString(),
                                size = size,
                                mimeType = mime,
                                category = category,
                                isSelected = true,
                                relativePath = relative
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Unreadable sub-folder: skip it, keep the rest.
        }
    }

    walk(rootDocId, rootName, 0)
    return results
}

private fun documentName(context: android.content.Context, treeUri: Uri, docId: String): String? {
    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    return try {
        context.contentResolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}
