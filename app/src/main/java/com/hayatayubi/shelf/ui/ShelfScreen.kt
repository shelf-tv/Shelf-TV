package com.hayatayubi.shelf.ui

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.hayatayubi.shelf.AppEntry
import com.hayatayubi.shelf.HomeButtonService
import com.hayatayubi.shelf.IdleColors
import com.hayatayubi.shelf.ShelfApp
import com.hayatayubi.shelf.ShelfViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val COLUMNS = 5
val SidePadding = 48.dp
private val Gap = 20.dp
private val RowTop = 16.dp
private val RowBottom = 38.dp

/** How much of the previous row stays visible above the focused one once the shelf scrolls away. */
private val PreviousRowPeek = 92.dp

private sealed interface Tile {
    val key: String
}

private data class AppTileItem(val app: AppEntry) : Tile {
    override val key get() = app.packageName
}

private data object SettingsTileItem : Tile {
    override val key = "shelf:settings"
}

private sealed interface Menu
private data class AppMenu(val app: AppEntry) : Menu
private data object SettingsMenu : Menu

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShelfScreen(vm: ShelfViewModel) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val apps = vm.apps
    val tiles = remember(apps) { apps.map(::AppTileItem) + SettingsTileItem }
    val rows = remember(tiles) { tiles.chunked(COLUMNS) }
    val listState = rememberLazyListState()
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }

    var focusedKey by remember { mutableStateOf<String?>(null) }
    var focusedRow by remember { mutableIntStateOf(0) }
    var movingKey by remember { mutableStateOf<String?>(null) }
    // A tile that changed rows and should take focus again once it's recomposed there.
    var followKey by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<Menu?>(null) }

    val updates = remember { (context.applicationContext as ShelfApp).updates }
    val update by updates.available.collectAsState()
    var showUpdate by remember { mutableStateOf(false) }
    // Pops up once per new version; "Later" leaves a dot on the Settings tile instead.
    LaunchedEffect(update, vm.loaded) {
        val release = update ?: return@LaunchedEffect
        if (vm.loaded && updates.shouldPrompt(release) && menu == null && movingKey == null) showUpdate = true
    }
    var didInitialFocus by remember { mutableStateOf(false) }

    fun focus(key: String?) {
        if (key != null) runCatching { requester(key).requestFocus() }
    }
    fun focusFirst() = focus(tiles.first().key)

    // The first row may have scrolled out of composition, so bring it back before focusing it.
    suspend fun returnToTop() {
        listState.scrollToItem(0)
        withFrameNanos { }
        focusFirst()
    }

    val view = LocalView.current
    val tilePositions = remember { HashMap<String, LayoutCoordinates>() }

    /** Opens [app], growing out of its tile. */
    fun open(app: AppEntry) {
        val tile = tilePositions[app.packageName]?.takeIf { it.isAttached }?.boundsInRoot()
        val options = tile?.let {
            ActivityOptions.makeScaleUpAnimation(view, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt())
        }
        if (!start(context, app.launchIntent, options?.toBundle())) {
            Toast.makeText(context, "Couldn't open ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    // Focus is only read inside lambdas and effects below, so moving it never recomposes the screen.
    fun app(key: String?) = apps.firstOrNull { it.packageName == key }
    // Lower rows leave the Top Shelf showing its last app while it fades away.
    var heroKey by remember { mutableStateOf<String?>(null) }
    val dim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { focusedRow == 0 }.collectLatest { top -> dim.animateTo(if (top) 0f else 1f, tween(500)) }
    }
    // Drawn here, off the main thread, rather than during the first focus animation.
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { TileShadow.image } }

    LaunchedEffect(tiles, vm.loaded) {
        if (!vm.loaded) return@LaunchedEffect
        withFrameNanos { }
        when {
            !didInitialFocus -> {
                focusFirst()
                didInitialFocus = true
            }
            movingKey != null || followKey != null -> {
                focus(movingKey ?: followKey)
                followKey = null
            }
            tiles.none { it.key == focusedKey } -> returnToTop()
        }
    }

    LaunchedEffect(vm.homePresses) {
        if (vm.homePresses == 0) return@LaunchedEffect
        movingKey = null
        menu = null
        returnToTop()
    }

    val scope = rememberCoroutineScope()
    BackHandler(enabled = movingKey == null) { scope.launch { returnToTop() } }

    ShelfTheme {
        Box(Modifier.fillMaxSize()) {
            HeroBackground(colors = { app(focusedKey)?.colors ?: IdleColors }, dim = { dim.value })

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val tileWidth = (maxWidth - SidePadding * 2 - Gap * (COLUMNS - 1)) / COLUMNS
                val tileHeight = tileWidth * 9f / 16f
                val shelfHeight = maxHeight * 0.6f
                val rowHeightPx = with(density) { (RowTop + tileHeight + RowBottom).roundToPx() }
                val peekPx = with(density) { PreviousRowPeek.roundToPx() }

                // tvOS-style paging: the top row sits under the Top Shelf; any lower row
                // scrolls the shelf away and parks itself just below the previous row.
                LaunchedEffect(rowHeightPx, peekPx) {
                    snapshotFlow { focusedRow }.collectLatest { row ->
                        if (row == 0) {
                            listState.animateScrollToItem(0)
                        } else {
                            listState.animateScrollToItem(index = row, scrollOffset = rowHeightPx - peekPx)
                        }
                    }
                }

                CompositionLocalProvider(LocalBringIntoViewSpec provides ManualScroll) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = maxHeight * 0.5f),
                    ) {
                        item(key = "shelf") {
                            ShelfHero(
                                app = { app(heroKey) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(shelfHeight)
                                    .graphicsLayer { alpha = 1f - dim.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
                            )
                        }
                        itemsIndexed(rows, key = { index, _ -> "row$index" }) { rowIndex, row ->
                            Row(
                                Modifier.padding(start = SidePadding, end = SidePadding, top = RowTop, bottom = RowBottom),
                                horizontalArrangement = Arrangement.spacedBy(Gap),
                            ) {
                                row.forEach { tile ->
                                    key(tile.key) {
                                        val position = Modifier.onPlaced { tilePositions[tile.key] = it }
                                        val onFocused = {
                                            focusedKey = tile.key
                                            focusedRow = rowIndex
                                            if (rowIndex == 0) heroKey = tile.key
                                        }
                                        when (tile) {
                                            is AppTileItem -> AppTile(
                                                app = tile.app,
                                                width = tileWidth,
                                                height = tileHeight,
                                                moving = movingKey == tile.key,
                                                showLabel = rowIndex > 0,
                                                modifier = position,
                                                focusRequester = requester(tile.key),
                                                onFocused = onFocused,
                                                onClick = { open(tile.app) },
                                                onLongClick = { menu = AppMenu(tile.app) },
                                                onMove = { by -> vm.move(tile.key, by) },
                                                onMoveDone = { movingKey = null },
                                            )
                                            SettingsTileItem -> SettingsTile(
                                                width = tileWidth,
                                                height = tileHeight,
                                                focusRequester = requester(tile.key),
                                                onFocused = onFocused,
                                                onClick = { start(context, Intent(Settings.ACTION_SETTINGS)) },
                                                onLongClick = { menu = SettingsMenu },
                                                badge = update != null,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Clock(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = SidePadding)
                    .graphicsLayer { alpha = 1f - dim.value; compositingStrategy = CompositingStrategy.ModulateAlpha },
            )

            AnimatedVisibility(
                visible = movingKey != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
            ) {
                MoveHint()
            }
        }

        when (val m = menu) {
            is AppMenu -> {
                val pkg = m.app.packageName
                val index = apps.indexOfFirst { it.packageName == pkg }
                OptionsDialog(
                    title = m.app.label,
                    options = buildList {
                        add("Open" to { open(m.app) })
                        add("Move" to { movingKey = pkg })
                        if (index >= COLUMNS) {
                            add("Move to Top Row" to {
                                followKey = pkg
                                vm.moveTo(pkg, 0)
                            })
                        }
                        add("Hide" to { vm.hide(pkg) })
                        add("App Info" to {
                            start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
                        })
                        add("Uninstall" to { start(context, Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null))) })
                    },
                    onDismiss = { menu = null },
                )
            }
            SettingsMenu -> OptionsDialog(
                title = "Shelf",
                options = buildList {
                    val release = update
                    if (release != null) {
                        add("Update to ${release.version}" to { showUpdate = true })
                    } else {
                        add("Check for Updates" to {
                            updates.checkInBackground(force = true) {
                                if (updates.available.value != null) {
                                    showUpdate = true
                                } else {
                                    Toast.makeText(context, "Shelf ${updates.currentVersion} is up to date", Toast.LENGTH_SHORT).show()
                                }
                            }
                        })
                    }
                    if (!HomeButtonService.isEnabled(context)) {
                        add("Set Up Home Button" to { start(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
                    }
                    add("Open Settings" to { start(context, Intent(Settings.ACTION_SETTINGS)) })
                    if (vm.hiddenCount > 0) add("Show ${vm.hiddenCount} Hidden App${if (vm.hiddenCount == 1) "" else "s"}" to vm::unhideAll)
                    add("Reset Layout" to vm::resetLayout)
                },
                onDismiss = { menu = null },
            )
            null -> Unit
        }

        val release = update
        if (showUpdate && release != null) {
            UpdateDialog(
                updates = updates,
                release = release,
                onLater = {
                    updates.snooze(release)
                    showUpdate = false
                },
            )
        }
    }
}

/** Focus changes never auto-scroll; [ShelfScreen] pages rows itself. */
@OptIn(ExperimentalFoundationApi::class)
private object ManualScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

private fun start(context: Context, intent: Intent, options: Bundle? = null): Boolean =
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options) }.isSuccess
