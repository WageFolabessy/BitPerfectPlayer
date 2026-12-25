package com.cangkir.bitperfectplayer.library

import com.cangkir.bitperfectplayer.audio.PlaybackTrack

/**
 * Pure-Kotlin selection state transitions for multi-select track lists and the playlist track
 * picker (zero `android.*` / `androidx.*` imports).
 */
object TrackSelectionPolicy {

    fun toggleUri(selectedUris: Set<String>, uri: String): Set<String> = if (uri in selectedUris) {
        selectedUris - uri
    } else {
        selectedUris + uri
    }

    fun areAllVisibleSelected(selectedUris: Set<String>, visibleSelectableUris: List<String>): Boolean =
        visibleSelectableUris.isNotEmpty() && visibleSelectableUris.all { it in selectedUris }

    /**
     * Toggles only [visibleSelectableUris] while preserving any existing selections outside the
     * active search filter.
     */
    fun toggleAllVisible(selectedUris: Set<String>, visibleSelectableUris: List<String>): Set<String> {
        if (visibleSelectableUris.isEmpty()) return selectedUris
        return if (areAllVisibleSelected(selectedUris, visibleSelectableUris)) {
            selectedUris - visibleSelectableUris.toSet()
        } else {
            selectedUris + visibleSelectableUris
        }
    }

    fun resolveOrderedSelection(orderedTracks: List<PlaybackTrack>, selectedUris: Set<String>): List<PlaybackTrack> {
        if (selectedUris.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        return orderedTracks.filter { track ->
            track.uriString in selectedUris && seen.add(track.uriString)
        }
    }

    fun pruneMissing(selectedUris: Set<String>, availableUris: Set<String>): Set<String> =
        selectedUris.filterTo(LinkedHashSet()) { it in availableUris }
}
