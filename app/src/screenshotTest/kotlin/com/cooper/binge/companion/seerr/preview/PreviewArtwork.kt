package com.cooper.binge.companion.seerr.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import coil3.ColorImage
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.request.ErrorResult
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_ARTWORK_HOST

/**
 * Wraps [content] so a Coil image whose URL the preview data gave (one under [PREVIEW_ARTWORK_HOST]) draws a solid picture of
 * [widthPx] by [heightPx], and any other image, a missing URL included, draws nothing and takes the fallback the page has for it.
 *
 * A frame has no network, so without this a backdrop, poster or portrait never draws and a frame with its artwork equals one without.
 * The design system's `WithPreviewImage` resolves every model, a null one too, so it would paint a portrait the page has none of. Give
 * the size the aspect ratio the real artwork has, so the page crops or letterboxes it as it does a real one.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun WithPreviewArtwork(
    widthPx: Int,
    heightPx: Int,
    content: @Composable () -> Unit,
) {
    val picture = AsyncImagePreviewHandler { ColorImage(PREVIEW_ARTWORK_COLOR, widthPx, heightPx) }
    val handler =
        AsyncImagePreviewHandler { imageLoader, request ->
            if (request.data.toString().startsWith(PREVIEW_ARTWORK_HOST)) {
                picture.handle(imageLoader, request)
            } else {
                AsyncImagePainter.State.Error(null, ErrorResult(null, request, IllegalStateException("No preview artwork")))
            }
        }
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides handler, content = content)
}

/** Opaque slate, the colour the design system's own preview image uses, so a picture reads as artwork beside the theme's plates. */
private const val PREVIEW_ARTWORK_COLOR: Int = 0xFF6E7A8A.toInt()

/** A 16:9 backdrop, as a hub, a title page and a card's still are drawn. */
internal const val BACKDROP_WIDTH_PX = 1280
internal const val BACKDROP_HEIGHT_PX = 720

/** A 2:3 portrait or poster. */
internal const val PORTRAIT_WIDTH_PX = 400
internal const val PORTRAIT_HEIGHT_PX = 600
