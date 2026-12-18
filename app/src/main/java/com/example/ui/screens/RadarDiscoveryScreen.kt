package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.example.model.PeerDevice
import com.example.ui.MainViewModel
import com.example.ui.theme.BlueNeon
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.DarkNavyCard
import com.example.ui.theme.DarkNavySurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun RadarDiscoveryScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val discoveredDevices by viewModel.discoveredDevices.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val context = LocalContext.current

    var showManualIpDialog by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf("") }
    var textToSend by remember { mutableStateOf("") }
    val connectingPeerId by viewModel.connectingPeerId.collectAsState()
    val connectedPeer by viewModel.connectedPeer.collectAsState()
    val selectedFiles by viewModel.selectedFiles.collectAsState()

    DisposableEffect(Unit) {
        viewModel.startRadarScanning()
        onDispose {
            viewModel.stopRadarScanning()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )
    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, delayMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.navigateBack() },
                    modifier = Modifier.testTag("radar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Searching Nearby Devices",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row {
                IconButton(onClick = {
                    val options = GmsBarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .build()
                    GmsBarcodeScanning.getClient(context, options).startScan()
                        .addOnSuccessListener { barcode ->
                            val raw = barcode.rawValue
                            if (raw.isNullOrBlank()) {
                                Toast.makeText(context, "QR code could not be read. Try again in good light", Toast.LENGTH_LONG).show()
                            } else {
                                viewModel.connectFromQr(raw).exceptionOrNull()?.let { error ->
                                    Toast.makeText(context, error.message ?: "QR peer is not reachable", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        .addOnFailureListener { error ->
                            Toast.makeText(context, "QR scanner failed: ${error.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                        }
                        .addOnCanceledListener {
                            Toast.makeText(context, "QR scan cancelled", Toast.LENGTH_SHORT).show()
                        }
                }) {
                    Icon(
                        imageVector = Icons.Default.QrCode,
                        contentDescription = "Scan pairing QR",
                        tint = CyanElectric
                    )
                }
                IconButton(onClick = { showManualIpDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.AddLink,
                        contentDescription = "Manual IP",
                        tint = CyanElectric
                    )
                }
                IconButton(onClick = { viewModel.startRadarScanning() }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Radar Scanning Graphic
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(190.dp)) {
                val radius = size.minDimension / 2
                drawCircle(
                    color = CyanElectric.copy(alpha = (1f - pulse1).coerceIn(0f, 0.4f)),
                    radius = radius * pulse1,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = BlueNeon.copy(alpha = (1f - pulse2).coerceIn(0f, 0.4f)),
                    radius = radius * pulse2,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(CyanElectric, BlueNeon))
                    )
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DeviceHub,
                    contentDescription = null,
                    tint = Color(0xFF080D1A),
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Text(
            text = if (selectedFiles.isEmpty()) {
                "Tap a device to connect - they will get an accept request"
            } else {
                "Tap a device to send ${selectedFiles.size} selected file(s)"
            },
            fontSize = 12.sp,
            color = TextMuted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        if (connectedPeer != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Connected to ${connectedPeer!!.name}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CyanElectric,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Text / clipboard sharing
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Send Text / Link / Code",
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = textToSend,
                    onValueChange = { textToSend = it },
                    placeholder = { Text("Type or paste text here, then tap Send Text on a device", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = Color(0xFF2D3E66),
                        focusedContainerColor = DarkNavyCard,
                        unfocusedContainerColor = DarkNavyCard
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Available Receivers (${discoveredDevices.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (discoveredDevices.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Scanning for peers...",
                        color = TextWhite,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Both devices should be on the same Wi-Fi or Hotspot",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(discoveredDevices, key = { it.ipAddress }) { peer ->
                    PeerDeviceCard(
                            peer = peer,
                            isConnecting = connectingPeerId == peer.id,
                            showTextButton = textToSend.isNotBlank(),
                            onConnect = { viewModel.connectToPeer(peer) },
                            onSendText = {
                                viewModel.sendTextToPeer(peer, textToSend)
                                textToSend = ""
                            }
                        )
                    }
            }
        }
    }

    if (showManualIpDialog) {
        AlertDialog(
            onDismissRequest = { showManualIpDialog = false },
            title = { Text("Connect by IP Address") },
            text = {
                Column {
                    Text("Enter the IP address shown on recipient's screen:", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        placeholder = { Text("192.168.1.50") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanElectric,
                            focusedContainerColor = DarkNavyCard,
                            unfocusedContainerColor = DarkNavyCard
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (manualIp.isNotBlank()) {
                            val manualPeer = PeerDevice(
                                id = "manual_$manualIp",
                                name = "Receiver ($manualIp)",
                                ipAddress = manualIp.trim(),
                                port = 8990
                            )
                            showManualIpDialog = false
                            viewModel.sendToPeer(manualPeer)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric)
                ) {
                    Text("Connect & Send", color = Color(0xFF080D1A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualIpDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PeerDeviceCard(
    peer: PeerDevice,
    isConnecting: Boolean = false,
    showTextButton: Boolean = false,
    onConnect: () -> Unit,
    onSendText: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isConnecting, onClick = onConnect)
            .testTag("peer_card_${peer.ipAddress}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DarkNavyCard)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (peer.hasAvatar) {
                        AsyncImage(
                            model = "http://${peer.ipAddress}:${peer.port}/api/avatar",
                            contentDescription = peer.name,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(DarkNavySurfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = peer.name.trim().take(1).uppercase().ifBlank { "?" },
                                color = CyanElectric,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = peer.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${peer.ipAddress} • ${peer.connectionType}",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }

                Button(
                    onClick = onConnect,
                    enabled = !isConnecting,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric),
                    modifier = Modifier.testTag("connect_peer_${peer.ipAddress}")
                ) {
                    Text(
                        text = if (isConnecting) "Waiting..." else "Connect",
                        color = Color(0xFF080D1A),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            if (showTextButton) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onSendText,
                    enabled = !isConnecting,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DarkNavySurfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Send Text to ${peer.name}",
                        color = TextWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
