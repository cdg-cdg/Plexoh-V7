package com.cdgapp.plexoh.ui.screens.library

import androidx.annotation.OptIn
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.cdgapp.plexoh.data.local.HeaderJsonCodec
import com.cdgapp.plexoh.data.local.WatchLaterDao
import com.cdgapp.plexoh.data.playback.MusicPlaybackController
import com.cdgapp.plexoh.data.playback.MusicPlaybackSourceKind
import com.cdgapp.plexoh.data.preferences.PlexohPreferences
import com.cdgapp.plexoh.domain.contracts.LibraryRepository
import com.cdgapp.plexoh.domain.model.BiometricLockMode
import com.cdgapp.plexoh.domain.model.DownloadProgress
import com.cdgapp.plexoh.domain.model.LibraryItem
import com.cdgapp.plexoh.domain.model.LibrarySortOrder
import com.cdgapp.plexoh.domain.model.MediaCategory
import com.cdgapp.plexoh.domain.model.MediaFormatOption
import com.cdgapp.plexoh.domain.model.MediaMetadata
import com.cdgapp.plexoh.domain.model.PlatformFilter
import com.cdgapp.plexoh.domain.model.StorageSyncResult
import com.cdgapp.plexoh.domain.model.ThumbnailRegenerationResult
import com.cdgapp.plexoh.domain.model.WatchLaterItem
import com.cdgapp.plexoh.domain.model.toPlaybackMediaMetadata
import com.cdgapp.plexoh.security.BiometricAuthHelper
import com.cdgapp.plexoh.ui.state.PlexohActivityCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryFilterTab(val label: String, val category: MediaCategory?) {
    ALL("Todo", null),
    DOWNLOADING("Descargando", null),
    VIDEO("Video", MediaCategory.VIDEO),
    MUSIC("Música", MediaCategory.AUDIO),
    IMAGES("Imágenes", null),
    BATCHES("Lotes", MediaCategory.BATCH),
    WATCH_LATER("Ver Después", null)
}

object LibraryFilterHelpers {
    private val IMAGE_EXTENSIONS = setOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp")
    private val AUDIO_EXTENSIONS = setOf(".mp3", ".m4a", ".aac", ".flac", ".wav", ".ogg", ".opus", ".weba")

    fun isImageItem(item: LibraryItem): Boolean {
        val codec = item.resolutionOrCodec.trim().uppercase()
        val path = item.filePath.trim().lowercase()
        return codec == "IMG" ||
            codec.startsWith("IMG ") ||
            IMAGE_EXTENSIONS.any { path.endsWith(it) }
    }

    fun isAudioItem(item: LibraryItem): Boolean {
        if (item.category == MediaCategory.AUDIO) return true
        if (isImageItem(item)) return false
        val path = item.filePath.trim().lowercase()
        val codec = item.resolutionOrCodec.trim().uppercase()
        return AUDIO_EXTENSIONS.any { path.endsWith(it) } ||
            codec.contains("MP3") ||
            codec.contains("FLAC") ||
            codec.contains("WAV") ||
            codec.contains("AAC") ||
            codec.contains("M4A") ||
            codec.contains("LOSSLESS") ||
            codec.contains("KBPS")
    }

    fun isVideoItem(item: LibraryItem): Boolean =
        !isAudioItem(item) && !isImageItem(item) &&
            (item.category == MediaCategory.VIDEO || item.category == MediaCategory.BATCH)
}

private data class CompletedItemsFilterInput(
    val items: List<LibraryItem>,
    val selectedTab: LibraryFilterTab,
    val selectedPlatform: PlatformFilter,
    val sortOrder: LibrarySortOrder,
    val searchQuery: String
)

private fun filterCompletedItems(input: CompletedItemsFilterInput): List<LibraryItem> {
    val queryLower = input.searchQuery.trim().lowercase()
    val filteredItems = input.items.filter { item ->
        val matchesTab = when (input.selectedTab) {
            LibraryFilterTab.ALL -> true
            LibraryFilterTab.DOWNLOADING -> false
            LibraryFilterTab.VIDEO -> LibraryFilterHelpers.isVideoItem(item)
            LibraryFilterTab.MUSIC -> LibraryFilterHelpers.isAudioItem(item)
            LibraryFilterTab.IMAGES -> LibraryFilterHelpers.isImageItem(item)
            LibraryFilterTab.BATCHES -> item.isBatchItem || item.category == MediaCategory.BATCH
            LibraryFilterTab.WATCH_LATER -> false
        }
        val matchesPlatform = input.selectedPlatform.key == null ||
            item.platform.equals(input.selectedPlatform.key, ignoreCase = true)
        val matchesSearch = queryLower.isEmpty() ||
            item.title.lowercase().contains(queryLower) ||
            item.resolutionOrCodec.lowercase().contains(queryLower) ||
            item.platform.lowercase().contains(queryLower)
        matchesTab && matchesPlatform && matchesSearch
    }

    return when (input.sortOrder) {
        LibrarySortOrder.RECENT -> filteredItems.sortedByDescending { it.createdAtMillis }
        LibrarySortOrder.SIZE_DESC -> filteredItems.sortedByDescending { it.sizeBytes }
        LibrarySortOrder.DURATION_DESC -> filteredItems.sortedByDescending { it.durationSeconds }
    }
}

