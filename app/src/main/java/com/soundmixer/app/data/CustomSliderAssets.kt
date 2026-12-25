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
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Per-skin custom slider asset storage (slider photo, slider hand drawing, thumb avatar photo,
 * thumb hand-drawn charm) with strict low-RAM & zero-background-battery discipline:
 * - Decoded via API 29+ ImageDecoder directly at slider/thumb scale (never full megapixel images).
 * - Bounded in-memory LruCache(16) immediately wiped by evictMemoryCache() whenever the overlay
 *   closes or MainActivity stops (0 KB persistent background RAM).
 * - Seamlessly falls back to legacy v2.1.0 flat files for skinId="default".
 */
class CustomSliderAssets(private val context: Context) {

    private val cache = LruCache<String, Bitmap>(16)

    private fun rootDir(): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun safeId(skinId: String): String =
        skinId.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { CustomSliderSkin.DEFAULT_SKIN_ID }

    private fun skinDir(skinId: String): File = File(rootDir(), safeId(skinId)).apply { mkdirs() }

    private fun resolveFile(skinId: String, fileName: String): File {
        val scoped = File(skinDir(skinId), fileName)
        if (scoped.exists()) return scoped
        // Backward compatibility with v2.1.0 single-skin flat directory
        if (skinId == CustomSliderSkin.DEFAULT_SKIN_ID) {
            val legacy = File(rootDir(), fileName)
            if (legacy.exists()) return legacy
        }
        return scoped
    }

    private fun cacheKey(skinId: String, kind: String, version: Long): String =
        "${safeId(skinId)}:$kind:$version"

    fun evictMemoryCache() {
        cache.evictAll()
    }

    suspend fun deleteSkinAssets(skinId: String) = withContext(Dispatchers.IO) {
        runCatching { skinDir(skinId).deleteRecursively() }
        evictMemoryCache()
    }

    suspend fun duplicateSkinAssets(fromSkinId: String, toSkinId: String) = withContext(Dispatchers.IO) {
        val names = listOf(PHOTO_FILE, DRAWING_FILE, THUMB_PHOTO_FILE, THUMB_DRAWING_FILE)
        val dstDir = skinDir(toSkinId)
        for (name in names) {
            val src = resolveFile(fromSkinId, name)
            if (src.exists()) {
                runCatching { src.copyTo(File(dstDir, name), overwrite = true) }
            }
        }
    }

    // --- Slider Body Photo ---

    suspend fun importPhotoFromUri(skinId: String, uri: Uri): Long? =
        importScaledImage(
            skinId = skinId,
            uri = uri,
            fileName = PHOTO_FILE,
            targetW = TARGET_PHOTO_W,
            targetH = TARGET_PHOTO_H,
            cacheKind = KIND_PHOTO,
        )

    suspend fun clearPhoto(skinId: String) = clearAsset(skinId, PHOTO_FILE)

    suspend fun loadPhotoBitmap(skinId: String, expectedVersion: Long): Bitmap? =
        loadAsset(skinId, PHOTO_FILE, KIND_PHOTO, expectedVersion)

    // --- Slider Body Hand Drawing ---

    suspend fun saveDrawingStrokes(
        skinId: String,
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
    ): Long? = saveVectorCanvas(
        skinId = skinId,
        strokes = strokes,
        keepExistingBase = keepExistingBase,
        fileName = DRAWING_FILE,
        targetW = TARGET_DRAWING_W,
        targetH = TARGET_DRAWING_H,
        cacheKind = KIND_DRAWING,
    )

    suspend fun clearDrawing(skinId: String) = clearAsset(skinId, DRAWING_FILE)

    suspend fun loadDrawingBitmap(skinId: String, expectedVersion: Long): Bitmap? =
        loadAsset(skinId, DRAWING_FILE, KIND_DRAWING, expectedVersion)

    // --- Thumb Avatar Photo (推杆头像) ---

    suspend fun importThumbPhotoFromUri(skinId: String, uri: Uri): Long? =
        importScaledImage(
            skinId = skinId,
            uri = uri,
            fileName = THUMB_PHOTO_FILE,
            targetW = TARGET_THUMB_PHOTO_SIZE,
            targetH = TARGET_THUMB_PHOTO_SIZE,
            cacheKind = KIND_THUMB_PHOTO,
        )

    suspend fun clearThumbPhoto(skinId: String) = clearAsset(skinId, THUMB_PHOTO_FILE)

    suspend fun loadThumbPhotoBitmap(skinId: String, expectedVersion: Long): Bitmap? =
        loadAsset(skinId, THUMB_PHOTO_FILE, KIND_THUMB_PHOTO, expectedVersion)

    // --- Thumb Hand-Drawn Charm (推杆手绘挂件) ---

    suspend fun saveThumbDrawingStrokes(
        skinId: String,
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
    ): Long? = saveVectorCanvas(
        skinId = skinId,
        strokes = strokes,
        keepExistingBase = keepExistingBase,
        fileName = THUMB_DRAWING_FILE,
        targetW = TARGET_THUMB_DRAWING_SIZE,
        targetH = TARGET_THUMB_DRAWING_SIZE,
        cacheKind = KIND_THUMB_DRAWING,
    )

    suspend fun clearThumbDrawing(skinId: String) = clearAsset(skinId, THUMB_DRAWING_FILE)

