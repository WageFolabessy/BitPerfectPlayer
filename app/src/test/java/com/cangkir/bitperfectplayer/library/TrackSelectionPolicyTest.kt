package com.cangkir.bitperfectplayer.library

import com.cangkir.bitperfectplayer.audio.PlaybackTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackSelectionPolicyTest {

    private fun track(id: Int): PlaybackTrack = PlaybackTrack(
        uriString = "content://test/$id",
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        fileName = "track_$id.flac",
    )

    @Test
    fun toggleUri_addsAndRemovesCleanly() {
        val afterAdd = TrackSelectionPolicy.toggleUri(emptySet(), "content://test/1")
        assertEquals(setOf("content://test/1"), afterAdd)

        val afterRemove = TrackSelectionPolicy.toggleUri(afterAdd, "content://test/1")
        assertTrue(afterRemove.isEmpty())
    }

    @Test
    fun toggleAllVisible_selectsAndClearsOnlyVisibleItemsPreservingOffFilterSelections() {
        val initial = setOf("content://test/off-filter")
        val visible = listOf("content://test/1", "content://test/2")

        assertFalse(TrackSelectionPolicy.areAllVisibleSelected(initial, visible))

        val selectedAll = TrackSelectionPolicy.toggleAllVisible(initial, visible)
        assertTrue(TrackSelectionPolicy.areAllVisibleSelected(selectedAll, visible))
        assertEquals(setOf("content://test/off-filter", "content://test/1", "content://test/2"), selectedAll)

        val clearedVisible = TrackSelectionPolicy.toggleAllVisible(selectedAll, visible)
        assertFalse(TrackSelectionPolicy.areAllVisibleSelected(clearedVisible, visible))
        assertEquals(setOf("content://test/off-filter"), clearedVisible)
    }

    @Test
    fun resolveOrderedSelection_preservesDisplayOrderAndDeduplicates() {
        val t1 = track(1)
        val t2 = track(2)
        val t3 = track(3)
        val ordered = TrackSelectionPolicy.resolveOrderedSelection(
            orderedTracks = listOf(t3, t1, t2, t1),
            selectedUris = setOf(t2.uriString, t1.uriString),
        )
        assertEquals(listOf(t1, t2), ordered)
    }

    @Test
    fun pruneMissing_dropsUrisAbsentFromAvailableSet() {
        val pruned = TrackSelectionPolicy.pruneMissing(
            selectedUris = setOf("a", "b", "c"),
            availableUris = setOf("b", "d"),
        )
        assertEquals(setOf("b"), pruned)
    }
}
