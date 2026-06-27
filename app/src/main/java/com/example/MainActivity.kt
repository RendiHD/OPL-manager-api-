package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// --- DATA MODELS ---
data class Ps2Game(
    val id: String,
    val originalFilename: String,
    val title: String,
    val size: String,
    val format: String,
    val mediaType: String,
    val hasCover: Boolean = false,
    val hasDiscArt: Boolean = false,
    val synopsis: String = "",
    val releaseYear: String = "",
    val genre: String = "",
    val modes: List<Boolean> = List(8) { false },
    val cheats: String = ""
)

val initialMockGames = listOf(
    Ps2Game("SLUS_209.09", "SLUS_209.09.Grand Theft Auto San Andreas.iso", "Grand Theft Auto: San Andreas", "4.1 GB", "ISO", "DVD", true, true, "Five years ago, Carl Johnson escaped from the pressures of life in Los Santos, San Andreas...", "2004", "Action"),
    Ps2Game("SLES_503.30", "SilentHill2.iso", "Silent Hill 2", "3.8 GB", "ISO", "DVD", false, false, "James Sunderland receives a letter from his deceased wife...", "2001", "Horror"),
    Ps2Game("unknown", "NFS_UG.iso", "Unknown Game", "2.1 GB", "ISO", "DVD", false, false, "", "", ""),
    Ps2Game("SLPM_663.20", "SLPM_663.20.Yakuza 2.iso", "Yakuza 2", "4.2 GB", "ISO", "DVD", true, false, "A year after the 10 billion yen incident...", "2006", "Action")
)

// --- VIEWMODEL ---
class OplViewModel : ViewModel() {
    private val _games = MutableStateFlow(initialMockGames)
    val games: StateFlow<List<Ps2Game>> = _games.asStateFlow()

    private val _selectedDirectories = MutableStateFlow<List<String>>(listOf("Internal Storage/PS2"))
    val selectedDirectories: StateFlow<List<String>> = _selectedDirectories.asStateFlow()

    fun addDirectory(path: String) {
        if (!_selectedDirectories.value.contains(path)) {
            _selectedDirectories.value = _selectedDirectories.value + listOf(path)
        }
    }

    fun removeDirectory(path: String) {
        _selectedDirectories.value = _selectedDirectories.value.filter { it != path }
    }

    fun updateGame(updatedGame: Ps2Game) {
        _games.value = _games.value.map { if (it.originalFilename == updatedGame.originalFilename) updatedGame else it }
    }

    // Database Auto-Rename Simulation
    fun autoRenameAndFetchDb() {
        _games.value = _games.value.map {
            if (it.id == "unknown" && it.originalFilename == "NFS_UG.iso") {
                it.copy(
                    id = "SLUS_207.12",
                    originalFilename = "SLUS_207.12.Need for Speed Underground.iso",
                    title = "Need for Speed: Underground",
                    hasCover = true
                )
            } else {
                it
            }
        }
    }

    fun batchDownloadArt() {
        _games.value = _games.value.map { it.copy(hasCover = true, hasDiscArt = true) }
    }
}

// --- ACTIVITY ---
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                OplManagerApp()
            }
        }
    }
}

