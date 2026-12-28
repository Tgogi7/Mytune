package com.opentune.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.opentune.data.Http
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.jetbrains.skia.Image as SkiaImage

/**
 * A moving picture in the chat — a GIF, an animated WebP, even a short looping
 * video someone linked — fetched once and played frame by frame, as the phone
 * plays it and as every other listener in the room sees it. A still first frame
 * is shown while it loads, and stays if whatever came isn't one that moves
 * ( Coil's plain [androidx.compose.material3.Icon]-style loading in a bubble
 * showed the first frame and no more: on the computer, what arrived stood
 * still while everyone else's screens moved).
 *
 * Frames are decoded by the FFmpeg the desktop already plays through, at the
 * size the bubble shows them, and cached by their address for as long as the
 * app runs: a GIF sent twice doesn't travel or decode twice.
 */
private const val MAX_GIF_BYTES = 24L * 1024 * 1024
private const val MAX_GIF_FRAMES = 240
private const val MAX_GIF_WIDTH = 480

/** One decoded frame and how long it stays up, in ms. */
private class GifFrame(val bitmap: ImageBitmap, val ms: Long)

private val gifCache = java.util.concurrent.ConcurrentHashMap<String, List<GifFrame>>()

/** The frames of a moving picture at [url], decoded off the UI thread; null while unknown. */
private suspend fun framesOf(url: String): List<GifFrame>? = withContext(Dispatchers.IO) {
    gifCache[url]?.let { return@withContext it }
    val bytes = runCatching {
        // A browser's name, as the phone sends: some picture hosts answer a bare
        // client with nothing. A call timeout, so a host that stops answering
        // doesn't hold the bubble loading for good.
        Http.client.newBuilder().callTimeout(40, java.util.concurrent.TimeUnit.SECONDS).build()
            .newCall(okhttp3.Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android)").build()).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val out = java.io.ByteArrayOutputStream()
            r.body?.byteStream()?.use { s ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    if (out.size() + n > MAX_GIF_BYTES) return@use null
                    out.write(buf, 0, n)
                }
            }
            out.toByteArray()
        }
    }.getOrNull() ?: return@withContext null

    val decoded = runCatching { decodeFrames(bytes) }.getOrNull()
    com.opentune.data.together.JamLog.event(
        "gif",
        if (decoded == null) "a picture at ${url.take(60)} wouldn't decode as a moving one"
        else "${decoded.size} frames decoded from ${url.take(60)}",
    )
    if (decoded != null) gifCache[url] = decoded
    decoded
}

/** The moving picture's own frames: each an [ImageBitmap] with its duration in ms. */
private fun decodeFrames(bytes: ByteArray): List<GifFrame> {
    val f = File.createTempFile("chatgif", ".bin", File(System.getProperty("java.io.tmpdir")))
    try {
        f.writeBytes(bytes)
        val grabber = FFmpegFrameGrabber(f)
        grabber.start()
        try {
            // The frames come raw (javacv's own shape); the converter turns each
            // into the image every other part of this computer draws.
            val converter = org.bytedeco.javacv.Java2DFrameConverter()
            val out = mutableListOf<GifFrame>()
            var stamp = 0L
            while (out.size < MAX_GIF_FRAMES) {
                val frame = grabber.grab() ?: break
                val image = runCatching { converter.convert(frame) }.getOrNull() ?: continue
                val nextMs = frame.timestamp / 1000L // the grabber's clock is µs
                val w = image.width
                val h = image.height
                val scale = if (w > MAX_GIF_WIDTH) MAX_GIF_WIDTH.toFloat() / w else 1f
                val scaled = if (scale < 1f) {
                    val scaledW = (w * scale).toInt().coerceAtLeast(1)
                    val scaledH = (h * scale).toInt().coerceAtLeast(1)
                    java.awt.image.BufferedImage(scaledW, scaledH, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                    .also { img ->
                        val g = img.createGraphics()
                        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                        g.drawImage(image, 0, 0, scaledW, scaledH, null)
                        g.dispose()
                    }
                } else image

                val encoded = java.io.ByteArrayOutputStream()
                runCatching {
                    javax.imageio.ImageIO.write(scaled, "png", encoded)
                    val bitmap = SkiaImage.makeFromEncoded(encoded.toByteArray()).toComposeImageBitmap()
                    val ms = (nextMs - stamp).coerceIn(10L, 400L)
                    out += GifFrame(bitmap, if (out.isEmpty()) 80L else ms)
                    stamp = nextMs
                }
            }
            if (out.isEmpty()) throw IllegalStateException("no frames")
            return out
        } finally {
            runCatching { grabber.stop() }
            runCatching { grabber.release() }
        }
    } finally {
        runCatching { f.delete() }
    }
}

/**
 * The moving picture itself: what's decoded plays at its own pace, starting
 * over when it ends; while it loads (or when it never will) the still first
 * frame — or a plain grey place — holds the bubble's room.
 */
@Composable
internal fun AnimatedGif(url: String, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val frames by produceState<List<GifFrame>?>(null, url) { value = framesOf(url) }
    val at = remember(frames) { mutableIntStateOf(0) }
    val list = frames
    if (list == null || list.isEmpty()) {
        Box(modifier)
        return
    }
    LaunchedEffect(list) {
        while (true) {
            val f = list[at.intValue]
            at.intValue = (at.intValue + 1) % list.size
            delay(f.ms.coerceAtLeast(20L))
        }
    }
    Image(
        bitmap = list[at.intValue].bitmap,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

/** A chat bubble's GIF: moving, as tall as a sticker and no larger, so a chat of them still reads. */
@Composable
internal fun AnimatedGifBubble(url: String, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(max = 148.dp).aspectRatio(1.35f).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        AnimatedGif(url, Modifier.matchParentSize(), contentDescription = com.opentune.i18n.Tr.t("GIF"))
    }
}
