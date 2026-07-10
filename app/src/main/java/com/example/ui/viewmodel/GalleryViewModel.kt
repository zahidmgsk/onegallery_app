package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.MediaItem
import com.example.data.repository.MediaRepository
import com.example.data.api.GeminiClient
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class NavState(
    val route: String,
    val selectedAlbum: String? = null,
    val activeMediaItem: MediaItem? = null
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("onegallery_prefs", Context.MODE_PRIVATE)
    private val repository: MediaRepository

    // Native Flows from Room
    val allMedia: StateFlow<List<MediaItem>>
    val favorites: StateFlow<List<MediaItem>>
    val hiddenMedia: StateFlow<List<MediaItem>>
    val deletedMedia: StateFlow<List<MediaItem>>
    val customAlbums: StateFlow<List<String>>

    // Navigation and UI states
    private val _activeRoute = MutableStateFlow("photos") // photos, collections, explore, details, settings, trash, hidden
    val activeRoute: StateFlow<String> = _activeRoute.asStateFlow()

    private val _selectedAlbum = MutableStateFlow<String?>(null)
    val selectedAlbum: StateFlow<String?> = _selectedAlbum.asStateFlow()

    val albumMedia: StateFlow<List<MediaItem>> = _selectedAlbum
        .flatMapLatest { album ->
            if (album != null) repository.getMediaByAlbum(album) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeMediaItem = MutableStateFlow<MediaItem?>(null)
    val activeMediaItem: StateFlow<MediaItem?> = _activeMediaItem.asStateFlow()

    private val _detailList = MutableStateFlow<List<MediaItem>>(emptyList())
    val detailList: StateFlow<List<MediaItem>> = _detailList.asStateFlow()

    // PIN lock management for Private safe (Hidden)
    private val _vaultPin = MutableStateFlow(sharedPrefs.getString("vault_pin", "") ?: "")
    val isVaultPinSet: StateFlow<Boolean> = _vaultPin.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _vaultSecurityQuestion = MutableStateFlow(sharedPrefs.getString("vault_security_question", "") ?: "")
    val vaultSecurityQuestion: StateFlow<String> = _vaultSecurityQuestion.asStateFlow()

    private val _vaultSecurityAnswer = MutableStateFlow(sharedPrefs.getString("vault_security_answer", "") ?: "")
    val vaultSecurityAnswer: StateFlow<String> = _vaultSecurityAnswer.asStateFlow()

    // Gemini API states
    private val _aiResponse = MutableStateFlow<String?>(null)
    val aiResponse: StateFlow<String?> = _aiResponse.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    // Selected grid size: OnePlus has option to switch grid size
    private val _gridColumns = MutableStateFlow(3)
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    // Theme and Animation Preferences
    private val _selectedTheme = MutableStateFlow(sharedPrefs.getString("app_theme", "oxygen_dark") ?: "oxygen_dark")
    val selectedTheme: StateFlow<String> = _selectedTheme.asStateFlow()

    private val _animationSpeed = MutableStateFlow(sharedPrefs.getString("animation_speed", "fluid") ?: "fluid") // fluid, standard, disabled
    val animationSpeed: StateFlow<String> = _animationSpeed.asStateFlow()

    fun setTheme(themeId: String) {
        _selectedTheme.value = themeId
        sharedPrefs.edit().putString("app_theme", themeId).apply()
    }

    fun setAnimationSpeed(speed: String) {
        _animationSpeed.value = speed
        sharedPrefs.edit().putString("animation_speed", speed).apply()
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = MediaRepository(database.mediaDao())

        // Collect and expose states
        allMedia = repository.allMedia
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        favorites = repository.favorites
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        hiddenMedia = repository.hiddenMedia
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        deletedMedia = repository.deletedMedia
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        customAlbums = repository.customAlbums
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Initial launch checks
        viewModelScope.launch {
            repository.deletePreloadedMedia()
            repository.scanDeviceImages(application)
        }
    }

    // Navigation back stack to support one-step back
    private val _backStack = MutableStateFlow<List<NavState>>(listOf(NavState("photos")))
    val backStack: StateFlow<List<NavState>> = _backStack.asStateFlow()

    private fun navigateTo(route: String, selectedAlbum: String?, activeMediaItem: MediaItem?) {
        val newState = NavState(route, selectedAlbum, activeMediaItem)
        val currentStack = _backStack.value
        val top = currentStack.lastOrNull()

        if (route == "photos" || route == "collections" || route == "explore") {
            // Reset backstack to have just this bottom-level screen to avoid infinite cycles
            _backStack.value = listOf(newState)
        } else {
            if (top != newState) {
                _backStack.value = currentStack + newState
            }
        }

        _activeRoute.value = route
        _selectedAlbum.value = selectedAlbum
        _activeMediaItem.value = activeMediaItem

        if (route != "details") {
            _aiResponse.value = null
        }
        if (route != "hidden" && _isVaultUnlocked.value) {
            _isVaultUnlocked.value = false
        }
    }

    fun goBack(): Boolean {
        val currentStack = _backStack.value
        if (currentStack.size > 1) {
            val updatedStack = currentStack.dropLast(1)
            _backStack.value = updatedStack
            val previousState = updatedStack.last()

            _activeRoute.value = previousState.route
            _selectedAlbum.value = previousState.selectedAlbum
            _activeMediaItem.value = previousState.activeMediaItem

            if (previousState.route != "details") {
                _aiResponse.value = null
            }
            if (previousState.route != "hidden" && _isVaultUnlocked.value) {
                _isVaultUnlocked.value = false
            }
            return true
        }
        return false
    }

    fun setRoute(route: String) {
        val album = if (route == "album_detail") _selectedAlbum.value else null
        val media = if (route == "details") _activeMediaItem.value else null
        navigateTo(route, album, media)
    }

    fun selectAlbum(albumName: String?) {
        if (albumName != null) {
            navigateTo("album_detail", albumName, null)
        } else {
            navigateTo("collections", null, null)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setActiveMedia(item: MediaItem?, list: List<MediaItem> = emptyList()) {
        if (item != null) {
            _detailList.value = if (list.isNotEmpty()) {
                list
            } else {
                val currentRoute = _activeRoute.value
                when (currentRoute) {
                    "album_detail" -> albumMedia.value
                    "hidden" -> hiddenMedia.value
                    "photos" -> {
                        if (searchQuery.value.isNotEmpty()) {
                            allMedia.value.filter {
                                it.title.contains(searchQuery.value, ignoreCase = true) ||
                                        it.category.contains(searchQuery.value, ignoreCase = true) ||
                                        (it.customAlbum?.contains(searchQuery.value, ignoreCase = true) == true)
                            }
                        } else {
                            allMedia.value
                        }
                    }
                    else -> allMedia.value
                }
            }
            navigateTo("details", _selectedAlbum.value, item)
        } else {
            _detailList.value = emptyList()
            if (!goBack()) {
                navigateTo("photos", null, null)
            }
        }
    }

    fun updateActiveMediaItem(item: MediaItem) {
        _activeMediaItem.value = item
        val currentStack = _backStack.value
        if (currentStack.isNotEmpty() && currentStack.last().route == "details") {
            val updatedStack = currentStack.dropLast(1) + currentStack.last().copy(activeMediaItem = item)
            _backStack.value = updatedStack
        }
        _aiResponse.value = null
    }

    fun setGridColumns(cols: Int) {
        _gridColumns.value = cols.coerceIn(2, 5)
    }

    // Media interaction wrappers
    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            repository.toggleFavorite(item.id)
            // If currently viewing details, sync state
            if (_activeMediaItem.value?.id == item.id) {
                _activeMediaItem.value = _activeMediaItem.value?.copy(isFavorite = !item.isFavorite)
            }
        }
    }

    fun deleteMedia(item: MediaItem) {
        viewModelScope.launch {
            repository.moveToTrash(item.id)
            if (_activeMediaItem.value?.id == item.id) {
                _activeMediaItem.value = null
                setRoute("photos")
            }
        }
    }

    fun restoreMedia(item: MediaItem) {
        viewModelScope.launch {
            repository.restoreFromTrash(item.id)
        }
    }

    fun permanentlyDeleteMedia(item: MediaItem) {
        viewModelScope.launch {
            repository.deletePermanently(item)
        }
    }

    fun clearAllTrash() {
        viewModelScope.launch {
            repository.clearTrash()
        }
    }

    fun toggleHideMedia(item: MediaItem) {
        viewModelScope.launch {
            repository.toggleHide(item.id)
            if (_activeMediaItem.value?.id == item.id) {
                _activeMediaItem.value = null
                setRoute("photos")
            }
        }
    }

    fun addCustomMedia(url: String, title: String, category: String, album: String?) {
        viewModelScope.launch {
            val newItem = MediaItem(
                uriString = url,
                title = title,
                category = category,
                customAlbum = album,
                timestamp = System.currentTimeMillis()
            )
            repository.insertMedia(newItem)
        }
    }

    fun createCustomAlbum(albumName: String) {
        viewModelScope.launch {
            // Find a random sample photo or pre-populated photo to put in this album,
            // or let it start as empty / prompt to add.
            // Putting at least 1 image creates a physical folder category instantly.
            val list = allMedia.value
            if (list.isNotEmpty()) {
                val item = list.first()
                repository.addToAlbum(item.id, albumName)
            }
        }
    }

    fun movePhotoToAlbum(itemId: Int, albumName: String) {
        viewModelScope.launch {
            repository.addToAlbum(itemId, albumName)
            // Sync active view
            val active = _activeMediaItem.value
            if (active != null && active.id == itemId) {
                _activeMediaItem.value = active.copy(customAlbum = albumName)
            }
        }
    }

    fun dissolveAlbum(albumName: String) {
        viewModelScope.launch {
            repository.dissolveAlbum(albumName)
        }
    }

    fun deleteAlbumAndTrashMedia(albumName: String) {
        viewModelScope.launch {
            repository.deleteAlbumAndTrashMedia(albumName)
        }
    }

    // Vault PIN security
    fun setupVaultPin(pin: String) {
        if (pin.length == 4 && pin.all { it.isDigit() }) {
            sharedPrefs.edit().putString("vault_pin", pin).apply()
            _vaultPin.value = pin
            _isVaultUnlocked.value = true
            _pinError.value = null
        } else {
            _pinError.value = "PIN must be exactly 4 digits"
        }
    }

    fun unlockVault(pin: String): Boolean {
        return if (pin == _vaultPin.value) {
            _isVaultUnlocked.value = true
            _pinError.value = null
            true
        } else {
            _pinError.value = "Incorrect PIN, please try again."
            false
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun setupVaultSecurityQuestionAndAnswer(question: String, answer: String) {
        sharedPrefs.edit()
            .putString("vault_security_question", question)
            .putString("vault_security_answer", answer.trim().lowercase())
            .apply()
        _vaultSecurityQuestion.value = question
        _vaultSecurityAnswer.value = answer.trim().lowercase()
    }

    fun verifySecurityAnswer(enteredAnswer: String): Boolean {
        val savedAnswer = _vaultSecurityAnswer.value
        return savedAnswer.isNotEmpty() && enteredAnswer.trim().equals(savedAnswer, ignoreCase = true)
    }

    fun resetVaultPin() {
        sharedPrefs.edit()
            .remove("vault_pin")
            .remove("vault_security_question")
            .remove("vault_security_answer")
            .apply()
        _vaultPin.value = ""
        _vaultSecurityQuestion.value = ""
        _vaultSecurityAnswer.value = ""
        _isVaultUnlocked.value = false
    }

    // AI Assistant calls
    fun askAiAssistant(question: String, bitmap: Bitmap? = null) {
        val activeItem = _activeMediaItem.value ?: return
        _isAnalyzing.value = true
        _aiResponse.value = null

        viewModelScope.launch {
            val response = GeminiClient.askAssistantAboutImage(
                prompt = question,
                imageUrl = activeItem.uriString,
                localBitmap = bitmap
            )
            _aiResponse.value = response
            _isAnalyzing.value = false
        }
    }

    // Trigger full system scan manually
    fun triggerScan() {
        viewModelScope.launch {
            repository.deletePreloadedMedia()
            repository.scanDeviceImages(getApplication())
        }
    }
}