// --- MAIN APP COMPOSABLE ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OplManagerApp(viewModel: OplViewModel = viewModel()) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val screens = listOf(
        Screen.Utilities,
        Screen.ArtManager,
        Screen.CfgCheats
    )

    var showSettingsDialog by remember { mutableStateOf(false) }
    var usbDirectory by remember { mutableStateOf("mass0:/") }
    var artDirectory by remember { mutableStateOf("mass0:/ART/") }
    var dvdDirectory by remember { mutableStateOf("mass0:/DVD/") }

    val rootLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val path = it.path?.substringAfter("tree/") ?: it.lastPathSegment ?: "mass0:/"
            usbDirectory = path
        }
    }

    val artLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val path = it.path?.substringAfter("tree/") ?: it.lastPathSegment ?: "mass0:/ART/"
            artDirectory = path
        }
    }

    val dvdLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val path = it.path?.substringAfter("tree/") ?: it.lastPathSegment ?: "mass0:/DVD/"
            dvdDirectory = path
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Directory Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Configure your OPL directories for USB/SMB.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = usbDirectory,
                        onValueChange = { },
                        readOnly = true,
                        label = { Text("Root Directory") },
                        trailingIcon = {
                            IconButton(onClick = { rootLauncher.launch(null) }) {
                                Icon(Icons.Default.Folder, contentDescription = "Pick Root Folder")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { rootLauncher.launch(null) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = artDirectory,
                        onValueChange = { },
                        readOnly = true,
                        label = { Text("ART Directory") },
                        trailingIcon = {
                            IconButton(onClick = { artLauncher.launch(null) }) {
                                Icon(Icons.Default.Folder, contentDescription = "Pick ART Folder")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { artLauncher.launch(null) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dvdDirectory,
                        onValueChange = { },
                        readOnly = true,
                        label = { Text("DVD/CD (ISO) Directory") },
                        trailingIcon = {
                            IconButton(onClick = { dvdLauncher.launch(null) }) {
                                Icon(Icons.Default.Folder, contentDescription = "Pick DVD/CD Folder")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { dvdLauncher.launch(null) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Save")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "OPL Manager Mobile", 
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    ) 
                },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                screens.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        )
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Utilities.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Utilities.route) { GameUtilitiesScreen(viewModel) }
            composable(Screen.ArtManager.route) { ArtManagerScreen(viewModel) }
            composable(Screen.CfgCheats.route) { CfgCheatsScreen(viewModel) }
        }
    }
}

sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Utilities : Screen("utils", "Games & Utils", Icons.Default.Folder)
    object ArtManager : Screen("art", "ART Manager", Icons.Default.Image)
    object CfgCheats : Screen("cfg", "CFG & Cheats", Icons.Default.SettingsApplications)
}

// --- 1. GAME UTILITIES SCREEN ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameUtilitiesScreen(viewModel: OplViewModel) {
    val games by viewModel.games.collectAsState()
    val directories by viewModel.selectedDirectories.collectAsState()
    val scope = rememberCoroutineScope()
    var snackbarHostState = remember { SnackbarHostState() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val name = it.lastPathSegment?.substringAfterLast(":") ?: "Unknown Folder"
            viewModel.addDirectory(name)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { 
                    viewModel.autoRenameAndFetchDb()
                    scope.launch { snackbarHostState.showSnackbar("Database synced. Files renamed to OPL format.") }
                },
                icon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null) },
                text = { Text("Auto Rename (DB)") },
                containerColor = MaterialTheme.colorScheme.primary
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "1. GAME UTILITIES",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
                Text(
                    "Manage files, fix naming to GAME_ID.Title.iso, and split large games for FAT32 USB.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Text("Selected Directories", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { launcher.launch(null) },
                            label = { Text("Add Folder") },
                            leadingIcon = { Icon(Icons.Default.Add, null) }
                        )
                    }
                    items(directories) { dir ->
                        FilterChip(
                            selected = true,
                            onClick = { },
                            label = { Text(dir) },
                            leadingIcon = { Icon(Icons.Default.Folder, null) },
                            trailingIcon = { 
                                IconButton(
                                    onClick = { viewModel.removeDirectory(dir) },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(12.dp))
                                }
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            items(games) { game ->
                UtilityGameItem(game = game, onSplitClick = {
                    scope.launch { snackbarHostState.showSnackbar("Splitting ${game.title} into 1GB parts (USBExtreme format)...") }
                })
            }
            
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun UtilityGameItem(game: Ps2Game, onSplitClick: () -> Unit) {
    val isBadName = game.id == "unknown" || !game.originalFilename.startsWith(game.id)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Album, 
                    contentDescription = null,
                    tint = if (isBadName) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.originalFilename,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isBadName) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ID: ${game.id} • ${game.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            if (isBadName) {
                Text(
                    "⚠️ Invalid naming format. OPL may not detect this.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp), 
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = onSplitClick) {
                    Icon(Icons.Default.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Split (FAT32)")
                }
            }
        }
    }
}

// --- 2. ART MANAGER SCREEN ---
@Composable
fun ArtManagerScreen(viewModel: OplViewModel) {
    val games by viewModel.games.collectAsState()
    val scope = rememberCoroutineScope()
    var snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { 
                    viewModel.batchDownloadArt()
                    scope.launch { snackbarHostState.showSnackbar("Batch downloading covers and disc arts from OPLDB...") }
                },
                icon = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
                text = { Text("Batch Download ART") },
                containerColor = MaterialTheme.colorScheme.primary
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                "2. ART MANAGER",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
            Text(
                "Manage Cover (COV), Spine (LAB), and Disc Art (SCR) for the PS2 UI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(games) { game ->
                    ArtGameItem(game)
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
fun ArtGameItem(game: Ps2Game) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.7f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (game.hasCover) {
                val sanitizedId = game.id.replace("_", "-").replace(".", "")
                val coverUrl = "https://raw.githubusercontent.com/xlenore/ps2-covers/main/covers/default/$sanitizedId.jpg"
                
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(coverUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Cover for ${game.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.HideImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No Cover", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            
            // Status badges
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text("COV", color = if (game.hasCover) Color.Green else Color.Red, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("SCR", color = if (game.hasDiscArt) Color.Green else Color.Red, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// --- 3. CFG & CHEATS SCREEN ---
@Composable
fun CfgCheatsScreen(viewModel: OplViewModel) {
    val games by viewModel.games.collectAsState()
    var selectedGame by remember { mutableStateOf<Ps2Game?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            "3. CFG & CHEATS EDITOR",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
        )
        Text(
            "Edit metadata, compatibility modes, and CodeBreaker/Raw cheats.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        if (selectedGame == null) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(games) { game ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedGame = game },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(game.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(game.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            CfgEditorForm(
                game = selectedGame!!,
                onBack = { selectedGame = null },
                onSave = { updatedGame -> 
                    viewModel.updateGame(updatedGame)
                    selectedGame = null
                }
            )
        }
    }
}

@Composable
fun CfgEditorForm(game: Ps2Game, onBack: () -> Unit, onSave: (Ps2Game) -> Unit) {
    var title by remember { mutableStateOf(game.title) }
    var releaseYear by remember { mutableStateOf(game.releaseYear) }
    var genre by remember { mutableStateOf(game.genre) }
    var synopsis by remember { mutableStateOf(game.synopsis) }
    var cheats by remember { mutableStateOf(game.cheats) }
    var modes by remember { mutableStateOf(game.modes.toMutableList()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text("Editing: ${game.id}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = releaseYear,
                    onValueChange = { releaseYear = it },
                    label = { Text("Release Year") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = synopsis,
                onValueChange = { synopsis = it },
                label = { Text("Synopsis") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            Text("Compatibility Modes", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            
            // Grid for Modes 1-8
            Column(modifier = Modifier.fillMaxWidth()) {
                for (row in 0..3) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0..1) {
                            val index = row * 2 + col
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = modes[index],
                                    onCheckedChange = { checked ->
                                        modes = modes.toMutableList().also { it[index] = checked }
                                    }
                                )
                                Text("Mode ${index + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Cheat Engine (.cht)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Enter Raw PS2 / CodeBreaker codes here.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))
            
            OutlinedTextField(
                value = cheats,
                onValueChange = { cheats = it },
                label = { Text("Mastercode / Cheats") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                textStyle = LocalTextStyle.current.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            )
            
            Spacer(modifier = Modifier.height(80.dp))
        }

        Button(
            onClick = {
                onSave(game.copy(
                    title = title,
                    releaseYear = releaseYear,
                    genre = genre,
                    synopsis = synopsis,
                    modes = modes,
                    cheats = cheats
                ))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Text("Save CFG & CHT")
        }
    }
}

