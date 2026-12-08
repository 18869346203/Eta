package io.github.mangi.eta.ui.markdown.rich

import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface ChatImageLoadState {
    data object Loading : ChatImageLoadState
    data class Loaded(val bitmap: ImageBitmap) : ChatImageLoadState
    data object Failed : ChatImageLoadState
}

/** Local adapter: no dependency on the donor chat message implementation. */
@Composable
internal fun rememberChatImageState(
    source: String,
    maxDimensionPx: Int = 1600,
    retryNonce: Int = 0,
    referer: String? = null,
    fallbackUrl: String? = null,
): ChatImageLoadState {
    val context = LocalContext.current.applicationContext
    val state by produceState<ChatImageLoadState>(
        ChatImageLoadState.Loading,
        source, listOf(maxDimensionPx, retryNonce, referer, fallbackUrl),
    ) {
        value = ChatImageLoadState.Loading
        val bitmap = withContext(Dispatchers.IO) {
            if (ChatNetworkImageLoader.isHttpUrl(source)) {
                ChatNetworkImageLoader.loadBitmap(
                    context, source, maxDimensionPx, retryNonce > 0, referer, fallbackUrl,
                )
            } else {
                runCatching {
                    val input = when {
                        source.startsWith("content://") ->
                            ImageDecoder.createSource(context.contentResolver, Uri.parse(source))
                        source.startsWith("data:image/") -> {
                            require(source.length <= 16 * 1024 * 1024)
                            val bytes = Base64.decode(source.substringAfter("base64,", ""), Base64.DEFAULT)
                            ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                        }
                        else -> ImageDecoder.createSource(File(source.removePrefix("file://")))
                    }
                    ImageDecoder.decodeBitmap(input) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val limit = maxDimensionPx.coerceAtLeast(256)
                        val scale = maxOf(info.size.width, info.size.height).toFloat() / limit
                        if (scale > 1f) decoder.setTargetSize(
                            (info.size.width / scale).toInt().coerceAtLeast(1),
                            (info.size.height / scale).toInt().coerceAtLeast(1),
                        )
                    }.asImageBitmap()
                }.getOrNull()
            }
        }
        value = bitmap?.let { ChatImageLoadState.Loaded(it) } ?: ChatImageLoadState.Failed
    }
    return state
}
