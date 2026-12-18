package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.InfiniteSpeedApplication
import com.example.engine.ActiveTransferUiState
import com.example.model.FileCategory
import com.example.model.FileItem
import com.example.model.PeerDevice
import com.example.data.TransferEntity as HistoryEntity
import com.example.network.ConnectionRequest
import com.example.network.IncomingTransferRequest
import com.example.network.ReceivedText
import com.example.storage.AppSettings
import com.example.network.NetworkUtils
import com.example.storage.MediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen {
    HOME,
    SEND_FILE_PICKER,
    RADAR_DISCOVERY,
    RECEIVE,
    ACTIVE_TRANSFER,
    HISTORY,
    GROUP_SHARE,
    WEB_SHARE,
    SETTINGS,
    TROUBLESHOOTING,
    MEDIA_VIEWER
}

enum class SortOption {
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    SIZE_ASC,
    DATE_DESC
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as InfiniteSpeedApplication
    private val transferManager = app.transferManager
    private val mediaScanner = app.mediaScanner
    private val repository = app.repository

    // Navigation Stack
    private val _screenStack = MutableStateFlow(listOf(Screen.HOME))
    val currentScreen: StateFlow<Screen> = MutableStateFlow(Screen.HOME).apply {
        viewModelScope.launch {
            _screenStack.collect { stack ->
                value = stack.lastOrNull() ?: Screen.HOME
            }
        }
    }

    // Storage info
    private val _storageInfo = MutableStateFlow(mediaScanner.getStorageStats())
    val storageInfo: StateFlow<MediaScanner.StorageInfo> = _storageInfo.asStateFlow()

    // File Browser State
    private val _currentCategory = MutableStateFlow(FileCategory.ALL)
    val currentCategory: StateFlow<FileCategory> = _currentCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DATE_DESC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _browserFiles = MutableStateFlow<List<FileItem>>(emptyList())
    val browserFiles: StateFlow<List<FileItem>> = _browserFiles.asStateFlow()

    private val _isLoadingFiles = MutableStateFlow(false)
    val isLoadingFiles: StateFlow<Boolean> = _isLoadingFiles.asStateFlow()

    // Selected files cart
    private val _selectedFiles = MutableStateFlow<Map<String, FileItem>>(emptyMap())
    val selectedFiles: StateFlow<Map<String, FileItem>> = _selectedFiles.asStateFlow()

    // Nearby Discovery
    val discoveredDevices: StateFlow<List<PeerDevice>> = transferManager.discovery.discoveredDevices
    val isScanning: StateFlow<Boolean> = transferManager.discovery.isScanning

    // Active Transfer State from TransferManager
    val activeTransfer: StateFlow<ActiveTransferUiState> = transferManager.activeTransferState

    // Transfer History from Room
    val transferHistory: StateFlow<List<HistoryEntity>> = repository.allTransfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTransfers: StateFlow<List<HistoryEntity>> = repository.recentTransfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Incoming Request Dialog State
    private val _incomingRequest = MutableStateFlow<IncomingTransferRequest?>(null)
    val incomingRequest: StateFlow<IncomingTransferRequest?> = _incomingRequest.asStateFlow()

    // Easy-connection state
    private val _connectionRequest = MutableStateFlow<ConnectionRequest?>(null)
    val connectionRequest: StateFlow<ConnectionRequest?> = _connectionRequest.asStateFlow()
    private val _receivedText = MutableStateFlow<ReceivedText?>(null)
    val receivedText: StateFlow<ReceivedText?> = _receivedText.asStateFlow()
    private val _connectedPeer = MutableStateFlow<PeerDevice?>(null)
    val connectedPeer: StateFlow<PeerDevice?> = _connectedPeer.asStateFlow()
    private var connectedToken: String? = null
    private val _connectingPeerId = MutableStateFlow<String?>(null)
    val connectingPeerId: StateFlow<String?> = _connectingPeerId.asStateFlow()
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Profile + save location
    private val _profileName = MutableStateFlow(transferManager.deviceName)
    val profileName: StateFlow<String> = _profileName.asStateFlow()
    private val _avatarPath = MutableStateFlow<String?>(
        AppSettings.avatarFile(application).takeIf { it.exists() }?.absolutePath
    )
    val avatarPath: StateFlow<String?> = _avatarPath.asStateFlow()
    private val _saveLocationLabel = MutableStateFlow(AppSettings.saveLabel(application))
    val saveLocationLabel: StateFlow<String> = _saveLocationLabel.asStateFlow()

