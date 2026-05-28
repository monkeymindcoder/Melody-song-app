package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.MusicViewModel
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayerScreen(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // -- STATE OBSERVATION --
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val currentPlaylistTracks by viewModel.currentPlaylistTracks.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()

    val currentTrack by viewModel.playerController.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by viewModel.playerController.isPlaying.collectAsStateWithLifecycle()
    val progress by viewModel.playerController.playbackProgress.collectAsStateWithLifecycle()
    val duration by viewModel.playerController.playbackDuration.collectAsStateWithLifecycle()
    val isShuffle by viewModel.playerController.isShuffle.collectAsStateWithLifecycle()
    val isRepeat by viewModel.playerController.isRepeat.collectAsStateWithLifecycle()

    // -- UI-ONLY FLOW STATES --
    var currentTab by remember { mutableIntStateOf(0) } // 0: Library, 1: Playlists, 2: Synth Lab
    var isNowPlayingExpanded by remember { mutableStateOf(false) }
    var trackMenuAnchorItem by remember { mutableStateOf<Track?>(null) }
    var playlistMenuAnchorItem by remember { mutableStateOf<Playlist?>(null) }

    // Dialog flags
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf<Track?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    // System Picker launcher for importing custom files
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importUserAudioFile(context, uri, null, null)
            Toast.makeText(context, "Importing audio file offline...", Toast.LENGTH_SHORT).show()
        }
    }

    // Intercept back button when Now Playing sheet is expanded
    if (isNowPlayingExpanded) {
        BackHandler { isNowPlayingExpanded = false }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.music_app_icon_1779976853507),
                            contentDescription = "Melody Logo",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "MELODY",
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            // Elegant Tab Selection Bar
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == 0 && selectedPlaylist == null,
                    onClick = {
                        viewModel.selectPlaylist(null)
                        currentTab = 0
                    },
                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "Library") },
                    label = { Text("Library", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1 || selectedPlaylist != null,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = "Playlists") },
                    label = { Text("Playlists", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.GraphicEq, contentDescription = "Synth Lab") },
                    label = { Text("Sound Lab", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // --- MAIN PANELS BASED ON SEC SELECTED ---
            Column(modifier = Modifier.fillMaxSize()) {
                if (currentTab != 2) {
                    // Minimal search bar for tracks & playlists
                    SearchBar(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                // Smooth transitions between panels
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        currentTab == 0 && selectedPlaylist == null -> {
                            // LIBRARY PANEL
                            val filteredTracks = allTracks.filter {
                                it.title.contains(searchQuery, ignoreCase = true) ||
                                        it.artist.contains(searchQuery, ignoreCase = true)
                            }
                            LibraryTab(
                                tracks = filteredTracks,
                                onTrackSelected = {
                                    viewModel.playerController.setQueue(filteredTracks, it)
                                },
                                currentPlayingTrack = currentTrack,
                                onFavoriteToggled = { viewModel.toggleFavorite(it) },
                                onMoreOptionsClicked = { trackMenuAnchorItem = it },
                                onImportFileClicked = { fileLauncher.launch("audio/*") }
                            )
                        }

                        currentTab == 1 || selectedPlaylist != null -> {
                            // PLAYLIST DETAILS OR LIST VIEW
                            if (selectedPlaylist != null) {
                                val currentPl = selectedPlaylist!!
                                val filteredPlTracks = currentPlaylistTracks.filter {
                                    it.title.contains(searchQuery, ignoreCase = true) ||
                                            it.artist.contains(searchQuery, ignoreCase = true)
                                }
                                PlaylistDetailView(
                                    playlist = currentPl,
                                    tracks = filteredPlTracks,
                                    currentPlayingTrack = currentTrack,
                                    onTrackSelected = {
                                        viewModel.playerController.setQueue(filteredPlTracks, it)
                                    },
                                    onBackSelected = { viewModel.selectPlaylist(null) },
                                    onRemoveTrack = { tr ->
                                        viewModel.removeTrackFromPlaylist(tr.id, currentPl.id)
                                    }
                                )
                            } else {
                                PlaylistsTab(
                                    playlists = playlists,
                                    onPlaylistSelected = { viewModel.selectPlaylist(it) },
                                    onCreatePlaylistClicked = { showCreatePlaylistDialog = true },
                                    onDeletePlaylistClicked = { playlistMenuAnchorItem = it }
                                )
                            }
                        }

                        currentTab == 2 -> {
                            // SYNTHESIS LAB FOR CUSTOM LOOPS
                            SoundLabTab(
                                isGenerating = isGenerating,
                                onGenerateTrack = { title, artist, style, durSec ->
                                    viewModel.generateProceduralTrack(title, artist, style, durSec)
                                    Toast.makeText(context, "Creating beautiful lofi loop...", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }

                // Add solid space below list for the floating quick player bottom deck
                Spacer(modifier = Modifier.height(72.dp))
            }

            // Quick Floating Player Deck or Expanded Sheet
            QuickPlayerDeck(
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                progress = progress,
                duration = duration,
                onHeaderClick = { isNowPlayingExpanded = true },
                onPlayPauseClick = { viewModel.playerController.togglePlayPause() },
                onNextClick = { viewModel.playerController.next() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // --- FULL SCALE NOW PLAYING INTERACTIVE SLIDE EXPAND SHEET ---
            AnimatedVisibility(
                visible = isNowPlayingExpanded,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                ExpandedNowPlayingView(
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    progress = progress,
                    duration = duration,
                    isShuffle = isShuffle,
                    isRepeat = isRepeat,
                    onCollapse = { isNowPlayingExpanded = false },
                    onPlayPause = { viewModel.playerController.togglePlayPause() },
                    onPrevious = { viewModel.playerController.previous() },
                    onNext = { viewModel.playerController.next() },
                    onSeek = { viewModel.playerController.seekTo(it) },
                    onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                    onToggleRepeat = { viewModel.playerController.toggleRepeat() },
                    onFavoriteToggled = { tr -> viewModel.toggleFavorite(tr) }
                )
            }
        }
    }

    // --- OVERLAYS & DIALOGS ---

    // Track Long-Press action options menu
    if (trackMenuAnchorItem != null) {
        val targetTrack = trackMenuAnchorItem!!
        AlertDialog(
            onDismissRequest = { trackMenuAnchorItem = null },
            title = { Text(targetTrack.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text("Add to Playlist") },
                        leadingContent = { Icon(Icons.Default.PlaylistAdd, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showAddToPlaylistDialog = targetTrack
                            trackMenuAnchorItem = null
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Delete Song") },
                        leadingContent = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable {
                            viewModel.deleteTrack(targetTrack)
                            trackMenuAnchorItem = null
                            Toast.makeText(context, "Song deleted from library", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            },
            confirmButton = {}
        )
    }

    // Playlist options menu
    if (playlistMenuAnchorItem != null) {
        val targetPlaylist = playlistMenuAnchorItem!!
        AlertDialog(
            onDismissRequest = { playlistMenuAnchorItem = null },
            title = { Text(targetPlaylist.name) },
            text = { Text("Are you sure you want to delete this playlist?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlaylist(targetPlaylist)
                        playlistMenuAnchorItem = null
                        Toast.makeText(context, "Playlist deleted", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistMenuAnchorItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // "Create Playlist" Input Dialog
    if (showCreatePlaylistDialog) {
        var playlistName by remember { mutableStateOf("") }
        var playlistDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("playlist_name_input")
                    )
                    OutlinedTextField(
                        value = playlistDesc,
                        onValueChange = { playlistDesc = it },
                        label = { Text("Description (Optional)") },
                        modifier = Modifier.fillMaxWidth().testTag("playlist_desc_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playlistName.isNotBlank()) {
                            viewModel.createPlaylist(playlistName, playlistDesc)
                            showCreatePlaylistDialog = false
                            Toast.makeText(context, "Playlist Created", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("submit_playlist")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // "Add Track to Playlist" Dialog
    if (showAddToPlaylistDialog != null) {
        val targetTrack = showAddToPlaylistDialog!!
        Dialog(onDismissRequest = { showAddToPlaylistDialog = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "Add to Playlist",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (playlists.isEmpty()) {
                        Text("No playlists found. Create one from the Playlists tab!")
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(playlists) { play ->
                                Card(
                                    onClick = {
                                        viewModel.addTrackToPlaylist(targetTrack.id, play.id)
                                        showAddToPlaylistDialog = null
                                        Toast.makeText(context, "Added to ${play.name}", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(play.name, fontWeight = FontWeight.Bold)
                                        if (play.description.isNotBlank()) {
                                            Text(play.description, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { showAddToPlaylistDialog = null },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: SEARCH BAR
// ==========================================
@Composable
fun SearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text("Search songs or artists...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
        ),
        singleLine = true,
        modifier = modifier.testTag("search_bar")
    )
}

// ==========================================
// SUBCOMPONENTS: TAB - LIBRARY
// ==========================================
@Composable
fun LibraryTab(
    tracks: List<Track>,
    onTrackSelected: (Track) -> Unit,
    currentPlayingTrack: Track?,
    onFavoriteToggled: (Track) -> Unit,
    onMoreOptionsClicked: (Track) -> Unit,
    onImportFileClicked: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "My Offline Songs",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Button(
                onClick = onImportFileClicked,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("import_audio_button")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import Track", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Library is Empty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Use the button above to import audio from storage, or visit Sound Lab to synthesize relaxed melodies!",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(tracks, key = { it.id }) { track ->
                    TrackListItem(
                        track = track,
                        isSelected = currentPlayingTrack?.id == track.id,
                        onSelect = { onTrackSelected(track) },
                        onFavoriteToggled = { onFavoriteToggled(track) },
                        onMoreClicked = { onMoreOptionsClicked(track) }
                    )
                }
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: ITEM ROW - TRACK ITEM
// ==========================================
@Composable
fun TrackListItem(
    track: Track,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggled: () -> Unit,
    onMoreClicked: () -> Unit
) {
    val highlightColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    val durationText = formatDuration(track.duration)

    Card(
        onClick = onSelect,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("track_item_${track.id}")
            .border(
                width = if (isSelected) 1.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rotating disk preview as icon using hue seed rotation
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.sweepGradient(
                            listOf(
                                Color.hsl(track.colorSeed.toFloat(), 0.6f, 0.5f),
                                Color.hsl((track.colorSeed + 120) % 360f, 0.7f, 0.4f),
                                Color.hsl((track.colorSeed + 240) % 360f, 0.6f, 0.5f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = highlightColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.artist,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = " • $durationText",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                }
            }

            // Quick Actions (Favorite & More)
            IconButton(
                onClick = onFavoriteToggled,
                modifier = Modifier.testTag("favorite_toggle_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (track.isFavorite) Color(0xFFE24C4C) else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                )
            }

            IconButton(
                onClick = onMoreClicked,
                modifier = Modifier.testTag("more_action_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: TAB - PLAYLISTS
// ==========================================
@Composable
fun PlaylistsTab(
    playlists: List<Playlist>,
    onPlaylistSelected: (Playlist) -> Unit,
    onCreatePlaylistClicked: () -> Unit,
    onDeletePlaylistClicked: (Playlist) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "My Playlists",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Button(
                onClick = onCreatePlaylistClicked,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("create_playlist_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New List", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (playlists.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No Custom Playlists",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Organize your newly synthesized sounds or imported audio by creating your very first custom folder!",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    Card(
                        onClick = { onPlaylistSelected(playlist) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .testTag("playlist_card_${playlist.id}")
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = playlist.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (playlist.description.isNotBlank()) {
                                Text(
                                    text = playlist.description,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Quick Delete anchor
                            IconButton(
                                onClick = { onDeletePlaylistClicked(playlist) },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .offset(x = 8.dp, y = 8.dp)
                                    .size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: PLAYLIST DETAIL VIEW
// ==========================================
@Composable
fun PlaylistDetailView(
    playlist: Playlist,
    tracks: List<Track>,
    currentPlayingTrack: Track?,
    onTrackSelected: (Track) -> Unit,
    onBackSelected: () -> Unit,
    onRemoveTrack: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackSelected) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (playlist.description.isNotBlank()) {
                    Text(
                        playlist.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.Default.PlaylistAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Playlist is Empty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Go back to Library, click on the track's options (three dots) and tap 'Add to Playlist'!",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(tracks, key = { it.id }) { track ->
                    // Custom track items showing quick remove options
                    TrackListItem(
                        track = track,
                        isSelected = currentPlayingTrack?.id == track.id,
                        onSelect = { onTrackSelected(track) },
                        onFavoriteToggled = {}, // Handled in Main, but let's hide here for simplicity
                        onMoreClicked = { onRemoveTrack(track) } // Re-route three dots to direct removal in this context!
                    )
                }
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: TAB - SOUND LAB SYNTH
// ==========================================
@Composable
fun SoundLabTab(
    isGenerating: Boolean,
    onGenerateTrack: (String, String, Int, Double) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableIntStateOf(0) }
    var durationSec by remember { mutableDoubleStateOf(16.0) }

    val stylesList = listOf(
        "Lucid Dreams (Mellow Sine Pad)",
        "Meadow Harp (Triangle Arp Plucks)",
        "Forest Meditation (Deep Bass Drone)",
        "Neon Retro Sunset (Analog Wave Pad)"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Synthesizer Engine",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Generate high-quality relaxing lofi soundscapes procedurally utilizing pure sine, triangle, or vintage sawtooth wave shapes. Safe and locally compiled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Track Title") },
            placeholder = { Text("e.g., Mystic Mint") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("synth_title_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = artist,
            onValueChange = { artist = it },
            label = { Text("Artist / Mood") },
            placeholder = { Text("e.g., Cozy Lab") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("synth_artist_input"),
            shape = RoundedCornerShape(12.dp)
        )

        // Waveform/Style picker
        Text(
            "Waveform Theme",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 14.sp
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            stylesList.forEachIndexed { index, styleName ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selectedStyle == index) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { selectedStyle = index }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedStyle == index,
                        onClick = { selectedStyle = index }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = styleName,
                        fontWeight = if (selectedStyle == index) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedStyle == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Duration Slider
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Loop Duration", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${durationSec.toInt()} Seconds", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = durationSec.toFloat(),
                onValueChange = { durationSec = it.toDouble() },
                valueRange = 8f..30f,
                steps = 22,
                modifier = Modifier.testTag("duration_slider")
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                onGenerateTrack(title, artist, selectedStyle, durationSec)
                title = ""
                artist = ""
            },
            enabled = !isGenerating,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("generate_track_submit"),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (isGenerating) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text("COMPILE PROCEDURAL ALBUM", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: FLOATING PLAYER DECK
// ==========================================
@Composable
fun QuickPlayerDeck(
    currentTrack: Track?,
    isPlaying: Boolean,
    progress: Long,
    duration: Long,
    onHeaderClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (currentTrack == null) return

    val progressFraction = if (duration > 0) progress.toFloat() / duration else 0f

    Card(
        onClick = onHeaderClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .testTag("quick_player_bar")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Tiny progress track overlay along the bottom border of card
            LinearProgressIndicator(
                progress = { progressFraction },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Colored small sphere
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color.hsl(currentTrack.colorSeed.toFloat(), 0.7f, 0.5f),
                                    Color.hsl((currentTrack.colorSeed + 120) % 360f, 0.7f, 0.4f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val angleRotation by rememberInfiniteTransition().animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(4000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        )
                    )
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (isPlaying) angleRotation else 0f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentTrack.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentTrack.artist,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onPlayPauseClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quick_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onNextClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quick_next")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// SUBCOMPONENTS: INTERACTIVE EXPANDED VIEW
// ==========================================
@Composable
fun ExpandedNowPlayingView(
    currentTrack: Track?,
    isPlaying: Boolean,
    progress: Long,
    duration: Long,
    isShuffle: Boolean,
    isRepeat: Boolean,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onFavoriteToggled: (Track) -> Unit
) {
    if (currentTrack == null) return

    val progressFraction = if (duration > 0) progress.toFloat() / duration else 0f
    val rotatingAngle by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Upper action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimize", tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                "NOW PLAYING",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
            IconButton(
                onClick = { onFavoriteToggled(currentTrack) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (currentTrack.isFavorite) Icons.Filled.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (currentTrack.isFavorite) Color(0xFFE24C4C) else MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // Large Rotating Creative Record Art using Custom Drawing
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(280.dp)
                .clip(CircleShape)
                .rotate(if (isPlaying) rotatingAngle else 0f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val primaryColor = Color.hsl(currentTrack.colorSeed.toFloat(), 0.65f, 0.45f)
                val secondaryColor = Color.hsl((currentTrack.colorSeed + 180) % 360f, 0.6f, 0.3f)

                // Background gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor, secondaryColor, Color(0xFF0C1410)),
                        radius = size.width / 2
                    )
                )

                // Sound Vinyl Lines using circles
                val linesCount = 18
                val radiusMax = size.width / 2
                for (i in 4 until linesCount) {
                    val r = radiusMax * (i.toFloat() / linesCount)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = r,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Aesthetic central labels
                drawCircle(
                    color = Color(0xFFAFE7C8),
                    radius = radiusMax * 0.28f
                )
                drawCircle(
                    color = Color(0xFF0B1410),
                    radius = radiusMax * 0.08f
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.15f))

        // Song Metadata with smooth responsive titles
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = currentTrack.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = currentTrack.artist,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // Waveform Visualizer simulation (Generative canvas line wave)
        WaveformSim(
            isPlaying = isPlaying,
            colorSeed = currentTrack.colorSeed,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        )

        Spacer(modifier = Modifier.weight(0.08f))

        // Seek Bar Controls
        Column {
            Slider(
                value = progressFraction,
                onValueChange = { onSeek((it * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                ),
                modifier = Modifier.testTag("expanded_slider")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(progress),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
                Text(
                    text = formatDuration(duration),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // Main Playback Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (isShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("previous_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            // Central large play pausing sphere
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onPlayPause() }
                    .testTag("expanded_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(42.dp)
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("next_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(
                onClick = onToggleRepeat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("repeat_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = if (isRepeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.1f))
    }
}

// ==========================================
// WAVEFORM SIMULATION PAINT DRAWING
// ==========================================
@Composable
fun WaveformSim(
    isPlaying: Boolean,
    colorSeed: Int,
    modifier: Modifier = Modifier
) {
    val phase by rememberInfiniteTransition().animateFloat(
        initialValue =  0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val barWidth = 4.dp.toPx()
        val space = 3.dp.toPx()
        val count = (width / (barWidth + space)).toInt()

        val primaryColor = Color.hsl(colorSeed.toFloat(), 0.6f, 0.45f)
        val secondaryColor = Color.hsl((colorSeed + 90) % 360f, 0.6f, 0.5f)

        for (i in 0 until count) {
            val progressFactor = i.toFloat() / count
            // Double sine mathematical oscillation for dynamic waveforms
            val multiplier = if (isPlaying) {
                val angle = (progressFactor * 4 * Math.PI.toFloat()) + phase
                0.3f + 0.7f * (sin(angle) * cos(angle / 2f))
            } else {
                // static waveform design
                val angle = progressFactor * 2 * Math.PI.toFloat()
                0.15f + 0.1f * sin(angle)
            }

            val finalMultiplier = abs(multiplier).coerceIn(0.1f, 1.0f)
            val barHeight = height * finalMultiplier

            val color = lerp(primaryColor, secondaryColor, progressFactor)

            drawRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(
                    x = i * (barWidth + space),
                    y = (height - barHeight) / 2
                ),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight)
            )
        }
    }
}

// ==========================================
// FORMATTER UTILITY: FORMAT MILLISECONDS TO MIN:SEC
// ==========================================
fun formatDuration(durationMs: Long): String {
    val totalSecs = durationMs / 1000
    val mins = totalSecs / 60
    val secs = totalSecs % 60
    return String.format("%02d:%02d", mins, secs)
}
