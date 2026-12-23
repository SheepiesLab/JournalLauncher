/*
 * Copyright 2026 SheepiesLab
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.sheepieslab.journallauncher.ui.drawer

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.data.prefs.LauncherPreferences
import com.sheepieslab.journallauncher.domain.model.CellsPerPage
import com.sheepieslab.journallauncher.domain.model.DrawerColumns
import com.sheepieslab.journallauncher.domain.model.DrawerItem
import com.sheepieslab.journallauncher.domain.model.DrawerRows
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.firstEmptyDrawerCell
import com.sheepieslab.journallauncher.domain.model.folderVisibleRows
import com.sheepieslab.journallauncher.domain.model.groupDrawerApps
import com.sheepieslab.journallauncher.domain.model.moveAppIntoDrawerFolder
import com.sheepieslab.journallauncher.domain.model.paginateFolderApps
import com.sheepieslab.journallauncher.domain.model.removeDrawerApp
import com.sheepieslab.journallauncher.domain.model.placeDrawerItem
import com.sheepieslab.journallauncher.domain.model.resolveDrawerCells
import com.sheepieslab.journallauncher.ui.components.AppIconImage
import com.sheepieslab.journallauncher.ui.theme.JournalLauncherTheme
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val DrawerHandleHeight = 20.dp
private val DrawerPageEdgeWidth = 28.dp
private const val FolderHoverMillis = 650L
private val DockTopPadding = DrawerHandleHeight
private val DockHeight = 104.dp + DockTopPadding
val APP_DRAWER_PEEK_HEIGHT = DrawerHandleHeight + DockHeight
val APP_DRAWER_TOP_CLEARANCE = 64.dp
private val AppIconSize = 60.dp

private data class AppDropTarget(
    val app: InstalledApp?,
    val dockSlot: Int? = null,
    val cell: Int? = null,
    val folderCell: Int? = null,
    val folderPage: Int? = null,
    val item: DrawerItem? = app?.let { DrawerItem.App(it.appKey) },
) {
    val page: Int? get() = cell?.div(CellsPerPage)
}

internal fun draggedItemCenter(fingerPosition: Offset, iconSizePx: Float): Offset =
    Offset(
        x = fingerPosition.x,
        y = fingerPosition.y - iconSizePx,
    )

private class DrawerDisplacement(
    val item: DrawerItem,
    val start: Offset,
    val fromCell: Int,
    val toCell: Int,
)

private class AppDragState {
    var coordinates: LayoutCoordinates? = null
    var dockCoordinates: LayoutCoordinates? = null
    var drawerCoordinates: LayoutCoordinates? = null
    var folderCoordinates: LayoutCoordinates? = null
    var folderBounds by mutableStateOf<Rect?>(null)
    var folderHiddenDuringDrag by mutableStateOf(false)
    var folderDragEnteredPanel = false
    val targets = mutableStateMapOf<AppDropTarget, Rect>()
    var source by mutableStateOf<AppDropTarget?>(null)
    var position by mutableStateOf(Offset.Zero)
    var menuTarget by mutableStateOf<AppDropTarget?>(null)
    var currentPage by mutableIntStateOf(0)
    var folderCurrentPage by mutableIntStateOf(0)
    var showGrid by mutableStateOf(false)
    var pagerBounds by mutableStateOf(Rect.Zero)
    var folderHoverCell by mutableStateOf<Int?>(null)
    var folderCreatedDuringDrag = false
    var displacement by mutableStateOf<DrawerDisplacement?>(null)
    var displacedPosition by mutableStateOf<Offset?>(null)

    fun cellCenter(cell: Int): Offset? =
        targets.entries.firstOrNull { (target, bounds) -> target.cell == cell && !bounds.isEmpty }
            ?.value?.center

    fun targetAt(position: Offset): AppDropTarget? {
        if (!folderHiddenDuringDrag && folderBounds?.contains(position) == true) {
            return targets.entries
                .filter { (target, bounds) ->
                    target.folderCell != null &&
                        (target.folderPage == null || target.folderPage == folderCurrentPage) &&
                        bounds.contains(position)
                }
                .maxByOrNull { (target, _) -> if (target.app == null) 0 else 1 }
                ?.key
        }
        return targets.entries.firstOrNull { (target, bounds) ->
            target.folderCell == null &&
                (target.page == null || target.page == currentPage) &&
                bounds.contains(position)
        }?.key
    }
}

@Composable
private fun Modifier.dropTarget(drag: AppDragState, target: AppDropTarget): Modifier {
    DisposableEffect(drag, target) {
        onDispose { drag.targets.remove(target) }
    }
    return this.onGloballyPositioned { drag.targets[target] = it.boundsInRoot() }
}

internal fun resolveDrawerTargetExpanded(
    currentOffsetPx: Float,
    expandedOffsetPx: Float,
    collapsedOffsetPx: Float,
    velocityPxPerSec: Float,
    flingVelocityThresholdPxPerSec: Float,
    wasExpanded: Boolean,
): Boolean {
    val span = collapsedOffsetPx - expandedOffsetPx
    if (span <= 0f) return wasExpanded
    return when {
        velocityPxPerSec <= -flingVelocityThresholdPxPerSec -> true
        velocityPxPerSec >= flingVelocityThresholdPxPerSec -> false
        else -> {
            val progress = ((collapsedOffsetPx - currentOffsetPx) / span).coerceIn(0f, 1f)
            if (!wasExpanded) progress > (1f / 3f) else progress >= (2f / 3f)
        }
    }
}

@Stable
class AppDrawerSheetState internal constructor(
    private val coroutineScope: CoroutineScope,
    private val flingVelocityThresholdPxPerSec: Float,
    private val initialExpanded: Boolean,
) {
    val offsetY: Animatable<Float, *> = Animatable(0f)

    var expandedOffsetPx: Float by mutableFloatStateOf(0f)
        private set
    var collapsedOffsetPx: Float by mutableFloatStateOf(0f)
        private set
    var isInitialized: Boolean by mutableStateOf(false)
        private set
    var isDragging: Boolean by mutableStateOf(false)
    var lowAnimation: Boolean by mutableStateOf(false)

    private var settleJob: Job? = null
    private var activeSettleTargetExpanded: Boolean? = null

    val isPulledAboveCollapsed: Boolean
        get() = isInitialized && offsetY.value < collapsedOffsetPx - 0.5f

    fun progressFor(currentOffsetPx: Float): Float {
        val span = (collapsedOffsetPx - expandedOffsetPx).coerceAtLeast(1f)
        return ((collapsedOffsetPx - currentOffsetPx) / span).coerceIn(0f, 1f)
    }

    internal suspend fun updateBounds(
        expandedPx: Float,
        collapsedPx: Float,
        isExpanded: Boolean,
    ) {
        expandedOffsetPx = expandedPx
        collapsedOffsetPx = collapsedPx
        if (!isInitialized) {
            offsetY.snapTo(if (isExpanded) expandedPx else collapsedPx)
            isInitialized = true
        } else if (!isDragging && settleJob?.isActive != true) {
            offsetY.snapTo(if (isExpanded) expandedPx else collapsedPx)
        }
    }

    fun cancelSettle() {
        settleJob?.cancel()
    }

    fun dragBy(deltaY: Float): Float {
        if (!isInitialized) return 0f
        val current = offsetY.value
        val target = (current + deltaY).coerceIn(expandedOffsetPx, collapsedOffsetPx)
        val consumed = target - current
        if (consumed != 0f) {
            settleJob?.cancel()
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                offsetY.snapTo(target)
            }
        }
        return consumed
    }

    fun settle(
        velocityY: Float,
        wasExpanded: Boolean,
        onExpandedChange: (Boolean) -> Unit,
    ) {
        if (!isInitialized) return
        val targetExpanded = resolveDrawerTargetExpanded(
            currentOffsetPx = offsetY.value,
            expandedOffsetPx = expandedOffsetPx,
            collapsedOffsetPx = collapsedOffsetPx,
            velocityPxPerSec = velocityY,
            flingVelocityThresholdPxPerSec = flingVelocityThresholdPxPerSec,
            wasExpanded = wasExpanded,
        )
        val targetOffset = if (targetExpanded) expandedOffsetPx else collapsedOffsetPx
        if (targetExpanded != wasExpanded) {
            onExpandedChange(targetExpanded)
        }
        settleJob?.cancel()
        activeSettleTargetExpanded = targetExpanded
        settleJob = coroutineScope.launch {
            try {
                if (lowAnimation) {
                    offsetY.snapTo(targetOffset)
                } else {
                    offsetY.animateTo(
                        targetValue = targetOffset,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        initialVelocity = velocityY,
                    )
                }
            } finally {
                if (activeSettleTargetExpanded == targetExpanded) {
                    activeSettleTargetExpanded = null
                }
            }
        }
    }

    internal suspend fun animateToExpanded(
        expanded: Boolean,
    ) {
        if (!isInitialized) return
        if (settleJob?.isActive == true && activeSettleTargetExpanded == expanded) {
            return
        }
        val target = if (expanded) expandedOffsetPx else collapsedOffsetPx
        if (!isDragging && abs(offsetY.value - target) > 0.5f) {
            settleJob?.cancel()
            activeSettleTargetExpanded = expanded
            val job = coroutineScope.launch {
                try {
                    if (lowAnimation) {
                        offsetY.snapTo(target)
                    } else {
                        offsetY.animateTo(
                            targetValue = target,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                } finally {
                    if (activeSettleTargetExpanded == expanded) {
                        activeSettleTargetExpanded = null
                    }
                }
            }
            settleJob = job
            job.join()
        }
    }

    internal fun initialOffsetFor(expandedPx: Float, collapsedPx: Float): Float =
        if (initialExpanded) expandedPx else collapsedPx
}

@Composable
fun rememberAppDrawerSheetState(
    initialExpanded: Boolean,
    lowAnimation: Boolean = false,
): AppDrawerSheetState {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val flingVelocityThresholdPx = with(density) { 180.dp.toPx() }
    val state = remember(coroutineScope, flingVelocityThresholdPx) {
        AppDrawerSheetState(
            coroutineScope = coroutineScope,
            flingVelocityThresholdPxPerSec = flingVelocityThresholdPx,
            initialExpanded = initialExpanded,
        )
    }
    state.lowAnimation = lowAnimation
    return state
}

@Composable
fun rememberHomePullUpDrawerNestedScroll(
    drawerState: AppDrawerSheetState,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
): NestedScrollConnection {
    val latestIsExpanded by rememberUpdatedState(isExpanded)
    val latestOnExpandedChange by rememberUpdatedState(onExpandedChange)

    return remember(drawerState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                return if (
                    source == NestedScrollSource.UserInput &&
                    drawerState.isPulledAboveCollapsed &&
                    available.y != 0f
                ) {
                    drawerState.isDragging = true
                    Offset(0f, drawerState.dragBy(available.y))
                } else {
                    Offset.Zero
                }
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                return if (
                    source == NestedScrollSource.UserInput &&
                    available.y < 0f &&
                    drawerState.isInitialized &&
                    drawerState.offsetY.value > drawerState.expandedOffsetPx
                ) {
                    drawerState.isDragging = true
                    Offset(0f, drawerState.dragBy(available.y))
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                return if (drawerState.isDragging && drawerState.isPulledAboveCollapsed) {
                    drawerState.isDragging = false
                    drawerState.settle(
                        velocityY = available.y,
                        wasExpanded = latestIsExpanded,
                        onExpandedChange = latestOnExpandedChange,
                    )
                    Velocity(0f, available.y)
                } else {
                    if (drawerState.isDragging) {
                        drawerState.isDragging = false
                    }
                    Velocity.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (drawerState.isDragging) {
                    drawerState.isDragging = false
                    drawerState.settle(
                        velocityY = available.y,
                        wasExpanded = latestIsExpanded,
                        onExpandedChange = latestOnExpandedChange,
                    )
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }
}

@Composable
fun PersistentAppDrawerSheet(
    dockSlots: List<InstalledApp?>,
    installedApps: List<InstalledApp>,
    isExpanded: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onExpandedChange: (Boolean) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onNewTaskForApp: (InstalledApp) -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    onOpenAppInfo: (InstalledApp) -> Unit,
    onReplaceDockSlot: (Int) -> Unit,
    onConfigureDockApps: () -> Unit,
    modifier: Modifier = Modifier,
    drawerAppOrder: List<String> = emptyList(),
    onDropAppOnDock: (Int, InstalledApp) -> Unit = { _, _ -> },
    drawerLayouts: Map<Int, Map<Int, DrawerItem>> = emptyMap(),
    onSaveDrawerLayout: (Int, Map<Int, DrawerItem>, String?) -> Unit = { _, _, _ -> },
    drawerState: AppDrawerSheetState = rememberAppDrawerSheetState(initialExpanded = isExpanded),
) {
    val density = LocalDensity.current
    val hasWorkProfile = remember(installedApps) { installedApps.any(InstalledApp::isWorkProfile) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val pinnedAppKeys = remember(dockSlots) {
        dockSlots.asSequence().mapNotNull { it?.appKey }.toSet()
    }

    val orderedApps = remember(installedApps, drawerAppOrder) {
        val byKey = installedApps.associateBy(InstalledApp::appKey)
        val savedKeys = drawerAppOrder.toSet()
        drawerAppOrder.mapNotNull(byKey::get) + installedApps.filter { it.appKey !in savedKeys }
    }
    val profileApps = remember(orderedApps, selectedTab, hasWorkProfile) {
        orderedApps.filter { !hasWorkProfile || it.isWorkProfile == (selectedTab == 1) }
    }
    val appsByKey = remember(profileApps) { profileApps.associateBy(InstalledApp::appKey) }
    val savedCells = drawerLayouts[selectedTab].orEmpty()
    var cells by remember(profileApps, pinnedAppKeys, savedCells, selectedTab) {
        mutableStateOf(resolveDrawerCells(
            savedCells,
            profileApps.map(InstalledApp::appKey).filterNot(pinnedAppKeys::contains),
        ))
    }
    fun saveCells(updated: Map<Int, DrawerItem>, undockedApp: String? = null) {
        cells = updated
        onSaveDrawerLayout(selectedTab, updated, undockedApp)
    }

    var renameFolder by remember(selectedTab) { mutableStateOf(false) }
    var openFolder by remember(selectedTab) { mutableStateOf<Int?>(null) }
    val latestIsExpanded by rememberUpdatedState(isExpanded)
    val latestOnExpandedChange by rememberUpdatedState(onExpandedChange)

    val drag = remember { AppDragState() }
    val onDockDragStart by rememberUpdatedState<(InstalledApp) -> Unit>({ app ->
        if (hasWorkProfile) selectedTab = if (app.isWorkProfile) 1 else 0
    })
    LaunchedEffect(isExpanded, selectedTab) {
        drag.showGrid = false
        drag.menuTarget = null
        drag.displacement = null
        drag.displacedPosition = null
        if (!isExpanded) {
            renameFolder = false
            openFolder = null
        }
    }
    val onDrop by rememberUpdatedState<(AppDropTarget, AppDropTarget) -> Unit>({ source, target ->
        val item = source.item
        if (item != null && source != target) {
            val app = source.app
            val drawerCells = if (source.folderCell != null && app != null) {
                cells.removeDrawerApp(app.appKey, deleteEmptyFolder = true)
            } else {
                cells
            }
            val undockedApp = app?.appKey?.takeIf { source.dockSlot != null }
            val destinationFolder = target.folderCell ?: target.cell?.takeIf {
                it == openFolder && !drag.folderHiddenDuringDrag
            }
            if (target.dockSlot != null && app != null) {
                onDropAppOnDock(target.dockSlot, app)
                if (source.folderCell != null) saveCells(drawerCells)
            } else if (destinationFolder != null && app != null && app.appKey in appsByKey) {
                saveCells(
                    moveAppIntoDrawerFolder(
                        if (destinationFolder == source.folderCell) cells else drawerCells,
                        destinationFolder,
                        app.appKey,
                        target.app?.appKey,
                    ),
                    undockedApp,
                )
            } else if (target.cell != null && (source.dockSlot == null || app?.appKey in appsByKey)) {
                val placement = placeDrawerItem(drawerCells, source.cell, target.cell, item)
                val displacedCell = placement.displacedCell
                val occupant = cells[target.cell]
                val start = drag.cellCenter(target.cell)
                if (source.folderCell != null) openFolder = null
                if (displacedCell != null && occupant != null && start != null) {
                    drag.displacedPosition = start
                    drag.displacement = DrawerDisplacement(occupant, start, target.cell, displacedCell)
                }
                saveCells(placement.cells, undockedApp)
            }
        }
    })
    val onHoverOccupiedCell by rememberUpdatedState<(AppDropTarget, Int) -> Unit>({ source, destination ->
        val app = source.item as? DrawerItem.App
        if (app != null && app.key in appsByKey) {
            when (cells[destination]) {
                is DrawerItem.Folder -> if (openFolder != destination || drag.folderHiddenDuringDrag) {
                    // The source surface stays mounted, so the same pointer can continue into the folder.
                    openFolder = destination
                    drag.folderDragEnteredPanel = false
                    drag.folderHiddenDuringDrag = false
                    renameFolder = false
                }
                is DrawerItem.App -> {
                    val drawerCells = if (source.folderCell != null) {
                        cells.removeDrawerApp(app.key, deleteEmptyFolder = true)
                    } else {
                        cells
                    }
                    val updated = groupDrawerApps(drawerCells, source.cell, destination, app)
                    if (updated != null) {
                        saveCells(updated, app.key.takeIf { source.dockSlot != null })
                        drag.folderCreatedDuringDrag = true
                        drag.source = null
                        openFolder = destination
                        renameFolder = true
                    }
                }
                null -> Unit
            }
        }
    })

    val pageEdgeWidth = with(density) { DrawerPageEdgeWidth.toPx() }
    LaunchedEffect(drag, isExpanded, pageEdgeWidth) {
        if (!isExpanded) return@LaunchedEffect
        snapshotFlow {
            val source = drag.source
            val position = drag.position
            val bounds = drag.pagerBounds
            if (source?.item !is DrawerItem.App ||
                position.x !in bounds.left + pageEdgeWidth..bounds.right - pageEdgeWidth
            ) {
                null
            } else {
                val target = drag.targetAt(position)
                val cell = target?.cell
                if (cell != null && target.item != null && target.item != source.item) {
                    source to cell
                } else {
                    null
                }
            }
        }.collectLatest { candidate ->
            drag.folderHoverCell = candidate?.second
            try {
                if (candidate != null) {
                    delay(FolderHoverMillis)
                    if (drag.source == candidate.first &&
                        drag.targetAt(drag.position)?.cell == candidate.second
                    ) {
                        onHoverOccupiedCell(candidate.first, candidate.second)
                    }
                }
            } finally {
                drag.folderHoverCell = null
            }
        }
    }

    fun appDragGestures(isDock: Boolean = false, isFolder: Boolean = false) = Modifier
        .onGloballyPositioned {
            when {
                isFolder -> drag.folderCoordinates = it
                isDock -> drag.dockCoordinates = it
                else -> drag.drawerCoordinates = it
            }
        }
        .pointerInput(drag, isDock, isFolder) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val coordinates = when {
                    isFolder -> drag.folderCoordinates
                    isDock -> drag.dockCoordinates
                    else -> drag.drawerCoordinates
                }
                val start = coordinates?.localToRoot(down.position) ?: return@awaitEachGesture
                if (drag.displacement != null) return@awaitEachGesture
                val source = drag.targetAt(start) ?: return@awaitEachGesture
                if (source.item == null) return@awaitEachGesture
                val hold = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                if (hold.id != down.id) return@awaitEachGesture
                drag.folderDragEnteredPanel = isFolder
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                        val fingerPosition = coordinates.localToRoot(change.position)
                        val itemPosition = draggedItemCenter(fingerPosition, AppIconSize.toPx())
                        change.consume()
                        if (drag.folderCreatedDuringDrag) break
                        if (!change.pressed) {
                            if (drag.source == null) {
                                drag.menuTarget = source
                            } else {
                                drag.targetAt(itemPosition)?.let { onDrop(source, it) }
                            }
                            break
                        }
                        if (drag.source != null || (fingerPosition - start).getDistance() > viewConfiguration.touchSlop) {
                            if (isDock && drag.source == null) source.app?.let(onDockDragStart)
                            drag.position = itemPosition
                            drag.source = source
                            if (isFolder && !drag.folderHiddenDuringDrag) {
                                if (drag.folderBounds?.contains(itemPosition) == true) {
                                    drag.folderDragEnteredPanel = true
                                } else if (drag.folderDragEnteredPanel) {
                                    drag.folderHiddenDuringDrag = true
                                    drag.menuTarget = null
                                }
                            }
                            if (isDock && !latestIsExpanded && change.position.y < 0f) {
                                latestOnExpandedChange(true)
                            }
                        }
                    }
                } finally {
                    if (drag.folderHiddenDuringDrag) {
                        openFolder = null
                        drag.folderHiddenDuringDrag = false
                    }
                    drag.source = null
                    drag.folderCreatedDuringDrag = false
                    drag.folderDragEnteredPanel = false
                }
            }
        }

    val folderCell = openFolder
    val folder = folderCell?.let { cells[it] as? DrawerItem.Folder }
    val dismissFolder = {
        if (renameFolder) {
            renameFolder = false
        } else {
            openFolder = null
        }
    }
    BackHandler(enabled = folder != null && !drag.folderHiddenDuringDrag, onBack = dismissFolder)
    BackHandler(enabled = drag.showGrid && folder == null && drag.source == null) { drag.showGrid = false }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize().onGloballyPositioned { drag.coordinates = it },
    ) {
        val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val dockBottomInset = with(density) { navBarBottomPx.toDp() }
        val dockTotalHeight = DockHeight + dockBottomInset
        val drawerBottomPx = constraints.maxHeight - with(density) { dockTotalHeight.toPx() }
        val collapsedOffsetPx = (drawerBottomPx - with(density) { DrawerHandleHeight.toPx() })
            .coerceAtLeast(0f)
        val expandedOffsetPx = (statusBarTopPx + with(density) { APP_DRAWER_TOP_CLEARANCE.toPx() })
            .coerceAtMost(collapsedOffsetPx)
        val sheetHeightDp = with(density) {
            (drawerBottomPx - expandedOffsetPx).coerceAtLeast(0f).toDp()
        }

        LaunchedEffect(expandedOffsetPx, collapsedOffsetPx) {
            drawerState.updateBounds(
                expandedPx = expandedOffsetPx,
                collapsedPx = collapsedOffsetPx,
                isExpanded = latestIsExpanded,
            )
        }

        LaunchedEffect(isExpanded, drawerState.isInitialized) {
            if (drawerState.isInitialized) {
                drawerState.animateToExpanded(
                    expanded = isExpanded,
                )
            }
        }

        val currentOffsetY = if (drawerState.isInitialized) {
            drawerState.offsetY.value
        } else {
            drawerState.initialOffsetFor(expandedOffsetPx, collapsedOffsetPx)
        }
        val progress = if (drawerState.isInitialized) {
            drawerState.progressFor(currentOffsetY)
        } else if (isExpanded) {
            1f
        } else {
            0f
        }

        if (progress > 0.002f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f * progress))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            latestOnExpandedChange(false)
                        }
                    },
            )
        }

        val isEInk = LocalEInkMode.current
        val sheetColor = if (isEInk) {
            MaterialTheme.colorScheme.surface
        } else {
            lerp(
                WallpaperSurfaceDefaults.dockContainerColor(),
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.98f),
                progress,
            )
        }

        val drawerGestures = Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta -> drawerState.dragBy(delta) },
            onDragStarted = {
                drawerState.cancelSettle()
                drawerState.isDragging = true
            },
            onDragStopped = { velocity ->
                drawerState.isDragging = false
                drawerState.settle(
                    velocityY = velocity,
                    wasExpanded = latestIsExpanded,
                    onExpandedChange = latestOnExpandedChange,
                )
            },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = dockTotalHeight)
                .clipToBounds(),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sheetHeightDp)
                    .offset { IntOffset(0, currentOffsetY.roundToInt()) }
                    .then(appDragGestures(isDock = false))
                    .then(drawerGestures),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                border = WallpaperSurfaceDefaults.cardBorder(),
                color = sheetColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = if (isEInk) 0.dp else 6.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DrawerHandleHeight)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    latestOnExpandedChange(!latestIsExpanded)
                                }
                            }
                            .semantics {
                                contentDescription = if (latestIsExpanded) {
                                    "Collapse app drawer"
                                } else {
                                    "Expand app drawer"
                                }
                                onClick {
                                    latestOnExpandedChange(!latestIsExpanded)
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isEInk) {
                                        MaterialTheme.colorScheme.outline
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    }
                                ),
                        )
                    }

                    if (progress > 0.002f || isExpanded) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = if (isEInk) {
                                        if (progress > 0.002f || isExpanded) 1f else 0f
                                    } else {
                                        (progress / 0.25f).coerceIn(0f, 1f)
                                    }
                                }
                                .padding(horizontal = 16.dp),
                        ) {

                            if (hasWorkProfile) {
                                Spacer(modifier = Modifier.height(8.dp))
                                PrimaryTabRow(
                                    selectedTabIndex = selectedTab,
                                    containerColor = Color.Transparent,
                                ) {
                                    Tab(
                                        selected = selectedTab == 0,
                                        onClick = { selectedTab = 0 },
                                        text = { Text("Personal") },
                                    )
                                    Tab(
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 },
                                        text = { Text("Work") },
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            DrawerAppPages(
                                cells = cells,
                                appsByKey = appsByKey,
                                profile = selectedTab,
                                pinnedAppKeys = pinnedAppKeys,
                                drag = drag,
                                loadAppIcon = loadAppIcon,
                                cachedIconProvider = cachedIconProvider,
                                onLaunchApp = onLaunchApp,
                                onNewTaskForApp = onNewTaskForApp,
                                onTogglePinApp = onTogglePinApp,
                                onOpenAppInfo = onOpenAppInfo,
                                onCreateFolder = { cell ->
                                    val app = cells[cell] as? DrawerItem.App ?: return@DrawerAppPages
                                    saveCells(cells + (cell to DrawerItem.Folder("Folder", listOf(app.key))))
                                    openFolder = cell
                                    renameFolder = true
                                },
                                onOpenFolder = { openFolder = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        val outlineColor = MaterialTheme.colorScheme.outline
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(dockTotalHeight)
                .drawBehind {
                    if (isEInk) {
                        val stroke = 2.dp.toPx()
                        drawLine(outlineColor, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), stroke)
                    }
                }
                .then(appDragGestures(isDock = true))
                .then(drawerGestures),
            color = WallpaperSurfaceDefaults.dockContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        top = DockTopPadding,
                        end = 16.dp,
                        bottom = dockBottomInset,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(LauncherPreferences.MAX_PINNED_APPS) { slot ->
                    val app = dockSlots.getOrNull(slot)
                    val target = AppDropTarget(app, dockSlot = slot)
                    key(target) {
                        val slotModifier = Modifier.weight(1f).dropTarget(drag, target)
                        if (app == null) {
                            DockSlotEmptyItem(slot, slotModifier)
                        } else {
                            DockSlotFilledItem(
                                app = app,
                                loadAppIcon = loadAppIcon,
                                cachedIconProvider = cachedIconProvider,
                                onLaunch = { onLaunchApp(app) },
                                onReplaceSlot = { onReplaceDockSlot(slot) },
                                onConfigureDock = onConfigureDockApps,
                                onNewTask = { onNewTaskForApp(app) },
                                onAppInfo = { onOpenAppInfo(app) },
                                drag = drag,
                                target = target,
                                modifier = slotModifier,
                            )
                        }
                    }
                }
            }
        }

        if (folderCell != null && folder != null) {
            if (!drag.folderHiddenDuringDrag) {
                Box(
                    Modifier.matchParentSize()
                        .background(Color.Black.copy(alpha = 0.34f))
                        .pointerInput(renameFolder) { detectTapGestures { dismissFolder() } },
                )
            }
            // Keep the source pointer handler mounted until the user releases the app.
            Box(
                Modifier.fillMaxSize().imePadding().padding(20.dp)
                    .graphicsLayer { alpha = if (drag.folderHiddenDuringDrag) 0f else 1f },
                contentAlignment = Alignment.Center,
            ) {
                DrawerFolderPanel(
                    cell = folderCell,
                    folder = folder,
                    apps = folder.appKeys.mapNotNull(appsByKey::get),
                    renaming = renameFolder,
                    drag = drag,
                    modifier = if (!renameFolder) appDragGestures(isFolder = true) else Modifier,
                    loadAppIcon = loadAppIcon,
                    cachedIconProvider = cachedIconProvider,
                    onBeginRename = { renameFolder = true },
                    onSaveName = { name ->
                        saveCells(cells + (folderCell to folder.copy(name = name)))
                        renameFolder = false
                    },
                    onLaunchApp = { app ->
                        openFolder = null
                        onLaunchApp(app)
                    },
                    onRemoveApp = { key ->
                        val updated = cells.removeDrawerApp(key, deleteEmptyFolder = true)
                        saveCells(updated + (updated.firstEmptyDrawerCell() to DrawerItem.App(key)))
                        if (updated[folderCell] !is DrawerItem.Folder) {
                            openFolder = null
                        }
                    },
                    onDeleteEmptyFolder = {
                        saveCells(cells - folderCell)
                        openFolder = null
                    },
                    onDismiss = dismissFolder,
                )
            }
        }

        drag.source?.item?.let { item ->
            DrawerItemGhost(
                item = item,
                drag = drag,
                position = { drag.position },
                loadAppIcon = loadAppIcon,
                cachedIconProvider = cachedIconProvider,
            )
        }
        val displacement = drag.displacement
        if (displacement != null && drag.displacedPosition != null) {
            DrawerItemGhost(
                displacement.item, drag, { drag.displacedPosition ?: displacement.start },
                loadAppIcon, cachedIconProvider,
            )
        }
    }
}

@Composable
private fun DrawerItemGhost(
    item: DrawerItem,
    drag: AppDragState,
    position: () -> Offset,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
) {
    val modifier = Modifier.absoluteOffset {
        val origin = drag.coordinates?.localToRoot(Offset.Zero) ?: Offset.Zero
        val local = position() - origin
        val halfIcon = AppIconSize.toPx() / 2f
        IntOffset(
            (local.x - halfIcon).roundToInt(),
            (local.y - halfIcon).roundToInt(),
        )
    }
    when (item) {
        is DrawerItem.App -> AppIconImage(
            appKey = item.key,
            contentDescription = null,
            loadIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            size = AppIconSize,
            modifier = modifier,
        )
        is DrawerItem.Folder -> DrawerFolderPreview(
            item, AppIconSize, loadAppIcon, cachedIconProvider, modifier,
        )
    }
}

@Composable
private fun DrawerAppPages(
    cells: Map<Int, DrawerItem>,
    appsByKey: Map<String, InstalledApp>,
    profile: Int,
    pinnedAppKeys: Set<String>,
    drag: AppDragState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onLaunchApp: (InstalledApp) -> Unit,
    onNewTaskForApp: (InstalledApp) -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    onOpenAppInfo: (InstalledApp) -> Unit,
    onCreateFolder: (Int) -> Unit,
    onOpenFolder: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val indicatorHeight = 32.dp
        val gridHeight = (maxHeight - indicatorHeight).coerceAtLeast(0.dp)
        val rowHeight = gridHeight / DrawerRows
        val iconSize = (rowHeight - 34.dp).coerceIn(0.dp, AppIconSize)
        val pageCount = (cells.keys.maxOrNull() ?: 0) / CellsPerPage + 1
        val gridVisible = drag.showGrid || drag.source != null

        val isEInk = LocalEInkMode.current
        val totalPages = pageCount + if (drag.source != null) 1 else 0
        val density = LocalDensity.current

        key(profile) {
            // The extra page exists only during a drag unless an item is dropped there.
            val pagerState = rememberPagerState { totalPages }
            var eInkPage by remember { mutableIntStateOf(0) }
            val activePage = if (isEInk) {
                eInkPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            } else {
                pagerState.currentPage
            }
            val pagerBounds = drag.pagerBounds
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val edgeWidth = with(density) { DrawerPageEdgeWidth.toPx() }
            val swipeThresholdPx = with(density) { 48.dp.toPx() }
            val position = drag.position
            val edgeDirection = when {
                drag.source == null || position.y !in pagerBounds.top..pagerBounds.bottom -> 0
                position.x <= pagerBounds.left + edgeWidth -> if (isRtl) 1 else -1
                position.x >= pagerBounds.right - edgeWidth -> if (isRtl) -1 else 1
                else -> 0
            }

            LaunchedEffect(pagerState, isEInk, activePage) {
                if (isEInk) {
                    drag.currentPage = activePage
                    if (pagerState.currentPage != activePage) {
                        pagerState.scrollToPage(activePage)
                    }
                } else {
                    snapshotFlow { pagerState.currentPage }.collect {
                        eInkPage = it
                        drag.currentPage = it
                    }
                }
            }
            LaunchedEffect(edgeDirection, pageCount, isEInk) {
                if (edgeDirection == 0) return@LaunchedEffect
                while (true) {
                    val current = if (isEInk) eInkPage else pagerState.currentPage
                    val nextPage = current + edgeDirection
                    if (nextPage !in 0..pageCount) break
                    delay(450)
                    if (isEInk) {
                        eInkPage = nextPage
                    } else {
                        pagerState.animateScrollToPage(nextPage)
                    }
                }
            }

            LaunchedEffect(drag.displacement, isEInk) {
                val move = drag.displacement ?: return@LaunchedEffect
                if (isEInk) {
                    val targetPage = move.toCell / CellsPerPage
                    eInkPage = targetPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                    drag.displacement = null
                    drag.displacedPosition = null
                    return@LaunchedEffect
                }
                val animPosition = Animatable(move.start, Offset.VectorConverter)
                try {
                    val targetPage = move.toCell / CellsPerPage
                    if (targetPage != move.fromCell / CellsPerPage) {
                        val forwardEdge = if (isRtl) pagerBounds.left else pagerBounds.right
                        val entryEdge = if (isRtl) pagerBounds.right else pagerBounds.left
                        animPosition.animateTo(Offset(forwardEdge, move.start.y), tween(180)) {
                            drag.displacedPosition = value
                        }
                        drag.displacedPosition = null
                        pagerState.animateScrollToPage(targetPage, animationSpec = tween(240))
                        withFrameNanos { }
                        val destination = drag.cellCenter(move.toCell) ?: return@LaunchedEffect
                        animPosition.snapTo(Offset(entryEdge, destination.y))
                        drag.displacedPosition = animPosition.value
                    } else {
                        withFrameNanos { }
                    }
                    val destination = drag.cellCenter(move.toCell) ?: return@LaunchedEffect
                    animPosition.animateTo(destination, tween(220)) { drag.displacedPosition = value }
                } finally {
                    if (drag.displacement === move) {
                        drag.displacement = null
                        drag.displacedPosition = null
                    }
                }
            }

            val pageContent: @Composable (Int) -> Unit = { page ->
                val columnSpacing = 8.dp
                val dividerColor = MaterialTheme.colorScheme.outlineVariant
                Column(
                    Modifier
                        .pointerInput(drag) {
                            detectTapGestures(
                                onTap = {
                                    if (drag.showGrid && drag.source == null) drag.showGrid = false
                                }
                            )
                        }
                        .drawBehind {
                        if (gridVisible) {
                            val gap = columnSpacing.toPx()
                            val cellWidth = (size.width - gap * (DrawerColumns - 1)) / DrawerColumns
                            val cellHeight = size.height / DrawerRows
                            val stroke = 1.dp.toPx()
                            for (column in 1 until DrawerColumns) {
                                val x = column * (cellWidth + gap) - gap / 2
                                drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), stroke)
                            }
                            for (row in 1 until DrawerRows) {
                                val y = row * cellHeight
                                drawLine(dividerColor, Offset(0f, y), Offset(size.width, y), stroke)
                            }
                        }
                    },
                ) {
                    repeat(DrawerRows) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(columnSpacing),
                        ) {
                            repeat(DrawerColumns) { column ->
                                val cell = page * CellsPerPage + row * DrawerColumns + column
                                val item = cells[cell]
                                val app = (item as? DrawerItem.App)?.let { appsByKey[it.key] }
                                val target = AppDropTarget(app, cell = cell, item = item)
                                val hoverColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(rowHeight)
                                        .dropTarget(drag, target)
                                        .drawBehind {
                                            if (drag.folderHoverCell == cell) drawRect(hoverColor)
                                        }
                                        .graphicsLayer {
                                            alpha = if (drag.displacement?.toCell == cell) 0f else 1f
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when (item) {
                                        is DrawerItem.App -> if (app != null) {
                                            AppDrawerGridItem(
                                                app = app,
                                                isPinned = app.appKey in pinnedAppKeys,
                                                iconSize = iconSize,
                                                loadAppIcon = loadAppIcon,
                                                cachedIconProvider = cachedIconProvider,
                                                onLaunch = { onLaunchApp(app) },
                                                onNewTask = { onNewTaskForApp(app) },
                                                onTogglePin = { onTogglePinApp(app) },
                                                onAppInfo = { onOpenAppInfo(app) },
                                                onCreateFolder = { onCreateFolder(cell) },
                                                drag = drag,
                                                target = target,
                                            )
                                        }
                                        is DrawerItem.Folder -> DrawerFolderCell(
                                            folder = item,
                                            iconSize = iconSize,
                                            loadAppIcon = loadAppIcon,
                                            cachedIconProvider = cachedIconProvider,
                                            onOpen = { onOpenFolder(cell) },
                                            drag = drag,
                                            target = target,
                                        )
                                        null -> Box(
                                            Modifier
                                                .fillMaxSize()
                                                .pointerInput(drag) {
                                                    detectTapGestures(
                                                        onTap = {
                                                            if (drag.showGrid && drag.source == null) {
                                                                drag.showGrid = false
                                                            }
                                                        },
                                                        onLongPress = {
                                                            if (!drag.showGrid) drag.showGrid = true
                                                        },
                                                    )
                                                }
                                                .semantics {
                                                    if (drag.showGrid) {
                                                        contentDescription = "Dismiss grid"
                                                        onClick {
                                                            drag.showGrid = false
                                                            true
                                                        }
                                                    } else {
                                                        contentDescription = "Empty drawer cell"
                                                        onLongClick {
                                                            drag.showGrid = true
                                                            true
                                                        }
                                                    }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(Modifier.fillMaxSize()) {
                if (isEInk) {
                    val latestTotalPages by rememberUpdatedState(totalPages)
                    val latestSwipeEnabled by rememberUpdatedState(drag.source == null && drag.displacement == null)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { drag.pagerBounds = it.boundsInRoot() }
                            .pointerInput(isRtl, swipeThresholdPx) {
                                var dragTotalX = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragTotalX = 0f },
                                    onDragCancel = { dragTotalX = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (latestSwipeEnabled) {
                                            dragTotalX += dragAmount
                                            change.consume()
                                        }
                                    },
                                    onDragEnd = {
                                        if (latestSwipeEnabled && abs(dragTotalX) >= swipeThresholdPx) {
                                            val delta = when {
                                                dragTotalX < 0f -> if (isRtl) -1 else 1
                                                else -> if (isRtl) 1 else -1
                                            }
                                            eInkPage = (eInkPage + delta).coerceIn(
                                                0,
                                                (latestTotalPages - 1).coerceAtLeast(0),
                                            )
                                        }
                                        dragTotalX = 0f
                                    },
                                )
                            },
                    ) {
                        pageContent(activePage)
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { drag.pagerBounds = it.boundsInRoot() },
                        verticalAlignment = Alignment.Top,
                        userScrollEnabled = drag.source == null && drag.displacement == null,
                    ) { page ->
                        pageContent(page)
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(indicatorHeight)
                        .pointerInput(drag) {
                            detectTapGestures(
                                onTap = {
                                    if (drag.showGrid && drag.source == null) drag.showGrid = false
                                }
                            )
                        },
                ) {
                    if (totalPages > 1) {
                        Row(
                            modifier = Modifier.align(Alignment.Center).semantics {
                                contentDescription = "Page ${activePage + 1} of $totalPages"
                            },
                            horizontalArrangement = Arrangement.spacedBy(if (isEInk) 10.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(totalPages) { page ->
                                val isCurrent = page == activePage
                                Box(
                                    Modifier
                                        .size(if (isEInk) 10.dp else 7.dp)
                                        .then(
                                            if (isEInk) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .clickable { eInkPage = page }
                                                    .background(
                                                        color = if (isCurrent) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.surface
                                                        },
                                                        shape = CircleShape,
                                                    )
                                                    .border(
                                                        width = 1.5.dp,
                                                        color = MaterialTheme.colorScheme.outline,
                                                        shape = CircleShape,
                                                    )
                                            } else {
                                                Modifier.background(
                                                    color = if (isCurrent) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                    },
                                                    shape = CircleShape,
                                                )
                                            }
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFolderCell(
    folder: DrawerItem.Folder,
    iconSize: Dp,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onOpen: () -> Unit,
    drag: AppDragState,
    target: AppDropTarget,
) {
    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClickLabel = "Open folder", onClick = onOpen)
                .semantics {
                    onLongClick {
                        drag.menuTarget = target
                        true
                    }
                }
                .graphicsLayer { alpha = if (drag.source == target) 0.35f else 1f }
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DrawerFolderPreview(folder, iconSize, loadAppIcon, cachedIconProvider)
            Text(
                folder.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(
            expanded = drag.menuTarget == target,
            onDismissRequest = { drag.menuTarget = null },
        ) {
            DropdownMenuItem(
                text = { Text("Open folder") },
                onClick = {
                    drag.menuTarget = null
                    onOpen()
                },
            )
        }
    }
}

@Composable
private fun DrawerFolderPreview(
    folder: DrawerItem.Folder,
    size: Dp,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val isEInk = LocalEInkMode.current
    val shape = RoundedCornerShape(size / 4)
    Box(
        modifier = modifier
            .size(size)
            .background(
                if (isEInk) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer,
                shape,
            )
            .then(
                if (isEInk) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.outline, shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (folder.appKeys.isEmpty()) {
            Icon(
                Icons.Rounded.Folder,
                contentDescription = null,
                modifier = Modifier.size(size / 2),
                tint = if (isEInk) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(size / 16)) {
                repeat(2) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(size / 16)) {
                        repeat(2) { column ->
                            val appKey = folder.appKeys.getOrNull(row * 2 + column)
                            if (appKey == null) {
                                Spacer(Modifier.size(size / 3))
                            } else {
                                AppIconImage(
                                    appKey = appKey,
                                    contentDescription = null,
                                    loadIcon = loadAppIcon,
                                    cachedIconProvider = cachedIconProvider,
                                    size = size / 3,
                                    showEInkBorder = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFolderPanel(
    cell: Int,
    folder: DrawerItem.Folder,
    apps: List<InstalledApp>,
    renaming: Boolean,
    drag: AppDragState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onBeginRename: () -> Unit,
    onSaveName: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onRemoveApp: (String) -> Unit,
    onDeleteEmptyFolder: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(drag, cell) {
        drag.folderCurrentPage = 0
        onDispose {
            drag.folderBounds = null
            drag.folderCurrentPage = 0
        }
    }
    Surface(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .onGloballyPositioned { drag.folderBounds = it.boundsInRoot() }
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(28.dp),
        border = WallpaperSurfaceDefaults.cardBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (renaming) {
                    InlineFolderName(folder.name, onSaveName, onDismiss, Modifier.weight(1f))
                } else {
                    Text(
                        text = folder.name,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onBeginRename) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename folder")
                    }
                }
            }

            val appendTarget = AppDropTarget(null, folderCell = cell)
            val pages = remember(apps) { paginateFolderApps(apps) }
            val pageCount = pages.size
            val visibleRows = folderVisibleRows(apps.size, pageCount)
            val isEInk = LocalEInkMode.current
            val folderRowHeight = 92.dp
            val density = LocalDensity.current
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val edgeWidth = with(density) { DrawerPageEdgeWidth.toPx() }
            val swipeThresholdPx = with(density) { 48.dp.toPx() }
            val dividerColor = MaterialTheme.colorScheme.outlineVariant
            val hoverColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            val scope = rememberCoroutineScope()

            key(cell) {
                val pagerState = rememberPagerState { pageCount }
                var eInkPage by remember { mutableIntStateOf(0) }
                var folderPagerBounds by remember { mutableStateOf(Rect.Zero) }
                val activePage = if (isEInk) {
                    eInkPage.coerceIn(0, pageCount - 1)
                } else {
                    pagerState.currentPage.coerceIn(0, pageCount - 1)
                }

                LaunchedEffect(pageCount, isEInk) {
                    if (isEInk) {
                        eInkPage = eInkPage.coerceIn(0, pageCount - 1)
                    } else if (pagerState.currentPage >= pageCount) {
                        pagerState.scrollToPage(pageCount - 1)
                    }
                }

                LaunchedEffect(pagerState, isEInk, activePage) {
                    if (isEInk) {
                        drag.folderCurrentPage = activePage
                        if (pagerState.currentPage != activePage) {
                            pagerState.scrollToPage(activePage)
                        }
                    } else {
                        snapshotFlow { pagerState.currentPage }.collect {
                            eInkPage = it
                            drag.folderCurrentPage = it
                        }
                    }
                }

                val pointer = drag.position
                val edgeDirection = when {
                    drag.source == null || pageCount <= 1 ||
                        pointer.y !in folderPagerBounds.top..folderPagerBounds.bottom -> 0
                    pointer.x <= folderPagerBounds.left + edgeWidth -> if (isRtl) 1 else -1
                    pointer.x >= folderPagerBounds.right - edgeWidth -> if (isRtl) -1 else 1
                    else -> 0
                }
                LaunchedEffect(edgeDirection, pageCount, isEInk) {
                    if (edgeDirection == 0) return@LaunchedEffect
                    while (true) {
                        val current = if (isEInk) eInkPage else pagerState.currentPage
                        val nextPage = current + edgeDirection
                        if (nextPage !in 0 until pageCount) break
                        delay(450)
                        if (isEInk) {
                            eInkPage = nextPage
                        } else {
                            pagerState.animateScrollToPage(nextPage)
                        }
                    }
                }

                val pageContent: @Composable (Int) -> Unit = { page ->
                    val pageApps = pages.getOrElse(page) { emptyList() }
                    Column(Modifier.fillMaxWidth()) {
                        repeat(visibleRows) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = folderRowHeight),
                                verticalAlignment = Alignment.Top,
                            ) {
                                repeat(DrawerColumns) { column ->
                                    val slotIndex = row * DrawerColumns + column
                                    val app = pageApps.getOrNull(slotIndex)
                                    if (app != null) {
                                        val target = AppDropTarget(app, folderCell = cell, folderPage = page)
                                        FolderAppTile(
                                            app = app,
                                            drag = drag,
                                            target = target,
                                            renaming = renaming,
                                            loadAppIcon = loadAppIcon,
                                            cachedIconProvider = cachedIconProvider,
                                            onLaunchApp = onLaunchApp,
                                            onRemoveApp = onRemoveApp,
                                            modifier = Modifier.weight(1f).drawBehind {
                                                if (drag.source != null) {
                                                    if (drag.targetAt(drag.position) == target && drag.source != target) {
                                                        drawRect(hoverColor)
                                                    }
                                                    val stroke = 1.dp.toPx()
                                                    if (column < DrawerColumns - 1 && slotIndex + 1 < pageApps.size) {
                                                        val trailingX = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width
                                                        drawLine(dividerColor, Offset(trailingX, 0f), Offset(trailingX, size.height), stroke)
                                                    }
                                                    if (slotIndex + DrawerColumns < pageApps.size) {
                                                        drawLine(dividerColor, Offset(0f, size.height), Offset(size.width, size.height), stroke)
                                                    }
                                                }
                                            },
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f).height(folderRowHeight))
                                    }
                                }
                            }
                        }
                    }
                }

                val pagerModifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { folderPagerBounds = it.boundsInRoot() }
                    .let { if (renaming) it else it.dropTarget(drag, appendTarget) }

                if (isEInk) {
                    val latestPageCount by rememberUpdatedState(pageCount)
                    val latestSwipeEnabled by rememberUpdatedState(drag.source == null)
                    Box(
                        modifier = pagerModifier.pointerInput(isRtl, swipeThresholdPx) {
                            var dragTotalX = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { dragTotalX = 0f },
                                onDragCancel = { dragTotalX = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    if (latestSwipeEnabled) {
                                        dragTotalX += dragAmount
                                        change.consume()
                                    }
                                },
                                onDragEnd = {
                                    if (latestSwipeEnabled && abs(dragTotalX) >= swipeThresholdPx) {
                                        val delta = when {
                                            dragTotalX < 0f -> if (isRtl) -1 else 1
                                            else -> if (isRtl) 1 else -1
                                        }
                                        eInkPage = (eInkPage + delta).coerceIn(
                                            0,
                                            (latestPageCount - 1).coerceAtLeast(0),
                                        )
                                    }
                                    dragTotalX = 0f
                                },
                            )
                        },
                    ) {
                        pageContent(activePage)
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = pagerModifier,
                        verticalAlignment = Alignment.Top,
                        userScrollEnabled = drag.source == null,
                    ) { page ->
                        pageContent(page)
                    }
                }

                if (pageCount > 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .semantics { contentDescription = "Folder page ${activePage + 1} of $pageCount" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isEInk) 10.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(pageCount) { page ->
                                val isCurrent = page == activePage
                                Box(
                                    Modifier
                                        .size(if (isEInk) 10.dp else 7.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (isEInk) {
                                                eInkPage = page
                                            } else {
                                                scope.launch { pagerState.animateScrollToPage(page) }
                                            }
                                        }
                                        .then(
                                            if (isEInk) {
                                                Modifier
                                                    .background(
                                                        color = if (isCurrent) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.surface
                                                        },
                                                        shape = CircleShape,
                                                    )
                                                    .border(
                                                        width = 1.5.dp,
                                                        color = MaterialTheme.colorScheme.outline,
                                                        shape = CircleShape,
                                                    )
                                            } else {
                                                Modifier.background(
                                                    color = if (isCurrent) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                    },
                                                    shape = CircleShape,
                                                )
                                            }
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            if (!renaming && drag.source == null && apps.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDeleteEmptyFolder) { Text("Delete folder") }
                }
            }
        }
    }
}

@Composable
private fun InlineFolderName(
    name: String,
    onSaveName: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editedName by remember(name) { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val commit = {
        if (editedName.text.isNotBlank()) {
            keyboard?.hide()
            onSaveName(editedName.text.trim())
        }
    }
    LaunchedEffect(focusRequester) {
        withFrameNanos { }
        focusRequester.requestFocus()
        keyboard?.show()
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = editedName,
            onValueChange = { editedName = it },
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            label = { Text("Folder name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
        )
        IconButton(onClick = commit, enabled = editedName.text.isNotBlank()) {
            Icon(Icons.Rounded.Check, contentDescription = "Save folder name")
        }
        IconButton(onClick = {
            keyboard?.hide()
            onCancel()
        }) {
            Icon(Icons.Rounded.Close, contentDescription = "Cancel rename")
        }
    }
}

@Composable
private fun FolderAppTile(
    app: InstalledApp,
    drag: AppDragState,
    target: AppDropTarget,
    renaming: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onLaunchApp: (InstalledApp) -> Unit,
    onRemoveApp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .let { if (renaming) it else it.dropTarget(drag, target) }
            .graphicsLayer { alpha = if (drag.source == target) 0.35f else 1f },
    ) {
        AppIconWithLabelContent(
            app = app,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onClick = { onLaunchApp(app) },
            onOpenMenu = { drag.menuTarget = target },
            iconSize = 48.dp,
            enabled = !renaming,
        )
        DropdownMenu(
            expanded = drag.menuTarget == target,
            onDismissRequest = { drag.menuTarget = null },
        ) {
            DropdownMenuItem(
                text = { Text("Move to drawer") },
                onClick = {
                    drag.menuTarget = null
                    onRemoveApp(app.appKey)
                },
            )
        }
    }
}

@Composable
private fun AppIconWithLabelContent(
    app: InstalledApp,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = AppIconSize,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                enabled = enabled,
            )
            .semantics {
                if (enabled) onLongClick {
                    onOpenMenu()
                    true
                }
            }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppIconImage(
            appKey = app.appKey,
            contentDescription = null,
            loadIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            size = iconSize,
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DockSlotFilledItem(
    app: InstalledApp,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onLaunch: () -> Unit,
    onReplaceSlot: () -> Unit,
    onConfigureDock: () -> Unit,
    onNewTask: () -> Unit,
    onAppInfo: () -> Unit,
    drag: AppDragState,
    target: AppDropTarget,
    modifier: Modifier = Modifier,
) {

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        AppIconWithLabelContent(
            app = app,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onClick = onLaunch,
            onOpenMenu = { drag.menuTarget = target },
            modifier = Modifier
                .graphicsLayer { alpha = if (drag.source == target) 0.35f else 1f }
                .semantics { contentDescription = "Open ${app.label}" },
        )

        DropdownMenu(
            expanded = drag.menuTarget == target,
            onDismissRequest = { drag.menuTarget = null },
        ) {
            DropdownMenuItem(
                text = { Text("Replace app") },
                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onReplaceSlot()
                },
            )
            DropdownMenuItem(
                text = { Text("Configure 4 dock apps") },
                leadingIcon = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onConfigureDock()
                },
            )
            DropdownMenuItem(
                text = { Text("New task for this app") },
                leadingIcon = { Icon(Icons.Rounded.AddTask, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onNewTask()
                },
            )
            DropdownMenuItem(
                text = { Text("App info") },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onAppInfo()
                },
            )
        }
    }
}

@Composable
private fun DockSlotEmptyItem(
    slotIndex: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Empty dock slot ${slotIndex + 1}" },
    )
}

@Composable
private fun AppDrawerGridItem(
    app: InstalledApp,
    isPinned: Boolean,
    iconSize: Dp,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onLaunch: () -> Unit,
    onNewTask: () -> Unit,
    onTogglePin: () -> Unit,
    onAppInfo: () -> Unit,
    onCreateFolder: () -> Unit,
    drag: AppDragState,
    target: AppDropTarget,
    modifier: Modifier = Modifier,
) {

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AppIconWithLabelContent(
            app = app,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onClick = onLaunch,
            onOpenMenu = { drag.menuTarget = target },
            iconSize = iconSize,
            modifier = Modifier.graphicsLayer { alpha = if (drag.source == target) 0.35f else 1f },
        )

        DropdownMenu(
            expanded = drag.menuTarget == target,
            onDismissRequest = { drag.menuTarget = null },
        ) {
            DropdownMenuItem(
                text = { Text("Create folder here") },
                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                onClick = {
                    drag.menuTarget = null
                    onCreateFolder()
                },
            )
            DropdownMenuItem(
                text = { Text("New task for this app") },
                leadingIcon = { Icon(Icons.Rounded.AddTask, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onNewTask()
                },
            )
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from dock" else "Pin to dock") },
                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text("App info") },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    drag.menuTarget = null
                    onAppInfo()
                },
            )
        }
    }
}

private fun sampleInstalledApps(): List<InstalledApp> = listOf(
    InstalledApp("com.google.android.dialer", "DialtactsActivity", 0, "Phone", isWorkProfile = false),
    InstalledApp("com.google.android.apps.messaging", "MainActivity", 0, "Messages", isWorkProfile = false),
    InstalledApp("com.android.chrome", "Main", 0, "Chrome", isWorkProfile = false),
    InstalledApp("com.google.android.GoogleCamera", "CameraLauncher", 0, "Camera", isWorkProfile = false),
    InstalledApp("com.slack", "MainActivity", 0, "Slack", isWorkProfile = false),
    InstalledApp("com.github.android", "MainActivity", 0, "GitHub", isWorkProfile = false),
    InstalledApp("com.google.android.calendar", "AllInOneActivity", 0, "Calendar", isWorkProfile = false),
    InstalledApp("com.google.android.gm", "ConversationListActivity", 0, "Gmail", isWorkProfile = false),
)

@Preview(name = "App Drawer Collapsed (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showSystemUi = true)
@Composable
private fun AppDrawerCollapsedPreview() {
    val apps = remember { sampleInstalledApps() }
    JournalLauncherTheme(dynamicColor = false) {
        PersistentAppDrawerSheet(
            dockSlots = apps.take(4),
            installedApps = apps,
            isExpanded = false,
            loadAppIcon = { null },
            cachedIconProvider = { null },
            onExpandedChange = {},
            onLaunchApp = {},
            onNewTaskForApp = {},
            onTogglePinApp = {},
            onOpenAppInfo = {},
            onReplaceDockSlot = {},
            onConfigureDockApps = {},
        )
    }
}

@Preview(name = "App Drawer Expanded (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showSystemUi = true)
@Composable
private fun AppDrawerExpandedPreview() {
    val apps = remember { sampleInstalledApps() }
    JournalLauncherTheme(dynamicColor = false) {
        PersistentAppDrawerSheet(
            dockSlots = apps.take(4),
            installedApps = apps,
            isExpanded = true,
            loadAppIcon = { null },
            cachedIconProvider = { null },
            onExpandedChange = {},
            onLaunchApp = {},
            onNewTaskForApp = {},
            onTogglePinApp = {},
            onOpenAppInfo = {},
            onReplaceDockSlot = {},
            onConfigureDockApps = {},
        )
    }
}