    // Built-in viewer
    private val _viewerItem = MutableStateFlow<HistoryEntity?>(null)
    val viewerItem: StateFlow<HistoryEntity?> = _viewerItem.asStateFlow()

    // Settings
    val deviceName: String get() = transferManager.deviceName
    val deviceId: String = transferManager.deviceId
    val pairingPin: String = transferManager.pairingPin
    val localIp: String get() = NetworkUtils.getLocalIpAddress()

    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    init {
        // Collect incoming requests from server
        viewModelScope.launch {
            transferManager.server.incomingRequests.collect { req ->
                _incomingRequest.value = req
            }
        }
        viewModelScope.launch {
            transferManager.server.connectionRequests.collect { req ->
                _connectionRequest.value = req
            }
        }
        viewModelScope.launch {
            transferManager.server.receivedTexts.collect { txt ->
                _receivedText.value = txt
            }
        }
        // Be discoverable whenever the app is open, so the other phone's
        // nearby list shows this device and can tap to connect.
        transferManager.startReceiverMode()
        loadFilesForCategory(FileCategory.ALL)
    }

    fun navigateTo(screen: Screen) {
        val stack = _screenStack.value.toMutableList()
        if (stack.lastOrNull() != screen) {
            stack.add(screen)
            _screenStack.value = stack
        }
    }

    fun navigateBack(): Boolean {
        val stack = _screenStack.value.toMutableList()
        return if (stack.size > 1) {
            stack.removeAt(stack.size - 1)
            _screenStack.value = stack
            true
        } else {
            false
        }
    }

    fun setCategory(category: FileCategory) {
        _currentCategory.value = category
        loadFilesForCategory(category)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        loadFilesForCategory(_currentCategory.value, query)
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
        applySorting()
    }

