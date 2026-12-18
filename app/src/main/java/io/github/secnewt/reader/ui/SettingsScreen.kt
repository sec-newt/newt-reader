package io.github.secnewt.reader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.secnewt.reader.R
import io.github.secnewt.reader.reader.ReaderPrefs
import io.github.secnewt.ui.NewtFonts
import io.github.secnewt.ui.NewtPrimaryButton
import io.github.secnewt.ui.NewtSettingRow
import io.github.secnewt.ui.NewtSettingsCard
import io.github.secnewt.ui.NewtSwitchRow
import io.github.secnewt.ui.NewtTone
import io.github.secnewt.ui.NewtValueRow
import io.github.secnewt.ui.color
import kotlin.math.roundToInt

/**
 * The launcher screen: whether Reader is on, and its settings as a plain list. The big
 * "turn it on" button shows only while Reader is off; once it's on, that's a row like the rest.
 */
@Composable
fun SettingsScreen(
    serviceOn: Boolean,
    textScale: Float,
    onTextScale: (Float) -> Unit,
    floatingButton: Boolean,
    onFloatingButton: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenSpeechSettings: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewtFonts.Display),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp).semantics { heading() },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (serviceOn) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = NewtTone.Good.color(), modifier = Modifier.size(28.dp))
                    Text("Reader is on. Swipe up with two fingers to read a screen.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                Text(
                    "Reader is off. Turn it on in Accessibility settings, then choose it for the two-finger swipe up.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                NewtPrimaryButton("Open accessibility settings", onOpenAccessibilitySettings, Modifier.fillMaxWidth())
                Text(
                    "If Android says the setting is restricted: open App info for Newt Reader, tap ⋮, then Allow restricted settings.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            NewtSettingsCard("Reading") {
                NewtSettingRow(
                    "Text size",
                    hint = "Reader's own size. Your phone's stays the same.",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftButton({ onTextScale(ReaderPrefs.stepped(textScale, up = false)) }, Modifier.semantics { contentDescription = "Smaller text" }) {
                                Text("A−", style = MaterialTheme.typography.titleMedium)
                            }
                            Text("${(textScale * 100).roundToInt()}%", style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewtFonts.Mono))
                            SoftButton({ onTextScale(ReaderPrefs.stepped(textScale, up = true)) }, Modifier.semantics { contentDescription = "Bigger text" }) {
                                Text("A+", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    },
                )
                Text(
                    "Sample: the quick brown fox reads the news.",
                    style = MaterialTheme.typography.bodyLarge.let { it.copy(fontSize = it.fontSize * textScale, lineHeight = it.lineHeight * textScale) },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
                NewtSwitchRow(
                    "Floating button",
                    checked = floatingButton,
                    onCheckedChange = onFloatingButton,
                    hint = "A Read button on the screen's edge. Drag it out of the way.",
                )
            }

            NewtSettingsCard("Read aloud") {
                NewtValueRow("Voice and speed", null, onOpenSpeechSettings, hint = "From your phone's text-to-speech settings.")
            }

            if (serviceOn) {
                NewtSettingsCard("Turning Reader on and off") {
                    NewtValueRow("Accessibility settings", null, onOpenAccessibilitySettings, hint = "Turn Reader off, or change its gesture.")
                }
            }
        }
    }
}
