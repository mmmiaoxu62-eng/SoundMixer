package com.soundmixer.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Manages app-private custom slider photo & hand-drawn PNG assets with strict low-RAM discipline:
 * - Imported photos are decoded via API 29+ ImageDecoder (EXIF-aware) directly at slider scale (~216x640px)
 *   so multi-megapixel gallery photos are NEVER allocated full-size in memory.
 * - Hand drawings render vector strokes onto a compact transparent 240x720 PNG.
 * - In-memory Bitmap cache is immediately evicted by trimBackgroundMemory() when the overlay hides or
 *   MainActivity stops, keeping background RAM increase at 0 KB.
 */
class CustomSliderAssets(private val context: Context) {

    private val lock = Any()
    private var cachedPhotoVersion: Long = -1L
    private var cachedPhoto: Bitmap? = null
    private var cachedDrawingVersion: Long = -1L
    private var cachedDrawing: Bitmap? = null

    private fun assetsDir(): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
    private fun photoFile(): File = File(assetsDir(), PHOTO_FILE)
    private fun drawingFile(): File = File(assetsDir(), DRAWING_FILE)

    fun evictMemoryCache() {
        synchronized(lock) {
            cachedPhoto = null
            cachedPhotoVersion = -1L
            cachedDrawing = null
            cachedDrawingVersion = -1L
        }
    }

