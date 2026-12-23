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

import com.sheepieslab.journallauncher.ui.home.DAILY_PAGER_ORIGIN_PAGE
import com.sheepieslab.journallauncher.ui.home.DAILY_PAGER_PAGE_COUNT
import com.sheepieslab.journallauncher.ui.home.adjustHorizontalPagerFlingVelocity
import com.sheepieslab.journallauncher.ui.home.dailyPageToDate
import com.sheepieslab.journallauncher.ui.home.dateToDailyPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailySwipeGestureTest {

    @Test
    fun dateAndPageRoundTripForArbitraryDates() {
        val dates = listOf(
            LocalDate.of(2000, 1, 1),
            LocalDate.of(2026, 12, 22),
            LocalDate.of(2028, 2, 29),
            LocalDate.of(1999, 12, 31),
            LocalDate.of(2050, 6, 15),
        )
        dates.forEach { date ->
            val page = dateToDailyPage(date)
            assertTrue("page $page out of range for $date", page in 0 until DAILY_PAGER_PAGE_COUNT)
            assertEquals(date, dailyPageToDate(page))
        }
    }

    @Test
    fun adjacentDaysMapToAdjacentPages() {
        val today = LocalDate.of(2026, 12, 22)
        val todayPage = dateToDailyPage(today)
        assertEquals(todayPage - 1, dateToDailyPage(today.minusDays(1)))
        assertEquals(todayPage + 1, dateToDailyPage(today.plusDays(1)))
        assertEquals(today.minusDays(1), dailyPageToDate(todayPage - 1))
        assertEquals(today.plusDays(1), dailyPageToDate(todayPage + 1))
    }

    @Test
    fun leapDayAndYearRolloverAdvanceByOnePage() {
        val beforeLeap = LocalDate.of(2028, 2, 28)
        val leapDay = LocalDate.of(2028, 2, 29)
        val afterLeap = LocalDate.of(2028, 3, 1)
        assertEquals(dateToDailyPage(beforeLeap) + 1, dateToDailyPage(leapDay))
        assertEquals(dateToDailyPage(leapDay) + 1, dateToDailyPage(afterLeap))

        val endOfYear = LocalDate.of(2026, 12, 31)
        val startOfNextYear = LocalDate.of(2027, 1, 1)
        assertEquals(dateToDailyPage(endOfYear) + 1, dateToDailyPage(startOfNextYear))
    }

    @Test
    fun extremeDatesClampWithinPagerBounds() {
        val farPast = LocalDate.of(1500, 1, 1)
        val farFuture = LocalDate.of(2500, 1, 1)
        assertEquals(0, dateToDailyPage(farPast))
        assertEquals(DAILY_PAGER_PAGE_COUNT - 1, dateToDailyPage(farFuture))
        assertEquals(DAILY_PAGER_ORIGIN_PAGE, dateToDailyPage(LocalDate.of(2000, 1, 1)))
    }

    @Test
    fun adjustHorizontalPagerFlingVelocityBoostsGentleFlicksAndPreservesExtremes() {
        val minFlick = 400f
        val snapVelocity = 1000f

        // Below minFlick -> untouched (defers to 1/3 positional threshold).
        assertEquals(200f, adjustHorizontalPagerFlingVelocity(200f, minFlick, snapVelocity), 0.01f)
        assertEquals(-200f, adjustHorizontalPagerFlingVelocity(-200f, minFlick, snapVelocity), 0.01f)

        // Between minFlick and snapVelocity -> boosted to ±snapVelocity preserving direction.
        assertEquals(snapVelocity, adjustHorizontalPagerFlingVelocity(450f, minFlick, snapVelocity), 0.01f)
        assertEquals(-snapVelocity, adjustHorizontalPagerFlingVelocity(-450f, minFlick, snapVelocity), 0.01f)

        // At or above snapVelocity -> passed through unchanged.
        assertEquals(1800f, adjustHorizontalPagerFlingVelocity(1800f, minFlick, snapVelocity), 0.01f)
        assertEquals(-1800f, adjustHorizontalPagerFlingVelocity(-1800f, minFlick, snapVelocity), 0.01f)
    }
}