    fun loadFilesForCategory(category: FileCategory, query: String = _searchQuery.value) {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingFiles.value = true
            val items = mediaScanner.queryFilesByCategory(category, query)
            _browserFiles.value = sortItems(items, _sortOption.value)
            _isLoadingFiles.value = false
            _storageInfo.value = mediaScanner.getStorageStats()
        }
    }

    fun refreshFiles() {
        loadFilesForCategory(_currentCategory.value, _searchQuery.value)
    }

    private fun applySorting() {
        _browserFiles.value = sortItems(_browserFiles.value, _sortOption.value)
    }

    private fun sortItems(items: List<FileItem>, sort: SortOption): List<FileItem> {
        return when (sort) {
            SortOption.NAME_ASC -> items.sortedBy { it.name.lowercase() }
            SortOption.NAME_DESC -> items.sortedByDescending { it.name.lowercase() }
            SortOption.SIZE_DESC -> items.sortedByDescending { it.size }
            SortOption.SIZE_ASC -> items.sortedBy { it.size }
            SortOption.DATE_DESC -> items.sortedByDescending { it.dateModified }
        }
    }

    fun toggleFileSelection(file: FileItem) {
        val current = _selectedFiles.value.toMutableMap()
        if (current.containsKey(file.id)) {
            current.remove(file.id)
        } else {
            current[file.id] = file.copy(isSelected = true)
        }
        _selectedFiles.value = current
    }

    fun selectAllFiles() {
        val current = _selectedFiles.value.toMutableMap()
        _browserFiles.value.forEach { f ->
            current[f.id] = f.copy(isSelected = true)
        }
        _selectedFiles.value = current
    }

    fun clearSelection() {
        _selectedFiles.value = emptyMap()
    }

    // Discovery & Transfer
    fun startRadarScanning() {
        transferManager.discovery.startDiscovery()
    }

    fun stopRadarScanning() {
        transferManager.discovery.stopDiscovery()
    }

    fun startReceiving() {
        transferManager.startReceiverMode()
    }

    fun setAutoAccept(enabled: Boolean) {
        transferManager.server.autoAccept = enabled
    }

    fun stopReceiving() {
        transferManager.stopReceiverMode()
    }

    fun sendToPeer(peer: PeerDevice) {
        val files = _selectedFiles.value.values.toList()
        if (files.isEmpty()) return

        navigateTo(Screen.ACTIVE_TRANSFER)
        val token = if (_connectedPeer.value?.id == peer.id) connectedToken else null
        transferManager.startSendingFiles(peer, files, token) { success ->
            // Clear selection on completion
            if (success) {
                clearSelection()
            }
        }
    }

    fun connectFromQr(rawValue: String): Result<Unit> {
        return try {
            val uri = Uri.parse(rawValue.trim())
            if (uri.scheme != "infinitespeed" || uri.host != "pair") {
                return Result.failure(IllegalArgumentException("This is not an Infinite Speed pairing QR code"))
            }
            if (_selectedFiles.value.isEmpty()) {
                return Result.failure(IllegalArgumentException("Select the files first, then scan the receiver QR code"))
            }
            val deviceId = uri.getQueryParameter("device").orEmpty()
            val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8990
            val qrIp = uri.getQueryParameter("ip")?.trim().orEmpty()
            // Prefer the IP embedded in the QR (v2): it connects directly and
            // does not depend on UDP/NSD discovery having found the peer,
            // which many routers/hotspots block. Fall back to discovery for
            // old QR codes that carry no IP.
            val discovered = transferManager.discovery.discoveredDevices.value
                .firstOrNull { it.id == deviceId }
            val ip = when {
                qrIp.isNotBlank() && qrIp != "127.0.0.1" -> qrIp
                discovered != null -> discovered.ipAddress
                else -> return Result.failure(
                    IllegalArgumentException("Receiver not reachable. Keep both phones on the same Wi-Fi/hotspot and keep the Receive screen open, then scan again")
                )
            }
            sendToPeer(PeerDevice(
                id = deviceId.ifBlank { "qr_$ip" },
                name = uri.getQueryParameter("name") ?: discovered?.name ?: "Infinite Speed Peer",
                ipAddress = ip,
                port = port,
                connectionType = "QR / Wi-Fi LAN",
                pairingPin = uri.getQueryParameter("pin")
            ))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Files picked through the system file browser (works on every phone,
     *  even when media permission is denied or only partial access was given). */
    fun addExternalFiles(items: List<FileItem>) {
        if (items.isEmpty()) return
        val current = _selectedFiles.value.toMutableMap()
        items.forEach { current[it.id] = it.copy(isSelected = true) }
        _selectedFiles.value = current
    }

    /** Tap a nearby device: with files selected it sends (receiver accepts
     *  the transfer); with none it asks to connect first, then opens the picker. */
    fun connectToPeer(peer: PeerDevice) {
        if (_selectedFiles.value.isNotEmpty()) {
            sendToPeer(peer)
            return
        }
        if (_connectingPeerId.value != null) return
        _connectingPeerId.value = peer.id
        viewModelScope.launch {
            val result = transferManager.requestConnection(peer)
            _connectingPeerId.value = null
            result.onSuccess { token ->
                connectedToken = token
                _connectedPeer.value = peer
                _statusMessage.value = "Connected to ${peer.name}. Now select files to send."
                navigateTo(Screen.SEND_FILE_PICKER)
            }.onFailure { error ->
                _statusMessage.value = error.message ?: "Connection failed"
            }
        }
    }

    fun sendTextToPeer(peer: PeerDevice, text: String) {
        if (text.isBlank()) return
        _connectingPeerId.value = peer.id
        viewModelScope.launch {
            val token = if (_connectedPeer.value?.id == peer.id) connectedToken else null
            val result = transferManager.sendText(peer, text.trim(), token)
            _connectingPeerId.value = null
            result.onSuccess { approvedToken ->
                connectedToken = approvedToken
                _connectedPeer.value = peer
                _statusMessage.value = "Text sent to ${peer.name}"
            }.onFailure { error ->
                _statusMessage.value = error.message ?: "Text could not be sent"
            }
        }
    }

    fun acceptConnectionRequest() {
        val req = _connectionRequest.value ?: return
        transferManager.server.approveSession(req.sessionToken)
        _connectionRequest.value = null
        _statusMessage.value = "Connected to ${req.senderName}"
    }

    fun declineConnectionRequest() {
        val req = _connectionRequest.value ?: return
        transferManager.server.declineSession(req.sessionToken)
        _connectionRequest.value = null
    }

    fun dismissReceivedText() {
        _receivedText.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveProfileName(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        transferManager.updateDeviceName(clean)
        _profileName.value = clean
        _statusMessage.value = "Profile name saved"
    }

    fun setAvatar(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val app = getApplication<Application>()
                val resolver = app.contentResolver
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@launch
                // Full copy for own profile, small thumbnail served to peers.
                AppSettings.avatarFile(app).outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                val scale = 256f / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                val thumb = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                AppSettings.avatarThumbFile(app).outputStream().use { out ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
                _avatarPath.value = AppSettings.avatarFile(app).absolutePath
                // Re-advertise so nearby phones learn a photo is available.
                transferManager.discovery.restartBroadcasting(
                    transferManager.deviceName, transferManager.deviceId
                )
                _statusMessage.value = "Profile photo saved"
            } catch (_: Exception) {
                _statusMessage.value = "Could not set profile photo"
            }
        }
    }

    fun setSaveLocation(treeUri: Uri) {
        val app = getApplication<Application>()
        val label = try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            docId.substringAfterLast(":").ifBlank { "Custom folder" }
        } catch (_: Exception) {
            "Custom folder"
        }
        AppSettings.setSaveLocation(app, treeUri, label)
        _saveLocationLabel.value = label
        _statusMessage.value = "Received files will save to: $label"
    }

    fun resetSaveLocation() {
        val app = getApplication<Application>()
        AppSettings.setSaveLocation(app, null, "Downloads/InfiniteSpeed (default)")
        _saveLocationLabel.value = "Downloads/InfiniteSpeed (default)"
    }

    fun openViewer(item: HistoryEntity) {
        _viewerItem.value = item
        navigateTo(Screen.MEDIA_VIEWER)
    }

    fun acceptIncomingTransfer() {
        val req = _incomingRequest.value ?: return
        transferManager.server.approveSession(req.sessionToken)
        _incomingRequest.value = null
        navigateTo(Screen.ACTIVE_TRANSFER)
    }

    fun declineIncomingTransfer() {
        _incomingRequest.value?.let { transferManager.server.declineSession(it.sessionToken) }
        _incomingRequest.value = null
    }

    fun pauseTransfer() = transferManager.pauseTransfer()
    fun resumeTransfer() = transferManager.resumeTransfer()
    fun cancelTransfer() = transferManager.cancelTransfer()

    // History
    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteTransfer(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // Web share files setup
    fun prepareWebShare() {
        val files = _selectedFiles.value.values.toList()
        transferManager.server.setSharedFiles(files)
        transferManager.server.start()
    }

    fun toggleTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
    }
}
