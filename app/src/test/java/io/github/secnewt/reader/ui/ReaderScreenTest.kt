package io.github.secnewt.reader.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.secnewt.reader.engine.Action
import io.github.secnewt.reader.engine.ActionInfo
import io.github.secnewt.reader.engine.Block
import io.github.secnewt.reader.engine.Bounds
import io.github.secnewt.reader.engine.Control
import io.github.secnewt.reader.engine.NodeRef
import io.github.secnewt.reader.engine.Span
import io.github.secnewt.reader.engine.TapKind
import io.github.secnewt.reader.reader.Footer
import io.github.secnewt.reader.reader.ReaderState
import io.github.secnewt.reader.speech.ListenState
import io.github.secnewt.reader.speech.Playback
import io.github.secnewt.test.newtScreenshot
import io.github.secnewt.ui.NewtTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ReaderScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val ref = NodeRef(emptyList(), null, null, "x", Bounds(0, 0, 0, 0))
    private val sample = ReaderState(
        open = true,
        title = "Visual impairment - Wikipedia",
        blocks = listOf(
            Block.Heading("Visual impairment", true),
            Block.Paragraph(
                listOf(
                    Span.Plain("Visual or vision impairment is the partial or total inability of "),
                    Span.Link("visual perception", ref),
                    Span.Plain(". Without treatment it can make everyday tasks hard."),
                ),
                true,
            ),
            Block.ControlRow(listOf(Control("Article", ref, TapKind.FOLLOW), Control("Talk", ref, TapKind.FOLLOW), Control("Edit", ref, TapKind.CLOSE_FIRST)), true),
            Block.ControlRow(
                listOf(
                    Control("58 replies", ref, TapKind.FOLLOW, ActionInfo(Action.READ_REPLIES, 58)),
                    Control("58 Replies. Reply", ref, TapKind.CLOSE_FIRST, ActionInfo(Action.REPLY, 58)),
                    Control("179 reposts. Repost", ref, TapKind.CLOSE_FIRST, ActionInfo(Action.REPOST, 179)),
                    Control("4473 Likes. Liked", ref, TapKind.FOLLOW, ActionInfo(Action.LIKE, 4473, on = true)),
                    Control("Bookmark", ref, TapKind.FOLLOW, ActionInfo(Action.BOOKMARK)),
                    Control("Share post", ref, TapKind.CLOSE_FIRST, ActionInfo(Action.SHARE)),
                ),
                true,
            ),
            Block.ListItem("Today: sunny. High 81. Low 58.", ref, true),
            Block.Button(Control("Send", ref, TapKind.CLOSE_FIRST), true),
            Block.Field("Search", ref, false, true),
            Block.Image("A Snellen eye chart", true),
            Block.Image(null, true, ref),
            Block.Heading("Causes", true, ref),
        ),
    )

    @Composable private fun Screen(
        state: ReaderState = sample,
        listen: ListenState = ListenState(),
        actions: ListenActions = ListenActions(),
        onTap: (NodeRef, TapKind) -> Unit = { _, _ -> },
        onClose: () -> Unit = {},
        onTextScale: (Float) -> Unit = {},
    ) = ReaderScreen(state, 1.5f, onTextScale, onTap, onClose, {}, {}, {}, listen, actions)

    private val playing = ListenState(Playback.PLAYING, current = 1)

    @Test fun dark() {
        composeRule.newtScreenshot("reader-dark", dark = true) { Screen() }
        composeRule.onNodeWithText("visual perception", substring = true).assertIsDisplayed()
    }

    /** Black ICE: the colors Newt Home shares with `ice on`. */
    @Test fun ice() = composeRule.newtScreenshot("reader-ice", dark = true, theme = { d, c -> io.github.secnewt.ui.NewtTheme(darkTheme = d, palette = io.github.secnewt.ui.NewtPalette.BLACK_ICE, content = c) }) { Screen() }

    @Test fun iceLargeText() = composeRule.newtScreenshot("reader-ice-200pct", dark = true, fontScale = 2f, theme = { d, c -> io.github.secnewt.ui.NewtTheme(darkTheme = d, palette = io.github.secnewt.ui.NewtPalette.BLACK_ICE, content = c) }) { Screen() }

    @Test fun light() = composeRule.newtScreenshot("reader-light", dark = false) { Screen() }

    @Test fun largeText() = composeRule.newtScreenshot("reader-200pct", dark = true, fontScale = 2f) { Screen() }

    @Test fun busyWithMessage() = composeRule.newtScreenshot("reader-busy", dark = true) {
        Screen(sample.copy(busy = true, message = "That changed — here's the screen now"))
    }

    @Test fun loadMoreFooter() = composeRule.newtScreenshot("reader-load-more", dark = true) {
        Screen(sample.copy(blocks = sample.blocks.take(2), footer = Footer.LOAD_MORE))
    }

    @Test fun tappingSendReportsCloseFirst() {
        var tapped: TapKind? = null
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(onTap = { _, kind -> tapped = kind }) } }
        composeRule.onNodeWithText("Send", substring = true).performClick()
        assertEquals(TapKind.CLOSE_FIRST, tapped)
    }

    @Test fun tappingAPictureLinkReportsCloseFirst() {
        var tapped: TapKind? = null
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(onTap = { _, kind -> tapped = kind }) } }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("See picture", substring = true))
        composeRule.onNodeWithText("See picture", substring = true).performClick()
        assertEquals(TapKind.CLOSE_FIRST, tapped)
    }

    @Test fun likeStaysInReaderAndScreenReadersHearTheFullLabel() {
        var tapped: TapKind? = null
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(onTap = { _, kind -> tapped = kind }) } }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("4473 Likes. Liked"))
        composeRule.onNodeWithContentDescription("4473 Likes. Liked").performClick()
        assertEquals(TapKind.FOLLOW, tapped)
        composeRule.onNodeWithContentDescription("58 Replies. Reply, leaves Reader").assertExists()
    }

    @Test fun listening() {
        composeRule.newtScreenshot("reader-listening", dark = true) { Screen(listen = playing) }
        composeRule.onNodeWithText("Pause").assertIsDisplayed()
        composeRule.onNodeWithText("Listen").assertDoesNotExist()
    }

    @Test fun listeningLight() = composeRule.newtScreenshot("reader-listening-light", dark = false) { Screen(listen = playing) }

    @Test fun listeningLargeText() = composeRule.newtScreenshot("reader-listening-200pct", dark = true, fontScale = 2f) {
        Screen(listen = ListenState(Playback.PAUSED, current = 1))
    }

    @Test fun listenStartsAtTheFirstBlockOnScreen() {
        var from: Int? = null
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(actions = ListenActions(start = { from = it })) } }
        composeRule.onNodeWithText("Listen").performClick()
        assertEquals(0, from)
    }

    @Test fun playerButtonsDoWhatTheySay() {
        val pressed = mutableListOf<String>()
        composeRule.setContent {
            NewtTheme(darkTheme = true) {
                Screen(
                    listen = playing,
                    actions = ListenActions(
                        pause = { pressed += "pause" },
                        next = { pressed += "next" },
                        back = { pressed += "back" },
                        stop = { pressed += "stop" },
                    ),
                )
            }
        }
        composeRule.onNodeWithText("Back").performClick()
        composeRule.onNodeWithText("Pause").performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Stop").performClick()
        assertEquals(listOf("back", "pause", "next", "stop"), pressed)
    }

    @Test fun pausedShowsResume() {
        var resumed = false
        composeRule.setContent {
            NewtTheme(darkTheme = true) { Screen(listen = ListenState(Playback.PAUSED, current = 1), actions = ListenActions(resume = { resumed = true })) }
        }
        composeRule.onNodeWithText("Resume").performClick()
        assertTrue(resumed)
    }

    @Test fun startingDisablesListenAndAMessageShows() {
        composeRule.setContent {
            NewtTheme(darkTheme = true) { Screen(listen = ListenState(Playback.STARTING, current = 0)) }
        }
        composeRule.onNodeWithText("Starting…").assertIsNotEnabled()
    }

    @Test fun readAloudProblemsAreShown() {
        composeRule.setContent {
            NewtTheme(darkTheme = true) { Screen(listen = ListenState(message = "No text-to-speech engine is ready. Pick one in Speech settings.")) }
        }
        composeRule.onNodeWithText("No text-to-speech engine", substring = true).assertIsDisplayed()
    }

    @Test fun closeIsAnIconWithAName() {
        var closed = false
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(onClose = { closed = true }) } }
        composeRule.onNodeWithContentDescription("Close Reader").performClick()
        assertTrue(closed)
    }

    @Test fun textSizeOpensFromAa() {
        var scale: Float? = null
        composeRule.setContent { NewtTheme(darkTheme = true) { Screen(onTextScale = { scale = it }) } }
        composeRule.onNodeWithContentDescription("Bigger text").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Text size").performClick()
        composeRule.onNodeWithContentDescription("Bigger text").performClick()
        assertTrue(scale!! > 1.5f)
    }

    @Test fun textSizeOpen() = composeRule.newtScreenshot("reader-text-size", dark = true) {
        ReaderScreen(sample, 1.5f, {}, { _, _ -> }, {}, {}, {}, {}, textSizeOpen = true)
    }
}
