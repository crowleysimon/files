package com.crowleysimon.files.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crowleysimon.files.R
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.display
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.SelectionStore
import com.crowleysimon.files.data.OperationCoordinator
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.family.ui.components.FamilyHintBarStyle
import com.crowleysimon.family.ui.components.LocalFamilyHintBarStyle
import com.crowleysimon.files.ui.nav.AppController
import com.crowleysimon.files.ui.nav.HardwareKey
import com.crowleysimon.files.ui.nav.Navigator
import com.crowleysimon.files.ui.nav.Screen
import com.crowleysimon.files.ui.nav.saveKey
import com.crowleysimon.files.ui.nav.withDurableSelection
import com.crowleysimon.files.ui.screens.home.HomeRow
import com.crowleysimon.files.ui.screens.home.HomeScreen
import com.crowleysimon.files.ui.screens.home.HomeTab
import com.crowleysimon.files.ui.screens.home.HomeUiState
import com.crowleysimon.files.ui.screens.home.HomeViewModel
import com.crowleysimon.files.ui.screens.actions.ActionId
import com.crowleysimon.files.ui.screens.actions.ActionsScreen
import com.crowleysimon.files.ui.screens.actions.buildActions
import com.crowleysimon.files.ui.screens.confirm.ConfirmDeleteScreen
import com.crowleysimon.files.ui.screens.destination.DestinationScreen
import com.crowleysimon.files.ui.screens.destination.DestinationViewModel
import com.crowleysimon.files.ui.screens.details.DetailsScreen
import com.crowleysimon.files.ui.screens.details.DetailsViewModel
import com.crowleysimon.files.ui.screens.editname.EditNameEvent
import com.crowleysimon.files.ui.screens.editname.EditNameScreen
import com.crowleysimon.files.ui.screens.editname.EditNameViewModel
import com.crowleysimon.files.ui.screens.operation.OperationScreen
import com.crowleysimon.files.ui.screens.operation.OperationViewModel
import com.crowleysimon.files.ui.screens.search.SearchScreen
import com.crowleysimon.files.ui.screens.search.SearchViewModel
import com.crowleysimon.files.ui.screens.permission.PermissionScreen
import com.crowleysimon.files.ui.screens.settings.SettingsScreen
import com.crowleysimon.files.ui.screens.settings.SettingsViewModel
import com.crowleysimon.files.ui.screens.storage.StorageScreen
import com.crowleysimon.files.ui.screens.storage.StorageViewModel
import com.crowleysimon.files.data.toError
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun FilesRoot(
    navigator: Navigator,
    controller: AppController,
    pickerRequest: PickerRequest,
    onOpenFile: (String) -> Unit,
    onShareFile: (String) -> Unit,
    onDeliver: (List<String>) -> Unit,
    onCancelPicker: () -> Unit,
    onExit: () -> Unit,
) {
    val root: RootViewModel = hiltViewModel()
    val home: HomeViewModel = hiltViewModel()
    val context = LocalContext.current
    val operationScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by root.settings.collectAsStateWithLifecycle()
    val hasAccess by root.hasAccess.collectAsStateWithLifecycle()

    val tab by home.tab.collectAsStateWithLifecycle()
    val folderPath by home.folderPath.collectAsStateWithLifecycle()
    val recent by home.recent.collectAsStateWithLifecycle()
    val folder by home.folder.collectAsStateWithLifecycle()
    val roots by home.roots.collectAsStateWithLifecycle()
    val shortcuts by home.shortcuts.collectAsStateWithLifecycle()
    val selection by home.selection.collectAsStateWithLifecycle()
    val selectionMode by home.selectionMode.collectAsStateWithLifecycle()
    val loading by home.loading.collectAsStateWithLifecycle()
    val picker by home.picker.collectAsStateWithLifecycle()

    var focusedRow by remember { mutableStateOf<HomeRow?>(null) }
    val screen = navigator.current
    val screenState = rememberSaveableStateHolder()

    DisposableEffect(navigator, screenState, operationScope) {
        navigator.onScreenRemoved = { removed -> screenState.removeState(removed.saveKey()) }
        navigator.beforePush = { screen, prepared ->
            operationScope.launch { prepared(screen.withDurableSelection(root.selectionStore)) }
        }
        onDispose {
            navigator.onScreenRemoved = null
            navigator.beforePush = null
        }
    }

    fun handleBack() {
        if (!hasAccess) {
            if (pickerRequest.isPicker) onCancelPicker() else onExit()
            return
        }
        if (navigator.pop()) {
            if (navigator.current == Screen.Home) home.refresh()
        } else if (!home.back()) {
            if (pickerRequest.isPicker) onCancelPicker() else onExit()
        }
    }

    val launchAccessSettings = {
        try {
            context.startActivity(root.accessIntent())
        } catch (_: Exception) {
            Toast.makeText(context, R.string.permission_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
        Unit
    }

    LaunchedEffect(Unit) { home.configure(pickerRequest) }
    LaunchedEffect(hasAccess) { if (hasAccess) home.refresh() }
    LaunchedEffect(home) {
        home.events.collect { event ->
            when (event) {
                is com.crowleysimon.files.ui.screens.home.HomeEvent.OpenFile -> onOpenFile(event.path)
                is com.crowleysimon.files.ui.screens.home.HomeEvent.Deliver -> onDeliver(event.paths)
            }
        }
    }

    LaunchedEffect(home) {
        home.error.collect { error ->
            if (error != null) Toast.makeText(context, error.display(context), Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) root.refreshAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler { handleBack() }

    val permissionOwner = remember { Any() }
    DisposableEffect(controller, hasAccess) {
        if (!hasAccess) {
            controller.setKeyOverride(permissionOwner) { key ->
                if (key == HardwareKey.Call) {
                    launchAccessSettings()
                    true
                } else {
                    false
                }
            }
        } else {
            controller.clearKeyOverride(permissionOwner)
        }
        onDispose { controller.clearKeyOverride(permissionOwner) }
    }

    DisposableEffect(controller, screen, hasAccess, focusedRow, selectionMode) {
        if (screen == Screen.Home && hasAccess) {
            controller.setKeyOverride(home) { key ->
                when (key) {
                    HardwareKey.Call -> {
                        when {
                            pickerRequest.isPicker && pickerRequest.allowMultiple && selectionMode -> {
                                home.deliverSelection()
                            }
                            selectionMode -> {
                                navigator.push(
                                    Screen.Actions(
                                        targetPath = null,
                                        isDirectory = false,
                                        isRoot = false,
                                        selection = home.selection.value.toList(),
                                        picker = pickerRequest.isPicker,
                                    ),
                                )
                            }
                            else -> when (val row = focusedRow) {
                                is HomeRow.Recent -> home.open(row.file)
                                is HomeRow.File -> home.open(row.entry)
                                is HomeRow.Location -> home.openFolder(row.path)
                                else -> Unit
                            }
                        }
                        true
                    }
                    HardwareKey.Star -> {
                        pushHomeActions(navigator, home, focusedRow, pickerRequest)
                        true
                    }
                    HardwareKey.Pound -> {
                        navigator.push(
                            Screen.Search(if (tab == HomeTab.FILES) folderPath else null),
                        )
                        true
                    }
                }
            }
        } else {
            controller.clearKeyOverride(home)
        }
        onDispose { controller.clearKeyOverride(home) }
    }

    CompositionLocalProvider(
        LocalFamilyHintBarStyle provides (settings?.hintBarStyle?.toFamily() ?: FamilyHintBarStyle.OFF),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
        ) {
            if (!hasAccess) {
                PermissionScreen(
                    hasAccess = false,
                    onOpenSettings = launchAccessSettings,
                )
            } else {
                screenState.SaveableStateProvider(screen.saveKey()) {
                    when (screen) {
                    Screen.Home -> HomeScreen(
                        state = HomeUiState(
                            tab = tab,
                            folderPath = folderPath,
                            groups = recent,
                            folder = folder,
                            roots = roots,
                            shortcuts = shortcuts,
                            selection = selection,
                            selectionMode = selectionMode,
                            loading = loading,
                            picker = picker,
                        ),
                        onTabChange = home::selectTab,
                        onOpenRecent = home::open,
                        onOpenEntry = home::open,
                        onOpenLocation = home::openFolder,
                        onToggleSelection = home::toggleSelection,
                        onSelectionActions = {
                            navigator.push(
                                Screen.Actions(
                                    targetPath = null,
                                    isDirectory = false,
                                    isRoot = false,
                                    selection = selection.toList(),
                                    picker = pickerRequest.isPicker,
                                ),
                            )
                        },
                        onDeliverSelection = home::deliverSelection,
                        onActions = { target, isDirectory, isRoot ->
                            if (pickerRequest.isPicker && !pickerRequest.allowMultiple && target != null) {
                                navigator.push(Screen.Details(target))
                            } else {
                                navigator.push(
                                    Screen.Actions(
                                        targetPath = target,
                                        isDirectory = isDirectory,
                                        isRoot = isRoot,
                                        selection = selection.toList(),
                                        picker = pickerRequest.isPicker,
                                    ),
                                )
                            }
                        },
                        onSearch = { navigator.push(Screen.Search(it)) },
                        onBack = ::handleBack,
                        onFocusedRow = { focusedRow = it },
                    )

                    Screen.Settings -> SettingsDestination(
                        settingsViewModel = hiltViewModel(),
                        hasAccess = hasAccess,
                        onOpenAccess = launchAccessSettings,
                        onOpenStorage = { navigator.push(Screen.Storage) },
                    )

                    Screen.Storage -> StorageDestination(
                        storageViewModel = hiltViewModel(),
                    )

                    is Screen.Actions -> ActionsDestination(
                        screen = screen,
                        navigator = navigator,
                        controller = controller,
                        home = home,
                        selectionStore = root.selectionStore,
                        pickerRequest = pickerRequest,
                        onOpenFile = onOpenFile,
                        onShareFile = onShareFile,
                    )

                    is Screen.Details -> DetailsDestination(screen.path)
                    is Screen.EditName -> EditNameDestination(
                        screen = screen,
                        navigator = navigator,
                        home = home,
                        controller = controller,
                        onBack = ::handleBack,
                    )

                    is Screen.Destination -> DestinationDestination(
                        screen = screen,
                        navigator = navigator,
                        home = home,
                        selectionStore = root.selectionStore,
                        operations = root.operations,
                    )

                    is Screen.Operation -> OperationDestination(
                        screen = screen,
                        navigator = navigator,
                        home = home,
                    )

                    is Screen.ConfirmDelete -> ConfirmDeleteDestination(
                        screen = screen,
                        navigator = navigator,
                        home = home,
                        selectionStore = root.selectionStore,
                        operations = root.operations,
                    )

                    is Screen.Search -> SearchDestination(
                        screen = screen,
                        navigator = navigator,
                        home = home,
                        pickerRequest = pickerRequest,
                        onOpenFile = onOpenFile,
                        controller = controller,
                        onBack = ::handleBack,
                    )
                    }
                }
            }
        }
    }
}

private fun pushHomeActions(
    navigator: Navigator,
    home: HomeViewModel,
    focusedRow: HomeRow?,
    pickerRequest: PickerRequest,
) {
    if (pickerRequest.isPicker && !pickerRequest.allowMultiple) {
        val path = when (focusedRow) {
            is HomeRow.Recent -> focusedRow.file.path
            is HomeRow.File -> focusedRow.entry.path
            is HomeRow.Location -> focusedRow.path
            else -> null
        }
        if (path != null) navigator.push(Screen.Details(path))
        return
    }
    if (home.selectionMode.value) {
        navigator.push(
            Screen.Actions(
                targetPath = null,
                isDirectory = false,
                isRoot = false,
                selection = home.selection.value.toList(),
                picker = pickerRequest.isPicker,
            ),
        )
        return
    }
    when (focusedRow) {
        is HomeRow.Recent -> navigator.push(
            Screen.Actions(focusedRow.file.path, false, false, emptyList(), pickerRequest.isPicker),
        )
        is HomeRow.File -> navigator.push(
            Screen.Actions(
                focusedRow.entry.path,
                focusedRow.entry.isDirectory,
                false,
                emptyList(),
                pickerRequest.isPicker,
            ),
        )
        is HomeRow.Location -> navigator.push(
            Screen.Actions(focusedRow.path, true, true, emptyList(), pickerRequest.isPicker),
        )
        else -> navigator.push(
            Screen.Actions(null, false, home.folderPath.value == null, emptyList(), pickerRequest.isPicker),
        )
    }
}

@Composable
private fun SettingsDestination(
    settingsViewModel: SettingsViewModel,
    hasAccess: Boolean,
    onOpenAccess: () -> Unit,
    onOpenStorage: () -> Unit,
) {
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val hasAppearanceOverride by settingsViewModel.hasAppearanceOverride.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember(context) {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.versionName ?: "1.0"
    }
    LaunchedEffect(Unit) { settingsViewModel.refreshAccess() }
    SettingsScreen(
        settings = settings,
        hasAccess = hasAccess,
        versionName = version,
        onCycle = settingsViewModel::cycle,
        onOpenAccess = onOpenAccess,
        onOpenStorage = onOpenStorage,
        hasAppearanceOverride = hasAppearanceOverride,
        onFollowFamily = settingsViewModel::clearAppearanceOverrides,
    )
}

@Composable
private fun StorageDestination(storageViewModel: StorageViewModel) {
    val usage by storageViewModel.usage.collectAsStateWithLifecycle()
    val loading by storageViewModel.loading.collectAsStateWithLifecycle()
    StorageScreen(usage = usage, loading = loading)
}

@Composable
private fun ActionsDestination(
    screen: Screen.Actions,
    navigator: Navigator,
    controller: AppController,
    home: HomeViewModel,
    selectionStore: SelectionStore,
    pickerRequest: PickerRequest,
    onOpenFile: (String) -> Unit,
    onShareFile: (String) -> Unit,
) {
    val restored by produceState<List<String>?>(initialValue = null, screen) {
        value = if (screen.selectionId.isBlank()) screen.selection else selectionStore.read(screen.selectionId)
    }
    val selection = restored ?: return
    val items = remember(screen, pickerRequest, selection) {
        buildActions(
            targetPath = screen.targetPath,
            isDirectory = screen.isDirectory,
            isRoot = screen.isRoot,
            selection = selection,
            picker = pickerRequest.isPicker,
        )
    }
    val sources = selection.ifEmpty { listOfNotNull(screen.targetPath) }
    val source = sources.firstOrNull()
    ActionsScreen(
        items = items,
        controller = controller,
        onAction = { action ->
            when (action) {
                ActionId.OPEN -> {
                    if (source != null) {
                        navigator.pop()
                        home.recordOpen(listOf(source))
                        onOpenFile(source)
                    }
                }
                ActionId.OPEN_FOLDER -> {
                    if (source != null) {
                        home.openFolder(source)
                        navigator.popToRoot()
                    }
                }
                ActionId.SHARE -> {
                    if (source != null) {
                        onShareFile(source)
                        navigator.pop()
                    }
                }
                ActionId.RENAME -> {
                    if (source != null) {
                        val file = File(source)
                        navigator.push(
                            Screen.EditName(
                                parentPath = file.parent.orEmpty(),
                                currentName = file.name,
                                isDirectory = screen.isDirectory,
                            ),
                        )
                    }
                }
                ActionId.COPY, ActionId.MOVE -> {
                    if (sources.isNotEmpty()) {
                        val start = File(source.orEmpty()).parent
                            ?: home.folderPath.value
                            ?: sources.first()
                        navigator.push(
                            Screen.Destination(
                                sources = sources,
                                move = action == ActionId.MOVE,
                                startPath = start,
                            ),
                        )
                    }
                }
                ActionId.DELETE -> {
                    if (sources.isNotEmpty()) navigator.push(Screen.ConfirmDelete(sources))
                }
                ActionId.DETAILS -> {
                    if (source != null) navigator.push(Screen.Details(source))
                }
                ActionId.NEW_FOLDER -> {
                    val parent = if (screen.isDirectory) {
                        screen.targetPath
                    } else {
                        screen.targetPath?.let { File(it).parent }
                    }
                    if (parent != null) {
                        navigator.push(Screen.EditName(parent, currentName = null, isDirectory = true))
                    }
                }
                ActionId.SELECT -> {
                    if (pickerRequest.isPicker) {
                        if (selection.isNotEmpty()) {
                            home.deliverSelection()
                        } else if (source != null) {
                            home.deliver(listOf(source))
                        }
                    } else if (source != null) {
                        home.enterSelection(source)
                        navigator.popToRoot()
                    }
                }
                ActionId.SELECT_ALL -> {
                    home.selectAllVisible()
                    navigator.popToRoot()
                }
                ActionId.CLEAR_SELECTION -> {
                    home.clearSelection()
                    navigator.popToRoot()
                }
                ActionId.DONE -> {
                    home.clearSelection()
                    navigator.popToRoot()
                }
                ActionId.REFRESH -> {
                    home.refresh()
                    navigator.popToRoot()
                }
                ActionId.STORAGE -> navigator.push(Screen.Storage)
                ActionId.SETTINGS -> navigator.push(Screen.Settings)
            }
        },
    )
}

@Composable
private fun DetailsDestination(path: String) {
    val viewModel: DetailsViewModel = hiltViewModel(key = "details:$path")
    LaunchedEffect(path) { viewModel.load(path) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    DetailsScreen(state = state)
}

@Composable
private fun EditNameDestination(
    screen: Screen.EditName,
    navigator: Navigator,
    home: HomeViewModel,
    controller: AppController,
    onBack: () -> Unit,
) {
    DisposableEffect(Unit) {
        controller.hardwareShortcutsEnabled = false
        onDispose { controller.hardwareShortcutsEnabled = true }
    }
    val viewModel: EditNameViewModel = hiltViewModel(key = screen.saveKey())
    val below = navigator.previous
    val destination = if (below is Screen.Destination) {
        hiltViewModel<DestinationViewModel>(key = below.saveKey())
    } else {
        null
    }
    DisposableEffect(navigator, screen, destination) {
        onDispose { destination?.refresh() }
    }
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val nameError by viewModel.nameError.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is EditNameEvent.Saved) {
                val below = navigator.previous
                navigator.pop()
                if (below !is Screen.Destination && navigator.current != Screen.Home) {
                    navigator.popToRoot()
                }
                home.refresh()
            }
        }
    }
    EditNameScreen(
        initialName = screen.currentName,
        isDirectory = screen.isDirectory,
        saving = saving,
        nameError = nameError,
        failure = failure,
        onSave = { name ->
            viewModel.save(screen.parentPath, screen.currentName, screen.isDirectory, name)
        },
        onBack = onBack,
    )
}

@Composable
private fun DestinationDestination(
    screen: Screen.Destination,
    navigator: Navigator,
    home: HomeViewModel,
    selectionStore: SelectionStore,
    operations: OperationCoordinator,
) {
    val viewModel: DestinationViewModel = hiltViewModel(key = screen.saveKey())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val restored by produceState<List<String>?>(initialValue = null, screen) {
        value = if (screen.selectionId.isBlank()) screen.sources else selectionStore.read(screen.selectionId)
    }
    LaunchedEffect(screen, restored) {
        restored?.let { viewModel.initialize(it, screen.startPath, home.roots.value.map { it.path }) }
    }
    val currentPath by viewModel.currentPath.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val refused by viewModel.refused.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val listingError by viewModel.listingError.collectAsStateWithLifecycle()
    DestinationScreen(
        currentPath = currentPath,
        folders = folders,
        refused = refused,
        error = error,
        listingError = listingError,
        move = screen.move,
        onOpenFolder = viewModel::open,
        onChooseHere = {
            if (!viewModel.chooseHere()) {
                viewModel.reportFailure(FileOpError.INVALID_TARGET)
                return@DestinationScreen
            }
            val sources = restored
            if (sources == null) {
                viewModel.reportFailure(FileOpError.NOT_FOUND)
                return@DestinationScreen
            }
            scope.launch {
                try {
                    val id = operations.create(if (screen.move) "MOVE" else "COPY", sources, currentPath)
                    navigator.replaceTop(Screen.Operation(id))
                } catch (error: Exception) {
                    viewModel.reportFailure(error.toError())
                    Toast.makeText(context, R.string.operation_failed_message, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onNewFolder = { navigator.push(Screen.EditName(currentPath, currentName = null, isDirectory = true)) },
        onGoUp = viewModel::goUp,
        onExit = { navigator.pop() },
    )
}

@Composable
private fun ConfirmDeleteDestination(
    screen: Screen.ConfirmDelete,
    navigator: Navigator,
    home: HomeViewModel,
    selectionStore: SelectionStore,
    operations: OperationCoordinator,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val restored by produceState<List<String>?>(initialValue = null, screen) {
        value = if (screen.selectionId.isBlank()) screen.paths else selectionStore.read(screen.selectionId)
    }
    ConfirmDeleteScreen(
        paths = restored.orEmpty(),
        onConfirm = {
            restored?.let { sources -> scope.launch {
                try {
                    val id = operations.create("DELETE", sources, null)
                    navigator.replaceTop(Screen.Operation(id))
                } catch (_: Exception) {
                    Toast.makeText(context, R.string.operation_failed_message, Toast.LENGTH_SHORT).show()
                }
            } }
        },
        onDismiss = { navigator.pop() },
    )
}

@Composable
private fun OperationDestination(
    screen: Screen.Operation,
    navigator: Navigator,
    home: HomeViewModel,
) {
    val viewModel: OperationViewModel = hiltViewModel(key = screen.saveKey())
    LaunchedEffect(screen) { viewModel.start(screen.id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()
    OperationScreen(
        state = state,
        move = operation?.first ?: false,
        deleting = operation?.second ?: false,
        onCancel = { viewModel.cancel(screen.id) },
        onDone = {
            viewModel.acknowledge(screen.id)
            navigator.popToRoot()
            home.clearSelection()
            home.refresh()
        },
    )
}

@Composable
private fun SearchDestination(
    screen: Screen.Search,
    navigator: Navigator,
    home: HomeViewModel,
    pickerRequest: PickerRequest,
    onOpenFile: (String) -> Unit,
    controller: AppController,
    onBack: () -> Unit,
) {
    val viewModel: SearchViewModel = hiltViewModel(key = screen.saveKey())
    DisposableEffect(navigator, screen, viewModel) {
        onDispose {
            if (!navigator.contains(screen)) viewModel.reset()
            controller.hardwareShortcutsEnabled = true
        }
    }
    LaunchedEffect(screen) {
        viewModel.configure(
            scopePath = screen.scopePath,
            mimeFilter = if (pickerRequest.isPicker) pickerRequest.mimeTypes else listOf("*/*"),
        )
    }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val truncated by viewModel.truncated.collectAsStateWithLifecycle()
    val scopePath by viewModel.scopePath.collectAsStateWithLifecycle()
    SearchScreen(
        query = query,
        results = results,
        searching = searching,
        error = error,
        truncated = truncated,
        scopePath = scopePath,
        onQueryChange = viewModel::setQuery,
        onSubmit = viewModel::runSearch,
        onOpenResult = { entry ->
            if (entry.isDirectory) {
                home.openFolder(entry.path)
                navigator.popToRoot()
            } else if (pickerRequest.isPicker) {
                if (pickerRequest.allowMultiple) {
                    home.enterSelection(entry.path)
                } else {
                    home.deliver(listOf(entry.path))
                }
            } else {
                home.recordOpen(listOf(entry.path))
                onOpenFile(entry.path)
            }
        },
        onBack = onBack,
        onFieldFocusChanged = { focused ->
            controller.hardwareShortcutsEnabled = !focused
        },
        singlePicker = pickerRequest.isPicker && !pickerRequest.allowMultiple,
        onActions = { entry ->
            if (pickerRequest.isPicker && !pickerRequest.allowMultiple) {
                navigator.push(Screen.Details(entry.path))
            } else {
                navigator.push(
                    Screen.Actions(
                        targetPath = entry.path,
                        isDirectory = entry.isDirectory,
                        isRoot = false,
                        selection = emptyList(),
                        picker = pickerRequest.isPicker,
                    ),
                )
            }
        },
    )
}
