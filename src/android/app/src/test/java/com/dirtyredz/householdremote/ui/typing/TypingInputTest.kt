package com.dirtyredz.householdremote.ui.typing

import com.dirtyredz.householdremote.apps.TvApp
import com.dirtyredz.householdremote.remote.SamsungProtocol
import com.dirtyredz.householdremote.remote.grid.GridTyping
import com.dirtyredz.householdremote.remote.input.KeyDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TypingInputTest {
    @Test fun layoutChangeEndsTheGenerationAndReopenUsesTheNewGrid() {
        val gridKeys = mutableListOf<String>()
        var discarded = 0
        val input = TypingInput(
            { true },
            GridTyping({ presses -> gridKeys.addAll(presses.map { it.key }) }),
            { discarded++ }
        )
        input.onManualOpen()
        input.changed("h")
        assertEquals(listOf("KEY_DOWN", "KEY_RIGHT", "KEY_ENTER"), gridKeys)
        val before = discarded

        input.useLayout(TypingLayout.Jellyfin)
        assertTrue(discarded > before)
        assertFalse(input.changed("hi"))

        gridKeys.clear()
        input.onManualOpen()
        input.changed("h")
        assertEquals(listOf("KEY_DOWN", "KEY_ENTER"), gridKeys)
    }

    @Test fun appButtonsChooseTheirLayoutAndUnknownSavedNamesFallBack() {
        assertEquals(TypingLayout.Jellyfin, TypingLayout.forApp(TvApp.Jellyfin))
        listOf(TvApp.Netflix, TvApp.Prime, TvApp.Disney).forEach {
            assertEquals(TypingLayout.Shared, TypingLayout.forApp(it))
        }
        assertEquals(TypingLayout.Jellyfin, TypingLayout.parse("Jellyfin"))
        assertEquals(TypingLayout.Shared, TypingLayout.parse(null))
        assertEquals(TypingLayout.Shared, TypingLayout.parse("Plex"))
    }

    @Test fun onlyTheSharedLayoutFollowsTvImeEvents() {
        assertTrue(TypingLayout.Shared.followsTvIme)
        assertFalse(TypingLayout.Jellyfin.followsTvIme)
    }

    @Test fun jellyfinLayoutKeepsGridTypingWhenTheTvImeIsIgnored() {
        val snapshots = mutableListOf<String>()
        val gridKeys = mutableListOf<String>()
        val input = TypingInput(
            { snapshots.add(it) },
            GridTyping({ presses -> gridKeys.addAll(presses.map { it.key }) }),
            { gridKeys.clear() }
        )
        input.useLayout(TypingLayout.Jellyfin)
        input.onManualOpen()
        assertEquals(null, input.onTvIme(true))
        assertEquals(null, input.onTvIme(false))
        input.changed("h")
        assertEquals(listOf("KEY_DOWN", "KEY_ENTER"), gridKeys)
        assertTrue(snapshots.isEmpty())
    }

    @Test fun repeatedOpenPreservesDraftAndFocusUntilTvEnd() {
        val keys = mutableListOf<String>()
        val input = TypingInput(
            { error("Unexpected snapshot") },
            GridTyping({ presses -> keys.addAll(presses.map { it.key }) })
        )
        assertEquals(false, input.onTvIme(false))
        assertFalse(input.changed("stale"))
        assertTrue(input.onManualOpen())
        assertTrue(input.changed("h"))
        keys.clear()
        assertTrue(input.onManualOpen())
        assertTrue(input.changed("hi"))
        assertEquals(listOf("KEY_RIGHT", "KEY_ENTER"), keys)
        assertEquals(false, input.onTvIme(false))
        assertFalse(input.changed("hij"))
    }

    @Test fun imeStartDiscardsGridAndPreservesFullDraftSnapshots() {
        val snapshots = mutableListOf<String>()
        val gridKeys = mutableListOf<String>()
        val input = TypingInput(
            { snapshots.add(it) },
            GridTyping({ presses -> gridKeys.addAll(presses.map { it.key }) }),
            { gridKeys.clear() }
        )
        input.onManualOpen()
        input.changed("h")
        assertTrue(gridKeys.isNotEmpty())
        assertEquals(true, input.onTvIme(true))
        assertEquals(true, input.onTvIme(true))
        assertTrue(input.onManualOpen())
        input.changed("h1")
        input.changed("h")
        input.changed("")
        input.changed("é")
        assertTrue(gridKeys.isEmpty())
        assertEquals(listOf("h1", "h", "", "é"), snapshots)
    }

    @Test fun digitWithoutTvImeUsesRemoteKeyWithoutDuplicateTextOrEnter() {
        val frames = mutableListOf<String>()
        val input = TypingInput(
            { frames.add(SamsungProtocol.text(it)) },
            GridTyping({ presses ->
                frames.addAll(presses.map { SamsungProtocol.key(it.key) })
                true
            })
        )

        input.onManualOpen()
        input.changed("1")

        assertEquals(listOf(SamsungProtocol.key("KEY_1")), frames)
        assertFalse(frames.any { it.contains("KEY_ENTER") })
    }

    @Test fun digitWithTvImeUsesOnlyFullStringSnapshots() {
        val frames = mutableListOf<String>()
        val input = TypingInput(
            { frames.add(SamsungProtocol.text(it)) },
            GridTyping({ presses ->
                frames.addAll(presses.map { SamsungProtocol.key(it.key) })
                true
            })
        )

        input.onTvIme(true)
        input.changed("a")
        input.changed("a1")

        assertEquals(listOf(SamsungProtocol.text("a"), SamsungProtocol.text("a1")), frames)
        assertFalse(frames.any { it.contains("SendRemoteKey") || it.contains("KEY_ENTER") })
    }

    @Test fun reconnectAndNewKeyboardGenerationResetTvImeState() {
        val frames = mutableListOf<String>()
        val input = TypingInput(
            { frames.add(SamsungProtocol.text(it)) },
            GridTyping({ presses ->
                frames.addAll(presses.map { SamsungProtocol.key(it.key) })
                true
            })
        )

        input.onTvIme(true)
        input.changed("1")
        input.reset()
        assertFalse(input.changed("stale"))
        input.onManualOpen()
        input.changed("2")

        assertEquals(listOf(SamsungProtocol.text("1"), SamsungProtocol.key("KEY_2")), frames)
    }

    @Test fun imeVisibilityClosesExactlyOnceAfterItWasVisible() {
        val visibility = ImeVisibilityState()

        assertFalse(visibility.changed(visible = false))
        assertFalse(visibility.changed(visible = true))
        assertTrue(visibility.changed(visible = false))
        assertFalse(visibility.changed(visible = false))
    }

    @Test fun everyCancellationSourceKeepsGridAndTextQueueSemantics() = runTest {
        for (source in CancellationSource.entries) {
            val sent = mutableListOf<String>()
            val dispatcher = KeyDispatcher(backgroundScope, { sent.add(it) }, {})
            val input = TypingInput(
                dispatcher::text,
                GridTyping(dispatcher::grid),
                dispatcher::discardGrid
            )
            dispatcher.start()
            input.onManualOpen()
            input.changed("h")
            dispatcher.text("pending")

            when (source) {
                CancellationSource.Close -> {
                    input.reset()
                    dispatcher.endText()
                }

                CancellationSource.Dismiss -> {
                    input.reset()
                    dispatcher.discardText()
                }

                CancellationSource.Stop -> {
                    input.reset()
                    dispatcher.discardText()
                    dispatcher.cancel()
                }

                CancellationSource.Disconnect,
                CancellationSource.TvSwitch -> {
                    dispatcher.cancel()
                    input.reset()
                    dispatcher.discardText()
                }
            }
            runCurrent()

            val expected = if (source == CancellationSource.Close) {
                listOf(SamsungProtocol.text("pending"), SamsungProtocol.inputEnd())
            } else {
                emptyList()
            }
            assertEquals(source.name, expected, sent)
            dispatcher.cancel()
        }
    }

    private enum class CancellationSource {
        Close,
        Dismiss,
        Stop,
        Disconnect,
        TvSwitch
    }
}