    suspend fun importPhotoFromUri(uri: Uri): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val srcW = info.size.width.coerceAtLeast(1)
                val srcH = info.size.height.coerceAtLeast(1)
                val scale = max(
                    TARGET_PHOTO_W.toFloat() / srcW.toFloat(),
                    TARGET_PHOTO_H.toFloat() / srcH.toFloat(),
                ).coerceAtMost(1.0f)
                val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
                val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(targetW, targetH)
            }

            val cropped = centerCropToAspect(decoded, TARGET_PHOTO_W, TARGET_PHOTO_H)
            if (cropped !== decoded) {
                decoded.recycle()
            }

            val outFile = photoFile()
            FileOutputStream(outFile).use { fos ->
                cropped.compress(Bitmap.CompressFormat.PNG, 92, fos)
                fos.flush()
            }
            val version = System.currentTimeMillis()
            synchronized(lock) {
                cachedPhoto = cropped
                cachedPhotoVersion = version
            }
            version
        }.onFailure { err ->
            Log.w(TAG, "Failed to import custom slider photo: ${err.message}")
        }.getOrNull()
    }

    suspend fun saveDrawingStrokes(
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
    ): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = Bitmap.createBitmap(
                TARGET_DRAWING_W,
                TARGET_DRAWING_H,
                Bitmap.Config.ARGB_8888,
            )
            bitmap.eraseColor(Color.TRANSPARENT)
            val canvas = Canvas(bitmap)

            if (keepExistingBase && drawingFile().exists()) {
                val prev = BitmapFactory.decodeFile(drawingFile().absolutePath)
                if (prev != null) {
                    val scaled = Bitmap.createScaledBitmap(prev, TARGET_DRAWING_W, TARGET_DRAWING_H, true)
                    canvas.drawBitmap(scaled, 0f, 0f, null)
                    if (scaled !== prev) scaled.recycle()
                    prev.recycle()
                }
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            for (stroke in strokes) {
                if (stroke.points.isEmpty()) continue
                paint.strokeWidth = (stroke.widthRatio * TARGET_DRAWING_W).coerceIn(3f, 56f)
                if (stroke.isEraser) {
                    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    paint.color = Color.TRANSPARENT
                } else {
                    paint.xfermode = null
                    paint.color = stroke.colorArgb.toInt()
                }

                if (stroke.points.size == 1) {
                    val p = stroke.points.first()
                    val cx = p.x * TARGET_DRAWING_W
                    val cy = p.y * TARGET_DRAWING_H
                    canvas.drawPoint(cx, cy, paint)
                } else {
                    val path = Path()
                    val first = stroke.points.first()
                    var prevX = first.x * TARGET_DRAWING_W
                    var prevY = first.y * TARGET_DRAWING_H
                    path.moveTo(prevX, prevY)
                    for (i in 1 until stroke.points.size) {
                        val curr = stroke.points[i]
                        val currX = curr.x * TARGET_DRAWING_W
                        val currY = curr.y * TARGET_DRAWING_H
                        val midX = (prevX + currX) / 2f
                        val midY = (prevY + currY) / 2f
                        path.quadTo(prevX, prevY, midX, midY)
                        prevX = currX
                        prevY = currY
                    }
                    path.lineTo(prevX, prevY)
                    canvas.drawPath(path, paint)
                }
            }

            val outFile = drawingFile()
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                fos.flush()
            }
            val version = System.currentTimeMillis()
            synchronized(lock) {
                cachedDrawing = bitmap
                cachedDrawingVersion = version
            }
            version
        }.onFailure { err ->
            Log.w(TAG, "Failed to save custom slider drawing: ${err.message}")
        }.getOrNull()
    }

    suspend fun clearPhoto() = withContext(Dispatchers.IO) {
        runCatching { photoFile().delete() }
        synchronized(lock) {
            cachedPhoto = null
            cachedPhotoVersion = -1L
        }
    }

    suspend fun clearDrawing() = withContext(Dispatchers.IO) {
        runCatching { drawingFile().delete() }
        synchronized(lock) {
            cachedDrawing = null
            cachedDrawingVersion = -1L
        }
    }

    suspend fun loadPhotoBitmap(expectedVersion: Long): Bitmap? {
        synchronized(lock) {
            val existing = cachedPhoto
            if (existing != null && !existing.isRecycled && cachedPhotoVersion == expectedVersion) {
                return existing
            }
        }
        return withContext(Dispatchers.IO) {
            val file = photoFile()
            if (!file.exists()) return@withContext null
            val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            synchronized(lock) {
                cachedPhoto = decoded
                cachedPhotoVersion = expectedVersion
            }
            decoded
        }
    }

    suspend fun loadDrawingBitmap(expectedVersion: Long): Bitmap? {
        synchronized(lock) {
            val existing = cachedDrawing
            if (existing != null && !existing.isRecycled && cachedDrawingVersion == expectedVersion) {
                return existing
            }
        }
        return withContext(Dispatchers.IO) {
            val file = drawingFile()
            if (!file.exists()) return@withContext null
            val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            synchronized(lock) {
                cachedDrawing = decoded
                cachedDrawingVersion = expectedVersion
            }
            decoded
        }
    }

    private fun centerCropToAspect(src: Bitmap, outW: Int, outH: Int): Bitmap {
        val targetAspect = outW.toFloat() / outH.toFloat()
        val srcAspect = src.width.toFloat() / src.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (srcAspect > targetAspect) {
            cropH = src.height
            cropW = (src.height * targetAspect).roundToInt().coerceIn(1, src.width)
        } else {
            cropW = src.width
            cropH = (src.width / targetAspect).roundToInt().coerceIn(1, src.height)
        }
        val x = ((src.width - cropW) / 2).coerceAtLeast(0)
        val y = ((src.height - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(src, x, y, cropW, cropH)
        val finalW = cropW.coerceAtMost(outW)
        val finalH = cropH.coerceAtMost(outH)
        if (cropped.width == finalW && cropped.height == finalH) {
            return cropped
        }
        val scaled = Bitmap.createScaledBitmap(cropped, finalW, finalH, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    companion object {
        private const val TAG = "CustomSliderAssets"
        private const val DIR_NAME = "custom_slider"
        private const val PHOTO_FILE = "photo.png"
        private const val DRAWING_FILE = "drawing.png"
        private const val TARGET_PHOTO_W = 216
        private const val TARGET_PHOTO_H = 640
        private const val TARGET_DRAWING_W = 240
        private const val TARGET_DRAWING_H = 720
    }
}
