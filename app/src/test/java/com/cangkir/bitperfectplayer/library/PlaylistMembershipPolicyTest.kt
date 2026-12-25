package com.cangkir.bitperfectplayer.library

import com.cangkir.bitperfectplayer.audio.PlaybackTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistMembershipPolicyTest {

    private val trackA = PlaybackTrack(
        uriString = "content://media/external/audio/media/10",
        title = "Peacemaker",
        artist = "Green Day",
        album = "21st Century Breakdown",
        folderName = "FLAC",
        fileName = "07 - Peacemaker.flac",
        contentFingerprint = "a".repeat(64),
    )

    @Test
    fun isTrackDuplicateOfPersisted_matchesNormalizedFingerprintOrTrimmedUri() {
        // Exact lowercase/uppercase/whitespace fingerprint match
        assertTrue(
            PlaylistMembershipPolicy.isTrackDuplicateOfPersisted(
                trackFingerprint = "  ${"A".repeat(64)} ",
                trackUri = "content://moved/new_location.flac",
                persistedFingerprints = listOf("a".repeat(64)),
                persistedUris = listOf("content://media/external/audio/media/10"),
            ),
        )

        // Exact trimmed URI match when fingerprint is absent
        assertTrue(
            PlaylistMembershipPolicy.isTrackDuplicateOfPersisted(
                trackFingerprint = null,
                trackUri = " content://media/external/audio/media/10 ",
                persistedFingerprints = listOf(null),
                persistedUris = listOf("content://media/external/audio/media/10"),
            ),
        )
    }

    @Test
    fun isTrackDuplicateOfPersisted_doesNotFalsePositiveOnUntaggedDifferentFilesWithSameFilename() {
        assertFalse(
            PlaylistMembershipPolicy.isTrackDuplicateOfPersisted(
                trackFingerprint = null,
                trackUri = "content://folder_b/01.wav",
                persistedFingerprints = listOf("", null),
                persistedUris = listOf("content://folder_a/01.wav"),
            ),
        )
    }

    @Test
    fun isTrackInPlaylist_detectsExistingEntryAndAllowsDistinctTracks() {
        val playlist = ResolvedPlaylist(
            id = 1L,
            name = "Reference Mix",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
            entries = listOf(
                ResolvedPlaylistEntry(entryId = 100L, playlistId = 1L, positionIndex = 0, track = trackA),
            ),
        )
        val sameContentRelocated = trackA.copy(uriString = "content://saf/copy/peacemaker.flac")
        val differentTrack = trackA.copy(
            uriString = "content://media/external/audio/media/11",
            title = "Static Age",
            contentFingerprint = "b".repeat(64),
        )

        assertTrue(PlaylistMembershipPolicy.isTrackInPlaylist(trackA, playlist))
        assertTrue(PlaylistMembershipPolicy.isTrackInPlaylist(sameContentRelocated, playlist))
        assertFalse(PlaylistMembershipPolicy.isTrackInPlaylist(differentTrack, playlist))
    }

    @Test
    fun filterUniqueTracksToAdd_skipsPersistedAndIntraBatchDuplicatesWhilePreservingOrder() {
        val trackB = trackA.copy(
            uriString = "content://media/external/audio/media/11",
            title = "Static Age",
            contentFingerprint = "b".repeat(64),
        )
        val trackC = trackA.copy(
            uriString = "content://media/external/audio/media/12",
            title = "Horseshoes",
            contentFingerprint = null,
        )
        val candidates = listOf(
            // Already persisted by uppercase fingerprint
            BatchPlaylistCandidate(track = trackA.copy(uriString = "content://moved/a.flac"), normalizedFingerprint = "A".repeat(64)),
            // Unique new track
            BatchPlaylistCandidate(track = trackB, normalizedFingerprint = "B".repeat(64)),
            // Duplicate of trackB within the same batch
            BatchPlaylistCandidate(track = trackB.copy(uriString = "content://copy/b.flac"), normalizedFingerprint = "b".repeat(64)),
            // Unique URI-only track
            BatchPlaylistCandidate(track = trackC, normalizedFingerprint = null),
            // Duplicate URI within the same batch
            BatchPlaylistCandidate(track = trackC.copy(uriString = " ${trackC.uriString} "), normalizedFingerprint = null),
        )

        val result = PlaylistMembershipPolicy.filterUniqueTracksToAdd(
            candidates = candidates,
            persistedFingerprints = listOf("a".repeat(64)),
            persistedUris = listOf("content://media/external/audio/media/10"),
        )

        assertEquals(3, result.skippedDuplicateCount)
        assertEquals(listOf(trackB.uriString, trackC.uriString), result.tracksToInsert.map { it.track.uriString })
        assertEquals("b".repeat(64), result.tracksToInsert.first().normalizedFingerprint)
    }

    @Test
    fun countOverlapWithPlaylist_distinguishesNonePartialAndFullOverlap() {
        val trackB = trackA.copy(uriString = "content://media/external/audio/media/11", contentFingerprint = "b".repeat(64))
        val trackC = trackA.copy(uriString = "content://media/external/audio/media/12", contentFingerprint = "c".repeat(64))
        val playlist = ResolvedPlaylist(
            id = 1L,
            name = "Mix",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
            entries = listOf(
                ResolvedPlaylistEntry(entryId = 1L, playlistId = 1L, positionIndex = 0, track = trackA),
                ResolvedPlaylistEntry(entryId = 2L, playlistId = 1L, positionIndex = 1, track = trackB),
            ),
        )

        val none = PlaylistMembershipPolicy.countOverlapWithPlaylist(listOf(trackC), playlist)
        assertEquals(0, none.alreadyInPlaylistCount)
        assertEquals(1, none.totalCandidateCount)
        assertFalse(none.allAlreadyInPlaylist)

        val partial = PlaylistMembershipPolicy.countOverlapWithPlaylist(listOf(trackA, trackC), playlist)
        assertEquals(1, partial.alreadyInPlaylistCount)
        assertEquals(2, partial.totalCandidateCount)
        assertFalse(partial.allAlreadyInPlaylist)

        val full = PlaylistMembershipPolicy.countOverlapWithPlaylist(listOf(trackA, trackB), playlist)
        assertEquals(2, full.alreadyInPlaylistCount)
        assertEquals(2, full.totalCandidateCount)
        assertTrue(full.allAlreadyInPlaylist)
    }

    @Test
    fun formatBatchAddSnackbarMessage_formatsSingleAndBatchOutcomesAccurately() {
        assertEquals(
            "Added \"Peacemaker\" to \"Mix\"",
            PlaylistMembershipPolicy.formatBatchAddSnackbarMessage(
                playlistName = "Mix",
                summary = BatchAddTracksToPlaylistSummary(addedCount = 1, skippedDuplicateCount = 0),
                singleTrackTitle = "Peacemaker",
            ),
        )
        assertEquals(
            "\"Peacemaker\" is already in \"Mix\"",
            PlaylistMembershipPolicy.formatBatchAddSnackbarMessage(
                playlistName = "Mix",
                summary = BatchAddTracksToPlaylistSummary(addedCount = 0, skippedDuplicateCount = 1),
                singleTrackTitle = "Peacemaker",
            ),
        )
        assertEquals(
            "Added 3 tracks to \"Mix\"",
            PlaylistMembershipPolicy.formatBatchAddSnackbarMessage(
                playlistName = "Mix",
                summary = BatchAddTracksToPlaylistSummary(addedCount = 3, skippedDuplicateCount = 0),
            ),
        )
        assertEquals(
            "Added 2 tracks to \"Mix\" (1 already in playlist)",
            PlaylistMembershipPolicy.formatBatchAddSnackbarMessage(
                playlistName = "Mix",
                summary = BatchAddTracksToPlaylistSummary(addedCount = 2, skippedDuplicateCount = 1),
            ),
        )
        assertEquals(
            "All 3 tracks are already in \"Mix\"",
            PlaylistMembershipPolicy.formatBatchAddSnackbarMessage(
                playlistName = "Mix",
                summary = BatchAddTracksToPlaylistSummary(addedCount = 0, skippedDuplicateCount = 3),
            ),
        )
    }
}
