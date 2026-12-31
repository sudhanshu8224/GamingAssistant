package com.example.gamingassistant

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Converts a user-selected gameplay recording into a local frame dataset.
 * This is dataset preparation only; it does not train a policy/model.
 */
object VideoTrainingProcessor {
    data class Result(val directory: File, val frameCount: Int, val durationMs: Long)

    fun prepare(context: Context, uri: Uri, onProgress: (Int) -> Unit = {}): Result {
        val retriever = MediaMetadataRetriever()
        val root = File(context.filesDir, "training").apply { mkdirs() }
        val output = File(root, "session_" + System.currentTimeMillis()).apply { mkdirs() }
        try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            require(duration > 0L) { "Could not read video duration." }
            val interval = 1500L
            val total = min(120, ((duration + interval - 1) / interval).toInt()).coerceAtLeast(1)
            val manifestFrames = JSONArray()
            var saved = 0
            for (index in 0 until total) {
                val timeMs = index * interval
                val bitmap = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                val file = File(output, "frame_%04d.jpg".format(index))
                FileOutputStream(file).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
                }
                bitmap.recycle()
                manifestFrames.put(JSONObject().put("file", file.name).put("timestampMs", timeMs))
                saved++
                onProgress(((index + 1) * 100 / total).coerceIn(0, 100))
            }
            require(saved > 0) { "No frames could be extracted from this video." }
            val manifest = JSONObject()
                .put("formatVersion", 1)
                .put("sourceDurationMs", duration)
                .put("samplingIntervalMs", interval)
                .put("frameCount", saved)
                .put("trainingStatus", "DATASET_PREPARED_NOT_TRAINED")
                .put("frames", manifestFrames)
            File(output, "manifest.json").writeText(manifest.toString(2))
            return Result(output, saved, duration)
        } finally {
            retriever.release()
        }
    }
}
