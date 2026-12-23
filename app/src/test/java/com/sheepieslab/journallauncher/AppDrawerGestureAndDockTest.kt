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

package com.sheepieslab.journallauncher

import androidx.compose.ui.geometry.Offset
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.ui.drawer.draggedItemCenter
import com.sheepieslab.journallauncher.ui.drawer.resolveDrawerTargetExpanded
import com.sheepieslab.journallauncher.domain.model.DrawerItem
import com.sheepieslab.journallauncher.domain.model.FolderCellsPerPage
import com.sheepieslab.journallauncher.domain.model.FolderMaxRows
import com.sheepieslab.journallauncher.domain.model.folderVisibleRows
import com.sheepieslab.journallauncher.domain.model.groupDrawerApps
import com.sheepieslab.journallauncher.domain.model.moveAppIntoDrawerFolder
import com.sheepieslab.journallauncher.domain.model.paginateFolderApps
import com.sheepieslab.journallauncher.domain.model.removeDrawerApp
import com.sheepieslab.journallauncher.domain.model.placeDrawerItem
import com.sheepieslab.journallauncher.domain.model.resolveDrawerCells
import com.sheepieslab.journallauncher.ui.home.replaceDockSlotKey
import com.sheepieslab.journallauncher.ui.home.resolveDockSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDrawerGestureAndDockTest {

    private val phone = InstalledApp("com.google.android.dialer", "Main", 0, "Phone", isWorkProfile = false)
    private val messages = InstalledApp("com.google.android.apps.messaging", "Main", 0, "Messages", isWorkProfile = false)
    private val chrome = InstalledApp("com.android.chrome", "Main", 0, "Chrome", isWorkProfile = false)
    private val camera = InstalledApp("com.google.android.GoogleCamera", "Main", 0, "Camera", isWorkProfile = false)
    private val slack = InstalledApp("com.slack", "Main", 0, "Slack", isWorkProfile = false)
    private val notes = InstalledApp("com.example.notes", "Main", 0, "Notes", isWorkProfile = false)
    private val workSlack = InstalledApp("com.slack", "Main", 10, "Slack", isWorkProfile = true)

    @Test
    fun fastFlingUpExpandsAndFastFlingDownCollapses() {
        assertTrue(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 1900f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = -1800f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = false
            )
        )
        assertFalse(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 300f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = 1800f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = true
            )
        )
    }

    @Test
    fun gentleFlickUpExpandsAndGentleFlickDownCollapsesEvenAtLowProgress() {
        // Low progress (10% up from collapsed: 2000 - 180 = 1820) still opens on gentle flick up.
        assertTrue(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 1820f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = -450f,
                flingVelocityThresholdPxPerSec = 400f,
                wasExpanded = false,
            )
        )
        // High progress (10% down from expanded: 200 + 180 = 380) still closes on gentle flick down.
        assertFalse(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 380f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = 450f,
                flingVelocityThresholdPxPerSec = 400f,
                wasExpanded = true,
            )
        )
    }

    @Test
    fun slowPullFromCollapsedUsesOneThirdThreshold() {
        // span = 1800; 1/3 up from collapsed (2000) is 1400
        assertFalse(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 1400f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = -100f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = false,
            )
        )
        assertTrue(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 1390f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = -100f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = false,
            )
        )
    }

    @Test
    fun slowPullFromExpandedUsesTwoThirdsThreshold() {
        // span = 1800; 2/3 up from collapsed (2000) is 800
        assertTrue(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 800f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = 100f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = true,
            )
        )
        assertFalse(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 810f,
                expandedOffsetPx = 200f,
                collapsedOffsetPx = 2000f,
                velocityPxPerSec = 100f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = true,
            )
        )
    }

    @Test
    fun degenerateBoundsPreservePreviousExpandedState() {
        assertTrue(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 500f,
                expandedOffsetPx = 500f,
                collapsedOffsetPx = 500f,
                velocityPxPerSec = 0f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = true
            )
        )
        assertFalse(
            resolveDrawerTargetExpanded(
                currentOffsetPx = 500f,
                expandedOffsetPx = 500f,
                collapsedOffsetPx = 500f,
                velocityPxPerSec = -2000f,
                flingVelocityThresholdPxPerSec = 1200f,
                wasExpanded = false
            )
        )
    }

    @Test
    fun resolveDockSlotsAutoPicksEssentialsWhenUnconfigured() {
        val installed = listOf(workSlack, notes, camera, slack, chrome, messages, phone)
        val slots = resolveDockSlots(
            installedApps = installed,
            pinnedAppKeys = emptyList(),
        )
        assertEquals(4, slots.size)
        assertEquals(listOf(phone, messages, chrome, camera), slots)
    }

    @Test
    fun resolveDockSlotsRespectsConfiguredAppsPadsAndCapsAtFour() {
        val installed = listOf(phone, messages, chrome, camera, slack, notes)
        val twoConfigured = resolveDockSlots(
            installedApps = installed,
            pinnedAppKeys = listOf(slack.appKey, "missing/Main/0", notes.appKey),
        )
        assertEquals(4, twoConfigured.size)
        assertEquals(slack, twoConfigured[0])
        assertEquals(notes, twoConfigured[1])
        assertNull(twoConfigured[2])
        assertNull(twoConfigured[3])

        val capped = resolveDockSlots(
            installedApps = installed,
            pinnedAppKeys = listOf(phone.appKey, messages.appKey, chrome.appKey, camera.appKey, slack.appKey),
        )
        assertEquals(listOf(phone, messages, chrome, camera), capped)

        val emptyConfigured = resolveDockSlots(
            installedApps = installed,
            pinnedAppKeys = emptyList(),
        )
        assertEquals(listOf(phone, messages, chrome, camera), emptyConfigured)

        val allUninstalled = resolveDockSlots(
            installedApps = installed,
            pinnedAppKeys = listOf("gone/Main/0"),
        )
        assertEquals(listOf(phone, messages, chrome, camera), allUninstalled)
    }

    @Test
    fun replaceDockSlotKeyReplacesOrSwapsExistingSlot() {
        val initial = listOf(phone.appKey, messages.appKey, chrome.appKey, camera.appKey)
        val replaced = replaceDockSlotKey(initial, slotIndex = 1, newAppKey = slack.appKey)
        assertEquals(listOf(phone.appKey, slack.appKey, chrome.appKey, camera.appKey), replaced)

        val swapped = replaceDockSlotKey(initial, slotIndex = 0, newAppKey = camera.appKey)
        assertEquals(listOf(camera.appKey, messages.appKey, chrome.appKey, phone.appKey), swapped)
    }

    @Test
    fun movingDockAppToAnEmptySlotPreservesItsPosition() {
        val keys = replaceDockSlotKey(
            currentSlotKeys = listOf(phone.appKey, messages.appKey, null, null),
            slotIndex = 3,
            newAppKey = phone.appKey,
        )
        assertEquals(
            listOf(null, messages, null, phone),
            resolveDockSlots(listOf(phone, messages), keys),
        )
    }

    @Test
    fun crossPageDropMovesOccupantToFirstEmptyCellOnDestinationPage() {
        val phone = DrawerItem.App("phone")
        val camera = DrawerItem.App("camera")
        val cells = mapOf(0 to DrawerItem.App("messages"), 3 to phone, 26 to camera)

        val moved = placeDrawerItem(cells, source = 3, destination = 26, item = phone)

        assertEquals(phone, moved.cells[26])
        assertEquals(camera, moved.cells[24])
        assertEquals(24, moved.displacedCell)
        assertNull(moved.cells[3])
    }

    @Test
    fun samePageDropSwapsAppsEvenWhenAnEarlierCellIsEmpty() {
        val phone = DrawerItem.App("phone")
        val camera = DrawerItem.App("camera")
        val cells = mapOf(4 to phone, 6 to camera)

        val moved = placeDrawerItem(cells, source = 4, destination = 6, item = phone)

        assertEquals(mapOf(4 to camera, 6 to phone), moved.cells)
        assertEquals(4, moved.displacedCell)
    }

    @Test
    fun fullDestinationPageDisplacesOccupantToFollowingPage() {
        val phone = DrawerItem.App("phone")
        val cells = (24 until 49).associateWith { DrawerItem.App("app-$it") } + (0 to phone)

        val moved = placeDrawerItem(cells, source = 0, destination = 29, item = phone)

        assertEquals(phone, moved.cells[29])
        assertEquals(DrawerItem.App("app-29"), moved.cells[49])
        assertEquals(49, moved.displacedCell)
        assertNull(moved.cells[0])
    }

    @Test
    fun groupingTwoAppsCreatesFolderInTheOccupiedCell() {
        val dragged = DrawerItem.App("phone")
        val occupant = DrawerItem.App("camera")
        val cells = mapOf(3 to dragged, 26 to occupant)

        assertEquals(
            mapOf(26 to DrawerItem.Folder("Folder", listOf("camera", "phone"))),
            groupDrawerApps(cells, source = 3, destination = 26, dragged = dragged),
        )
        assertNull(groupDrawerApps(cells, source = 3, destination = 3, dragged = dragged))
        assertNull(groupDrawerApps(cells, source = 3, destination = 8, dragged = dragged))
    }

    @Test
    fun movingAnAppIntoAFolderRemovesItsOriginalPlacementAndInsertsAtTarget() {
        val apps = mapOf(
            0 to DrawerItem.App("camera"),
            1 to DrawerItem.Folder("Tools", listOf("clock", "mail")),
            4 to DrawerItem.Folder("Other", listOf("maps")),
        )

        val inserted = moveAppIntoDrawerFolder(apps, 1, "camera", "mail")
        val transferred = moveAppIntoDrawerFolder(inserted, 1, "maps")

        assertNull(transferred[0])
        assertEquals(DrawerItem.Folder("Other", emptyList()), transferred[4])
        assertEquals(DrawerItem.Folder("Tools", listOf("clock", "camera", "mail", "maps")), transferred[1])
    }

    @Test
    fun draggingAppsOutDeletesOnlyTheFolderEmptiedByTheDrop() {
        val cells = mapOf(
            0 to DrawerItem.Folder("Tools", listOf("camera", "clock")),
            1 to DrawerItem.Folder("Empty", emptyList()),
        )

        val afterFirst = cells.removeDrawerApp("camera", deleteEmptyFolder = true)
        assertEquals(DrawerItem.Folder("Tools", listOf("clock")), afterFirst[0])

        val afterLast = afterFirst.removeDrawerApp("clock", deleteEmptyFolder = true)
        assertEquals(mapOf(1 to DrawerItem.Folder("Empty", emptyList())), afterLast)
    }

    @Test
    fun reorderingInsideAFolderInsertsBeforeTheTargetWithoutEmptyCells() {
        val apps = mapOf(1 to DrawerItem.Folder("Tools", listOf("clock", "camera", "mail")))

        assertEquals(
            DrawerItem.Folder("Tools", listOf("camera", "clock", "mail")),
            moveAppIntoDrawerFolder(apps, 1, "clock", "mail")[1],
        )
        assertEquals(
            DrawerItem.Folder("Tools", listOf("mail", "clock", "camera")),
            moveAppIntoDrawerFolder(apps, 1, "mail", "clock")[1],
        )
    }

    @Test
    fun newPageAndFolderPositionsSurviveLayoutResolution() {
        val phone = DrawerItem.App("phone")
        val folder = DrawerItem.Folder("Travel", listOf("maps"))
        val cells = placeDrawerItem(mapOf(6 to folder, 0 to phone), 0, 32, phone)

        assertEquals(
            mapOf(0 to DrawerItem.App("new"), 6 to folder, 32 to phone),
            resolveDrawerCells(cells.cells, listOf("phone", "maps", "new")),
        )
    }

    @Test
    fun removingPinnedAppsFromAvailableKeysHidesThemWithoutCompactingOtherCells() {
        val cells = mapOf(0 to DrawerItem.App("phone"), 4 to DrawerItem.App("camera"))
        assertEquals(mapOf(4 to DrawerItem.App("camera")), resolveDrawerCells(cells, listOf("camera")))
    }

    @Test
    fun folderPaginationCapsAtThreeRowsPerPageAndComputesStableRowCounts() {
        assertEquals(3, FolderMaxRows)
        assertEquals(12, FolderCellsPerPage)

        assertEquals(listOf(emptyList<String>()), paginateFolderApps(emptyList<String>()))
        assertEquals(listOf(1), paginateFolderApps((1..1).toList()).map { it.size })
        assertEquals(listOf(12), paginateFolderApps((1..12).toList()).map { it.size })
        assertEquals(listOf(12, 1), paginateFolderApps((1..13).toList()).map { it.size })
        assertEquals(listOf(12, 12), paginateFolderApps((1..24).toList()).map { it.size })
        assertEquals(listOf(12, 12, 1), paginateFolderApps((1..25).toList()).map { it.size })

        assertEquals(1, folderVisibleRows(appCount = 1, pageCount = 1))
        assertEquals(1, folderVisibleRows(appCount = 4, pageCount = 1))
        assertEquals(2, folderVisibleRows(appCount = 5, pageCount = 1))
        assertEquals(3, folderVisibleRows(appCount = 9, pageCount = 1))
        assertEquals(3, folderVisibleRows(appCount = 12, pageCount = 1))
        assertEquals(3, folderVisibleRows(appCount = 13, pageCount = 2))
    }

    @Test
    fun draggedItemCenterIsCenteredHorizontallyAndOneIconAboveFinger() {
        val finger = Offset(200f, 300f)
        val iconSizePx = 60f
        val center = draggedItemCenter(finger, iconSizePx)
        assertEquals(Offset(200f, 240f), center)
        assertEquals(Offset(170f, 210f), Offset(center.x - iconSizePx / 2f, center.y - iconSizePx / 2f))
    }
}
