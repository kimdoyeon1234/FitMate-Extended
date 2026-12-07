package com.fitmate.presentation.workout.pose

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File

internal fun MediaFormat.videoInt(key: String): Int = if (containsKey(key)) getInteger(key) else 0

internal data class PoseVideoInfo(
    val mime: String, val width: Int, val height: Int, val rotation: Int,
    val durationUs: Long?, val declaredFps: Float?
)

internal class PoseVideoDecoder : AutoCloseable {
    private val extractor = MediaExtractor()
    private var codec: MediaCodec? = null
    private val output = MediaCodec.BufferInfo()
    private var inputEnded = false
    private var outputEnded = false
    private var rgb = IntArray(0)

    fun open(file: File): PoseVideoInfo {
        extractor.setDataSource(file.absolutePath)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        } ?: error("영상 트랙이 없습니다.")
        val format = extractor.getTrackFormat(track)
        val mime = checkNotNull(format.getString(MediaFormat.KEY_MIME))
        val info = PoseVideoInfo(
            mime, format.getInteger(MediaFormat.KEY_WIDTH), format.getInteger(MediaFormat.KEY_HEIGHT),
            format.videoInt(MediaFormat.KEY_ROTATION),
            if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else null,
            if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                    .getOrElse { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.takeIf { it > 0f }
            } else null
        )
        require(info.rotation in listOf(0, 90, 180, 270)) { "지원하지 않는 영상 회전입니다." }
        extractor.selectTrack(track)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        return info.also {
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()
        }
    }

    fun next(cancelled: () -> Boolean, frame: (Image, Long, Long, MediaFormat) -> Unit): Boolean {
        val decoder = checkNotNull(codec)
        val started = System.nanoTime()
        while (!outputEnded && !cancelled()) {
            if (!inputEnded) {
                val input = decoder.dequeueInputBuffer(0)
                if (input >= 0) {
                    val buffer = checkNotNull(decoder.getInputBuffer(input))
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    inputEnded = size < 0
                    decoder.queueInputBuffer(input, 0, size.coerceAtLeast(0),
                        if (inputEnded) 0 else extractor.sampleTime,
                        if (inputEnded) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    if (!inputEnded) extractor.advance()
                }
            }
            val index = decoder.dequeueOutputBuffer(output, 5_000)
            if (index >= 0) {
                outputEnded = output.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                try {
                    if (output.size > 0 && output.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        val format = decoder.getOutputFormat(index)
                        checkNotNull(decoder.getOutputImage(index)) { "디코더가 YUV 이미지를 반환하지 않았습니다." }.use {
                            frame(it, output.presentationTimeUs, System.nanoTime() - started, format)
                        }
                        return true
                    }
                } finally {
                    decoder.releaseOutputBuffer(index, false)
                }
            }
            check(System.nanoTime() - started < 10_000_000_000L) { "영상 디코더 출력 대기 초과" }
        }
        return false
    }

    fun copyPixels(image: Image, format: MediaFormat): Bitmap {
        require(image.format == ImageFormat.YUV_420_888) { "8-bit YUV420 디코더 출력이 필요합니다." }
        val crop = image.cropRect
        val width = crop.width()
        val height = crop.height()
        if (rgb.size != width * height) rgb = IntArray(width * height)
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer
        val yBase = yBuffer.position()
        val uBase = uBuffer.position()
        val vBase = vBuffer.position()
        val fullRange = format.videoInt(MediaFormat.KEY_COLOR_RANGE) == MediaFormat.COLOR_RANGE_FULL
        val (kr, kb) = when (format.videoInt(MediaFormat.KEY_COLOR_STANDARD)) {
            MediaFormat.COLOR_STANDARD_BT709 -> 0.2126 to 0.0722
            MediaFormat.COLOR_STANDARD_BT2020 -> 0.2627 to 0.0593
            else -> 0.299 to 0.114
        }
        val kg = 1 - kr - kb
        val redV = 2 * (1 - kr)
        val blueU = 2 * (1 - kb)
        val greenU = kb * blueU / kg
        val greenV = kr * redV / kg
        val chromaScale = if (fullRange) 1.0 else 255.0 / 224
        for (row in 0 until height) {
            val sourceY = crop.top + row
            val yOffset = yBase + sourceY * yPlane.rowStride
            val uOffset = uBase + sourceY / 2 * uPlane.rowStride
            val vOffset = vBase + sourceY / 2 * vPlane.rowStride
            for (column in 0 until width) {
                val sourceX = crop.left + column
                val luma = yBuffer.get(yOffset + sourceX * yPlane.pixelStride).toInt() and 255
                val y = if (fullRange) luma.toDouble() else (luma - 16) * 255.0 / 219
                val u = ((uBuffer.get(uOffset + sourceX / 2 * uPlane.pixelStride).toInt() and 255) - 128) * chromaScale
                val v = ((vBuffer.get(vOffset + sourceX / 2 * vPlane.pixelStride).toInt() and 255) - 128) * chromaScale
                val r = (y + redV * v).toInt().coerceIn(0, 255)
                val g = (y - greenU * u - greenV * v).toInt().coerceIn(0, 255)
                val b = (y + blueU * u).toInt().coerceIn(0, 255)
                rgb[row * width + column] = (255 shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(rgb, width, height, Bitmap.Config.ARGB_8888)
    }

    override fun close() {
        try {
            codec?.release()
        } finally {
            extractor.release()
        }
    }
}

internal fun Bitmap.uprightVideoFrame(rotation: Int): Bitmap =
    if (rotation == 0) this else Bitmap.createBitmap(this, 0, 0, width, height,
        Matrix().apply { postRotate(rotation.toFloat()) }, false)