private data class ActiveDownloadsFilterInput(
    val downloads: List<DownloadProgress>,
    val selectedPlatform: PlatformFilter,
    val searchQuery: String
)

private fun filterActiveDownloadIds(input: ActiveDownloadsFilterInput): List<String> {
    val queryLower = input.searchQuery.trim().lowercase()
    return input.downloads.filter { download ->
        val matchesPlatform = input.selectedPlatform.key == null ||
            download.platform.equals(input.selectedPlatform.key, ignoreCase = true)
        val matchesSearch = queryLower.isEmpty() ||
            download.title.lowercase().contains(queryLower) ||
            download.resolutionOrCodec.lowercase().contains(queryLower) ||
            download.platform.lowercase().contains(queryLower)
        matchesPlatform && matchesSearch
    }.map { it.downloadId }
}

@HiltViewModel
class LibraryViewModel @OptIn(UnstableApi::class) @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val watchLaterDao: WatchLaterDao,
    private val preferences: PlexohPreferences,
    private val activityCoordinator: PlexohActivityCoordinator,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val musicPlaybackController: MusicPlaybackController
) : ViewModel() {

    val activeDownloads: StateFlow<List<DownloadProgress>> = libraryRepository.activeDownloads
    val activeDownloadCount: StateFlow<Int> = activeDownloads
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), activeDownloads.value.size)
    val completedItems: StateFlow<List<LibraryItem>> = libraryRepository.completedItems

    val watchLaterItems: StateFlow<List<WatchLaterItem>> = watchLaterDao.observeAll()
        .map { entities ->
            entities.map { entity ->
                WatchLaterItem(
                    id = entity.id,
                    title = entity.title,
                    streamUrl = entity.streamUrl,
                    pageUrl = entity.pageUrl,
                    headers = HeaderJsonCodec.decode(entity.headersJson),
                    protocol = entity.protocol,
                    resolution = entity.resolution,
                    playlistName = entity.playlistName,
                    addedAtMillis = entity.addedAtMillis,
                    platform = entity.platform,
                    durationSeconds = entity.durationSeconds
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sortOrder: StateFlow<LibrarySortOrder> = preferences.state
        .map { it.librarySortOrder }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibrarySortOrder.RECENT)

    val biometricLockMode: StateFlow<BiometricLockMode> = preferences.state
        .map { it.biometricLockMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BiometricLockMode.OFF)

    val biometricUnlocked: StateFlow<Boolean> = activityCoordinator.biometricUnlocked

    private val _selectedTab = MutableStateFlow(LibraryFilterTab.ALL)
    val selectedTab: StateFlow<LibraryFilterTab> = _selectedTab.asStateFlow()

    private val _selectedPlatform = MutableStateFlow(PlatformFilter.ALL)
    val selectedPlatform: StateFlow<PlatformFilter> = _selectedPlatform.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val filteredCompletedItems: StateFlow<List<LibraryItem>> = combine(
        completedItems,
        selectedTab,
        selectedPlatform,
        sortOrder,
        searchQuery
    ) { items, tab, platform, order, query ->
        CompletedItemsFilterInput(items, tab, platform, order, query)
    }
        .mapLatest { input ->
            withContext(Dispatchers.Default) {
                filterCompletedItems(input)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val filteredActiveDownloadIds: StateFlow<List<String>> = combine(
        activeDownloads,
        selectedPlatform,
        searchQuery
    ) { downloads, platform, query ->
        ActiveDownloadsFilterInput(downloads, platform, query)
    }
        .mapLatest { input ->
            withContext(Dispatchers.Default) {
                filterActiveDownloadIds(input)
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _storageSyncResult = MutableStateFlow<StorageSyncResult?>(null)
    val storageSyncResult: StateFlow<StorageSyncResult?> = _storageSyncResult.asStateFlow()

    private val _isVerifyingStorage = MutableStateFlow(false)
    val isVerifyingStorage: StateFlow<Boolean> = _isVerifyingStorage.asStateFlow()

    private val _thumbnailRegenResult = MutableStateFlow<ThumbnailRegenerationResult?>(null)
    val thumbnailRegenResult: StateFlow<ThumbnailRegenerationResult?> = _thumbnailRegenResult.asStateFlow()

    private val _isRegeneratingThumbnails = MutableStateFlow(false)
    val isRegeneratingThumbnails: StateFlow<Boolean> = _isRegeneratingThumbnails.asStateFlow()

    fun selectTab(tab: LibraryFilterTab) {
        _selectedTab.value = tab
    }

    fun selectPlatform(platform: PlatformFilter) {
        _selectedPlatform.value = platform
    }

    fun setSortOrder(order: LibrarySortOrder) {
        preferences.setLibrarySortOrder(order)
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun pauseDownload(downloadId: String) {
        libraryRepository.pauseDownload(downloadId)
    }

    fun retryDownload(downloadId: String) {
        libraryRepository.retryDownload(downloadId)
    }

    fun retryWithAlternateEngine(downloadId: String) {
        libraryRepository.retryDownloadWithAlternateEngine(downloadId)
    }

    fun cancelDownload(downloadId: String) {
        libraryRepository.cancelDownload(downloadId)
    }

    fun verifyStorage(pruneMissing: Boolean = false) {
        if (_isVerifyingStorage.value) return
        viewModelScope.launch {
            _isVerifyingStorage.value = true
            try {
                _storageSyncResult.value = libraryRepository.verifyAndSyncLocalStorage(pruneMissing)
            } finally {
                _isVerifyingStorage.value = false
            }
        }
    }

    fun dismissStorageSyncResult() {
        _storageSyncResult.value = null
    }

    fun regenerateThumbnails(onlyMissingOrBlack: Boolean = true) {
        if (_isRegeneratingThumbnails.value) return
        viewModelScope.launch {
            _isRegeneratingThumbnails.value = true
            try {
                _thumbnailRegenResult.value = libraryRepository.regenerateThumbnails(onlyMissingOrBlack)
            } finally {
                _isRegeneratingThumbnails.value = false
            }
        }
    }

    fun dismissThumbnailRegenResult() {
        _thumbnailRegenResult.value = null
    }

    fun unlockWithBiometric(activity: FragmentActivity, onError: (String) -> Unit) {
        if (!biometricAuthHelper.isAuthenticationAvailable()) {
            activityCoordinator.setBiometricUnlocked(true)
            onError("Sin PIN/biometría configurada: acceso concedido")
            return
        }
        biometricAuthHelper.authenticate(
            activity = activity,
            title = "Biblioteca Plexoh",
            subtitle = "Confirma tu identidad para ver tus descargas",
            onSuccess = { activityCoordinator.setBiometricUnlocked(true) },
            onError = onError
        )
    }

    fun downloadWatchLaterItem(item: WatchLaterItem) {
        val isAudio = item.protocol.contains("MP3", true) ||
            item.protocol.contains("M4A", true) ||
            item.protocol.contains("AAC", true)
        val format = MediaFormatOption(
            id = "wl_${item.id}",
            label = item.resolution ?: item.protocol,
            extension = if (isAudio) "mp3" else "mp4",
            category = if (isAudio) MediaCategory.AUDIO else MediaCategory.VIDEO,
            resolution = item.resolution ?: item.protocol,
            estimatedSizeBytes = 0L,
            estimatedSizeLabel = "",
            requiresMuxing = true
        )
        libraryRepository.enqueueDownload(
            sourceUrl = item.streamUrl,
            title = item.title,
            format = format,
            isBatch = false,
            headers = item.headers
        )
    }

    fun deleteWatchLaterItem(id: String) {
        viewModelScope.launch {
            watchLaterDao.deleteById(id)
        }
    }

    @OptIn(UnstableApi::class)
    fun playWatchLaterMusicQueue(items: List<WatchLaterItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val tracks = items.map { item ->
            MediaMetadata(
                sourceUrl = item.pageUrl?.takeIf { it.isNotBlank() } ?: item.streamUrl,
                title = item.title,
                authorOrSite = item.playlistName.ifBlank { item.platform },
                durationSeconds = item.durationSeconds
            )
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        musicPlaybackController.playQueue(tracks, safeIndex)
        activityCoordinator.requestOpenFullMusicPlayer()
    }

    @OptIn(UnstableApi::class)
    fun playLocalAudioItems(
        items: List<LibraryItem>,
        startIndex: Int = 0,
        headers: Map<String, String> = emptyMap()
    ) {
        if (items.isEmpty()) return
        val tracks = items.map { it.toPlaybackMediaMetadata(headers) }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val sourceKind = if (tracks[safeIndex].isLocalFile) {
            MusicPlaybackSourceKind.LOCAL_LIBRARY
        } else {
            MusicPlaybackSourceKind.ONLINE_STREAM
        }
        musicPlaybackController.playDirectQueue(
            tracks = tracks,
            index = safeIndex,
            startPositionMillis = 0L,
            sourceKind = sourceKind
        )
        activityCoordinator.requestOpenFullMusicPlayer()
    }

    fun openWatchLaterInYouTubeHub(items: List<WatchLaterItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        activityCoordinator.requestOpenYouTubeHub(items, startIndex)
        activityCoordinator.requestNavigateToRoute("shorts")
    }
}
