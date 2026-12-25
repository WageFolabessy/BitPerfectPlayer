package com.cangkir.bitperfectplayer.library

import com.cangkir.bitperfectplayer.audio.PlaybackTrack

data class BatchAddTracksToPlaylistSummary(val addedCount: Int, val skippedDuplicateCount: Int) {
    val totalRequestedCount: Int
        get() = addedCount + skippedDuplicateCount
}

data class BatchPlaylistCandidate(val track: PlaybackTrack, val normalizedFingerprint: String?)

data class BatchPlaylistFilterResult(val tracksToInsert: List<BatchPlaylistCandidate>, val skippedDuplicateCount: Int)

data class PlaylistBatchOverlap(val alreadyInPlaylistCount: Int, val totalCandidateCount: Int) {
    val allAlreadyInPlaylist: Boolean
        get() = totalCandidateCount > 0 && alreadyInPlaylistCount >= totalCandidateCount
}

/**
 * Pure-Kotlin duplicate-membership detector for user playlists (zero `android.*` / `androidx.*`
 * imports), used by both `AddToPlaylistDialog` UI badges and `PlaylistRepository` inserts.
 */
object PlaylistMembershipPolicy {

    /**
     * Returns `true` when [track] is already present inside [playlist], matching either a
     * non-blank normalized SHA-256 `contentFingerprint` or the exact trimmed `uriString`.
     */
    fun isTrackInPlaylist(track: PlaybackTrack, playlist: ResolvedPlaylist): Boolean = isTrackDuplicateOfPersisted(
        trackFingerprint = track.contentFingerprint,
        trackUri = track.uriString,
        persistedFingerprints = playlist.entries.asSequence().map { it.track.contentFingerprint }.asIterable(),
        persistedUris = playlist.entries.asSequence().map { it.track.uriString }.asIterable(),
    )

    /**
     * Checks whether a candidate track (`trackFingerprint`, `trackUri`) already matches any existing
     * persisted row via non-blank lowercase fingerprint or exact trimmed URI. Intentionally does
     * not match on bare `fileName` so distinct untagged files in different folders (`01.wav`) are
     * never falsely rejected as duplicates.
     */
    fun isTrackDuplicateOfPersisted(
        trackFingerprint: String?,
        trackUri: String,
        persistedFingerprints: Iterable<String?>,
        persistedUris: Iterable<String>,
    ): Boolean {
        val normFp = trackFingerprint?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val normUri = trackUri.trim()

        if (normFp != null) {
            for (existingFp in persistedFingerprints) {
                val cleanExisting = existingFp?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                if (cleanExisting == normFp) return true
            }
        }
        if (normUri.isNotEmpty()) {
            for (existingUri in persistedUris) {
                if (existingUri.trim() == normUri) return true
            }
        }
        return false
    }

    /**
     * Filters [candidates] in order against both persisted rows and earlier entries within the same
     * batch so duplicate fingerprints or URIs are inserted at most once.
     */
    fun filterUniqueTracksToAdd(
        candidates: List<BatchPlaylistCandidate>,
        persistedFingerprints: Collection<String?>,
        persistedUris: Collection<String>,
    ): BatchPlaylistFilterResult {
        val seenFingerprints = HashSet<String>()
        val seenUris = HashSet<String>()
        persistedFingerprints.forEach { fp ->
            fp?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let(seenFingerprints::add)
        }
        persistedUris.forEach { uri ->
            uri.trim().takeIf { it.isNotEmpty() }?.let(seenUris::add)
        }

        val toInsert = ArrayList<BatchPlaylistCandidate>(candidates.size)
        var skipped = 0
        for (candidate in candidates) {
            val normFp = candidate.normalizedFingerprint?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val normUri = candidate.track.uriString.trim()
            val duplicateFp = normFp != null && normFp in seenFingerprints
            val duplicateUri = normUri.isNotEmpty() && normUri in seenUris
            if (duplicateFp || duplicateUri) {
                skipped++
            } else {
                if (normFp != null) seenFingerprints.add(normFp)
                if (normUri.isNotEmpty()) seenUris.add(normUri)
                toInsert.add(candidate.copy(normalizedFingerprint = normFp))
            }
        }
        return BatchPlaylistFilterResult(tracksToInsert = toInsert, skippedDuplicateCount = skipped)
    }

    fun countOverlapWithPlaylist(candidates: List<PlaybackTrack>, playlist: ResolvedPlaylist): PlaylistBatchOverlap {
        val alreadyCount = candidates.count { track -> isTrackInPlaylist(track, playlist) }
        return PlaylistBatchOverlap(
            alreadyInPlaylistCount = alreadyCount,
            totalCandidateCount = candidates.size,
        )
    }

    fun formatBatchAddSnackbarMessage(
        playlistName: String,
        summary: BatchAddTracksToPlaylistSummary,
        singleTrackTitle: String? = null,
    ): String {
        if (summary.totalRequestedCount == 1 && !singleTrackTitle.isNullOrBlank()) {
            return if (summary.addedCount == 1) {
                "Added \"$singleTrackTitle\" to \"$playlistName\""
            } else {
                "\"$singleTrackTitle\" is already in \"$playlistName\""
            }
        }
        val addedWord = if (summary.addedCount == 1) "track" else "tracks"
        return when {
            summary.addedCount > 0 && summary.skippedDuplicateCount == 0 ->
                "Added ${summary.addedCount} $addedWord to \"$playlistName\""
            summary.addedCount > 0 && summary.skippedDuplicateCount > 0 ->
                "Added ${summary.addedCount} $addedWord to \"$playlistName\" (${summary.skippedDuplicateCount} already in playlist)"
            summary.skippedDuplicateCount == 1 ->
                "1 track is already in \"$playlistName\""
            else ->
                "All ${summary.skippedDuplicateCount} tracks are already in \"$playlistName\""
        }
    }
}
