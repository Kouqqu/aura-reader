package com.aura.reader.ui.screens.library

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aura.reader.data.analytics.AnalyticsManager
import com.aura.reader.data.model.Book
import com.aura.reader.data.repository.BookRepository
import com.aura.reader.data.updater.AppUpdateManager
import com.aura.reader.data.updater.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream
import java.io.OutputStream

import com.aura.reader.data.model.isReadingStarted
import com.aura.reader.data.model.isUnread
import com.aura.reader.data.model.isFinished
import com.aura.reader.data.model.ReaderSettings
import com.aura.reader.data.model.AppDesignStyle
import com.aura.reader.data.model.AppSettings
import com.aura.reader.data.model.BookAction
import com.aura.reader.data.model.BookTarget
import com.aura.reader.data.model.HolidaySeason
import com.aura.reader.data.model.ReaderThemeMode
import com.aura.reader.data.preferences.PreferencesManager
import com.aura.reader.data.service.BookEnricher
import com.aura.reader.ui.theme.AppLanguage
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

enum class LibrarySortOption {
    RECENT,
    TITLE,
    AUTHOR,
    SERIES,
    CUSTOM
}

enum class CollectionFilterType {
    ALL,
    READING,
    FAVORITES,
    SERIES,
    UNREAD,
    FINISHED,
    CUSTOM,
    PRIVATE_FOLDER,
    TRASH
}

data class ActiveCollectionFilter(
    val type: CollectionFilterType,
    val customName: String? = null
)

sealed interface LibraryUiState {
    data object Idle : LibraryUiState
    data object Loading : LibraryUiState
    data class Success(val book: Book) : LibraryUiState
    data class Error(val message: String) : LibraryUiState
    data class Message(val message: String) : LibraryUiState
}

/** What the manual "check for updates" button is showing at this moment. */
sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data object UpToDate : UpdateCheckState
    data class Failed(val detail: String?) : UpdateCheckState
}

/** The in-app download and install flow for a release APK. */
sealed interface UpdateInstallState {
    data object Idle : UpdateInstallState
    data class Downloading(val progress: Float?) : UpdateInstallState
    data object Ready : UpdateInstallState
    data object PermissionRequired : UpdateInstallState
    data class Failed(val detail: String?) : UpdateInstallState
}

