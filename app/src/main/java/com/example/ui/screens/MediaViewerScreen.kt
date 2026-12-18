package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.ui.MainViewModel
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DarkNavyCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.delay
import java.io.File

/**
 * Built-in handling of received files: image viewer, video player,
 * audio player and APK install, without leaving the app.
 */
@Composable
fun MediaViewerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val item by viewModel.viewerItem.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.navigateBack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = item?.fileName ?: "File",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val current = item
        if (current == null) {
            Text("No file selected.", color = TextMuted, fontSize = 14.sp)
            return@Column
        }

        val path = current.filePath
        val uri: Uri? = when {
            path.startsWith("content://") -> Uri.parse(path)
            File(path).exists() -> Uri.fromFile(File(path))
            else -> null
        }
        val ext = current.fileName.substringAfterLast(".", "").lowercase()
        val mime = current.mimeType.lowercase()

        if (uri == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "This file is not available inside the app.",
                        color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Older transfers were saved in Downloads/InfiniteSpeed. " +
                            "New received files open here directly.",
                        color = TextMuted, fontSize = 13.sp
                    )
                }
            }
            return@Column
        }

        when {
            mime.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "gif", "webp", "bmp") -> {
                AsyncImage(
                    model = uri,
                    contentDescription = current.fileName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentScale = ContentScale.Fit
                )
            }

            mime.startsWith("video/") || ext in listOf("mp4", "mkv", "mov", "webm", "3gp", "avi") -> {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(uri)
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { it.start() }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            mime.startsWith("audio/") || ext in listOf("mp3", "wav", "m4a", "ogg", "aac", "flac") -> {
                AudioPlayer(uri = uri, fileName = current.fileName)
            }

            ext == "apk" || mime == "application/vnd.android.package-archive" -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = null,
                            tint = CyanElectric,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            current.fileName,
                            color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(current.formattedSize, color = TextMuted, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { installApk(context, uri, path) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Install App",
                                color = Color(0xFF080D1A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Android will ask you to confirm. If asked, allow " +
                                "\"Install unknown apps\" for Infinite Speed, then tap Install again.",
                            color = TextMuted, fontSize = 12.sp
                        )
                    }
                }
            }

            else -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = CyanElectric,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            current.fileName,
                            color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(current.formattedSize, color = TextMuted, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { openExternal(context, uri, path, current.mimeType) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Open File",
                                color = Color(0xFF080D1A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPlayer(uri: Uri, fileName: String) {
    val context = LocalContext.current
    val player = remember(uri) { MediaPlayer() }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var prepared by remember { mutableStateOf(false) }

    DisposableEffect(uri) {
        try {
            player.reset()
            player.setDataSource(context, uri)
            player.setOnPreparedListener {
                durationMs = it.duration.coerceAtLeast(0)
                prepared = true
            }
            player.setOnCompletionListener { isPlaying = false }
            player.prepareAsync()
        } catch (_: Exception) {
            Toast.makeText(context, "Could not play this audio file", Toast.LENGTH_SHORT).show()
        }
        onDispose {
            runCatching { player.stop() }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(0)
            delay(500)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Audiotrack,
                contentDescription = null,
                tint = CyanElectric,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                fileName,
                color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))
            Slider(
                value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                onValueChange = { fraction ->
                    if (prepared && durationMs > 0) {
                        val target = (fraction * durationMs).toInt()
                        runCatching { player.seekTo(target) }
                        positionMs = target
                    }
                },
                enabled = prepared
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(positionMs), color = TextMuted, fontSize = 12.sp)
                Text(formatTime(durationMs), color = TextMuted, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    if (!prepared) return@Button
                    if (isPlaying) {
                        runCatching { player.pause() }
                        isPlaying = false
                    } else {
                        runCatching { player.start() }
                        isPlaying = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color(0xFF080D1A)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    if (isPlaying) "Pause" else "Play",
                    color = Color(0xFF080D1A),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

/** Content uri usable by other apps: FileProvider for plain files. */
private fun shareableUri(context: android.content.Context, uri: Uri, path: String): Uri {
    return if (path.startsWith("content://")) {
        uri
    } else {
        FileProvider.getUriForFile(
            context,
            "com.infinitespeed.app.fileprovider",
            File(path)
        )
    }
}

private fun installApk(context: android.content.Context, uri: Uri, path: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        Toast.makeText(
            context,
            "Allow \"Install unknown apps\" for Infinite Speed, then tap Install again",
            Toast.LENGTH_LONG
        ).show()
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(settingsIntent) }
        return
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(
            shareableUri(context, uri, path),
            "application/vnd.android.package-archive"
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "Could not open the installer", Toast.LENGTH_LONG).show()
        }
}

private fun openExternal(context: android.content.Context, uri: Uri, path: String, mimeType: String) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(shareableUri(context, uri, path), mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Open file"))
    }.onFailure {
        Toast.makeText(context, "No app found to open this file", Toast.LENGTH_LONG).show()
    }
}
