package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DarkNavyCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    var autoAccept by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val profileName by viewModel.profileName.collectAsState()
    val avatarPath by viewModel.avatarPath.collectAsState()
    val saveLocationLabel by viewModel.saveLocationLabel.collectAsState()
    var nameDraft by remember(profileName) { mutableStateOf(profileName) }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.setAvatar(uri)
    }
    val saveFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setSaveLocation(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.navigateBack() },
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Settings & Diagnostics",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device Profile
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Device Identification",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyanElectric
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (avatarPath != null) {
                        AsyncImage(
                            model = File(avatarPath!!),
                            contentDescription = "Profile photo",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(CyanElectric.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profileName.trim().take(1).uppercase().ifBlank { "?" },
                                color = CyanElectric,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(text = profileName, fontSize = 15.sp, color = TextWhite, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Shown to nearby phones in the device list",
                            fontSize = 11.sp, color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { avatarPicker.launch(arrayOf("image/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "Change Photo",
                                color = Color(0xFF080D1A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Device Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = Color(0xFF2D3E66),
                        focusedContainerColor = DarkNavyCard,
                        unfocusedContainerColor = DarkNavyCard
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.saveProfileName(nameDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Name", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Active Local IP", fontSize = 13.sp, color = TextWhite)
                        Text(text = viewModel.localIp, fontSize = 12.sp, color = TextMuted)
                    }
                    Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null, tint = CyanElectric)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Save location
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Save Received Files To",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CyanElectric
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = saveLocationLabel, fontSize = 13.sp, color = TextWhite)
                Text(
                    text = "Choose phone storage, an SD card folder, or any folder. " +
                        "If the folder becomes unavailable, files fall back to Downloads/InfiniteSpeed.",
                    fontSize = 11.sp, color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { saveFolderPicker.launch(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Choose Folder", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = { viewModel.resetSaveLocation() },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkNavyCard),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Use Default", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Share this app
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Share App",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CyanElectric
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Send Infinite Speed itself to another phone via Bluetooth or any sharing app.",
                    fontSize = 12.sp, color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { shareThisApp(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Share App (APK)", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Transfer Engine Settings
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Transfer Optimization",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyanElectric
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Chunk Buffer Size", fontSize = 13.sp, color = TextWhite)
                        Text(text = "128 KB (Benchmarked for sustained maximum throughput)", fontSize = 11.sp, color = TextMuted)
                    }
                    Icon(imageVector = Icons.Default.Speed, contentDescription = null, tint = CyanElectric)
                }
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Socket Port", fontSize = 13.sp, color = TextWhite)
                        Text(text = "TCP 8990 (HTTP/Streaming) • UDP 8988 (Beacon)", fontSize = 11.sp, color = TextMuted)
                    }
                    Icon(imageVector = Icons.Default.Build, contentDescription = null, tint = TextMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Security & Privacy
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Security & Privacy",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyanElectric
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Automatic Transfer Acceptance", fontSize = 13.sp, color = TextWhite)
                        Text(text = "When off, prompt is required before receiving any file", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = autoAccept,
                        onCheckedChange = { autoAccept = it; viewModel.setAutoAccept(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanElectric)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "SHA-256 Stream Verification", fontSize = 13.sp, color = TextWhite)
                        Text(text = "Enforces bit-for-bit file integrity check for all chunks", fontSize = 11.sp, color = TextMuted)
                    }
                    Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = CyanElectric)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Appearance
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Appearance",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyanElectric
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Cyber Dark Theme", fontSize = 13.sp, color = TextWhite)
                        Text(text = "Optimized dark navy theme with electric cyan accents", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { viewModel.toggleTheme() },
                        colors = SwitchDefaults.colors(checkedThumbColor = CyanElectric)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // About & Version
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "About Infinite Speed",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CyanElectric
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Version 2.0 (Production Build)",
                    fontSize = 13.sp,
                    color = TextWhite,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Engineered for maximum offline file-sharing velocity without internet dependencies, telemetry, or intrusive ads. Powered by Kotlin Coroutines, Jetpack Compose, Room SQLite, and streaming socket I/O.",
                    fontSize = 12.sp,
                    color = TextMuted,
                    lineHeight = 16.sp
                )
            }
        }
    }
}


/** Share the installed APK itself through the Android chooser. */
private fun shareThisApp(context: android.content.Context) {
    try {
        val sourceApk = File(context.applicationInfo.sourceDir)
        val shareFile = File(context.cacheDir, "InfiniteSpeed.apk")
        sourceApk.inputStream().use { input ->
            shareFile.outputStream().use { output -> input.copyTo(output, 128 * 1024) }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "com.infinitespeed.app.fileprovider",
            shareFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Infinite Speed - fast offline file sharing. Install this APK to receive files from me."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Infinite Speed"))
    } catch (_: Exception) {
        // Fallback: share the download link as text.
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Infinite Speed APK: https://github.com/roopanaaz2-code/Infinite-Speed/releases"
            )
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Infinite Speed")) }
    }
}
