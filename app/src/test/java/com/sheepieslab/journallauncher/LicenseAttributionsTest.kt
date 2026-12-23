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

import com.sheepieslab.journallauncher.ui.settings.AttributionCategory
import com.sheepieslab.journallauncher.ui.settings.LicenseAttributions
import com.sheepieslab.journallauncher.ui.settings.LicenseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicenseAttributionsTest {

    @Test
    fun allAttributionsHaveUniqueIdsAndRequiredFields() {
        val items = LicenseAttributions.items
        assertTrue(items.isNotEmpty())
        assertEquals(items.size, items.map { it.id }.toSet().size)
        items.forEach { item ->
            assertTrue("Blank id", item.id.isNotBlank())
            assertTrue("Blank name for ${item.id}", item.name.isNotBlank())
            assertTrue("Blank author for ${item.id}", item.author.isNotBlank())
            assertTrue("Blank summary for ${item.id}", item.summary.isNotBlank())
        }
    }

    @Test
    fun appEntryContainsOwnerEmailAndApacheLicense() {
        val app = LicenseAttributions.items.single { it.category == AttributionCategory.APP }
        assertTrue(app.author.contains("SheepiesLab"))
        assertTrue(app.author.contains("benng@sheepieslab.com"))
        assertEquals(LicenseType.APACHE_2_0, app.license)
    }

    @Test
    fun openMeteoDataAttributionIsPresentWithCcBy40() {
        val weather = LicenseAttributions.items.find { it.id == "open-meteo" }
        assertNotNull(weather)
        requireNotNull(weather)
        assertEquals(AttributionCategory.DATA_SOURCE, weather.category)
        assertEquals("https://open-meteo.com/", weather.url)
        assertEquals(LicenseType.CC_BY_4_0, weather.license)
    }

    @Test
    fun everyLicenseTypeIsRepresentedAndResolvesNonBlankText() {
        val represented = LicenseAttributions.items.map { it.license }.toSet()
        assertEquals(LicenseType.entries.toSet(), represented)

        LicenseType.entries.forEach { type ->
            assertTrue(
                "Blank fallback text for $type",
                LicenseAttributions.licenseTextFor(type, apache2FullText = "").isNotBlank()
            )
            assertTrue(
                "Blank text for $type",
                LicenseAttributions.licenseTextFor(type, apache2FullText = "Full Apache text").isNotBlank()
            )
        }
        assertEquals(
            "Full Apache text",
            LicenseAttributions.licenseTextFor(LicenseType.APACHE_2_0, apache2FullText = "Full Apache text")
        )
    }

    @Test
    fun bundledRawApacheLicenseMatchesRootLicenseFile() {
        val rootLicense = File("../LICENSE")
        val bundledLicense = File("src/main/res/raw/apache_2_0_license.txt")
        assertTrue("Missing root LICENSE at ${rootLicense.absolutePath}", rootLicense.isFile)
        assertTrue("Missing raw license at ${bundledLicense.absolutePath}", bundledLicense.isFile)
        assertEquals(rootLicense.readText(Charsets.UTF_8), bundledLicense.readText(Charsets.UTF_8))
    }
}
