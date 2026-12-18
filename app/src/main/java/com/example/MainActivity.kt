package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.example.ui.screens.formatBytes
import com.example.ui.theme.DarkNavyCard
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.example.model.FileCategory
import com.example.model.FileItem
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.screens.ActiveTransferScreen
import com.example.ui.screens.GroupShareScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.RadarDiscoveryScreen
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.SendFilePickerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WebShareScreen
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DarkNavySurface
import com.example.ui.theme.InfiniteSpeedTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingSharedIntent(intent)

        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()

            InfiniteSpeedTheme(darkTheme = isDarkTheme) {
                MainContent(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingSharedIntent(intent)
    }

    private fun handleIncomingSharedIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type

        if (Intent.ACTION_SEND == action && type != null) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            }
            if (uri != null) {
                addSharedUri(uri, type)
            }
        } else if (Intent.ACTION_SEND_MULTIPLE == action && type != null) {
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }
            uris?.forEach { uri ->
                addSharedUri(uri, type)
            }
        }
    }

    private fun addSharedUri(uri: Uri, mimeType: String) {
        val resolver = contentResolver
        var fileName = uri.lastPathSegment ?: "shared_file_${System.currentTimeMillis()}"
        var size = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val category = when {
            mimeType.startsWith("image/") -> FileCategory.PHOTO
            mimeType.startsWith("video/") -> FileCategory.VIDEO
            mimeType.startsWith("audio/") -> FileCategory.AUDIO
            mimeType == "application/vnd.android.package-archive" -> FileCategory.APP
            else -> FileCategory.OTHER
        }
        val item = FileItem(
            id = "shared_${System.currentTimeMillis()}_${fileName.hashCode()}",
            name = fileName,
            path = uri.toString(),
            size = size,
            mimeType = mimeType,
            category = category,
            isSelected = true
        )
        viewModel.toggleFileSelection(item)
        viewModel.navigateTo(Screen.SEND_FILE_PICKER)
    }
}

