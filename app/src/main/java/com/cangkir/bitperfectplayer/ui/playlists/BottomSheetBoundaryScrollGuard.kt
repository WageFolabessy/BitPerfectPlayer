package com.cangkir.bitperfectplayer.ui.playlists

/**
 * Consumes downward unconsumed scroll/fling energy (`< 0f`) past the bottom edge of a list inside
 * `ModalBottomSheet` so Material 3 `AnchoredDraggableState` never receives bottom-of-list bounce
 * while upward pull-to-dismiss (`> 0f`) at the top edge keeps working normally.
 */
internal object BottomSheetBoundaryScrollGuard {
    fun consumeBottomPostScrollY(availableY: Float): Float = if (availableY < 0f) availableY else 0f

    fun consumeBottomPostFlingVelocityY(availableVelocityY: Float): Float = if (availableVelocityY < 0f) availableVelocityY else 0f
}
