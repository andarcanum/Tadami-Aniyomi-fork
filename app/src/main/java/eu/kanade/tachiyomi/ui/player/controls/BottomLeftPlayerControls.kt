/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.kanade.tachiyomi.ui.player.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.vivvvek.seeker.Segment
import eu.kanade.tachiyomi.ui.player.Sheets
import eu.kanade.tachiyomi.ui.player.controls.components.CurrentChapter
import eu.kanade.tachiyomi.ui.player.layout.PlayerLayoutSlot
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun BottomLeftPlayerControls(
    layoutSlots: Set<PlayerLayoutSlot>,
    slotActions: BottomPlayerSlotActions,
    currentChapter: Segment?,
    onOpenSheet: (Sheets) -> Unit,
    modifier: Modifier = Modifier,
    compactSpacing: Boolean = false,
) {
    val playerPreferences = remember { Injekt.get<PlayerPreferences>() }
    val showCurrentChapter by playerPreferences.showCurrentChapter().collectAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RenderBottomPlayerSlots(
            layoutSlots = layoutSlots,
            actions = slotActions,
            compactSpacing = compactSpacing,
        )
        AnimatedVisibility(
            visible = currentChapter != null && showCurrentChapter,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (currentChapter != null) {
                CurrentChapter(
                    chapter = currentChapter,
                    onClick = { onOpenSheet(Sheets.Chapters) },
                )
            }
        }
    }
}
