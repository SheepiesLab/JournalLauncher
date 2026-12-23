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

package com.sheepieslab.journallauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode

@Composable
fun AppIconImage(
    appKey: String,
    contentDescription: String?,
    loadIcon: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    isInstalled: Boolean = true,
    cachedIconProvider: (String) -> ImageBitmap? = { null },
    showEInkBorder: Boolean = true,
) {
    val useEInkBorder = LocalEInkMode.current && showEInkBorder
    val containerModifier = if (useEInkBorder) {
        val shape = RoundedCornerShape(size / 4)
        val borderWidth = if (size >= 32.dp) 2.dp else 1.25.dp
        val innerPadding = if (size >= 32.dp) 3.dp else 1.5.dp
        modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(borderWidth, MaterialTheme.colorScheme.outline, shape)
            .padding(innerPadding)
    } else {
        modifier.size(size)
    }

    if (!isInstalled) {
        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LinkOff,
                contentDescription = contentDescription,
                tint = if (LocalEInkMode.current) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val iconState = produceState<ImageBitmap?>(
        initialValue = cachedIconProvider(appKey),
        key1 = appKey
    ) {
        // produceState keeps the previous value when the key changes; reset it so a
        // reused composable never shows the icon of a previously bound app.
        value = cachedIconProvider(appKey)
        if (value == null) {
            value = loadIcon(appKey)
        }
    }

    val bitmap = iconState.value
    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