@Composable
fun MainContent(viewModel: MainViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val context = LocalContext.current
    val statusMessage by viewModel.statusMessage.collectAsState()
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearStatusMessage()
        }
    }
    GlobalRequestDialogs(viewModel)

    // Request necessary runtime permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // The initial scan runs before Android finishes the permission dialog.
        // Refresh now so Photos/Videos/Music and installed APKs become visible immediately.
        viewModel.refreshFiles()
    }

    LaunchedEffect(Unit) {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    // Handle system back navigation
    BackHandler(enabled = currentScreen != Screen.HOME) {
        viewModel.navigateBack()
    }

    val showBottomNav = currentScreen in listOf(
        Screen.HOME,
        Screen.SEND_FILE_PICKER,
        Screen.HISTORY,
        Screen.SETTINGS
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        bottomBar = {
            if (showBottomNav) {
                NavigationBar(
                    containerColor = DarkNavySurface,
                    contentColor = CyanElectric,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("main_bottom_nav")
                ) {
                    NavigationBarItem(
                        selected = currentScreen == Screen.HOME,
                        onClick = { viewModel.navigateTo(Screen.HOME) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF080D1A),
                            selectedTextColor = CyanElectric,
                            indicatorColor = CyanElectric,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                    NavigationBarItem(
                        selected = currentScreen == Screen.SEND_FILE_PICKER,
                        onClick = { viewModel.navigateTo(Screen.SEND_FILE_PICKER) },
                        icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send") },
                        label = { Text("Files") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF080D1A),
                            selectedTextColor = CyanElectric,
                            indicatorColor = CyanElectric,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                    NavigationBarItem(
                        selected = currentScreen == Screen.HISTORY,
                        onClick = { viewModel.navigateTo(Screen.HISTORY) },
                        icon = { Icon(Icons.Default.History, contentDescription = "History") },
                        label = { Text("History") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF080D1A),
                            selectedTextColor = CyanElectric,
                            indicatorColor = CyanElectric,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                    NavigationBarItem(
                        selected = currentScreen == Screen.SETTINGS,
                        onClick = { viewModel.navigateTo(Screen.SETTINGS) },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF080D1A),
                            selectedTextColor = CyanElectric,
                            indicatorColor = CyanElectric,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screenTransition"
            ) { screen ->
                when (screen) {
                    Screen.HOME -> HomeScreen(viewModel = viewModel)
                    Screen.SEND_FILE_PICKER -> SendFilePickerScreen(viewModel = viewModel)
                    Screen.RADAR_DISCOVERY -> RadarDiscoveryScreen(viewModel = viewModel)
                    Screen.RECEIVE -> ReceiveScreen(viewModel = viewModel)
                    Screen.ACTIVE_TRANSFER -> ActiveTransferScreen(viewModel = viewModel)
                    Screen.HISTORY -> HistoryScreen(viewModel = viewModel)
                    Screen.GROUP_SHARE -> GroupShareScreen(viewModel = viewModel)
                    Screen.WEB_SHARE -> WebShareScreen(viewModel = viewModel)
                    Screen.SETTINGS -> SettingsScreen(viewModel = viewModel)
                    Screen.TROUBLESHOOTING -> SettingsScreen(viewModel = viewModel)
                    Screen.MEDIA_VIEWER -> MediaViewerScreen(viewModel = viewModel)
                }
            }
        }
    }
}


/**
 * Accept/decline and received-text dialogs, shown on ANY screen so a
 * connection request is never missed because the user is elsewhere.
 */
@Composable
fun GlobalRequestDialogs(viewModel: MainViewModel) {
    val incomingRequest by viewModel.incomingRequest.collectAsState()
    val connectionRequest by viewModel.connectionRequest.collectAsState()
    val receivedText by viewModel.receivedText.collectAsState()
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    incomingRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Incoming Transfer Request", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column {
                    Text("${req.senderName} wants to send you:", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "${req.files.size} files",
                                fontWeight = FontWeight.Bold, color = CyanElectric
                            )
                            Text(
                                "Total size: ${formatBytes(req.totalSize)}",
                                fontSize = 12.sp, color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            req.files.take(4).forEach { f ->
                                Text(
                                    "• ${f.relativePath ?: f.fileName} (${formatBytes(f.fileSize)})",
                                    fontSize = 11.sp, color = TextWhite, maxLines = 1
                                )
                            }
                            if (req.files.size > 4) {
                                Text("+ ${req.files.size - 4} more files", fontSize = 11.sp, color = TextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.acceptIncomingTransfer() },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) {
                    Text("Accept & Receive", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.declineIncomingTransfer() }) {
                    Text("Decline", color = RedDanger)
                }
            }
        )
    }

    if (incomingRequest == null) {
        connectionRequest?.let { req ->
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Connection Request", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
                text = {
                    Text(
                        "${req.senderName} wants to connect to your phone to share files or text.",
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.acceptConnectionRequest() },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                    ) {
                        Text("Accept", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.declineConnectionRequest() }) {
                        Text("Decline", color = RedDanger)
                    }
                }
            )
        }
    }

    receivedText?.let { received ->
        val isUrl = received.text.trim().startsWith("http://") ||
            received.text.trim().startsWith("https://")
        AlertDialog(
            onDismissRequest = { viewModel.dismissReceivedText() },
            title = {
                Text("Text from ${received.senderName}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            },
            text = {
                Column(
                    modifier = Modifier
                        .height(220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(received.text, fontSize = 15.sp, color = TextWhite)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(received.text))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        viewModel.dismissReceivedText()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric)
                ) {
                    Text("Copy", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (isUrl) {
                        TextButton(onClick = {
                            runCatching { uriHandler.openUri(received.text.trim()) }
                        }) {
                            Text("Open Link", color = CyanElectric)
                        }
                    }
                    TextButton(onClick = { viewModel.dismissReceivedText() }) {
                        Text("Close", color = TextMuted)
                    }
                }
            }
        )
    }
}
