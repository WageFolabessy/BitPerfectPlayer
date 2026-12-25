package com.cangkir.bitperfectplayer.ui.playlists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.cangkir.bitperfectplayer.audio.PlaybackTrack
import com.cangkir.bitperfectplayer.library.AlbumArtworkLoader
import com.cangkir.bitperfectplayer.library.PlaylistMembershipPolicy
import com.cangkir.bitperfectplayer.library.ResolvedPlaylist
import com.cangkir.bitperfectplayer.library.TrackSelectionPolicy
import com.cangkir.bitperfectplayer.ui.LibraryAndLyricsCoordinator
import com.cangkir.bitperfectplayer.ui.TrackArtworkThumbnail
import com.cangkir.bitperfectplayer.ui.theme.LocalBitPerfectExtendedColors

/**
 * Full-height modal track picker allowing users to search local tracks, pick individual songs or
 * select all visible unadded songs, and batch-insert them into [playlist] in one action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistTrackPickerSheet(
    playlist: ResolvedPlaylist,
    libraryTracks: List<PlaybackTrack>,
    albumArtworkLoader: AlbumArtworkLoader,
    onAddTracks: (List<PlaybackTrack>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bottomBoundaryScrollGuard = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, BottomSheetBoundaryScrollGuard.consumeBottomPostScrollY(available.y))

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                Velocity(0f, BottomSheetBoundaryScrollGuard.consumeBottomPostFlingVelocityY(available.y))
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedUris by remember(playlist.id) { mutableStateOf<Set<String>>(emptySet()) }

    val filteredTracks = remember(libraryTracks, searchQuery) {
        LibraryAndLyricsCoordinator.filterTracks(libraryTracks, searchQuery)
    }
    val alreadyInPlaylistUris = remember(libraryTracks, playlist.entries) {
        libraryTracks.filter { PlaylistMembershipPolicy.isTrackInPlaylist(it, playlist) }
            .mapTo(HashSet()) { it.uriString }
    }
    val visibleSelectableUris = remember(filteredTracks, alreadyInPlaylistUris) {
        filteredTracks.filterNot { it.uriString in alreadyInPlaylistUris }.map { it.uriString }
    }
    val allVisibleSelected = remember(selectedUris, visibleSelectableUris) {
        TrackSelectionPolicy.areAllVisibleSelected(selectedUris, visibleSelectableUris)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add Songs",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "to \"${playlist.name}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close add songs picker",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = if (searchQuery.isNotEmpty()) 0.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search tracks, artists, albums",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalBitPerfectExtendedColors.current.mutedContent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val summaryLabel = if (selectedUris.isNotEmpty()) {
                    "${selectedUris.size} selected"
                } else {
                    "${visibleSelectableUris.size} available"
                }
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        selectedUris = TrackSelectionPolicy.toggleAllVisible(selectedUris, visibleSelectableUris)
                    },
                    enabled = visibleSelectableUris.isNotEmpty(),
                    modifier = Modifier.sizeIn(minHeight = 48.dp),
                ) {
                    Text(
                        text = if (allVisibleSelected) "Clear" else "Select All",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            )

            if (filteredTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching tracks" else "No local audio tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(bottomBoundaryScrollGuard),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    overscrollEffect = null,
                ) {
                    items(
                        items = filteredTracks,
                        key = { "picker_${it.uriString}" },
                        contentType = { "playlist_track_picker_row" },
                    ) { track ->
                        val alreadyAdded = track.uriString in alreadyInPlaylistUris
                        val isSelected = !alreadyAdded && track.uriString in selectedUris
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PickerTrackRow(
                                track = track,
                                alreadyAdded = alreadyAdded,
                                isSelected = isSelected,
                                albumArtworkLoader = albumArtworkLoader,
                                onToggle = {
                                    selectedUris = TrackSelectionPolicy.toggleUri(selectedUris, track.uriString)
                                },
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                modifier = Modifier.padding(start = 104.dp, end = 16.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            )
            val buttonLabel = when (selectedUris.size) {
                0 -> "Select songs to add"
                1 -> "Add 1 Song"
                else -> "Add ${selectedUris.size} Songs"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = {
                        val ordered = TrackSelectionPolicy.resolveOrderedSelection(libraryTracks, selectedUris)
                        if (ordered.isNotEmpty()) {
                            onAddTracks(ordered)
                        }
                        onDismiss()
                    },
                    enabled = selectedUris.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp),
                ) {
                    Text(
                        text = buttonLabel,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerTrackRow(
    track: PlaybackTrack,
    alreadyAdded: Boolean,
    isSelected: Boolean,
    albumArtworkLoader: AlbumArtworkLoader,
    onToggle: () -> Unit,
) {
    val rowModifier = if (alreadyAdded) {
        Modifier
            .fillMaxWidth()
            .alpha(0.55f)
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .semantics { selected = isSelected }
            .clickable(onClick = onToggle)
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alreadyAdded) {
            Box(
                modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Already in playlist",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Checkbox(
                checked = isSelected,
                onCheckedChange = null,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            )
        }

        TrackArtworkThumbnail(
            track = track,
            artworkLoader = albumArtworkLoader,
            size = 44.dp,
            cornerRadius = 8.dp,
            targetSizePx = AlbumArtworkLoader.THUMBNAIL_SIZE_PX,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.artistAlbumLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.formatBadge,
                style = MaterialTheme.typography.labelSmall,
                color = LocalBitPerfectExtendedColors.current.mutedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (alreadyAdded) {
            Text(
                text = "Added",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        } else if (track.durationLabel.isNotEmpty()) {
            Text(
                text = track.durationLabel,
                style = MaterialTheme.typography.labelSmall,
                color = LocalBitPerfectExtendedColors.current.mutedContent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
