package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToLong

data class PickedVideoMetadata(
    val persistedUri: String,
    val fileName: String,
    val durationSec: Long,
    val fileSizeMb: Double
)

class VideoFrameExtractor(private val context: Context) {

    /**
     * Copies the selected video from the system Photo Picker URI into app-private storage
     * when possible so playback and frame extraction remain reliable across app restarts,
     * without requiring broad storage permissions (Google Play compliant).
     */
    suspend fun importPickedVideo(sourceUri: Uri): PickedVideoMetadata = withContext(Dispatchers.IO) {
        var displayName = "reel_${System.currentTimeMillis()}.mp4"
        var byteSize = 0L

        runCatching {
            context.contentResolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0) byteSize = cursor.getLong(sizeIndex)
                }
            }
        }

        val reelsDir = File(context.filesDir, "reels_media").apply { mkdirs() }
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        val destFile = File(reelsDir, "${System.currentTimeMillis()}_$safeName")

        var finalUriString = sourceUri.toString()
        runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                finalUriString = Uri.fromFile(destFile).toString()
                byteSize = destFile.length()
            }
        }.onFailure {
            Log.w(TAG, "Falling back to content URI directly: ${it.message}")
        }

        val durationSec = extractDurationSeconds(Uri.parse(finalUriString))
        val sizeMb = ((byteSize / (1024.0 * 1024.0)) * 10.0).roundToLong() / 10.0

        PickedVideoMetadata(
            persistedUri = finalUriString,
            fileName = displayName,
            durationSec = durationSec,
            fileSizeMb = sizeMb.coerceAtLeast(0.1)
        )
    }

    suspend fun extractThumbnail(videoUri: String, thumbnailResKey: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            if (videoUri.startsWith("demo://") || !thumbnailResKey.isNullOrBlank()) {
                return@withContext loadBundledSampleBitmap(thumbnailResKey)
            }
            val retriever = MediaMetadataRetriever()
            try {
                setRetrieverDataSource(retriever, Uri.parse(videoUri))
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                frame?.let { scaleDownBitmap(it, 480) }
            } catch (e: Exception) {
                Log.w(TAG, "Thumbnail extraction failed for $videoUri: ${e.message}")
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    /**
     * Extracts up to 2 lightweight keyframe bitmaps from a video for Gemini multimodal analysis.
     * Scaled to <= 512px max dimension so total inline payload stays well under 20MB.
     */
    suspend fun extractKeyframesForAi(videoUri: String, thumbnailResKey: String?): List<Bitmap> =
        withContext(Dispatchers.IO) {
            if (videoUri.startsWith("demo://")) {
                return@withContext listOfNotNull(loadBundledSampleBitmap(thumbnailResKey))
            }
            val retriever = MediaMetadataRetriever()
            val bitmaps = mutableListOf<Bitmap>()
            try {
                setRetrieverDataSource(retriever, Uri.parse(videoUri))
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 4_000L
                val sampleTimesUs = listOf(
                    (durationMs * 0.2f).toLong().coerceAtLeast(300L) * 1000L,
                    (durationMs * 0.65f).toLong().coerceAtLeast(800L) * 1000L
                )
                for (timeUs in sampleTimesUs) {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { bitmaps.add(scaleDownBitmap(it, 512)) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Keyframe extraction failed for $videoUri: ${e.message}")
            } finally {
                runCatching { retriever.release() }
            }
            if (bitmaps.isEmpty() && !thumbnailResKey.isNullOrBlank()) {
                loadBundledSampleBitmap(thumbnailResKey)?.let { bitmaps.add(it) }
            }
            bitmaps
        }

    private fun extractDurationSeconds(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            setRetrieverDataSource(retriever, uri)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            (ms / 1000L).coerceAtLeast(1L)
        } catch (_: Exception) {
            15L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun setRetrieverDataSource(retriever: MediaMetadataRetriever, uri: Uri) {
        if (uri.scheme == "file" && uri.path != null) {
            retriever.setDataSource(uri.path)
        } else {
            retriever.setDataSource(context, uri)
        }
    }

    private fun loadBundledSampleBitmap(resKey: String?): Bitmap? {
        val resId = when (resKey) {
            "img_reel_travel" -> R.drawable.img_reel_travel
            "img_reel_tech" -> R.drawable.img_reel_tech
            else -> R.drawable.img_reel_tech
        }
        return BitmapFactory.decodeResource(context.resources, resId)
            ?.let { scaleDownBitmap(it, 512) }
    }

    private fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (width >= height) {
            targetW = maxDimension
            targetH = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDimension
            targetW = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private companion object {
        const val TAG = "VideoFrameExtractor"
    }
}
