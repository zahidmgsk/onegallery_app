package com.example.ui.view

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.request.ImageRequest
import com.example.data.database.MediaItem
import com.example.ui.theme.*
import com.example.ui.viewmodel.GalleryViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GalleryMainScreen(
    viewModel: GalleryViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // State collections
    val allMedia by viewModel.allMedia.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val hiddenMedia by viewModel.hiddenMedia.collectAsState()
    val deletedMedia by viewModel.deletedMedia.collectAsState()
    val customAlbums by viewModel.customAlbums.collectAsState()
    val activeRoute by viewModel.activeRoute.collectAsState()
    val selectedAlbum by viewModel.selectedAlbum.collectAsState()
    val albumMedia by viewModel.albumMedia.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeMediaItem by viewModel.activeMediaItem.collectAsState()
    val isVaultPinSet by viewModel.isVaultPinSet.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val pinError by viewModel.pinError.collectAsState()
    val vaultSecurityQuestion by viewModel.vaultSecurityQuestion.collectAsState()
    val aiResponse by viewModel.aiResponse.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val gridColumns by viewModel.gridColumns.collectAsState()
    val selectedTheme by viewModel.selectedTheme.collectAsState()
    val backStack by viewModel.backStack.collectAsState()

    val currentDetailList by viewModel.detailList.collectAsState()

    // System Back Handler to prevent exiting when not on the main photos screen
    val shouldInterceptBack = activeRoute != "photos" || searchQuery.isNotEmpty()
    BackHandler(enabled = shouldInterceptBack) {
        if (searchQuery.isNotEmpty() && activeRoute == "photos") {
            viewModel.setSearchQuery("")
        } else {
            if (!viewModel.goBack()) {
                viewModel.setRoute("photos")
            }
        }
    }

    // Modals & Sheets Control
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var showCreateAlbumDialog by remember { mutableStateOf(false) }
    var showAddToAlbumSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAiAssistantSheet by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSettingsResetDialog by remember { mutableStateOf(false) }

    // Floating Camera trigger
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            // Save Bitmap locally via simulated save
            coroutineScope.launch {
                // Convert bitmap to a base64 encoded block or temporary simulated cache for display
                val out = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                val base64 = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.DEFAULT)
                val simulatedUri = "data:image/jpeg;base64,$base64"

                viewModel.addCustomMedia(
                    url = simulatedUri,
                    title = "Camera Photo ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())}",
                    category = "Camera",
                    album = "Camera"
                )
                Toast.makeText(context, "Captured and saved to OnePlus Camera collection!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Dynamic Permission request
    val storagePermissions = rememberMultiplePermissionsState(
        permissions = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            listOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.CAMERA)
        } else {
            listOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.CAMERA)
        }
    ) { permissions ->
        if (permissions.all { it.value }) {
            viewModel.triggerScan()
            Toast.makeText(context, "Media permissions granted successfully!", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!storagePermissions.allPermissionsGranted) {
            storagePermissions.launchMultiplePermissionRequest()
        } else {
            viewModel.triggerScan()
        }
    }

    val albumCounts = remember(allMedia, customAlbums) {
        val counts = allMedia.groupingBy { it.customAlbum ?: "" }.eachCount()
        customAlbums.associateWith { counts[it] ?: 0 }
    }

    var activeDeletingAlbum by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = OnePlusBackgroundBlack,
        topBar = {
            if (activeRoute != "details") {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = OnePlusBackgroundBlack,
                        titleContentColor = Color.White
                    ),
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "OneGallery",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                when (activeRoute) {
                                    "photos" -> "Latest Photos"
                                    "collections" -> "Collections"
                                    "explore" -> "Smart Explore"
                                    "trash" -> "Trash Recycler"
                                    "hidden" -> "Hidden Private Vault"
                                    "album_detail" -> "Album: ${selectedAlbum ?: ""}"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = OnePlusAccentGrey,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    },
                    actions = {
                        if (activeRoute == "photos" || activeRoute == "album_detail" || activeRoute == "collections") {
                            IconButton(
                                onClick = { showAddUrlDialog = true },
                                modifier = Modifier.testTag("add_custom_photo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add image link", tint = Color.White)
                            }
                        }
                        if (activeRoute != "settings") {
                            IconButton(
                                onClick = { viewModel.setRoute("settings") },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Customize theme and animations", tint = Color.White)
                            }
                        }
                        IconButton(onClick = {
                            if (storagePermissions.allPermissionsGranted) {
                                viewModel.triggerScan()
                                Toast.makeText(context, "Scanning storage...", Toast.LENGTH_SHORT).show()
                            } else {
                                storagePermissions.launchMultiplePermissionRequest()
                            }
                        }, modifier = Modifier.testTag("system_scan_button")) {
                            Icon(Icons.Default.Refresh, contentDescription = "Scan Storage", tint = Color.White)
                        }
                    },
                    navigationIcon = {
                        if (activeRoute == "trash" || activeRoute == "hidden" || activeRoute == "album_detail" || activeRoute == "settings") {
                            IconButton(onClick = { 
                                if (!viewModel.goBack()) {
                                    if (activeRoute == "settings") {
                                        viewModel.setRoute("photos")
                                    } else {
                                        viewModel.setRoute("collections")
                                    }
                                }
                            }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        } else if (activeRoute == "photos" && searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear Search", tint = Color.White)
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (activeRoute == "photos" || activeRoute == "collections" || activeRoute == "explore") {
                NavigationBar(
                    containerColor = OnePlusDarkGrey,
                    tonalElevation = 8.dp,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    NavigationBarItem(
                        selected = activeRoute == "photos",
                        onClick = { viewModel.setRoute("photos") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OnePlusRed,
                            unselectedIconColor = OnePlusAccentGrey,
                            selectedTextColor = OnePlusRed,
                            unselectedTextColor = OnePlusAccentGrey,
                            indicatorColor = Color(0x2260A5FA)
                        ),
                        icon = { Icon(if (activeRoute == "photos") Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary, contentDescription = "Photos") },
                        label = { Text("Photos", fontWeight = FontWeight.Bold) }
                    )

                    NavigationBarItem(
                        selected = activeRoute == "collections" || activeRoute == "album_detail" || activeRoute == "trash" || activeRoute == "hidden",
                        onClick = { viewModel.setRoute("collections") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OnePlusRed,
                            unselectedIconColor = OnePlusAccentGrey,
                            selectedTextColor = OnePlusRed,
                            unselectedTextColor = OnePlusAccentGrey,
                            indicatorColor = Color(0x2260A5FA)
                        ),
                        icon = { Icon(if (activeRoute == "collections") Icons.Filled.FolderCopy else Icons.Outlined.FolderCopy, contentDescription = "Collections") },
                        label = { Text("Collections", fontWeight = FontWeight.Bold) }
                    )

                    NavigationBarItem(
                        selected = activeRoute == "explore",
                        onClick = { viewModel.setRoute("explore") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OnePlusRed,
                            unselectedIconColor = OnePlusAccentGrey,
                            selectedTextColor = OnePlusRed,
                            unselectedTextColor = OnePlusAccentGrey,
                            indicatorColor = Color(0x2260A5FA)
                        ),
                        icon = { Icon(if (activeRoute == "explore") Icons.Filled.GridGoldenratio else Icons.Outlined.GridGoldenratio, contentDescription = "Explore") },
                        label = { Text("Explore", fontWeight = FontWeight.Bold) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (activeRoute == "photos") {
                FloatingActionButton(
                    onClick = {
                        if (storagePermissions.allPermissionsGranted) {
                            cameraLauncher.launch()
                        } else {
                            storagePermissions.launchMultiplePermissionRequest()
                        }
                    },
                    containerColor = OnePlusRed,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("camera_fab")
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Capture Moment")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val animSpeed by viewModel.animationSpeed.collectAsState()

            AnimatedContent(
                targetState = activeRoute,
                transitionSpec = {
                    if (animSpeed == "disabled") {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val duration = if (animSpeed == "fluid") 280 else 180
                        val ease = if (animSpeed == "fluid") EaseOutQuart else FastOutSlowInEasing
                        
                        if (targetState == "details" || initialState == "details") {
                            (fadeIn(animationSpec = tween(duration, easing = ease)) + 
                             scaleIn(initialScale = 0.96f, animationSpec = tween(duration, easing = ease))) togetherWith
                            (fadeOut(animationSpec = tween(duration, easing = ease)) + 
                             scaleOut(targetScale = 0.98f, animationSpec = tween(duration, easing = ease)))
                        } else {
                            val isSlideLeft = when (initialState) {
                                "photos" -> false
                                "collections" -> targetState == "photos"
                                "explore" -> targetState == "photos" || targetState == "collections"
                                "settings" -> true
                                else -> false
                            }
                            if (isSlideLeft) {
                                (slideInHorizontally(animationSpec = tween(duration, easing = ease)) { width -> -(width * 0.10f).toInt() } + 
                                 fadeIn(animationSpec = tween(duration, easing = ease))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(duration, easing = ease)) { width -> (width * 0.10f).toInt() } + 
                                 fadeOut(animationSpec = tween(duration, easing = ease)))
                            } else {
                                (slideInHorizontally(animationSpec = tween(duration, easing = ease)) { width -> (width * 0.10f).toInt() } + 
                                 fadeIn(animationSpec = tween(duration, easing = ease))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(duration, easing = ease)) { width -> -(width * 0.10f).toInt() } + 
                                 fadeOut(animationSpec = tween(duration, easing = ease)))
                            }
                        }
                    }
                },
                label = "ScreenTransition"
            ) { targetRoute ->
                when (targetRoute) {
                    "photos" -> {
                        PhotosGridScreen(
                            mediaList = allMedia,
                            searchQuery = searchQuery,
                            gridColumns = gridColumns,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onColumnChange = { viewModel.setGridColumns(it) },
                            onItemClick = { item, list -> viewModel.setActiveMedia(item, list) }
                        )
                    }
                    "collections" -> {
                        val cameraCount = remember(allMedia) {
                            allMedia.count { it.customAlbum == "Camera" || it.customAlbum == "Camera Roll" || it.category == "Camera" }
                        }
                        CollectionsScreen(
                            customAlbums = customAlbums,
                            albumCounts = albumCounts,
                            mediaAllCount = allMedia.size,
                            favoritesCount = favorites.size,
                            cameraCount = cameraCount,
                            trashCount = deletedMedia.size,
                            allMedia = allMedia,
                            favoritesList = favorites,
                            deletedMediaList = deletedMedia,
                            createAlbumClick = { showCreateAlbumDialog = true },
                            onAlbumClick = { album ->
                                if (album == null) {
                                    viewModel.setRoute("photos")
                                } else {
                                    viewModel.selectAlbum(album)
                                }
                            },
                            onTrashClick = { viewModel.setRoute("trash") },
                            onHiddenClick = { viewModel.setRoute("hidden") },
                            onDeleteAlbumClick = { activeDeletingAlbum = it }
                        )
                    }
                    "album_detail" -> {
                        AlbumDetailScreen(
                            albumName = selectedAlbum ?: "",
                            items = albumMedia,
                            gridColumns = gridColumns,
                            onItemClick = { item, list -> viewModel.setActiveMedia(item, list) }
                        )
                    }
                    "explore" -> {
                        ExploreScreen(
                            mediaList = allMedia,
                            customAlbums = customAlbums,
                            albumCounts = albumCounts,
                            onCategoryClick = { category ->
                                viewModel.setSearchQuery(category)
                                viewModel.setRoute("photos")
                            },
                            onAlbumClick = { album ->
                                viewModel.selectAlbum(album)
                            },
                            onDeleteAlbumClick = { activeDeletingAlbum = it },
                            onItemClick = { item, list -> viewModel.setActiveMedia(item, list) }
                        )
                    }
                    "trash" -> {
                        TrashScreen(
                            deletedItems = deletedMedia,
                            onRestore = { viewModel.restoreMedia(it) },
                            onDeletePermanently = { viewModel.permanentlyDeleteMedia(it) },
                            onClearAll = { viewModel.clearAllTrash() }
                        )
                    }
                    "hidden" -> {
                        if (isVaultUnlocked) {
                            HiddenVaultScreen(
                                hiddenItems = hiddenMedia,
                                onUnhide = { viewModel.toggleHideMedia(it) },
                                onDelete = { viewModel.deleteMedia(it) },
                                onLockClick = { viewModel.lockVault() },
                                onResetPinClick = { showResetDialog = true }
                            )
                        } else {
                            VaultPinScreen(viewModel = viewModel)
                        }
                    }
                    "details" -> {
                        if (currentDetailList.isNotEmpty()) {
                            FullScreenDetailView(
                                itemList = currentDetailList,
                                initialItem = activeMediaItem ?: currentDetailList.first(),
                                aiResponse = aiResponse,
                                isAnalyzing = isAnalyzing,
                                onBack = { viewModel.setActiveMedia(null) },
                                onMediaItemChanged = { item -> viewModel.updateActiveMediaItem(item) },
                                onFavoriteToggle = { item -> viewModel.toggleFavorite(item) },
                                onDelete = { item -> viewModel.deleteMedia(item) },
                                onHide = { item -> viewModel.toggleHideMedia(item) },
                                onInfoClick = { showInfoSheet = true },
                                onAiClick = { showAiAssistantSheet = true },
                                onAddToAlbum = { showAddToAlbumSheet = true }
                            )
                        }
                    }
                    "settings" -> {
                        val allMediaCount = allMedia.size
                        val trashCount = deletedMedia.size
                        SettingsScreen(
                            currentTheme = selectedTheme,
                            currentSpeed = animSpeed,
                            onThemeSelect = { viewModel.setTheme(it) },
                            onSpeedSelect = { viewModel.setAnimationSpeed(it) },
                            onResetVaultPin = { showSettingsResetDialog = true },
                            vaultPinSet = isVaultPinSet,
                            allMediaCount = allMediaCount,
                            trashCount = trashCount
                        )
                    }
                }
            }

            // MODAL DIALOGS

            // 1. Add Image Link Dialog
            if (showAddUrlDialog) {
                var urlText by remember { mutableStateOf("") }
                var titleText by remember { mutableStateOf("") }
                val categories = listOf("Camera", "Download", "Other")
                var categoryText by remember {
                    mutableStateOf(
                        if (activeRoute == "album_detail" && selectedAlbum != null && selectedAlbum in categories) {
                            selectedAlbum!!
                        } else {
                            "Other"
                        }
                    )
                }

                Dialog(onDismissRequest = { showAddUrlDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Add Image Link",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = urlText,
                                onValueChange = { urlText = it },
                                label = { Text("Image URL", color = Color.Gray) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = OnePlusRed,
                                    unfocusedBorderColor = Color.Gray,
                                    focusedLabelColor = OnePlusRed
                                ),
                                textStyle = TextStyle(color = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("image_url_field")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = titleText,
                                onValueChange = { titleText = it },
                                label = { Text("Photo Title", color = Color.Gray) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = OnePlusRed,
                                    unfocusedBorderColor = Color.Gray,
                                    focusedLabelColor = OnePlusRed
                                ),
                                textStyle = TextStyle(color = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("image_title_field")
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text("Select Smart Category:", color = Color.LightGray, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categories.forEach { cat ->
                                    val isSel = categoryText == cat
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) OnePlusRed else OnePlusDarkGrey)
                                            .clickable { categoryText = cat }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            cat,
                                            color = if (isSel) Color.White else Color.LightGray,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showAddUrlDialog = false }) {
                                    Text("Cancel", color = Color.LightGray)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = {
                                        if (urlText.isNotEmpty() && urlText.startsWith("http")) {
                                            viewModel.addCustomMedia(
                                                url = urlText,
                                                title = titleText.ifEmpty { "Online Download" },
                                                category = categoryText,
                                                album = if (activeRoute == "album_detail") selectedAlbum else null
                                            )
                                            showAddUrlDialog = false
                                            Toast.makeText(context, "Photo linked in gallery!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Please enter a valid HTTP URL", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                                ) {
                                    Text("Add Stream")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Create Album Dialog
            if (showCreateAlbumDialog) {
                var albumName by remember { mutableStateOf("") }
                Dialog(onDismissRequest = { showCreateAlbumDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth()
                        ) {
                            Text(
                                "Create Smart Album",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = albumName,
                                onValueChange = { albumName = it },
                                label = { Text("Album Name", color = Color.Gray) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = OnePlusRed,
                                    unfocusedBorderColor = Color.Gray,
                                    focusedLabelColor = OnePlusRed
                                ),
                                textStyle = TextStyle(color = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("album_name_field")
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showCreateAlbumDialog = false }) {
                                    Text("Cancel", color = Color.LightGray)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = {
                                        if (albumName.trim().isNotEmpty()) {
                                            viewModel.createCustomAlbum(albumName.trim())
                                            showCreateAlbumDialog = false
                                            Toast.makeText(context, "New gallery collection created!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                                ) {
                                    Text("Create")
                                }
                            }
                        }
                    }
                }
            }

            if (activeDeletingAlbum != null) {
                val albumToDelete = activeDeletingAlbum!!
                val itemCount = albumCounts[albumToDelete] ?: 0
                Dialog(onDismissRequest = { activeDeletingAlbum = null }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Folder",
                                tint = OnePlusRed,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Delete Folder",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "How would you like to delete the folder \"$albumToDelete\" containing $itemCount item" + (if (itemCount != 1) "s" else "") + "?",
                                style = MaterialTheme.typography.bodyMedium.copy(color = OnePlusAccentGrey)
                            )
                            Spacer(modifier = Modifier.height(24.dp))

                            // Option 1: Move photos to Trash Recycler
                            Button(
                                onClick = {
                                    viewModel.deleteAlbumAndTrashMedia(albumToDelete)
                                    activeDeletingAlbum = null
                                    Toast.makeText(context, "Deleted folder \"$albumToDelete\" and moved its contents to Trash", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed),
                                modifier = Modifier.fillMaxWidth().testTag("delete_folder_trash_btn")
                            ) {
                                Text("Move Photos to Trash")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Option 2: Dissolve album but keep photos
                            OutlinedButton(
                                onClick = {
                                    viewModel.dissolveAlbum(albumToDelete)
                                    activeDeletingAlbum = null
                                    Toast.makeText(context, "Dissolved folder \"$albumToDelete\". Photos kept in gallery.", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, Color.Gray),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().testTag("delete_folder_dissolve_btn")
                            ) {
                                Text("Dissolve Folder Only (Keep Photos)")
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Cancel Action
                            TextButton(
                                onClick = { activeDeletingAlbum = null },
                                modifier = Modifier.align(Alignment.End).testTag("delete_folder_cancel_btn")
                            ) {
                                Text("Cancel", color = Color.LightGray)
                            }
                        }
                    }
                }
            }

            // 3. Add Photo to Album Sheet (Bottom Dialog Style)
            if (showAddToAlbumSheet) {
                Dialog(onDismissRequest = { showAddToAlbumSheet = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Add To Album", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                IconButton(onClick = { showAddToAlbumSheet = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (customAlbums.isEmpty()) {
                                Text(
                                    "No custom albums created yet. Go to Collections tab and tap create standard album.",
                                    color = Color.LightGray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            } else {
                                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                    items(customAlbums) { album ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    activeMediaItem?.let { item ->
                                                        viewModel.movePhotoToAlbum(item.id, album)
                                                        showAddToAlbumSheet = false
                                                        Toast.makeText(context, "Photo moved to collection $album", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                .padding(vertical = 12.dp, horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.Folder, contentDescription = album, tint = OnePlusRed)
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Text(album, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        }
                                        HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Info Modal Sheet
            if (showInfoSheet) {
                Dialog(onDismissRequest = { showInfoSheet = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        activeMediaItem?.let { item ->
                            Column(modifier = Modifier.padding(24.dp)) {
                                Text("Photo Information", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Spacer(modifier = Modifier.height(16.dp))

                                InfoRow(label = "Title", value = item.title)
                                InfoRow(label = "Category", value = item.category)
                                InfoRow(label = "Album", value = item.customAlbum ?: "Unsorted")
                                InfoRow(label = "Date", value = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(item.timestamp)))
                                InfoRow(
                                    label = "Path Source",
                                    value = if (item.uriString.startsWith("http")) "Online Cloud Engine" else if (item.uriString.startsWith("data")) "Captured local camera cache" else "Device Android Storage"
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                Button(
                                    onClick = { showInfoSheet = false },
                                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Got It")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Reset Vault PIN Dialog
            if (showResetDialog) {
                Dialog(onDismissRequest = { showResetDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text("Reset Safe PIN?", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Doing so will clear your vault PIN and relock Private folder. Your files will remain untouched.",
                                color = Color.LightGray,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showResetDialog = false }) {
                                    Text("Cancel", color = Color.White)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = {
                                        viewModel.resetVaultPin()
                                        showResetDialog = false
                                        Toast.makeText(context, "PIN successfully reset!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                                ) {
                                    Text("Confirm Reset")
                                }
                            }
                        }
                    }
                }
            }

            // 5b. Settings Security Reset PIN Dialog
            if (showSettingsResetDialog) {
                var answerInputText by remember { mutableStateOf("") }
                var answerErrorText by remember { mutableStateOf<String?>(null) }

                Dialog(onDismissRequest = { 
                    showSettingsResetDialog = false
                    answerInputText = ""
                    answerErrorText = null
                }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = "Security Challenge",
                                tint = OnePlusRed,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Verify Identity to Reset",
                                style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            if (vaultSecurityQuestion.isEmpty()) {
                                // Fallback if no security question set
                                Text(
                                    text = "A security recovery question was not configured for your Private Safe. Do you want to directly clear your PIN?",
                                    color = Color.LightGray,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { 
                                        showSettingsResetDialog = false
                                        answerInputText = ""
                                        answerErrorText = null
                                    }) {
                                        Text("Cancel", color = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Button(
                                        onClick = {
                                            viewModel.resetVaultPin()
                                            showSettingsResetDialog = false
                                            Toast.makeText(context, "PIN successfully reset!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                                    ) {
                                        Text("Reset PIN Directly")
                                    }
                                }
                            } else {
                                Text(
                                    text = "Answer your security question below to reset your secure gallery PIN.",
                                    color = OnePlusAccentGrey,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )

                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                    colors = CardDefaults.cardColors(containerColor = OnePlusDarkGrey),
                                    border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.2f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "SECURITY QUESTION",
                                            color = OnePlusAccentGrey,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = vaultSecurityQuestion,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = answerInputText,
                                    onValueChange = { answerInputText = it },
                                    label = { Text("Your Answer") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = OnePlusRed,
                                        unfocusedBorderColor = Color.Gray,
                                        focusedLabelColor = OnePlusRed,
                                        unfocusedLabelColor = Color.Gray
                                    )
                                )

                                if (answerErrorText != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = answerErrorText!!,
                                        color = OnePlusRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.Start)
                                    )
                                }

                                Spacer(modifier = Modifier.height(24.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { 
                                        showSettingsResetDialog = false
                                        answerInputText = ""
                                        answerErrorText = null
                                    }) {
                                        Text("Cancel", color = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Button(
                                        onClick = {
                                            if (viewModel.verifySecurityAnswer(answerInputText)) {
                                                viewModel.resetVaultPin()
                                                showSettingsResetDialog = false
                                                answerInputText = ""
                                                answerErrorText = null
                                                Toast.makeText(context, "Recovery validated! Secure lock PIN has been reset.", Toast.LENGTH_LONG).show()
                                            } else {
                                                answerErrorText = "Incorrect answer, please try again."
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                                    ) {
                                        Text("Reset PIN")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Gemini Assistant Dialog Sheet
            if (showAiAssistantSheet) {
                var aiQuestion by remember { mutableStateOf("") }
                val suggestions = listOf("Suggest a tagline", "Analyze composition", "Describe atmospheric style")

                Dialog(onDismissRequest = { showAiAssistantSheet = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = "AI", tint = OnePlusRed)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AI Image Assistant", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                }
                                IconButton(onClick = { showAiAssistantSheet = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Response Area
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 100.dp, max = 220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OnePlusDarkGrey)
                                    .padding(16.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                if (isAnalyzing) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator(color = OnePlusRed)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("AI analyzing photo details...", color = Color.LightGray, fontSize = 12.sp)
                                    }
                                } else {
                                    Text(
                                        text = aiResponse ?: "Enter a question or use a smart prompt suggestion below to let Gemini analyze this scene...",
                                        color = if (aiResponse != null) Color.White else Color.Gray,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Suggestions chips
                            Text("Quick prompts:", color = Color.Gray, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                maxItemsInEachRow = 2
                            ) {
                                suggestions.forEach { sug ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(OnePlusDarkGrey)
                                            .clickable {
                                                aiQuestion = sug
                                                viewModel.askAiAssistant(sug)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(sug, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Ask box
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = aiQuestion,
                                    onValueChange = { aiQuestion = it },
                                    placeholder = { Text("Ask your own question...", color = Color.Gray) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = OnePlusRed,
                                        unfocusedBorderColor = Color.Gray,
                                        focusedLabelColor = OnePlusRed
                                    ),
                                    textStyle = TextStyle(color = Color.White),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("ai_input_field")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        if (aiQuestion.trim().isNotEmpty()) {
                                            viewModel.askAiAssistant(aiQuestion.trim())
                                        }
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(OnePlusRed)
                                        .testTag("ai_send_button")
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================== PHOTOS SCREEN ==================

@Composable
fun PhotosGridScreen(
    mediaList: List<MediaItem>,
    searchQuery: String,
    gridColumns: Int,
    onSearchChange: (String) -> Unit,
    onColumnChange: (Int) -> Unit,
    onItemClick: (MediaItem, List<MediaItem>) -> Unit
) {
    val filteredList = mediaList.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true) ||
                (it.customAlbum?.contains(searchQuery, ignoreCase = true) == true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // High fidelity Search + Filter top row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search photos, locations, tags...", color = Color.LightGray) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OnePlusRed,
                    unfocusedBorderColor = OnePlusDarkGrey,
                    focusedContainerColor = OnePlusDarkGrey,
                    unfocusedContainerColor = OnePlusDarkGrey
                ),
                textStyle = TextStyle(color = Color.White),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("gallery_search_input")
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Grid column layout size selection trigger (2, 3, 4, 5 columns)
            IconButton(
                onClick = {
                    val nextCols = if (gridColumns >= 4) 2 else gridColumns + 1
                    onColumnChange(nextCols)
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(OnePlusDarkGrey)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = when (gridColumns) {
                        2 -> Icons.Default.GridView
                        3 -> Icons.Default.ViewModule
                        4 -> Icons.Default.GridOn
                        else -> Icons.Default.GridOff
                    },
                    contentDescription = "Column configuration",
                    tint = Color.White
                )
            }
        }

        // Premium Memory Highlights Banner (OnePlus feature + Sophisticated Dark aesthetic)
        if (searchQuery.isEmpty() && filteredList.isNotEmpty()) {
            var isYearAgoExpanded by remember { mutableStateOf(true) }
            val highlightPhoto = filteredList.firstOrNull { it.category == "Camera" || it.category == "Download" } ?: filteredList.first()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                // Collapsible Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OnePlusDarkGrey)
                        .clickable { isYearAgoExpanded = !isYearAgoExpanded }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Memory Highlights",
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "A YEAR AGO TODAY",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )
                        )
                    }
                    Icon(
                        imageVector = if (isYearAgoExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isYearAgoExpanded) "Collapse A Year Ago section" else "Expand A Year Ago section",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isYearAgoExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .aspectRatio(16f / 8f)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, Color(0x2260A5FA), RoundedCornerShape(22.dp))
                            .clickable { onItemClick(highlightPhoto, filteredList) }
                    ) {
                        // Background image
                        AsyncImage(
                            model = highlightPhoto.uriString,
                            contentDescription = "Memory Highlight",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Linear gradient dark overlay for dramatic look
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0x99000000), Color(0xCC000000))
                                    )
                                )
                        )
                        
                        // Overlay text
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = "A YEAR AGO TODAY WITH ONEGALLERY",
                                style = TextStyle(
                                    color = Color(0xFF60A5FA),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = highlightPhoto.title,
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                )
                            )
                        }
                        
                        // Auto awesome sparkles icon on top right
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Memory Highlight",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(18.dp)
                                .size(18.dp)
                        )
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.PhotoCameraBack, contentDescription = "No photos", tint = OnePlusAccentGrey, modifier = Modifier.size(72.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Your Gallery is Blank", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color.White))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Insert custom web images stream or click '+' at the top right to download gorgeous scenes.",
                    color = OnePlusAccentGrey,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredList, key = { it.id }) { item ->
                    var isVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        isVisible = true
                    }
                    val scale by animateFloatAsState(
                        targetValue = if (isVisible) 1f else 0.88f,
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        label = "GridScale"
                    )
                    val alpha by animateFloatAsState(
                        targetValue = if (isVisible) 1f else 0f,
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        label = "GridAlpha"
                    )

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onItemClick(item, filteredList) }
                    ) {
                        AsyncImage(
                            model = item.uriString,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top indicator banner for favorites or system classification
                        if (item.isFavorite) {
                            Icon(
                                Icons.Filled.Favorite,
                                contentDescription = "Favorite",
                                tint = OnePlusRed,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ================== COLLECTIONS SCREEN ==================

@Composable
fun CollectionsScreen(
    customAlbums: List<String>,
    albumCounts: Map<String, Int>,
    mediaAllCount: Int,
    favoritesCount: Int,
    cameraCount: Int,
    trashCount: Int,
    allMedia: List<MediaItem>,
    favoritesList: List<MediaItem>,
    deletedMediaList: List<MediaItem>,
    createAlbumClick: () -> Unit,
    onAlbumClick: (String?) -> Unit,
    onTrashClick: () -> Unit,
    onHiddenClick: () -> Unit,
    onDeleteAlbumClick: (String) -> Unit
) {
    val allPhotosPreview = remember(allMedia) {
        allMedia.lastOrNull { !it.isDeleted && !it.isHidden }?.uriString
    }

    val favoritesPreview = remember(favoritesList) {
        favoritesList.lastOrNull { !it.isDeleted && !it.isHidden }?.uriString
    }

    val cameraPreview = remember(allMedia) {
        allMedia.lastOrNull { !it.isDeleted && !it.isHidden && (it.customAlbum == "Camera" || it.customAlbum == "Camera Roll" || it.category == "Camera") }?.uriString
    }

    val deletedPreview = remember(deletedMediaList) {
        deletedMediaList.lastOrNull()?.uriString
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Smart Default collections
        item {
            CollectionTile(
                title = "All Photos",
                icon = Icons.Outlined.CollectionsBookmark,
                count = mediaAllCount,
                previewUri = allPhotosPreview,
                onClick = { onAlbumClick(null) }
            )
        }

        item {
            CollectionTile(
                title = "Favorites",
                icon = Icons.Outlined.FavoriteBorder,
                count = favoritesCount,
                color = OnePlusRed,
                previewUri = favoritesPreview,
                onClick = { onAlbumClick("Favorites") }
            )
        }

        item {
            CollectionTile(
                title = "Camera",
                icon = Icons.Outlined.Camera,
                count = cameraCount,
                previewUri = cameraPreview,
                onClick = { onAlbumClick("Camera") }
            )
        }

        item {
            CollectionTile(
                title = "Private Secure Safe",
                icon = Icons.Outlined.Lock,
                count = null,
                previewUri = null,
                onClick = onHiddenClick
            )
        }

        item {
            CollectionTile(
                title = "Recently Deleted",
                icon = Icons.Outlined.DeleteOutline,
                count = trashCount,
                previewUri = deletedPreview,
                onClick = onTrashClick
            )
        }

        // Custom User Collections and Auto-scanned Device folders have been moved to the Explore tab!

        // Create Album Action box
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.2f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(2.dp, Brush.linearGradient(listOf(Color.Gray.copy(alpha = 0.2f), Color.Transparent)), RoundedCornerShape(16.dp))
                    .clickable { createAlbumClick() }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = "Create Collection",
                        tint = OnePlusRed,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Create Collection",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun CollectionTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int? = null,
    color: Color = Color.White,
    previewUri: String? = null,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(if (previewUri != null) 1.2f else 1.3f)) {
            if (previewUri != null) {
                AsyncImage(
                    model = previewUri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Linear gradient to make text ultra-legible
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = if (previewUri != null) {
                        Modifier
                            .clip(RoundedCornerShape(30))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(6.dp)
                    } else Modifier
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (color != Color.White) color else OnePlusRed,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            shadow = if (previewUri != null) androidx.compose.ui.graphics.Shadow(
                                color = Color.Black,
                                blurRadius = 4f
                            ) else null
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (count != null) {
                        Text(
                            "$count item" + if (count != 1) "s" else "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (previewUri != null) Color.LightGray else OnePlusAccentGrey,
                                fontWeight = FontWeight.Bold,
                                shadow = if (previewUri != null) androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black,
                                    blurRadius = 4f
                                ) else null
                            ),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            if (onDeleteClick != null) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .testTag("delete_folder_$title")
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(30))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete folder $title",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ================== ALBUM DETAILS SCREEN ==================

@Composable
fun AlbumDetailScreen(
    albumName: String,
    items: List<MediaItem>,
    gridColumns: Int,
    onItemClick: (MediaItem, List<MediaItem>) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.FolderCopy, contentDescription = "Empty", tint = Color.Gray, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("This collection is empty", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "You can move photos here by selecting an image in fullscreen details -> Add To Album.",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    var isVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        isVisible = true
                    }
                    val scale by animateFloatAsState(
                        targetValue = if (isVisible) 1f else 0.88f,
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        label = "AlbumGridScale"
                    )
                    val alpha by animateFloatAsState(
                        targetValue = if (isVisible) 1f else 0f,
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        label = "AlbumGridAlpha"
                    )

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onItemClick(item, items) }
                    ) {
                        AsyncImage(
                            model = item.uriString,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

// ================== EXPLORE SCREEN ==================

@Composable
fun ExploreScreen(
    mediaList: List<MediaItem>,
    customAlbums: List<String>,
    albumCounts: Map<String, Int>,
    onCategoryClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onDeleteAlbumClick: (String) -> Unit,
    onItemClick: (MediaItem, List<MediaItem>) -> Unit
) {
    val categoriesMap = remember(mediaList) {
        mediaList.filter { 
            val cat = it.category
            cat.isNotBlank() && cat != "Other" && cat != "Camera" && cat != "Camera Roll" 
        }.groupBy { it.category }
    }

    val albumPreviewUris = remember(mediaList) {
        mediaList.filter { it.customAlbum != null }
            .groupBy { it.customAlbum!! }
            .mapValues { (_, items) -> items.lastOrNull { !it.isDeleted && !it.isHidden }?.uriString }
    }

    val samples = remember(mediaList) {
        mediaList.shuffled(Random(123)).take(4)
    }

    var sortType by remember { mutableStateOf("date") } // "date" or "name"
    var sortAscending by remember { mutableStateOf(false) } // descending by default for date, ascending by default for name

    val albumTimestamps = remember(mediaList) {
        mediaList.filter { it.customAlbum != null }
            .groupBy { it.customAlbum!! }
            .mapValues { entry -> entry.value.maxOfOrNull { it.timestamp } ?: 0L }
    }

    val displayedCustomAlbums = remember(customAlbums, sortType, sortAscending, albumTimestamps) {
        val filtered = customAlbums.filter { it != "Camera" && it != "Camera Roll" && it != "Favorites" }
        if (sortType == "date") {
            if (sortAscending) {
                filtered.sortedBy { albumTimestamps[it] ?: 0L }
            } else {
                filtered.sortedByDescending { albumTimestamps[it] ?: 0L }
            }
        } else { // sortType == "name"
            if (sortAscending) {
                filtered.sortedWith(String.CASE_INSENSITIVE_ORDER)
            } else {
                filtered.sortedWith(String.CASE_INSENSITIVE_ORDER.reversed())
            }
        }
    }

    val activeCategories = remember(categoriesMap) {
        categoriesMap.keys.toList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // 1. Stories Header
        item {
            Text(
                "Memories Highlight",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )

            // Horizontal view slider matching OnePlus story decks
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val rowScope = this
                if (samples.isEmpty()) {
                    rowScope.item {
                        Box(
                            modifier = Modifier
                                .width(280.dp)
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(OnePlusDarkGrey),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Your highlight deck will show here.", color = Color.Gray)
                        }
                    }
                } else {
                    rowScope.items(samples, key = { it.id }) { item ->
                        Box(
                            modifier = Modifier
                                .width(280.dp)
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onItemClick(item, mediaList) }
                        ) {
                            AsyncImage(
                                model = item.uriString,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Elegant shade gradient
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                        )
                                    )
                                    .padding(16.dp)
                            ) {
                                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(OnePlusRed)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("STORY", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        item.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Categories grids (dynamically rendered if any non-blank, non-generic custom classifications exist)
        if (activeCategories.isNotEmpty()) {
            item {
                Text(
                    "Categorized Memories",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val chunks = activeCategories.chunked(2)
                    chunks.forEach { rowCategories ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCategories.forEach { categoryName ->
                                CategoryGridTile(
                                    category = categoryName,
                                    items = categoriesMap[categoryName] ?: emptyList(),
                                    modifier = Modifier.weight(1f),
                                    onClick = onCategoryClick
                                )
                            }
                            if (rowCategories.size < 2) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // 3. Device Folders section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Device Folders",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var showDropdown by remember { mutableStateOf(false) }

                    Box {
                        IconButton(
                            onClick = { showDropdown = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Sort device folders",
                                tint = OnePlusRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showDropdown,
                            onDismissRequest = { showDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort by Date (Newest first)") },
                                onClick = {
                                    sortType = "date"
                                    sortAscending = false
                                    showDropdown = false
                                },
                                leadingIcon = {
                                    if (sortType == "date" && !sortAscending) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OnePlusRed)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Date (Oldest first)") },
                                onClick = {
                                    sortType = "date"
                                    sortAscending = true
                                    showDropdown = false
                                },
                                leadingIcon = {
                                    if (sortType == "date" && sortAscending) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OnePlusRed)
                                    }
                                }
                            )
                            Spacer(
                                modifier = Modifier
                                    .height(1.dp)
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.12f))
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Name (A-Z)") },
                                onClick = {
                                    sortType = "name"
                                    sortAscending = true
                                    showDropdown = false
                                },
                                leadingIcon = {
                                    if (sortType == "name" && sortAscending) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OnePlusRed)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sort by Name (Z-A)") },
                                onClick = {
                                    sortType = "name"
                                    sortAscending = false
                                    showDropdown = false
                                },
                                leadingIcon = {
                                    if (sortType == "name" && !sortAscending) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OnePlusRed)
                                    }
                                }
                            )
                        }
                    }

                    Text(
                        text = when {
                            sortType == "date" && !sortAscending -> "Date ↓"
                            sortType == "date" && sortAscending -> "Date ↑"
                            sortType == "name" && !sortAscending -> "Name ↓"
                            else -> "Name ↑"
                        },
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
        }

        if (displayedCustomAlbums.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No local device folders found.", color = Color.Gray)
                }
            }
        } else {
            val chunkedAlbums = displayedCustomAlbums.chunked(2)
            items(chunkedAlbums, key = { row -> row.joinToString("-") }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val first = row.firstOrNull()
                    val second = row.getOrNull(1)

                    if (first != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            val firstPreviewUri = albumPreviewUris[first]
                            CollectionTile(
                                title = first,
                                icon = Icons.Outlined.FolderOpen,
                                count = albumCounts[first] ?: 0,
                                previewUri = firstPreviewUri,
                                onClick = { onAlbumClick(first) },
                                onDeleteClick = { onDeleteAlbumClick(first) }
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (second != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            val secondPreviewUri = albumPreviewUris[second]
                            CollectionTile(
                                title = second,
                                icon = Icons.Outlined.FolderOpen,
                                count = albumCounts[second] ?: 0,
                                previewUri = secondPreviewUri,
                                onClick = { onAlbumClick(second) },
                                onDeleteClick = { onDeleteAlbumClick(second) }
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun CategoryGridTile(
    category: String,
    items: List<MediaItem>,
    modifier: Modifier = Modifier,
    onClick: (String) -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(1.3f)
            .clip(RoundedCornerShape(16.dp))
            .background(OnePlusDarkGrey)
            .clickable { onClick(category) }
    ) {
        val firstItem = items.firstOrNull()
        if (firstItem != null) {
            AsyncImage(
                model = firstItem.uriString,
                contentDescription = category,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Tint layout card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                    )
                )
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    category,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    "${items.size} moments",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = OnePlusLightGrey,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

// ================== RECENTLY DELETED (TRASH) SCREEN ==================

@Composable
fun TrashScreen(
    deletedItems: List<MediaItem>,
    onRestore: (MediaItem) -> Unit,
    onDeletePermanently: (MediaItem) -> Unit,
    onClearAll: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Trash will auto delete after 30 days.",
                color = OnePlusAccentGrey,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            if (deletedItems.isNotEmpty()) {
                Button(
                    onClick = onClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed.copy(alpha = 0.2f), contentColor = OnePlusRed)
                ) {
                    Text("Clear All Trash", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        if (deletedItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Empty Trash", tint = OnePlusAccentGrey, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Trash Bin is Clean", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Deleted items from the main gallery populate here first.", color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(deletedItems, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = OnePlusCardDark),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = item.uriString,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(
                                        "Deleted on ${SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(item.deletedTimestamp))}",
                                        color = Color.LightGray,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = { onRestore(item) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.05f))
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = "Restore", tint = Color.Green)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { onDeletePermanently(item) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.05f))
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete permanently", tint = OnePlusRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================== HIDDEN COLLECTION (PRIVATE SAFE) VIEW ==================

@Composable
fun VaultPinScreen(
    viewModel: com.example.ui.viewmodel.GalleryViewModel
) {
    val context = LocalContext.current
    val isPinSet by viewModel.isVaultPinSet.collectAsState()
    val pinError by viewModel.pinError.collectAsState()

    var codeText by remember { mutableStateOf("") }
    var tempPin by remember { mutableStateOf("") }
    var isSettingUpQuestion by remember { mutableStateOf(false) }
    var setupErrorString by remember { mutableStateOf<String?>(null) }

    var isVerifyingQuestion by remember { mutableStateOf(false) }
    var verifyAnswerText by remember { mutableStateOf("") }
    var verifyErrorText by remember { mutableStateOf<String?>(null) }

    val presetQuestions = remember {
        listOf(
            "What was your childhood nickname?",
            "What was the name of your first pet?",
            "In which city were your parents married?",
            "What is the name of your first school?",
            "What was your childhood dream job?",
            "Write a custom question..."
        )
    }

    var selectedQuestionIndex by remember { mutableStateOf(0) }
    var customQuestionText by remember { mutableStateOf("") }
    var answerText by remember { mutableStateOf("") }

    if (isSettingUpQuestion) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = "Setup Security Question",
                tint = OnePlusRed,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Recovery Question Setup",
                style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Choose a recovery question used to reset your secure PIN if forgotten.",
                color = OnePlusAccentGrey,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Select a Security Question",
                color = OnePlusLightGrey,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp)
            )

            // Custom secure dropdown
            var dropdownExpanded by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(
                    onClick = { dropdownExpanded = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = OnePlusDarkGrey),
                    border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = presetQuestions[selectedQuestionIndex],
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Expand",
                            tint = Color.LightGray
                        )
                    }
                }
                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier.background(OnePlusCardDark)
                ) {
                    presetQuestions.forEachIndexed { index, q ->
                        DropdownMenuItem(
                            text = { Text(q, color = Color.White) },
                            onClick = {
                                selectedQuestionIndex = index
                                dropdownExpanded = false
                            }
                        )
                    }
                }
            }

            if (selectedQuestionIndex == presetQuestions.lastIndex) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = customQuestionText,
                    onValueChange = { customQuestionText = it },
                    label = { Text("Custom Security Question") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = OnePlusRed,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = OnePlusRed,
                        unfocusedLabelColor = Color.Gray
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = answerText,
                onValueChange = { answerText = it },
                label = { Text("Your Answer") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = OnePlusRed,
                    unfocusedBorderColor = Color.Gray,
                    focusedLabelColor = OnePlusRed,
                    unfocusedLabelColor = Color.Gray
                )
            )

            if (setupErrorString != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(setupErrorString!!, color = OnePlusRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isSettingUpQuestion = false
                        tempPin = ""
                        setupErrorString = null
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.Gray)
                ) {
                    Text("Back")
                }

                Button(
                    onClick = {
                        val finalQuestion = if (selectedQuestionIndex == presetQuestions.lastIndex) {
                            customQuestionText.trim()
                        } else {
                            presetQuestions[selectedQuestionIndex]
                        }

                        if (finalQuestion.isEmpty()) {
                            setupErrorString = "Please enter a valid security question."
                        } else if (answerText.trim().isEmpty()) {
                            setupErrorString = "Please provide an answer."
                        } else {
                            viewModel.setupVaultPin(tempPin)
                            viewModel.setupVaultSecurityQuestionAndAnswer(finalQuestion, answerText)
                            isSettingUpQuestion = false
                            tempPin = ""
                            answerText = ""
                            customQuestionText = ""
                            setupErrorString = null
                            Toast.makeText(context, "Private Safe PIN and Setup recovery question complete!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                ) {
                    Text("Save & Create")
                }
            }
        }
    } else if (isVerifyingQuestion) {
        val savedQuestion by viewModel.vaultSecurityQuestion.collectAsState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = "Reset PIN",
                tint = OnePlusRed,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Verify Recovery Question",
                style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Confirm answer to reset your private safe lock PIN.",
                color = OnePlusAccentGrey,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            if (savedQuestion.isEmpty()) {
                Text(
                    text = "No security recovery question is set for this private safe yet.",
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        viewModel.resetVaultPin()
                        isVerifyingQuestion = false
                        Toast.makeText(context, "Lock secure PIN was cleared. Please set a new PIN.", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Secure Direct Reset")
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { isVerifyingQuestion = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.Gray)
                ) {
                    Text("Cancel")
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    colors = CardDefaults.cardColors(containerColor = OnePlusDarkGrey),
                    border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "SECURITY QUESTION",
                            color = OnePlusAccentGrey,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = savedQuestion,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                OutlinedTextField(
                    value = verifyAnswerText,
                    onValueChange = { verifyAnswerText = it },
                    label = { Text("Answer") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = OnePlusRed,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = OnePlusRed,
                        unfocusedLabelColor = Color.Gray
                    )
                )

                if (verifyErrorText != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(verifyErrorText!!, color = OnePlusRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            isVerifyingQuestion = false
                            verifyAnswerText = ""
                            verifyErrorText = null
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.Gray)
                    ) {
                        Text("Back")
                    }

                    Button(
                        onClick = {
                            if (viewModel.verifySecurityAnswer(verifyAnswerText)) {
                                viewModel.resetVaultPin()
                                isVerifyingQuestion = false
                                verifyAnswerText = ""
                                verifyErrorText = null
                                Toast.makeText(context, "Recovery verified! Please set your new secure 4-digit PIN.", Toast.LENGTH_LONG).show()
                            } else {
                                verifyErrorText = "Incorrect answer, please try again."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed)
                    ) {
                        Text("Reset PIN")
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = "PIN Secured", tint = OnePlusRed, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                if (isPinSet) "Enter Vault Secure PIN" else "Set up your Private Safe Vault PIN",
                style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
            )

            Text(
                if (isPinSet) "Input 4 standard numeric digits" else "Create a 4-digit security PIN to hide private files safely",
                color = OnePlusAccentGrey,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 32.dp)
            ) {
                for (i in 0 until 4) {
                    val filled = i < codeText.length
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (filled) OnePlusRed else OnePlusDarkGrey)
                            .border(1.5.dp, if (filled) OnePlusRed else Color.Gray, CircleShape)
                    )
                }
            }

            if (pinError != null) {
                Text(pinError!!, color = OnePlusRed, modifier = Modifier.padding(bottom = 20.dp), fontWeight = FontWeight.Bold)
            }

            Box(modifier = Modifier.width(280.dp)) {
                val buttons = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "X", "0", "OK")

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(buttons) { btn ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1.2f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(OnePlusDarkGrey)
                                .clickable {
                                    when (btn) {
                                        "X" -> {
                                            if (codeText.isNotEmpty()) {
                                                codeText = codeText.dropLast(1)
                                            }
                                        }
                                        "OK" -> {
                                            if (codeText.length == 4) {
                                                if (isPinSet) {
                                                    viewModel.unlockVault(codeText)
                                                    codeText = ""
                                                } else {
                                                    tempPin = codeText
                                                    isSettingUpQuestion = true
                                                    codeText = ""
                                                }
                                            }
                                        }
                                        else -> {
                                            if (codeText.length < 4) {
                                                codeText += btn
                                            }
                                            if (codeText.length == 4) {
                                                if (isPinSet) {
                                                    viewModel.unlockVault(codeText)
                                                    codeText = ""
                                                } else {
                                                    tempPin = codeText
                                                    isSettingUpQuestion = true
                                                    codeText = ""
                                                }
                                            }
                                        }
                                    }
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (btn == "X") {
                                Icon(Icons.Default.Backspace, contentDescription = "Backspace", tint = Color.LightGray)
                            } else {
                                Text(
                                    btn,
                                    color = if (btn == "OK") OnePlusRed else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }

            if (isPinSet) {
                Spacer(modifier = Modifier.height(24.dp))
                TextButton(
                    onClick = {
                        isVerifyingQuestion = true
                        verifyErrorText = null
                        verifyAnswerText = ""
                    }
                ) {
                    Text(
                        text = "Forgot PIN?",
                        color = Color(0xFF60A5FA),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun HiddenVaultScreen(
    hiddenItems: List<MediaItem>,
    onUnhide: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onLockClick: () -> Unit,
    onResetPinClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                Button(
                    onClick = onLockClick,
                    colors = ButtonDefaults.buttonColors(containerColor = OnePlusDarkGrey, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = "Lock", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Re-Lock Safe")
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onResetPinClick) {
                    Icon(Icons.Default.VpnKey, contentDescription = "Reset PIN", tint = Color.Gray)
                }
            }

            Text("${hiddenItems.size} Hidden Items", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        if (hiddenItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.EnhancedEncryption, contentDescription = "Vault Empty", tint = OnePlusAccentGrey, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Internal Private Vault is Secure", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Unshelved items stored here cannot be queried by outer directories.", color = Color.Gray, fontSize = 13.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(hiddenItems, key = { it.id }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = item.uriString,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Action pill overlying private safe blocks
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = { onUnhide(item) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Visibility, contentDescription = "Unhide", tint = Color.Green, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Trash", tint = OnePlusRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================== DETAILS FULLSCREEN VIEW ==================

@Composable
fun FullScreenDetailView(
    itemList: List<MediaItem>,
    initialItem: MediaItem,
    aiResponse: String?,
    isAnalyzing: Boolean,
    onBack: () -> Unit,
    onMediaItemChanged: (MediaItem) -> Unit,
    onFavoriteToggle: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onHide: (MediaItem) -> Unit,
    onInfoClick: () -> Unit,
    onAiClick: () -> Unit,
    onAddToAlbum: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val initialIndex = remember(itemList, initialItem) {
        val idx = itemList.indexOfFirst { it.id == initialItem.id }
        if (idx == -1) 0 else idx
    }

    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { itemList.size }
    )

    // Synchronize pager selection to active model item
    LaunchedEffect(pagerState.currentPage) {
        val selectedItem = itemList.getOrNull(pagerState.currentPage)
        if (selectedItem != null) {
            onMediaItemChanged(selectedItem)
        }
    }

    val currentItem = itemList.getOrNull(pagerState.currentPage) ?: initialItem

    // Root zoom-state block to disable pager swiping when images are actively zoomed/panned
    var rootZoomed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Horizontal Pager container
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !rootZoomed
        ) { page ->
            val pageItem = itemList.getOrNull(page)
            if (pageItem != null) {
                var pageScale by remember { mutableStateOf(1f) }
                var pageOffset by remember { mutableStateOf(Offset.Zero) }

                LaunchedEffect(pagerState.currentPage) {
                    pageScale = 1f
                    pageOffset = Offset.Zero
                    rootZoomed = false
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(Unit) {
                            detectCustomTransformGestures(
                                canConsume = { pageScale > 1f },
                                onGesture = { _, pan, zoom, _ ->
                                    pageScale = (pageScale * zoom).coerceIn(1f, 5f)
                                    rootZoomed = pageScale > 1f
                                    if (pageScale > 1f) {
                                        pageOffset = pageOffset + pan
                                    } else {
                                        pageOffset = Offset.Zero
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (pageScale > 1f) {
                                        pageScale = 1f
                                        pageOffset = Offset.Zero
                                        rootZoomed = false
                                    } else {
                                        pageScale = 3f
                                        rootZoomed = true
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = pageItem.uriString,
                        contentDescription = pageItem.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                                translationX = pageOffset.x
                                translationY = pageOffset.y
                            }
                    )
                }
            }
        }

        // Top controls bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .padding(vertical = 16.dp, horizontal = 8.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    currentItem.title,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    currentItem.category + (currentItem.customAlbum?.let { " • Album $it" } ?: ""),
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
            }

            IconButton(onClick = onInfoClick, modifier = Modifier.testTag("detail_info_button")) {
                Icon(Icons.Default.Info, contentDescription = "Details", tint = Color.White)
            }
        }

        // Bottom action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(vertical = 24.dp)
                .navigationBarsPadding()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Favorite Button
            DetailActionButton(
                label = "Favorite",
                icon = if (currentItem.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                tint = if (currentItem.isFavorite) OnePlusRed else Color.White,
                onClick = { onFavoriteToggle(currentItem) }
            )

            // Add to Album folder
            DetailActionButton(
                label = "Set Album",
                icon = Icons.Outlined.FolderCopy,
                onClick = onAddToAlbum
            )

            // Dynamic intelligent AI Assistant
            DetailActionButton(
                label = "AI Assistant",
                icon = Icons.Filled.AutoAwesome,
                tint = OnePlusRed,
                onClick = onAiClick,
                testTag = "ai_assistant_trigger"
            )

            // Secure private vault move
            DetailActionButton(
                label = "Hide",
                icon = Icons.Outlined.Lock,
                onClick = {
                    onHide(currentItem)
                    Toast.makeText(context, "Moved to Private Folder. Open under Collections using your 4-digit code.", Toast.LENGTH_SHORT).show()
                }
            )

            // Delete item
            DetailActionButton(
                label = "Delete",
                icon = Icons.Filled.DeleteOutline,
                tint = OnePlusRed,
                onClick = {
                    onDelete(currentItem)
                    Toast.makeText(context, "Moved to Trash Bin. Undo-able", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

@Composable
fun DetailActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = Color.White,
    testTag: String? = null,
    onClick: () -> Unit
) {
    var modifier = Modifier.clickable { onClick() }
    if (testTag != null) {
        modifier = modifier.testTag(testTag)
    }

    Column(
        modifier = modifier.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint)
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.Gray, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
    HorizontalDivider(color = Color.Gray.copy(alpha = 0.1f))
}

@Composable
fun SettingsScreen(
    currentTheme: String,
    currentSpeed: String,
    onThemeSelect: (String) -> Unit,
    onSpeedSelect: (String) -> Unit,
    onResetVaultPin: () -> Unit,
    vaultPinSet: Boolean,
    allMediaCount: Int,
    trashCount: Int
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "App Customization",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                "Personalize themes, colors, and motion physics to match your OxygenOS style.",
                color = OnePlusAccentGrey,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 1. Theme presets
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OnePlusDarkGrey.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Theme Presets",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val themes = listOf(
                        Triple("oxygen_dark", "Oxygen Dark (OnePlus Red)", listOf(Color(0xFFEF4444), Color(0xFF040405))),
                        Triple("carbon_slate", "Carbon Slate (Ice Blue)", listOf(Color(0xFF60A5FA), Color(0xFF090D16))),
                        Triple("sunset_emerald", "Sunset Emerald (Amber Green)", listOf(Color(0xFFF59E0B), Color(0xFF02170D))),
                        Triple("cyber_vibe", "Cyber Vibe (Neon Purple)", listOf(Color(0xFFEC4899), Color(0xFF0F0826))),
                        Triple("nordic_mint", "Nordic Mint (Teal Light)", listOf(Color(0xFF0D9488), Color(0xFFF1F5F9)))
                    )

                    themes.forEach { (id, name, colors) ->
                        val isSelected = currentTheme == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) OnePlusRed.copy(alpha = 0.1f) else Color.Transparent)
                                .clickable { onThemeSelect(id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Theme preview circles
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(colors[1])
                                        .border(2.dp, colors[0], CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = colors[0],
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    name,
                                    color = if (isSelected) OnePlusRed else Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 15.sp
                                )
                            }
                            
                            // Visual color pill to the right
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors[0])
                            )
                        }
                    }
                }
            }
        }

        // 2. Animation Engine Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OnePlusDarkGrey.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = "Animation", tint = OnePlusRed, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Motion Physics (Animations)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    val options = listOf(
                        Pair("fluid", "Oxygen Fluid Motion (Spring physics, 400ms curves)"),
                        Pair("standard", "Standard Transitions (Direct slide transitions, 250ms)"),
                        Pair("disabled", "Disabled Motion (No transitions, instant screen load)")
                    )

                    options.forEach { (id, label) ->
                        val isSelected = currentSpeed == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) OnePlusRed.copy(alpha = 0.1f) else Color.Transparent)
                                .clickable { onSpeedSelect(id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSpeedSelect(id) },
                                colors = RadioButtonDefaults.colors(selectedColor = OnePlusRed)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                label,
                                color = if (isSelected) Color.White else Color.Gray,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // 3. Vault & Storage details
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OnePlusDarkGrey.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Vault & Storage Diagnostics",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Scan Database Size", color = Color.Gray, fontSize = 14.sp)
                        Text("$allMediaCount Items", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Trash Recycle size", color = Color.Gray, fontSize = 14.sp)
                        Text("$trashCount Items", color = OnePlusRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Secure Private Vault", color = Color.Gray, fontSize = 14.sp)
                            Text(if (vaultPinSet) "Status: Lock PIN Active" else "Status: PIN Not Setup", color = OnePlusRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (vaultPinSet) {
                            Button(
                                onClick = onResetVaultPin,
                                colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed.copy(alpha = 0.2f), contentColor = OnePlusRed),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Reset PIN", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

suspend fun PointerInputScope.detectCustomTransformGestures(
    panZoomLock: Boolean = false,
    canConsume: () -> Boolean,
    onGesture: (centroid: Offset, pan: Offset, zoom: Float, rotation: Float) -> Unit
) {
    awaitEachGesture {
        var rotation = 0f
        var zoom = 1f
        var pan = Offset.Zero
        var pastTouchSlop = false
        val touchSlop = viewConfiguration.touchSlop
        var lockedToPanZoomRatio = false

        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val canceled = event.changes.any { it.isConsumed }
            if (!canceled) {
                val zoomChange = event.calculateZoom()
                val rotationChange = event.calculateRotation()
                val panChange = event.calculatePan()

                if (!pastTouchSlop) {
                    zoom *= zoomChange
                    rotation += rotationChange
                    pan += panChange

                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                    val zoomMotion = kotlin.math.abs(1 - zoom) * centroidSize
                    val rotationMotion = kotlin.math.abs(rotation * kotlin.math.min(Math.PI.toFloat() / 180f, centroidSize))
                    val panMotion = pan.getDistance()

                    if (zoomMotion > touchSlop ||
                        rotationMotion > touchSlop ||
                        panMotion > touchSlop
                    ) {
                        pastTouchSlop = true
                        lockedToPanZoomRatio = panZoomLock && rotationMotion < touchSlop
                    }
                }

                if (pastTouchSlop) {
                    val centroid = event.calculateCentroid(useCurrent = false)
                    val effectiveRotation = if (lockedToPanZoomRatio) 0f else rotationChange
                    if (effectiveRotation != 0f ||
                        zoomChange != 1f ||
                        panChange != Offset.Zero
                    ) {
                        onGesture(centroid, panChange, zoomChange, effectiveRotation)
                    }

                    val shouldConsume = canConsume() || event.changes.size > 1
                    event.changes.forEach {
                        if (it.positionChanged()) {
                            if (shouldConsume) {
                                it.consume()
                            }
                        }
                    }
                }
            }
        } while (!canceled && event.changes.any { it.pressed })
    }
}
