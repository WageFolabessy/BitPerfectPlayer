package com.cangkir.bitperfectplayer.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.cangkir.bitperfectplayer.audio.PlaybackControllerState
import com.cangkir.bitperfectplayer.audio.PlaybackTrack
import com.cangkir.bitperfectplayer.library.AlbumArtworkLoader
import com.cangkir.bitperfectplayer.library.LibrarySnapshot
import com.cangkir.bitperfectplayer.library.PlaylistsUiSnapshot
import com.cangkir.bitperfectplayer.library.ResolvedPlaylist
import com.cangkir.bitperfectplayer.library.ResolvedPlaylistEntry
import com.cangkir.bitperfectplayer.ui.library.LibraryScreen
import com.cangkir.bitperfectplayer.ui.playlists.AddToPlaylistDialog
import com.cangkir.bitperfectplayer.ui.playlists.PlaylistsScreen
import com.cangkir.bitperfectplayer.ui.theme.BitPerfectPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlaylistBatchSelectionUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var artworkLoader: AlbumArtworkLoader

    private val track1 = PlaybackTrack(
        uriString = "content://test/audio/1.flac",
        title = "Echoes",
        artist = "Pink Floyd",
        album = "Meddle",
        fileName = "01_echoes.flac",
        contentFingerprint = "1".repeat(64),
        durationMs = 240_000L,
        sampleRateHz = 96_000,
        bitDepth = 24,
        container = "FLAC",
        codec = "FLAC",
    )
    private val track2 = PlaybackTrack(
        uriString = "content://test/audio/2.flac",
        title = "Time",
        artist = "Pink Floyd",
        album = "Dark Side",
        fileName = "02_time.flac",
        contentFingerprint = "2".repeat(64),
        durationMs = 210_000L,
        sampleRateHz = 96_000,
        bitDepth = 24,
        container = "FLAC",
        codec = "FLAC",
    )
    private val track3 = PlaybackTrack(
        uriString = "content://test/audio/3.flac",
        title = "Money",
        artist = "Pink Floyd",
        album = "Dark Side",
        fileName = "03_money.flac",
        contentFingerprint = "3".repeat(64),
        durationMs = 200_000L,
        sampleRateHz = 44_100,
        bitDepth = 16,
        container = "FLAC",
        codec = "FLAC",
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        artworkLoader = AlbumArtworkLoader(context)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun playlistTrackPicker_supportsIndividualToggleSelectAllClearAndExcludesExistingTracks() {
        val targetPlaylist = ResolvedPlaylist(
            id = 7L,
            name = "Late Night",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
            entries = listOf(
                ResolvedPlaylistEntry(entryId = 10L, playlistId = 7L, positionIndex = 0, track = track1),
            ),
        )
        var addedPlaylistId = -1L
        var addedTracks: List<PlaybackTrack> = emptyList()

        composeRule.setContent {
            BitPerfectPlayerTheme {
                PlaylistsScreen(
                    playlistsState = PlaylistsUiSnapshot(
                        playlists = listOf(targetPlaylist),
                        isLoaded = true,
                    ),
                    activeTrackUri = null,
                    albumArtworkLoader = artworkLoader,
                    libraryTracks = listOf(track1, track2, track3),
                    onPlayTracks = { _, _, _ -> },
                    onEnqueueTracks = { _, _ -> },
                    onEnqueueTracksNext = { _, _ -> },
                    onSetPlaylistSort = { _, _ -> },
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = { _, _ -> },
                    onRemovePlaylistEntry = { _, _ -> },
                    onExportPlaylist = { _, _ -> },
                    onImportPlaylist = {},
                    onAddTracksToPlaylist = { playlistId, _, tracks ->
                        addedPlaylistId = playlistId
                        addedTracks = tracks
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // Open playlist detail and launch the Add Songs picker from the top app bar.
        composeRule.onNodeWithText("Late Night").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Add songs to Late Night").performClick()
        composeRule.waitForIdle()

        // Existing track is marked Added; two remaining tracks are selectable.
        composeRule.onNodeWithText("Added").assertIsDisplayed()
        composeRule.onNodeWithText("2 available").assertIsDisplayed()
        composeRule.onNodeWithText("Select songs to add").assertIsNotEnabled()

        // Select All selects only the 2 unadded tracks, Clear empties selection, then pick track2.
        composeRule.onNodeWithText("Select All").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Add 2 Songs").assertIsEnabled()

        composeRule.onNodeWithText("Clear").performClick()
        composeRule.onNodeWithText("2 available").assertIsDisplayed()

        composeRule.onNodeWithText("Time").performClick()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Add 1 Song").performClick()
        composeRule.waitForIdle()

        assertEquals(7L, addedPlaylistId)
        assertEquals(listOf(track2), addedTracks)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun libraryMultiSelect_selectsTracksAndDispatchesOrderedBatchThenExitsSelectionMode() {
        var dispatchedBatch: List<PlaybackTrack> = emptyList()

        composeRule.setContent {
            BitPerfectPlayerTheme {
                LibraryScreen(
                    libraryState = LibrarySnapshot(
                        allSongs = listOf(track1, track2, track3),
                    ),
                    favoriteTrackUris = emptySet(),
                    playbackState = PlaybackControllerState(),
                    albumArtworkLoader = artworkLoader,
                    onRefreshLibrary = {},
                    onImportFolder = {},
                    onPlayTracks = { _, _, _ -> },
                    onEnqueueTrack = {},
                    onEnqueueNext = {},
                    onEnqueueTracks = { _, _ -> },
                    onEnqueueTracksNext = { _, _ -> },
                    onSetTrackSort = { _, _ -> },
                    onSetGroupSort = { _, _ -> },
                    onAddToPlaylist = {},
                    onAddTracksToPlaylist = { batch -> dispatchedBatch = batch },
                    onShowTrackInfo = {},
                    onToggleFavorite = {},
                    onOpenDiagnostics = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Select tracks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("0 selected").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add selected tracks to playlist").assertIsNotEnabled()

        composeRule.onNodeWithText("Echoes").performClick()
        composeRule.onNodeWithText("Money").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Echoes").assertIsSelected()
        composeRule.onNodeWithText("Time").assertIsNotSelected()
        composeRule.onNodeWithText("Money").assertIsSelected()

        composeRule.onNodeWithContentDescription("Add selected tracks to playlist").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(track1, track3), dispatchedBatch)
        composeRule.onNodeWithContentDescription("Select tracks").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun batchAddToPlaylistDialog_displaysCountSubtitlePartialAndAllAddedBadges() {
        val partialPlaylist = ResolvedPlaylist(
            id = 1L,
            name = "Partial Mix",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
            entries = listOf(
                ResolvedPlaylistEntry(entryId = 1L, playlistId = 1L, positionIndex = 0, track = track1),
            ),
        )
        val fullPlaylist = ResolvedPlaylist(
            id = 2L,
            name = "Complete Mix",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 2L,
            entries = listOf(
                ResolvedPlaylistEntry(entryId = 2L, playlistId = 2L, positionIndex = 0, track = track1),
                ResolvedPlaylistEntry(entryId = 3L, playlistId = 2L, positionIndex = 1, track = track2),
            ),
        )

        composeRule.setContent {
            BitPerfectPlayerTheme {
                AddToPlaylistDialog(
                    tracks = listOf(track1, track2),
                    playlists = listOf(partialPlaylist, fullPlaylist),
                    onSelectPlaylist = {},
                    onCreateAndAdd = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2 selected tracks").assertIsDisplayed()
        composeRule.onNodeWithText("1/2 added").assertIsDisplayed()
        composeRule.onNodeWithText("All added").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("All selected tracks already added to Complete Mix").assertIsDisplayed()
    }
}