    suspend fun loadThumbDrawingBitmap(skinId: String, expectedVersion: Long): Bitmap? =
        loadAsset(skinId, THUMB_DRAWING_FILE, KIND_THUMB_DRAWING, expectedVersion)

    // --- Shared Low-RAM Helpers ---

    private suspend fun importScaledImage(
        skinId: String,
        uri: Uri,
        fileName: String,
        targetW: Int,
        targetH: Int,
        cacheKind: String,
    ): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val srcW = info.size.width.coerceAtLeast(1)
                val srcH = info.size.height.coerceAtLeast(1)
                // Keep enough resolution for crisp 1x–3x framing without allocating megapixels
                val scale = max(
                    targetW.toFloat() / srcW.toFloat(),
                    targetH.toFloat() / srcH.toFloat(),
                ).coerceAtMost(1.0f)
                decoder.setTargetSize(
                    (srcW * scale).roundToInt().coerceAtLeast(1),
                    (srcH * scale).roundToInt().coerceAtLeast(1),
                )
            }

            val finalBitmap = if (targetW == targetH) {
                centerCropToAspect(decoded, targetW, targetH)
            } else {
                // Keep slightly wider aspect margin when photo framing pan/zoom is used
                val maxW = (targetW * 1.45f).roundToInt()
                val maxH = (targetH * 1.15f).roundToInt()
                if (decoded.width > maxW || decoded.height > maxH) {
                    val ratio = minOf(maxW.toFloat() / decoded.width, maxH.toFloat() / decoded.height)
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                        (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                        true,
                    )
                } else {
                    decoded
                }
            }
            if (finalBitmap !== decoded) decoded.recycle()

            val outFile = File(skinDir(skinId), fileName)
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
                fos.flush()
            }
            val version = System.currentTimeMillis()
            cache.put(cacheKey(skinId, cacheKind, version), finalBitmap)
            version
        }.onFailure { err ->
            Log.w(TAG, "Failed to import $fileName: ${err.message}")
        }.getOrNull()
    }

    private suspend fun saveVectorCanvas(
        skinId: String,
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
        fileName: String,
        targetW: Int,
        targetH: Int,
        cacheKind: String,
    ): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.TRANSPARENT)
            val canvas = Canvas(bitmap)

            val existingFile = resolveFile(skinId, fileName)
            if (keepExistingBase && existingFile.exists()) {
                val prev = BitmapFactory.decodeFile(existingFile.absolutePath)
                if (prev != null) {
                    val scaled = Bitmap.createScaledBitmap(prev, targetW, targetH, true)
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
                paint.strokeWidth = (stroke.widthRatio * targetW).coerceIn(3f, 56f)
                if (stroke.isEraser) {
                    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    paint.color = Color.TRANSPARENT
                } else {
                    paint.xfermode = null
                    paint.color = stroke.colorArgb.toInt()
                }

                if (stroke.points.size == 1) {
                    val p = stroke.points.first()
                    canvas.drawPoint(p.x * targetW, p.y * targetH, paint)
                } else {
                    val path = Path()
                    val first = stroke.points.first()
                    var prevX = first.x * targetW
                    var prevY = first.y * targetH
                    path.moveTo(prevX, prevY)
                    for (i in 1 until stroke.points.size) {
                        val curr = stroke.points[i]
                        val currX = curr.x * targetW
                        val currY = curr.y * targetH
                        path.quadTo(prevX, prevY, (prevX + currX) / 2f, (prevY + currY) / 2f)
                        prevX = currX
                        prevY = currY
                    }
                    path.lineTo(prevX, prevY)
                    canvas.drawPath(path, paint)
                }
            }

            val outFile = File(skinDir(skinId), fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                fos.flush()
            }
            val version = System.currentTimeMillis()
            cache.put(cacheKey(skinId, cacheKind, version), bitmap)
            version
        }.onFailure { err ->
            Log.w(TAG, "Failed to save $fileName: ${err.message}")
        }.getOrNull()
    }

    private suspend fun clearAsset(skinId: String, fileName: String) = withContext(Dispatchers.IO) {
        runCatching { File(skinDir(skinId), fileName).delete() }
        if (skinId == CustomSliderSkin.DEFAULT_SKIN_ID) {
            runCatching { File(rootDir(), fileName).delete() }
        }
        cache.evictAll()
    }

    private suspend fun loadAsset(
        skinId: String,
        fileName: String,
        cacheKind: String,
        expectedVersion: Long,
    ): Bitmap? {
        val key = cacheKey(skinId, cacheKind, expectedVersion)
        cache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = resolveFile(skinId, fileName)
            if (!file.exists()) return@withContext null
            val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            if (decoded != null) {
                cache.put(key, decoded)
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
        private const val THUMB_PHOTO_FILE = "thumb_photo.png"
        private const val THUMB_DRAWING_FILE = "thumb_drawing.png"

        private const val KIND_PHOTO = "photo"
        private const val KIND_DRAWING = "drawing"
        private const val KIND_THUMB_PHOTO = "thumb_photo"
        private const val KIND_THUMB_DRAWING = "thumb_drawing"

        private const val TARGET_PHOTO_W = 240
        private const val TARGET_PHOTO_H = 660
        private const val TARGET_DRAWING_W = 240
        private const val TARGET_DRAWING_H = 720
        private const val TARGET_THUMB_PHOTO_SIZE = 128
        private const val TARGET_THUMB_DRAWING_SIZE = 144
    }
}
