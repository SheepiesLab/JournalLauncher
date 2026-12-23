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

package com.sheepieslab.journallauncher.domain.model

import kotlinx.serialization.Serializable

@Serializable
sealed interface DrawerItem {
    @Serializable
    data class App(val key: String) : DrawerItem

    @Serializable
    data class Folder(val name: String, val appKeys: List<String>) : DrawerItem
}

internal fun Map<Int, DrawerItem>.firstEmptyDrawerCell(): Int =
    (0..size).first { it !in this }

internal fun resolveDrawerCells(
    savedCells: Map<Int, DrawerItem>,
    availableKeys: List<String>,
): Map<Int, DrawerItem> {
    val available = availableKeys.toHashSet()
    val placed = mutableSetOf<String>()
    val cells = linkedMapOf<Int, DrawerItem>()
    savedCells.toSortedMap().forEach { (index, item) ->
        when (item) {
            is DrawerItem.App -> if (item.key in available && placed.add(item.key)) cells[index] = item
            is DrawerItem.Folder -> cells[index] = item.copy(
                appKeys = item.appKeys.filter { it in available && placed.add(it) },
            )
        }
    }
    availableKeys.filter(placed::add).forEach { key ->
        cells[cells.firstEmptyDrawerCell()] = DrawerItem.App(key)
    }
    return cells
}

internal const val DrawerColumns = 4
internal const val DrawerRows = 6
internal const val CellsPerPage = DrawerColumns * DrawerRows
internal const val FolderMaxRows = 3
internal const val FolderCellsPerPage = DrawerColumns * FolderMaxRows

internal fun <T> paginateFolderApps(apps: List<T>): List<List<T>> =
    if (apps.isEmpty()) listOf(emptyList()) else apps.chunked(FolderCellsPerPage)

internal fun folderVisibleRows(appCount: Int, pageCount: Int): Int =
    if (pageCount > 1) {
        FolderMaxRows
    } else {
        ((appCount + DrawerColumns - 1) / DrawerColumns).coerceIn(1, FolderMaxRows)
    }

internal data class DrawerPlacement(
    val cells: Map<Int, DrawerItem>,
    val displacedCell: Int? = null,
)

internal fun placeDrawerItem(
    cells: Map<Int, DrawerItem>,
    source: Int?,
    destination: Int,
    item: DrawerItem,
): DrawerPlacement {
    if (source == destination) return DrawerPlacement(cells)

    val updated = cells.toMutableMap()
    if (source != null) updated.remove(source)
    val occupant = updated.put(destination, item) ?: return DrawerPlacement(updated)
    val destinationPage = destination / CellsPerPage
    val firstCellOnPage = destinationPage * CellsPerPage
    val displacedCell = if (
        source != null && source / CellsPerPage == destinationPage &&
        item is DrawerItem.App && occupant is DrawerItem.App
    ) {
        source
    } else {
        (firstCellOnPage..firstCellOnPage + updated.size).first { it !in updated }
    }
    updated[displacedCell] = occupant
    return DrawerPlacement(updated, displacedCell)
}

internal fun groupDrawerApps(
    cells: Map<Int, DrawerItem>,
    source: Int?,
    destination: Int,
    dragged: DrawerItem.App,
): Map<Int, DrawerItem>? {
    val occupant = cells[destination] as? DrawerItem.App ?: return null
    if (occupant == dragged || (source != null && cells[source] != dragged)) return null
    return cells.toMutableMap().apply {
        if (source != null) remove(source)
        this[destination] = DrawerItem.Folder("Folder", listOf(occupant.key, dragged.key))
    }
}

internal fun Map<Int, DrawerItem>.removeDrawerApp(
    key: String,
    deleteEmptyFolder: Boolean = false,
): Map<Int, DrawerItem> = buildMap {
    this@removeDrawerApp.forEach { (cell, item) ->
        when {
            item == DrawerItem.App(key) -> Unit
            item is DrawerItem.Folder && key in item.appKeys -> {
                val keys = item.appKeys - key
                if (keys.isNotEmpty() || !deleteEmptyFolder) put(cell, item.copy(appKeys = keys))
            }
            else -> put(cell, item)
        }
    }
}

internal fun moveAppIntoDrawerFolder(
    cells: Map<Int, DrawerItem>,
    folderCell: Int,
    appKey: String,
    targetKey: String? = null,
): Map<Int, DrawerItem> {
    val folder = cells[folderCell] as? DrawerItem.Folder ?: return cells
    if (targetKey == appKey) return cells
    val keys = (folder.appKeys - appKey).toMutableList()
    val targetIndex = keys.indexOf(targetKey)
    keys.add(if (targetIndex < 0) keys.size else targetIndex, appKey)
    return cells.removeDrawerApp(appKey) + (folderCell to folder.copy(appKeys = keys))
}
