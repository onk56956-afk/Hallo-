package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class VideoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    CYBER_PURPLE("Cyber Purple"),
    WARM_SUNSET("Warm Sunset"),
    NOIR_BW("Noir B&W"),
    VIVID_BOOST("Vivid Boost"),
    VINTAGE("Vintage")
}

data class VideoEditConfig(
    val sourceUri: Uri,
    val startMs: Long,
    val endMs: Long,
    val filter: VideoFilterPreset,
    val speedMultiplier: Float,
    val aspectRatio: String, // "9:16" or "16:9"
    val enhanceQuality: Boolean,
    val removeAudio: Boolean,
    val subtitleText: String
)

data class SlideshowSceneInput(
    val bitmap: Bitmap?,
    val overlayText: String,
    val durationSec: Int
)

object VideoExportEngine {

    fun getVideoDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15_000L
        } catch (_: Exception) {
            15_000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun exportEditedVideo(
        context: Context,
        config: VideoEditConfig,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.Main) {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "himanshu_edit_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        val mediaItemBuilder = MediaItem.Builder().setUri(config.sourceUri)
        if (config.endMs > config.startMs && config.startMs >= 0L) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(config.startMs)
                    .setEndPositionMs(config.endMs)
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        val targetRatio = if (config.aspectRatio == "16:9") 16f / 9f else 9f / 16f
        videoEffects.add(
            Presentation.createForAspectRatio(
                targetRatio,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        if (config.enhanceQuality) {
            videoEffects.add(Presentation.createForHeight(1080))
            videoEffects.add(Contrast(0.18f))
        }

        when (config.filter) {
            VideoFilterPreset.ORIGINAL -> Unit
            VideoFilterPreset.CYBER_PURPLE -> {
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.12f)
                        .setGreenScale(0.84f)
                        .setBlueScale(1.28f)
                        .build()
                )
            }
            VideoFilterPreset.WARM_SUNSET -> {
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.22f)
                        .setGreenScale(1.02f)
                        .setBlueScale(0.80f)
                        .build()
                )
            }
            VideoFilterPreset.NOIR_BW -> {
                videoEffects.add(RgbFilter.createGrayscaleFilter())
            }
            VideoFilterPreset.VIVID_BOOST -> {
                videoEffects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(40f)
                        .adjustLightness(4f)
                        .build()
                )
            }
            VideoFilterPreset.VINTAGE -> {
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.15f)
                        .setGreenScale(1.05f)
                        .setBlueScale(0.75f)
                        .build()
                )
                videoEffects.add(Contrast(-0.08f))
            }
        }

        val editedItem = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(config.removeAudio)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()

        suspendCancellableCoroutine { cont ->
            var finished = false
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        onProgress(100)
                        if (cont.isActive) cont.resume(outFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        finished = true
                        if (cont.isActive) cont.resumeWithException(exportException)
                    }
                })
                .build()

            transformer.start(editedItem, outFile.absolutePath)

            val progressJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                val holder = ProgressHolder()
                while (!finished && cont.isActive) {
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress.coerceIn(0, 99))
                    }
                    delay(250L)
                }
            }

            cont.invokeOnCancellation {
                finished = true
                progressJob.cancel()
                transformer.cancel()
            }
        }
    }

    suspend fun renderTypographyReelToMp4(
        context: Context,
        quoteText: String,
        fontResId: Int,
        animationStyle: String,
        bgColorInt: Int,
        accentColorInt: Int,
        textColorInt: Int,
        bpm: Int,
        durationSec: Int = 5,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val width = 720
        val height = 1280
        val fps = 30
        val totalFrames = durationSec * fps
        val typeface = runCatching {
            ResourcesCompat.getFont(context, fontResId)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "himanshu_typo_reel_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        val words = quoteText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColorInt
            textSize = 72f
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorInt
            style = Paint.Style.FILL
        }
        val watermarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textSize = 26f
            this.typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        encodeCanvasFramesToMp4(
            width = width,
            height = height,
            fps = fps,
            totalFrames = totalFrames,
            outFile = outFile,
            onProgress = onProgress
        ) { canvas, frameIndex ->
            val progress = frameIndex.toFloat() / totalFrames.toFloat()
            val timeSec = frameIndex.toFloat() / fps.toFloat()
            val beatFreq = bpm / 60f
            val beatPulse = abs(sin(timeSec * beatFreq * PI)).toFloat()

            // Gradient background
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(bgColorInt, darkenColor(bgColorInt, 0.55f), blendColor(bgColorInt, accentColorInt, 0.28f)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Ambient reactive glow orb
            glowPaint.alpha = (45 + (beatPulse * 65)).toInt().coerceIn(20, 140)
            canvas.drawCircle(width * 0.5f, height * 0.45f, 240f + beatPulse * 70f, glowPaint)

            // Kinetic typography drawing
            canvas.save()
            when (animationStyle) {
                "JUMP" -> {
                    val jumpY = -abs(sin(timeSec * beatFreq * PI * 1.5)).toFloat() * 48f
                    val scale = 1f + beatPulse * 0.08f
                    canvas.translate(width / 2f, height * 0.45f + jumpY)
                    canvas.scale(scale, scale)
                }
                "WORD_POP" -> {
                    val scale = 0.92f + beatPulse * 0.16f
                    canvas.translate(width / 2f, height * 0.45f)
                    canvas.scale(scale, scale)
                }
                "NEON_PULSE" -> {
                    textPaint.setShadowLayer(24f + beatPulse * 20f, 0f, 0f, accentColorInt)
                    canvas.translate(width / 2f, height * 0.45f)
                }
                "SLIDE_UP" -> {
                    val slideOffset = (1f - (progress * 2f).coerceIn(0f, 1f)) * 180f
                    canvas.translate(width / 2f, height * 0.45f + slideOffset)
                }
                else -> {
                    canvas.translate(width / 2f, height * 0.45f)
                }
            }

            val visibleText = when (animationStyle) {
                "TYPEWRITER" -> {
                    val charCount = (quoteText.length * (progress * 1.4f).coerceIn(0.05f, 1f)).toInt()
                    quoteText.take(charCount)
                }
                "WORD_POP" -> {
                    val wordCount = (words.size * (progress * 1.6f).coerceIn(0.1f, 1f)).toInt().coerceAtLeast(1)
                    words.take(wordCount).joinToString(" ")
                }
                else -> quoteText
            }

            val layoutWidth = (width * 0.84f).toInt()
            textPaint.textAlign = Paint.Align.LEFT
            val staticLayout = StaticLayout.Builder.obtain(
                visibleText, 0, visibleText.length, textPaint, layoutWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(10f, 1.1f)
                .build()

            canvas.translate(-layoutWidth / 2f, -staticLayout.height / 2f)
            staticLayout.draw(canvas)
            canvas.restore()

            // Music visualizer bars at bottom
            val barCount = 24
            val barWidth = 12f
            val gap = 12f
            val totalBarsWidth = barCount * barWidth + (barCount - 1) * gap
            val startX = (width - totalBarsWidth) / 2f
            val baseY = height * 0.84f
            glowPaint.alpha = 210
            for (i in 0 until barCount) {
                val wave = abs(sin((timeSec * 4.5) + i * 0.55)).toFloat()
                val barH = 16f + wave * 75f * (0.6f + beatPulse * 0.6f)
                val x = startX + i * (barWidth + gap)
                canvas.drawRoundRect(
                    RectF(x, baseY - barH, x + barWidth, baseY),
                    6f, 6f, glowPaint
                )
            }

            canvas.drawText("HIMANSHU AI • STUDIO REEL", width / 2f, height * 0.92f, watermarkPaint)
        }
        outFile
    }

    suspend fun renderSlideshowVideoToMp4(
        context: Context,
        scenes: List<SlideshowSceneInput>,
        aspectRatio: String,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val isLandscape = aspectRatio == "16:9"
        val width = if (isLandscape) 1280 else 720
        val height = if (isLandscape) 720 else 1280
        val fps = 24
        val safeScenes = if (scenes.isEmpty()) {
            listOf(SlideshowSceneInput(null, "Himanshu AI Video Studio", 4))
        } else scenes
        val totalDurationSec = safeScenes.sumOf { it.durationSec.coerceIn(2, 6) }
        val totalFrames = totalDurationSec * fps

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(outDir, "himanshu_maker_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isLandscape) 44f else 52f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(12f, 0f, 3f, Color.BLACK)
        }
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 16, 8, 36)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF6B2C")
        }

        // Precompute frame offsets per scene
        val sceneRanges = mutableListOf<Pair<IntRange, SlideshowSceneInput>>()
        var cursor = 0
        for (scene in safeScenes) {
            val framesForScene = scene.durationSec.coerceIn(2, 6) * fps
            sceneRanges.add((cursor until (cursor + framesForScene)) to scene)
            cursor += framesForScene
        }

        encodeCanvasFramesToMp4(
            width = width,
            height = height,
            fps = fps,
            totalFrames = totalFrames,
            outFile = outFile,
            onProgress = onProgress
        ) { canvas, frameIndex ->
            val match = sceneRanges.firstOrNull { frameIndex in it.first } ?: sceneRanges.last()
            val range = match.first
            val scene = match.second
            val localProgress = (frameIndex - range.first).toFloat() / (range.last - range.first + 1).coerceAtLeast(1)

            // Background fallback gradient
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.parseColor("#120726"), Color.parseColor("#2E1259"), Color.parseColor("#542110")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Draw scene bitmap with gentle Ken Burns zoom
            scene.bitmap?.let { bmp ->
                val zoom = 1.0f + localProgress * 0.12f
                val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat()
                val canvasRatio = width.toFloat() / height.toFloat()
                val drawW: Float
                val drawH: Float
                if (bmpRatio > canvasRatio) {
                    drawH = height * zoom
                    drawW = drawH * bmpRatio
                } else {
                    drawW = width * zoom
                    drawH = drawW / bmpRatio
                }
                val left = (width - drawW) / 2f
                val top = (height - drawH) / 2f
                canvas.drawBitmap(
                    bmp,
                    Rect(0, 0, bmp.width, bmp.height),
                    RectF(left, top, left + drawW, top + drawH),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
            }

            // Bottom gradient scrim for readable overlay text
            val scrim = Paint().apply {
                shader = LinearGradient(
                    0f, height * 0.55f, 0f, height.toFloat(),
                    Color.TRANSPARENT, Color.argb(220, 10, 4, 24),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), scrim)

            // Caption card
            val layoutWidth = (width * 0.84f).toInt()
            val staticLayout = StaticLayout.Builder.obtain(
                scene.overlayText, 0, scene.overlayText.length, captionPaint, layoutWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()

            val cardTop = height * 0.72f
            val cardBottom = cardTop + staticLayout.height + 44f
            canvas.drawRoundRect(
                RectF(width * 0.06f, cardTop, width * 0.94f, cardBottom),
                28f, 28f, pillPaint
            )
            // Progress bar inside card
            val totalProg = frameIndex.toFloat() / totalFrames.coerceAtLeast(1)
            canvas.drawRoundRect(
                RectF(width * 0.08f, cardBottom - 10f, width * 0.08f + (width * 0.84f * totalProg), cardBottom - 4f),
                4f, 4f, accentPaint
            )

            canvas.save()
            canvas.translate((width - layoutWidth) / 2f, cardTop + 18f)
            staticLayout.draw(canvas)
            canvas.restore()
        }

        outFile
    }

    private fun encodeCanvasFramesToMp4(
        width: Int,
        height: Int,
        fps: Int,
        totalFrames: Int,
        outFile: File,
        onProgress: (Int) -> Unit,
        drawFrame: (Canvas, Int) -> Unit
    ) {
        val mimeType = MediaFormat.MIMETYPE_VIDEO_AVC
        val format = MediaFormat.createVideoFormat(mimeType, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(mimeType)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var encodedFrameIndex = 0L
        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
                codec.signalEndOfInputStream()
            }
            while (true) {
                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (!endOfStream) break
                } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (muxerStarted) throw RuntimeException("Format changed twice")
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outputIndex >= 0) {
                    val encodedData = codec.getOutputBuffer(outputIndex)
                    if (encodedData != null) {
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size != 0 && muxerStarted) {
                            bufferInfo.presentationTimeUs = (encodedFrameIndex * 1_000_000L) / fps
                            encodedFrameIndex++
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        break
                    }
                }
            }
        }

        try {
            for (i in 0 until totalFrames) {
                drainEncoder(false)
                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawFrame(canvas, i)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                if (i % 5 == 0) {
                    onProgress(((i * 95) / totalFrames.coerceAtLeast(1)).coerceIn(1, 95))
                }
            }
            drainEncoder(true)
            onProgress(100)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    suspend fun saveVideoToGallery(context: Context, file: File, displayName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val cleanName = displayName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "himanshu_video" }
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "${cleanName}_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/HimanshuAI")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry")

                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input ->
                        input.copyTo(out)
                    }
                } ?: error("Could not open MediaStore output stream")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