class LibraryViewModel(
    private val bookRepository: BookRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    val readerSettings: StateFlow<ReaderSettings> = preferencesManager.readerSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderSettings())

    val appLanguage: StateFlow<AppLanguage> = preferencesManager.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.RU)

    val appSettings: StateFlow<AppSettings> = preferencesManager.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { preferencesManager.updateAppSettings(transform) }
    }

    val updateNotificationsEnabled: StateFlow<Boolean> = preferencesManager.updateNotificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val anonymousAnalyticsEnabled: StateFlow<Boolean> = preferencesManager.anonymousAnalyticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val readingStatsEnabled: StateFlow<Boolean> = preferencesManager.readingStatsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val materialYouEnabled: StateFlow<Boolean> = preferencesManager.materialYouEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val colorPreset: StateFlow<String> = preferencesManager.colorPreset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "INDIGO")

    val libraryViewMode: StateFlow<String> = preferencesManager.libraryViewMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "LIST")

    fun toggleLibraryViewMode() {
        val next = if (libraryViewMode.value == "GRID") "LIST" else "GRID"
        viewModelScope.launch { preferencesManager.setLibraryViewMode(next) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            if (language != AppLanguage.UK && language != AppLanguage.EN && appFont.value == "ZAKON") {
                preferencesManager.setAppFont("GOOGLE_SANS")
            }
            preferencesManager.updateAppLanguage(language)
        }
    }

    fun setThemeMode(themeMode: ReaderThemeMode) {
        viewModelScope.launch { preferencesManager.updateThemeMode(themeMode) }
    }

    fun setAppDesignStyle(style: AppDesignStyle) {
        viewModelScope.launch { preferencesManager.setAppDesignStyle(style) }
    }

    fun setGlassClarity(clarity: Float) {
        viewModelScope.launch { preferencesManager.setGlassClarity(clarity) }
    }

    fun setAppThemeMode(themeMode: ReaderThemeMode) {
        viewModelScope.launch { preferencesManager.updateAppThemeMode(themeMode) }
    }

    fun setSyncThemesWithApp(sync: Boolean) {
        viewModelScope.launch { preferencesManager.updateSyncThemesWithApp(sync) }
    }

    fun updateFontSize(size: Float) {
        viewModelScope.launch { preferencesManager.updateFontSize(size) }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch { preferencesManager.updateLineHeight(multiplier) }
    }

    fun updateFontFamily(family: com.aura.reader.data.model.ReaderFontFamily) {
        viewModelScope.launch { preferencesManager.updateFontFamily(family) }
    }

    fun updateFontName(name: String) {
        viewModelScope.launch { preferencesManager.updateFontName(name) }
    }

    fun updateLightImageBackground(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateLightImageBackground(enabled) }
    }

    fun updatePagingMode(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updatePagingMode(enabled) }
    }

    fun updateAutoHyphenation(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateAutoHyphenation(enabled) }
    }

    fun updateTwoColumnMode(mode: com.aura.reader.data.model.TwoColumnMode) {
        viewModelScope.launch { preferencesManager.updateTwoColumnMode(mode) }
    }

    fun updatePageAnimation(animation: com.aura.reader.data.model.PageTurnAnimation) {
        viewModelScope.launch { preferencesManager.updatePageAnimation(animation) }
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateHapticFeedbackEnabled(enabled) }
    }

    fun setMaterialYouEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setMaterialYouEnabled(enabled) }
    }

    fun setColorPreset(preset: String) {
        viewModelScope.launch { preferencesManager.setColorPreset(preset) }
    }

    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setUpdateNotificationsEnabled(enabled) }
    }

    fun setAnonymousAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAnonymousAnalyticsEnabled(enabled)
            if (!enabled) {
                // Do not wait for the next launch: stop the SDK and drop queued
                // signals as soon as the switch is turned off.
                AnalyticsManager.stopTracking()
            }
        }
    }

    fun setReadingStatsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setReadingStatsEnabled(enabled) }
    }

    val autoFetchMetadataEnabled: StateFlow<Boolean> = preferencesManager.autoFetchMetadataEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setAutoFetchMetadataEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoFetchMetadataEnabled(enabled) }
    }

    val customOpdsEnabled: StateFlow<Boolean> = preferencesManager.customOpdsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val catalogBaseUrl: StateFlow<String> = preferencesManager.catalogBaseUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val developerModeEnabled: StateFlow<Boolean> = preferencesManager.developerModeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val updateChannel: StateFlow<String> = preferencesManager.updateChannel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "RELEASE")

    fun setDeveloperModeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDeveloperModeEnabled(enabled) }
    }

    fun setUpdateChannel(channel: String) {
        viewModelScope.launch { preferencesManager.setUpdateChannel(channel) }
    }

    val seasonalEffectsEnabled: StateFlow<Boolean> = preferencesManager.seasonalEffectsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val holidayOverride: StateFlow<String> = preferencesManager.holidayOverride
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "AUTO")

    val holidaySeason: StateFlow<HolidaySeason> = combine(
        preferencesManager.seasonalEffectsEnabled,
        preferencesManager.holidayOverride
    ) { enabled, override ->
        HolidaySeason.resolve(enabled = enabled, override = override)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HolidaySeason.resolve())

    fun setSeasonalEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setSeasonalEffectsEnabled(enabled) }
    }

    fun setHolidayOverride(override: String) {
        viewModelScope.launch { preferencesManager.setHolidayOverride(override) }
    }

    val lastHolidaySoundSeason: StateFlow<String> = preferencesManager.lastHolidaySoundSeason
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun markHolidaySoundPlayed(seasonId: String) {
        viewModelScope.launch { preferencesManager.setLastHolidaySoundSeason(seasonId) }
    }

    fun resetReadingStats() {
        viewModelScope.launch { preferencesManager.resetReadingStats() }
    }

    fun toggleTodayStreakFreeze() {
        viewModelScope.launch {
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(java.util.Calendar.getInstance().time)
            preferencesManager.toggleStreakFreezeDate(todayStr)
        }
    }

    val appFont: StateFlow<String> = preferencesManager.appFont
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "GOOGLE_SANS")

    fun setAppFont(font: String) {
        viewModelScope.launch { preferencesManager.setAppFont(font) }
    }

    fun resetReadingSpeed() {
        viewModelScope.launch { preferencesManager.resetAverageWpm() }
    }

    fun setCustomOpdsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setCustomOpdsEnabled(enabled) }
    }

    fun setCustomOpdsUrl(url: String) {
        viewModelScope.launch { preferencesManager.setCatalogBaseUrl(url) }
    }

    val recentBooks: StateFlow<List<Book>> = bookRepository.recentBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashCount: StateFlow<Int> = recentBooks.map { books ->
        books.count { it.deletedAtTimestamp != null }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val librarySearchHistory: StateFlow<List<String>> = preferencesManager.librarySearchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveLibrarySearchQuery(query: String) {
        viewModelScope.launch { preferencesManager.saveLibrarySearchQuery(query) }
    }

    fun removeLibrarySearchQuery(query: String) {
        viewModelScope.launch { preferencesManager.removeLibrarySearchQuery(query) }
    }

    fun clearLibrarySearchHistory() {
        viewModelScope.launch { preferencesManager.clearLibrarySearchHistory() }
    }

    val todayReadingMinutes: StateFlow<Int> = bookRepository.todayReadingMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val readingStatsData: StateFlow<com.aura.reader.data.preferences.ReadingStatsData> = bookRepository.readingStatsData
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.aura.reader.data.preferences.ReadingStatsData())

    val userCollections: StateFlow<List<String>> = bookRepository.userCollections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedWords: StateFlow<List<com.aura.reader.data.model.SavedWord>> = bookRepository.savedWords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteSavedWord(id: String) {
        viewModelScope.launch { bookRepository.removeSavedWord(id) }
    }

    fun toggleSavedWordMastered(id: String) {
        viewModelScope.launch { bookRepository.toggleSavedWordMastered(id) }
    }

    val privateBookIds: StateFlow<Set<String>> = preferencesManager.privateBookIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val hasPrivatePassword: StateFlow<Boolean> = preferencesManager.privateFolderPasswordHash
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isPrivateFolderUnlocked = MutableStateFlow(false)
    val isPrivateFolderUnlocked: StateFlow<Boolean> = _isPrivateFolderUnlocked.asStateFlow()

    fun unlockPrivateFolder(password: String, onSuccess: () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            if (preferencesManager.verifyPrivateFolderPassword(password)) {
                _isPrivateFolderUnlocked.value = true
                _activeCollectionFilter.value = ActiveCollectionFilter(CollectionFilterType.PRIVATE_FOLDER)
                onSuccess()
            } else {
                onError()
            }
        }
    }

    fun unlockPrivateFolderBiometric(onSuccess: () -> Unit) {
        _isPrivateFolderUnlocked.value = true
        _activeCollectionFilter.value = ActiveCollectionFilter(CollectionFilterType.PRIVATE_FOLDER)
        onSuccess()
    }

    fun setPrivateFolderPassword(password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            preferencesManager.setPrivateFolderPassword(password)
            _isPrivateFolderUnlocked.value = true
            _activeCollectionFilter.value = ActiveCollectionFilter(CollectionFilterType.PRIVATE_FOLDER)
            onSuccess()
        }
    }

    fun changePrivateFolderPassword(oldPassword: String, newPassword: String, onSuccess: () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            if (preferencesManager.verifyPrivateFolderPassword(oldPassword)) {
                preferencesManager.setPrivateFolderPassword(newPassword)
                onSuccess()
            } else {
                onError()
            }
        }
    }

    fun lockPrivateFolder() {
        _isPrivateFolderUnlocked.value = false
        if (_activeCollectionFilter.value.type == CollectionFilterType.PRIVATE_FOLDER) {
            _activeCollectionFilter.value = ActiveCollectionFilter(CollectionFilterType.ALL)
        }
    }

    fun addBooksToPrivateFolder(bookIds: Set<String>) {
        viewModelScope.launch {
            preferencesManager.addBooksToPrivateFolder(bookIds)
        }
    }

    fun removeBookFromPrivateFolder(bookId: String) {
        viewModelScope.launch {
            preferencesManager.removeBookFromPrivateFolder(bookId)
        }
    }

    private val _activeCollectionFilter = MutableStateFlow(ActiveCollectionFilter(CollectionFilterType.ALL))
    val activeCollectionFilter: StateFlow<ActiveCollectionFilter> = _activeCollectionFilter.asStateFlow()

    private val _customBookOrder = MutableStateFlow<List<String>>(emptyList())
    val customBookOrder: StateFlow<List<String>> = _customBookOrder.asStateFlow()

    private val metadataFetchChannel = Channel<Book>(Channel.UNLIMITED)

    init {
        viewModelScope.launch {
            preferencesManager.customBookOrder.collect { savedOrder ->
                if (_customBookOrder.value.isEmpty() && savedOrder.isNotEmpty()) {
                    _customBookOrder.value = savedOrder
                }
            }
        }
        startMetadataFetchWorker()
        viewModelScope.launch {
            bookRepository.loadRecentBooks()
        }
        scanDeviceForBooks()
        viewModelScope.launch {
            if (preferencesManager.updateNotificationsEnabled.first()) {
                checkForUpdates(manual = false)
            }
        }
    }

    private fun startMetadataFetchWorker() {
        viewModelScope.launch(Dispatchers.IO) {
            for (book in metadataFetchChannel) {
                try {
                    val current = bookRepository.recentBooks.value.firstOrNull { it.id == book.id } ?: book
                    if (current.description.isNullOrBlank() || current.genres.isEmpty()) {
                        val meta = BookEnricher.fetchMetadata(current.title, current.author)
                        if (meta != null && (!meta.description.isNullOrBlank() || meta.genres.isNotEmpty())) {
                            val newDesc = if (current.description.isNullOrBlank()) meta.description else current.description
                            val newGenres = if (current.genres.isEmpty()) meta.genres else current.genres
                            val newSeries = if (current.series.isNullOrBlank()) meta.series else current.series
                            val newSeriesNumber = current.seriesNumber ?: meta.seriesNumber
                            bookRepository.updateBookMetadata(
                                bookId = current.id,
                                title = current.title,
                                author = current.author,
                                description = newDesc ?: "",
                                genres = newGenres,
                                series = newSeries,
                                seriesNumber = newSeriesNumber
                            )
                        }
                        delay(250)
                    }
                } catch (_: Exception) {}
            }
        }
    }

    val librarySortOrder: StateFlow<LibrarySortOption> = preferencesManager.librarySortOrder
        .map {
            try { LibrarySortOption.valueOf(it) } catch (e: Exception) { LibrarySortOption.RECENT }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibrarySortOption.RECENT)

    fun setLibrarySortOrder(option: LibrarySortOption) {
        viewModelScope.launch {
            preferencesManager.setLibrarySortOrder(option.name)
        }
    }

    fun moveBookCustomOrder(bookId: String, direction: Int, currentBooks: List<Book>) {
        val currentOrder = if (_customBookOrder.value.isNotEmpty()) {
            _customBookOrder.value.toMutableList()
        } else {
            currentBooks.map { it.id }.toMutableList()
        }
        for (b in currentBooks) {
            if (!currentOrder.contains(b.id)) {
                currentOrder.add(b.id)
            }
        }
        val idx = currentOrder.indexOf(bookId)
        if (idx != -1) {
            var targetIdx = idx + direction
            if (targetIdx >= currentOrder.size && idx + 1 < currentOrder.size) {
                targetIdx = idx + 1
            } else if (targetIdx < 0 && idx - 1 >= 0) {
                targetIdx = idx - 1
            }
            targetIdx = targetIdx.coerceIn(0, currentOrder.size - 1)
            if (targetIdx != idx) {
                val item = currentOrder.removeAt(idx)
                currentOrder.add(targetIdx, item)
                _customBookOrder.value = currentOrder
                viewModelScope.launch {
                    preferencesManager.saveCustomBookOrder(currentOrder)
                }
            }
        }
    }

    fun startReorderMode(currentBooks: List<Book>) {
        viewModelScope.launch {
            preferencesManager.setLibrarySortOrder(LibrarySortOption.CUSTOM.name)
        }
        if (_customBookOrder.value.isEmpty() && currentBooks.isNotEmpty()) {
            val initial = currentBooks.map { it.id }
            _customBookOrder.value = initial
            viewModelScope.launch {
                preferencesManager.saveCustomBookOrder(initial)
            }
        }
    }

    fun setCollectionFilter(filter: ActiveCollectionFilter) {
        _activeCollectionFilter.value = filter
    }

    fun addUserCollection(name: String) {
        viewModelScope.launch { bookRepository.addUserCollection(name) }
    }

    fun removeUserCollection(name: String) {
        viewModelScope.launch {
            bookRepository.removeUserCollection(name)
            if (_activeCollectionFilter.value.customName == name) {
                _activeCollectionFilter.value = ActiveCollectionFilter(CollectionFilterType.ALL)
            }
        }
    }

    fun toggleFavorite(bookId: String) {
        viewModelScope.launch { bookRepository.toggleFavorite(bookId) }
    }

    fun updateBookCollections(bookId: String, collections: List<String>) {
        viewModelScope.launch { bookRepository.updateBookCollections(bookId, collections) }
    }

    fun updateBookPlacement(bookId: String, collections: List<String>, manualShelf: String?, isFavorite: Boolean) {
        viewModelScope.launch {
            bookRepository.updateBookPlacement(bookId, collections, manualShelf, isFavorite)
        }
    }

    fun setBookReadingProgress(bookId: String, progress: Int) {
        dispatchBookAction(BookAction.SetProgress(progress), BookTarget.Single(bookId))
    }

    fun updateBookCover(bookId: String, newCoverBase64: String?) {
        viewModelScope.launch { bookRepository.updateBookCover(bookId, newCoverBase64) }
    }

    fun autoDownloadMissingCovers(
        books: List<Book>,
        onComplete: (Int) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            var downloadedCount = 0
            for (book in books) {
                if (!book.coverBase64.isNullOrBlank()) continue
                try {
                    val cleanTitle = BookEnricher.cleanTitle(book.title)
                    val cleanAuthor = BookEnricher.cleanAuthor(book.author)
                    val query = if (cleanAuthor.isNotBlank()) "$cleanTitle $cleanAuthor" else cleanTitle
                    val results = BookEnricher.searchCovers(query, fallbackTitle = cleanTitle)
                    val bestCover = results.firstOrNull()
                    if (bestCover != null) {
                        val base64 = BookEnricher.downloadCoverAsBase64(bestCover.highResUrl)
                        if (!base64.isNullOrBlank()) {
                            bookRepository.updateBookCover(book.id, base64)
                            downloadedCount++
                        }
                    }
                } catch (_: Exception) {}
            }
            withContext(Dispatchers.Main) {
                onComplete(downloadedCount)
            }
        }
    }

    fun autoEnrichMissingMetadata(
        books: List<Book>,
        onComplete: (Int) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val candidates = books.filter { it.deletedAtTimestamp == null && (it.description.isNullOrBlank() || it.genres.isEmpty()) }
            var enrichedCount = 0
            for (book in candidates) {
                try {
                    val meta = BookEnricher.fetchMetadata(book.title, book.author)
                    if (meta != null && (!meta.description.isNullOrBlank() || meta.genres.isNotEmpty())) {
                        val current = bookRepository.recentBooks.value.firstOrNull { it.id == book.id } ?: book
                        val newDesc = if (current.description.isNullOrBlank()) meta.description else current.description
                        val newGenres = if (current.genres.isEmpty()) meta.genres else current.genres
                        val newSeries = if (current.series.isNullOrBlank()) meta.series else current.series
                        val newSeriesNumber = current.seriesNumber ?: meta.seriesNumber
                        bookRepository.updateBookMetadata(
                            bookId = current.id,
                            title = current.title,
                            author = current.author,
                            description = newDesc ?: "",
                            genres = newGenres,
                            series = newSeries,
                            seriesNumber = newSeriesNumber
                        )
                        enrichedCount++
                    }
                    delay(300)
                } catch (_: Exception) {}
            }
            withContext(Dispatchers.Main) {
                onComplete(enrichedCount)
            }
        }
    }

    fun exportBackup(
        uri: Uri,
        contentResolver: ContentResolver,
        includeBookFiles: Boolean = true,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val outputStream = contentResolver.openOutputStream(uri)
                    ?: throw java.io.IOException("Не удалось открыть файл для записи")
                val count = outputStream.use { out ->
                    val res = bookRepository.backupManager.exportBackup(out, includeBookFiles)
                    res.getOrThrow()
                }
                withContext(Dispatchers.Main) {
                    onSuccess(count)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: "Ошибка экспорта")
                }
            }
        }
    }

    fun exportBackup(outputStream: OutputStream, includeBookFiles: Boolean = true, onSuccess: (Int) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = bookRepository.backupManager.exportBackup(outputStream, includeBookFiles)
            withContext(Dispatchers.Main) {
                res.onSuccess { count ->
                    onSuccess(count)
                }.onFailure { e ->
                    onError(e.localizedMessage ?: "Ошибка экспорта")
                }
            }
        }
    }

    fun exportBackupToTempFile(includeBookFiles: Boolean = true, onSuccess: (File, Int) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = bookRepository.backupManager.exportBackupToTempFile(includeBookFiles)
            res.onSuccess { pair ->
                onSuccess(pair.first, pair.second)
            }.onFailure { e ->
                onError(e.localizedMessage ?: "Ошибка создания файла")
            }
        }
    }

    fun importBackup(
        uri: Uri,
        contentResolver: ContentResolver,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("Не удалось открыть файл для чтения")
                val count = inputStream.use { inStream ->
                    val res = bookRepository.backupManager.importBackup(inStream)
                    res.getOrThrow()
                }
                bookRepository.loadRecentBooks()
                withContext(Dispatchers.Main) {
                    onSuccess(count)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: "Ошибка импорта")
                }
            }
        }
    }

    fun importBackup(inputStream: InputStream, onSuccess: (Int) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = bookRepository.backupManager.importBackup(inputStream)
            withContext(Dispatchers.Main) {
                res.onSuccess { count ->
                    bookRepository.loadRecentBooks()
                    onSuccess(count)
                }.onFailure { e ->
                    onError(e.localizedMessage ?: "Ошибка импорта")
                }
            }
        }
    }

    val filteredRecentBooks: StateFlow<List<Book>> = kotlinx.coroutines.flow.combine(
        recentBooks,
        _searchQuery,
        _activeCollectionFilter,
        preferencesManager.librarySortOrder,
        _customBookOrder,
        preferencesManager.privateBookIds
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val books = args[0] as List<Book>
        val query = args[1] as String
        val filter = args[2] as ActiveCollectionFilter
        val sortStr = args[3] as String
        @Suppress("UNCHECKED_CAST")
        val customOrderList = args[4] as List<String>
        @Suppress("UNCHECKED_CAST")
        val privateIds = args[5] as Set<String>

        val isTrashActive = filter.type == CollectionFilterType.TRASH
        val isPrivateActive = filter.type == CollectionFilterType.PRIVATE_FOLDER

        val baseBooks: List<Book> = if (isTrashActive) {
            books.filter { it.deletedAtTimestamp != null }
        } else {
            val nonTrash = books.filter { it.deletedAtTimestamp == null }
            if (isPrivateActive) {
                nonTrash.filter { it.id in privateIds }
            } else {
                nonTrash.filter { it.id !in privateIds }
            }
        }

        val q = query.trim()
        val searchFiltered: List<Book> = if (q.isEmpty()) {
            baseBooks
        } else {
            baseBooks.filter {
                it.title.contains(q, ignoreCase = true) ||
                it.author.contains(q, ignoreCase = true) ||
                (it.series?.contains(q, ignoreCase = true) == true) ||
                it.format.name.equals(q, ignoreCase = true) ||
                it.genres.any { genre -> genre.contains(q, ignoreCase = true) }
            }
        }

        val collectionFiltered: List<Book> = when (filter.type) {
            CollectionFilterType.ALL, CollectionFilterType.PRIVATE_FOLDER, CollectionFilterType.TRASH -> searchFiltered
            CollectionFilterType.READING -> searchFiltered.filter { it.isReadingStarted }
            CollectionFilterType.FAVORITES -> searchFiltered.filter { it.isFavorite }
            CollectionFilterType.SERIES -> searchFiltered.filter { !it.series.isNullOrBlank() }
            CollectionFilterType.UNREAD -> searchFiltered.filter { it.isUnread }
            CollectionFilterType.FINISHED -> searchFiltered.filter { it.isFinished }
            CollectionFilterType.CUSTOM -> {
                val custom = filter.customName ?: ""
                searchFiltered.filter { it.collections.contains(custom) }
            }
        }

        val sortedBooks: List<Book> = if (isTrashActive) {
            collectionFiltered.sortedByDescending { it.deletedAtTimestamp ?: 0L }
        } else {
            val sortOption = try { LibrarySortOption.valueOf(sortStr) } catch (e: Exception) { LibrarySortOption.RECENT }
            when (sortOption) {
                LibrarySortOption.RECENT -> collectionFiltered.sortedByDescending { it.lastReadTimestamp }
                LibrarySortOption.TITLE -> collectionFiltered.sortedBy { it.title.lowercase() }
                LibrarySortOption.AUTHOR -> collectionFiltered.sortedBy { it.author.lowercase() }
                LibrarySortOption.SERIES -> {
                    collectionFiltered.sortedWith(
                        compareBy<Book> { it.series.isNullOrBlank() }
                            .thenBy { it.series?.lowercase() ?: "" }
                            .thenBy { it.seriesNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() }
                    )
                }
                LibrarySortOption.CUSTOM -> {
                    if (customOrderList.isEmpty()) {
                        collectionFiltered
                    } else {
                        val orderMap = customOrderList.withIndex().associate { it.value to it.index }
                        collectionFiltered.sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }
                    }
                }
            }
        }
        sortedBooks
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Unified entry point for single-book and multi-select batch mutations.
     */
    fun dispatchBookAction(action: BookAction, target: BookTarget) {
        val ids = target.bookIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            when (action) {
                is BookAction.MoveToTrash -> {
                    if (ids.size == 1) {
                        bookRepository.moveToTrash(ids.first())
                    } else {
                        bookRepository.batchMoveToTrash(ids)
                    }
                }
                is BookAction.RestoreFromTrash -> {
                    if (ids.size == 1) {
                        bookRepository.restoreFromTrash(ids.first())
                    } else {
                        bookRepository.batchRestoreFromTrash(ids)
                    }
                }
                is BookAction.DeletePermanently -> {
                    if (ids.size == 1) {
                        bookRepository.deletePermanently(ids.first())
                    } else {
                        bookRepository.batchDeletePermanently(ids)
                    }
                }
                is BookAction.SetProgress -> {
                    if (ids.size == 1) {
                        bookRepository.setBookReadingProgress(ids.first(), action.progressPercent)
                    } else {
                        bookRepository.batchSetReadingProgress(ids, action.progressPercent)
                    }
                }
                is BookAction.AddToCollection -> {
                    if (ids.size == 1) {
                        val book = bookRepository.recentBooks.value.find { it.id == ids.first() }
                        val currentCols = book?.collections ?: emptyList()
                        if (!currentCols.contains(action.collectionName)) {
                            bookRepository.updateBookCollections(ids.first(), currentCols + action.collectionName)
                        }
                    } else {
                        bookRepository.batchAddToCollection(ids, action.collectionName)
                    }
                }
                is BookAction.TogglePrivate -> {
                    if (action.makePrivate) {
                        preferencesManager.addBooksToPrivateFolder(ids)
                    } else {
                        preferencesManager.removeBooksFromPrivateFolder(ids)
                    }
                }
            }
        }
    }

    fun moveToTrash(bookId: String) = dispatchBookAction(BookAction.MoveToTrash, BookTarget.Single(bookId))

    fun restoreFromTrash(bookId: String) = dispatchBookAction(BookAction.RestoreFromTrash, BookTarget.Single(bookId))

    fun deletePermanently(bookId: String) = dispatchBookAction(BookAction.DeletePermanently, BookTarget.Single(bookId))

    fun clearTrash() {
        viewModelScope.launch {
            bookRepository.clearTrash()
        }
    }

    fun updateBookMetadata(
        bookId: String,
        title: String,
        author: String,
        series: String?,
        seriesNumber: Int?,
        genres: List<String>,
        description: String?,
        userNote: String? = null,
        updateUserNote: Boolean = false,
        writeToFile: Boolean = false,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val ok = bookRepository.updateBookMetadata(
                bookId = bookId,
                title = title,
                author = author,
                series = series,
                seriesNumber = seriesNumber,
                genres = genres,
                description = description,
                userNote = userNote,
                updateUserNote = updateUserNote,
                writeToFile = writeToFile
            )
            onResult?.invoke(ok)
        }
    }

    fun removeBook(bookId: String) {
        viewModelScope.launch {
            bookRepository.removeBook(bookId)
        }
    }

    // --- Batch Operations (Multi-Select) delegating to BookActionDispatcher ---

    fun batchMoveToTrash(bookIds: Set<String>) =
        dispatchBookAction(BookAction.MoveToTrash, BookTarget.Multiple(bookIds))

    fun batchRestoreFromTrash(bookIds: Set<String>) =
        dispatchBookAction(BookAction.RestoreFromTrash, BookTarget.Multiple(bookIds))

    fun batchDeletePermanently(bookIds: Set<String>) =
        dispatchBookAction(BookAction.DeletePermanently, BookTarget.Multiple(bookIds))

    fun batchSetReadingProgress(bookIds: Set<String>, progress: Int) =
        dispatchBookAction(BookAction.SetProgress(progress), BookTarget.Multiple(bookIds))

    fun batchAddToCollection(bookIds: Set<String>, collectionName: String) =
        dispatchBookAction(BookAction.AddToCollection(collectionName), BookTarget.Multiple(bookIds))

    fun batchTogglePrivate(bookIds: Set<String>, makePrivate: Boolean) =
        dispatchBookAction(BookAction.TogglePrivate(makePrivate), BookTarget.Multiple(bookIds))

    fun batchSetManualShelf(bookIds: Set<String>, manualShelf: String?) {
        viewModelScope.launch {
            bookRepository.batchSetManualShelf(bookIds, manualShelf)
        }
    }

    fun batchSetFavorite(bookIds: Set<String>, isFavorite: Boolean) {
        viewModelScope.launch {
            bookRepository.batchSetFavorite(bookIds, isFavorite)
        }
    }

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Idle)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Float?>(null)
    val downloadProgress: StateFlow<Float?> = _downloadProgress.asStateFlow()

    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _updateInstallState =
        MutableStateFlow<UpdateInstallState>(UpdateInstallState.Idle)
    val updateInstallState: StateFlow<UpdateInstallState> = _updateInstallState.asStateFlow()

    private var downloadedApk: File? = null
    private var updateDownloadJob: kotlinx.coroutines.Job? = null

    private val _foundDeviceFiles = MutableStateFlow<List<File>>(emptyList())
    val foundDeviceFiles: StateFlow<List<File>> = _foundDeviceFiles.asStateFlow()

    private var updateDismissedThisSession: Boolean = false

    fun checkForUpdates(manual: Boolean = true, context: Context? = null) {
        viewModelScope.launch {
            if (!manual && !preferencesManager.updateNotificationsEnabled.first()) {
                return@launch
            }
            if (!manual && updateDismissedThisSession) {
                return@launch
            }
            _updateCheckState.value = if (manual) UpdateCheckState.Checking else UpdateCheckState.Idle
            val currentVersion = "v${com.aura.reader.BuildConfig.VERSION_NAME}"
            val isBeta = preferencesManager.updateChannel.first() == "BETA"
            val result = AppUpdateManager.checkForUpdates(currentVersion, isBetaChannel = isBeta)
            result.onSuccess { info ->
                if (info != null && info.isAvailable) {
                    val skipped = preferencesManager.skippedUpdateVersion.first()
                    if (!manual && skipped.isNotBlank() && skipped.equals(info.latestVersion, ignoreCase = true)) {
                        return@onSuccess
                    }
                    _updateInfo.value = info
                    if (manual) _updateCheckState.value = UpdateCheckState.Idle
                    if (preferencesManager.updateNotificationsEnabled.first() && !manual) {
                        context?.let { AppUpdateManager.showUpdateNotification(it, info.latestVersion) }
                    }
                } else if (manual) {
                    // The button shows this inline, so it is a calm result rather
                    // than a red error snackbar.
                    _updateCheckState.value = UpdateCheckState.UpToDate
                }
            }.onFailure { e ->
                if (manual) {
                    _updateCheckState.value = UpdateCheckState.Failed(e.localizedMessage)
                }
            }
        }
    }

    /**
     * Opens the direct APK download or GitHub release page in the system browser.
     */
    fun downloadAndInstallUpdate(context: Context) {
        val info = _updateInfo.value ?: return
        openUpdatePage(context, info.apkUrl ?: info.releaseUrl)
        dismissUpdateDialog()
    }

    /** Re-opens the browser download page. */
    fun installDownloadedUpdate(context: Context) {
        val info = _updateInfo.value ?: return
        openUpdatePage(context, info.apkUrl ?: info.releaseUrl)
        dismissUpdateDialog()
    }

    fun resetUpdateInstallState() {
        _updateInstallState.value = UpdateInstallState.Idle
    }

    fun dismissUpdateDialog() {
        updateDismissedThisSession = true
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateInstallState.value = UpdateInstallState.Idle
        _updateInfo.value = null
    }

    fun skipUpdateVersion(version: String) {
        updateDismissedThisSession = true
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateInstallState.value = UpdateInstallState.Idle
        _updateInfo.value = null
        viewModelScope.launch {
            preferencesManager.setSkippedUpdateVersion(version)
        }
    }

    fun openUpdatePage(context: Context, releaseUrl: String) {
        AppUpdateManager.openReleasePage(context, releaseUrl)
    }

    private var scanJob: kotlinx.coroutines.Job? = null

    fun scanDeviceForBooks() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch(Dispatchers.IO) {
            val list = mutableListOf<File>()
            val candidates = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                File(Environment.getExternalStorageDirectory(), "Books"),
                File(Environment.getExternalStorageDirectory(), "Download"),
                File(Environment.getExternalStorageDirectory(), "Documents")
            )

            for (dir in candidates) {
                if (dir.exists() && dir.isDirectory) {
                    try {
                        dir.walkTopDown().maxDepth(3).forEach { file ->
                            val name = file.name.lowercase()
                            if (file.isFile && (name.endsWith(".fb2") || name.endsWith(".fb2.zip") || name.endsWith(".epub") || name.endsWith(".txt") || name.endsWith(".pdf") || name.endsWith(".mobi") || name.endsWith(".cbz"))) {
                                if (!list.any { it.absolutePath == file.absolutePath }) {
                                    list.add(file)
                                }
                            }
                        }
                    } catch (e: Exception) {}
                }
            }
            _foundDeviceFiles.value = list.sortedByDescending { it.lastModified() }
        }
    }

    private fun tryAutoFetchMetadata(book: Book) {
        if (!autoFetchMetadataEnabled.value) return
        if (!book.description.isNullOrBlank() && book.genres.isNotEmpty()) return
        metadataFetchChannel.trySend(book)
    }

    fun openBook(book: Book) {
        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loading
            val result = bookRepository.openBook(book)
            result.onSuccess { openedBook ->
                _uiState.value = LibraryUiState.Success(openedBook)
            }.onFailure { error ->
                _uiState.value = LibraryUiState.Error(error.localizedMessage ?: "Не удалось открыть книгу")
            }
        }
    }

    fun openBookFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loading
            val result = bookRepository.openBookFromUri(uri)
            result.onSuccess { book ->
                _uiState.value = LibraryUiState.Success(book)
                tryAutoFetchMetadata(book)
            }.onFailure { error ->
                _uiState.value = LibraryUiState.Error(error.localizedMessage ?: "Не удалось открыть книгу")
            }
        }
    }

    fun openBooksFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            openBookFromUri(uris.first())
            return
        }

        viewModelScope.launch {
            _uiState.value = LibraryUiState.Loading
            var addedCount = 0
            val errors = mutableListOf<String>()

            for (uri in uris) {
                val result = bookRepository.openBookFromUri(uri)
                result.onSuccess { book ->
                    addedCount++
                    tryAutoFetchMetadata(book)
                }.onFailure { e ->
                    errors.add(e.localizedMessage ?: "Неизвестная ошибка")
                }
            }

            if (addedCount > 0) {
                if (errors.isEmpty()) {
                    _uiState.value = LibraryUiState.Message("Добавлено книг в библиотеку: $addedCount")
                } else {
                    val firstErr = errors.first()
                    _uiState.value = LibraryUiState.Message("Добавлено книг: $addedCount. $firstErr")
                }
            } else {
                val firstErr = errors.firstOrNull() ?: "Не удалось добавить выбранные файлы"
                _uiState.value = LibraryUiState.Error(firstErr)
            }
        }
    }

    fun importBooksWithValidation(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val validUris = mutableListOf<Uri>()
        val invalidNames = mutableListOf<String>()

        for (uri in uris) {
            val name = bookRepository.getDisplayName(uri) ?: uri.lastPathSegment ?: "файл"
            if (bookRepository.isSupportedBookUri(uri)) {
                validUris.add(uri)
            } else {
                invalidNames.add(name)
            }
        }

        if (invalidNames.isNotEmpty() && validUris.isEmpty()) {
            val namesStr = invalidNames.take(2).joinToString(", ")
            _uiState.value = LibraryUiState.Error("Формат «$namesStr» не поддерживается. Aura Reader предназначен для FB2, FB2.ZIP и EPUB.")
            return
        }

        if (validUris.isNotEmpty()) {
            openBooksFromUris(validUris)
        }

        if (invalidNames.isNotEmpty()) {
            val namesStr = invalidNames.take(2).joinToString(", ")
            _uiState.value = LibraryUiState.Error("Пропущены неподдерживаемые файлы: $namesStr")
        }
    }

    fun scanAndImportFolder(context: Context, treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {}

            _uiState.value = LibraryUiState.Loading

            val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            if (rootDoc == null || !rootDoc.isDirectory) {
                _uiState.value = LibraryUiState.Error("Не удалось получить доступ к папке")
                return@launch
            }

            val foundUris = mutableListOf<Uri>()
            scanFolderRecursive(rootDoc, foundUris, maxDepth = 4)

            if (foundUris.isEmpty()) {
                _uiState.value = LibraryUiState.Error("В выбранной папке не найдено книг FB2 или EPUB")
                return@launch
            }

            var addedCount = 0
            for (uri in foundUris) {
                val res = bookRepository.openBookFromUri(uri)
                if (res.isSuccess) {
                    addedCount++
                    res.getOrNull()?.let { tryAutoFetchMetadata(it) }
                }
            }

            if (addedCount > 0) {
                _uiState.value = LibraryUiState.Message("Найдено и добавлено книг в библиотеку: $addedCount")
            } else {
                _uiState.value = LibraryUiState.Message("Книги из папки уже есть в библиотеке")
            }
        }
    }

    private fun scanFolderRecursive(dir: DocumentFile, result: MutableList<Uri>, maxDepth: Int) {
        if (maxDepth <= 0) return
        val files = dir.listFiles()
        for (file in files) {
            if (file.isDirectory) {
                scanFolderRecursive(file, result, maxDepth - 1)
            } else if (file.isFile) {
                val name = file.name?.lowercase() ?: ""
                if (name.endsWith(".fb2") || name.endsWith(".fb2.zip") || name.endsWith(".epub") || name.endsWith(".txt") || name.endsWith(".pdf") || name.endsWith(".mobi") || name.endsWith(".cbz")) {
                    result.add(file.uri)
                }
            }
        }
    }

    fun openBookFromFile(file: File) {
        openBookFromUri(Uri.fromFile(file))
    }

    fun openSampleBook() {
        val sample = bookRepository.loadSampleBook(appLanguage.value)
        _uiState.value = LibraryUiState.Success(sample)
    }

    fun resetUiState() {
        _uiState.value = LibraryUiState.Idle
    }
}
