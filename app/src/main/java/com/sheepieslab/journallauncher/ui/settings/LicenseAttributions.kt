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

package com.sheepieslab.journallauncher.ui.settings

enum class LicenseType(
    val displayName: String,
    val spdxId: String,
    val url: String
) {
    APACHE_2_0(
        displayName = "Apache License 2.0",
        spdxId = "Apache-2.0",
        url = "https://www.apache.org/licenses/LICENSE-2.0"
    ),
    BSD_3_CLAUSE(
        displayName = "BSD 3-Clause License",
        spdxId = "BSD-3-Clause",
        url = "https://opensource.org/licenses/BSD-3-Clause"
    ),
    MIT(
        displayName = "MIT License",
        spdxId = "MIT",
        url = "https://opensource.org/licenses/MIT"
    ),
    CC_BY_4_0(
        displayName = "Creative Commons Attribution 4.0",
        spdxId = "CC-BY-4.0",
        url = "https://creativecommons.org/licenses/by/4.0/"
    )
}

enum class AttributionCategory {
    APP,
    DATA_SOURCE,
    OPEN_SOURCE_LIBRARY
}

data class LicenseAttribution(
    val id: String,
    val name: String,
    val author: String,
    val license: LicenseType,
    val category: AttributionCategory,
    val summary: String,
    val url: String? = null,
    val notice: String? = null
)

object LicenseAttributions {
    const val AppCopyright: String = "Copyright 2026 SheepiesLab"
    const val AppContactEmail: String = "benng@sheepieslab.com"

    val items: List<LicenseAttribution> = listOf(
        LicenseAttribution(
            id = "journal-launcher",
            name = "Journal Launcher",
            author = "$AppCopyright ($AppContactEmail)",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.APP,
            summary = "An Android home launcher built around daily, monthly, and future journaling."
        ),
        LicenseAttribution(
            id = "open-meteo",
            name = "Open-Meteo",
            author = "Open-Meteo.com",
            license = LicenseType.CC_BY_4_0,
            category = AttributionCategory.DATA_SOURCE,
            summary = "Optional city-based weather forecast data fetched without requesting device location.",
            url = "https://open-meteo.com/",
            notice = "Weather data is provided under CC BY 4.0. Open-Meteo's free public API endpoints are restricted to non-commercial use."
        ),
        LicenseAttribution(
            id = "androidx-jetpack",
            name = "AndroidX & Jetpack",
            author = "The Android Open Source Project",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Core, AppCompat, Activity, Lifecycle, NavigationEvent, Room, DataStore, AppFunctions, AppSearch, Window, and supporting AndroidX libraries.",
            url = "https://developer.android.com/jetpack/androidx"
        ),
        LicenseAttribution(
            id = "jetpack-compose",
            name = "Jetpack Compose & Material 3",
            author = "The Android Open Source Project",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Compose UI, Foundation, Animation, Runtime, Material 3, and Material Icons Extended.",
            url = "https://developer.android.com/compose"
        ),
        LicenseAttribution(
            id = "material-components",
            name = "Material Components for Android",
            author = "Google LLC",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Material theme resources and platform view components.",
            url = "https://github.com/material-components/material-components-android"
        ),
        LicenseAttribution(
            id = "kotlin-kotlinx",
            name = "Kotlin & Kotlinx",
            author = "JetBrains s.r.o. and Kotlin contributors",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Kotlin Standard Library, Kotlinx Coroutines, Kotlinx Serialization, AtomicFU, and JetBrains Annotations.",
            url = "https://kotlinlang.org/"
        ),
        LicenseAttribution(
            id = "guava-google",
            name = "Guava & Supporting Google Libraries",
            author = "Google LLC and contributors",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Guava, AutoService Annotations, Error Prone Annotations, J2ObjC Annotations, and JSR 305.",
            url = "https://github.com/google/guava"
        ),
        LicenseAttribution(
            id = "okio",
            name = "Okio",
            author = "Square, Inc.",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "I/O utilities used by AndroidX DataStore.",
            url = "https://square.github.io/okio/"
        ),
        LicenseAttribution(
            id = "jspecify",
            name = "JSpecify",
            author = "The JSpecify Authors",
            license = LicenseType.APACHE_2_0,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Nullability annotations used across AndroidX libraries.",
            url = "https://jspecify.dev/"
        ),
        LicenseAttribution(
            id = "protobuf-datastore",
            name = "Protocol Buffers (DataStore External Protobuf)",
            author = "Google Inc.",
            license = LicenseType.BSD_3_CLAUSE,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Wire-format serialization runtime bundled with AndroidX DataStore Preferences.",
            url = "https://protobuf.dev/"
        ),
        LicenseAttribution(
            id = "checker-qual",
            name = "Checker Framework Qualifiers",
            author = "The Checker Framework developers",
            license = LicenseType.MIT,
            category = AttributionCategory.OPEN_SOURCE_LIBRARY,
            summary = "Type qualifier annotations referenced by Guava.",
            url = "https://checkerframework.org/"
        )
    )

    val Bsd3ClauseLicenseText: String = """
Copyright 2008 Google Inc.  All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are
met:

    * Redistributions of source code must retain the above copyright
notice, this list of conditions and the following disclaimer.
    * Redistributions in binary form must reproduce the above
copyright notice, this list of conditions and the following disclaimer
in the documentation and/or other materials provided with the
distribution.
    * Neither the name of Google Inc. nor the names of its
contributors may be used to endorse or promote products derived from
this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
"AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
    """.trimIndent()

    val MitLicenseText: String = """
Copyright 2004-present by the Checker Framework developers

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
    """.trimIndent()

    val CcBy40SummaryText: String = """
Creative Commons Attribution 4.0 International (CC BY 4.0)

Weather forecast data used by Journal Launcher is provided by Open-Meteo.com (https://open-meteo.com/).

Under CC BY 4.0, you are free to share and adapt the data for any purpose, provided you give appropriate credit, provide a link to the license, and indicate if changes were made.

License summary: https://creativecommons.org/licenses/by/4.0/
Full legal code: https://creativecommons.org/licenses/by/4.0/legalcode

Service usage notice: Open-Meteo's free public API endpoints are restricted to non-commercial use. Commercial distributions must use a paid Open-Meteo API plan or a different weather provider.
    """.trimIndent()

    private val Apache2FallbackText: String = """
Apache License
Version 2.0, January 2004
${LicenseType.APACHE_2_0.url}

Licensed under the Apache License, Version 2.0 (the "License"); you may not use this work except in compliance with the License. Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    """.trimIndent()

    fun licenseTextFor(type: LicenseType, apache2FullText: String): String = when (type) {
        LicenseType.APACHE_2_0 -> apache2FullText.ifBlank { Apache2FallbackText }
        LicenseType.BSD_3_CLAUSE -> Bsd3ClauseLicenseText
        LicenseType.MIT -> MitLicenseText
        LicenseType.CC_BY_4_0 -> CcBy40SummaryText
    }
}
