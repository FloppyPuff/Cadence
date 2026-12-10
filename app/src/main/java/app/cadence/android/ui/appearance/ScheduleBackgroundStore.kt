package app.cadence.android.ui.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 课表背景图本地私有存储与静态模糊位图 LRU 缓存。
 *
 * - 选图后自动降采样（最大边 1600px）并保存到 App 私有目录，避免重启后 SAF URI 权限失效；
 * - 按字节（12MB 上限）限制位图缓存并响应系统 `onTrimMemory`，杜绝后台常驻内存堆积；
 * - 缓存单份 320px 降采样基础像素，拖动模糊滑块零重复磁盘解码。
 */
object ScheduleBackgroundStore {

    private const val BG_DIR_NAME = "schedule_backgrounds"
    private const val MAX_STORED_EDGE_PX = 1600
    private const val MAX_CACHE_KB = 12 * 1024

    private data class DownsampledSource(
        val path: String,
        val width: Int,
        val height: Int,
        val pixels: IntArray,
    )

    private val bitmapCache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .toInt()
                .coerceAtLeast(1)
        }
    }

    @Volatile
    private var cachedBlurSource: DownsampledSource? = null

    fun trimMemory() {
        bitmapCache.evictAll()
        cachedBlurSource = null
    }

    suspend fun loadEditableBitmap(
        context: Context,
        sourceUri: Uri?,
        filePath: String?,
    ): Bitmap? = withContext(Dispatchers.IO) {
        when {
            sourceUri != null -> decodeUriToSoftwareBitmap(context, sourceUri)
            !filePath.isNullOrBlank() -> {
                val file = File(filePath)
                if (!file.exists()) return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(filePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_EDGE_PX)
                BitmapFactory.decodeFile(
                    filePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    },
                )
            }
            else -> null
        }
    }

    suspend fun saveCroppedBitmap(
        context: Context,
        source: Bitmap,
        cropRect: IntCropRect,
        scheduleId: Long,
        previousPath: String?,
    ): String? = withContext(Dispatchers.IO) {
        val safeLeft = cropRect.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
        val safeTop = cropRect.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
        val safeWidth = cropRect.width.coerceIn(1, (source.width - safeLeft).coerceAtLeast(1))
        val safeHeight = cropRect.height.coerceIn(1, (source.height - safeTop).coerceAtLeast(1))

        val cropped = runCatching {
            Bitmap.createBitmap(source, safeLeft, safeTop, safeWidth, safeHeight)
        }.getOrNull() ?: return@withContext null

        val dir = File(context.filesDir, BG_DIR_NAME).apply { mkdirs() }
        val outFile = File(dir, "bg_${scheduleId}_${System.currentTimeMillis()}.jpg")
        try {
            FileOutputStream(outFile).use { fos ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
        } finally {
            if (cropped !== source) {
                cropped.recycle()
            }
        }

        deleteBackgroundFile(previousPath)
        trimMemory()
        outFile.absolutePath
    }

    suspend fun importBackgroundFromUri(
        context: Context,
        sourceUri: Uri,
        scheduleId: Long,
        previousPath: String?,
    ): String? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, BG_DIR_NAME).apply { mkdirs() }
        val decoded = decodeUriToSoftwareBitmap(context, sourceUri) ?: return@withContext null

        val outFile = File(dir, "bg_${scheduleId}_${System.currentTimeMillis()}.jpg")
        try {
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
        } finally {
            decoded.recycle()
        }

        // 清理该课表旧背景文件，避免私有目录堆积
        deleteBackgroundFile(previousPath)
        trimMemory()
        outFile.absolutePath
    }

    private fun decodeUriToSoftwareBitmap(context: Context, sourceUri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val fromImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > MAX_STORED_EDGE_PX && w > 0 && h > 0) {
                        val scale = MAX_STORED_EDGE_PX.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            }.getOrNull()
            if (fromImageDecoder != null) return fromImageDecoder
        }

        // API 26-27 或特殊流兜底：先单次拷贝至临时文件再解码，避免重复打开 ContentProvider 流
        val tempFile = File(context.cacheDir, "tmp_bg_${System.currentTimeMillis()}.img")
        return try {
            val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { out -> input.copyTo(out) }
                true
            } ?: false
            if (!copied || !tempFile.exists()) return null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_EDGE_PX)
            BitmapFactory.decodeFile(
                tempFile.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        } catch (_: Throwable) {
            null
        } finally {
            tempFile.delete()
        }
    }

    suspend fun deleteBackgroundFile(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == BG_DIR_NAME) {
                file.delete()
            }
        }
        trimMemory()
    }

    suspend fun loadStaticBackground(
        path: String?,
        blurRadius: Float,
    ): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val quantizedRadius = blurRadius.roundToInt().coerceIn(0, 25)
        val cacheKey = "$path|r=$quantizedRadius"
        bitmapCache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            val file = File(path)
            if (!file.exists()) return@withContext null

            val finalBitmap = if (quantizedRadius > 0) {
                val source = cachedBlurSource?.takeIf { it.path == path } ?: run {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                    val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, 320)
                    val rawBitmap = BitmapFactory.decodeFile(
                        path,
                        BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    ) ?: return@withContext null
                    val w = rawBitmap.width
                    val h = rawBitmap.height
                    val pixels = IntArray(w * h)
                    rawBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    rawBitmap.recycle()
                    DownsampledSource(path = path, width = w, height = h, pixels = pixels).also {
                        cachedBlurSource = it
                    }
                }
                coroutineContext.ensureActive()
                // 将 UI 0..25 滑块值映射到降采样像素半径 1..18
                val pixelRadius = ((quantizedRadius * 0.72f).roundToInt()).coerceIn(1, 18)
                val blurredPixels = FastBitmapBlur.blurArgbPixels(source.pixels, source.width, source.height, pixelRadius)
                coroutineContext.ensureActive()
                Bitmap.createBitmap(blurredPixels, source.width, source.height, Bitmap.Config.ARGB_8888)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, 1280)
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    },
                ) ?: return@withContext null
            }

            finalBitmap.asImageBitmap().also { img ->
                bitmapCache.put(cacheKey, img)
            }
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while ((largest / (sample * 2)) >= maxEdge) {
            sample *= 2
        }
        return sample
    }
}
