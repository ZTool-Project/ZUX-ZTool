package com.qimian233.ztool.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import com.qimian233.ztool.R
import java.io.File
import java.io.FileOutputStream

/** Resolves or extracts the tablet bezel overlay and composites user header images inside it. */
object AboutDeviceHeaderFrameProcessor {

    private const val TAG = "HeaderFrameProcessor"
    private const val DEVICE_INFO_DIR = "/etc/deviceinfo"
    private const val DEVICE_IMAGE_PREFIX = "device_image"
    private const val DEVICE_IMAGE_DEFAULT_NAME = "device_image.png"
    private const val CACHE_SUBDIR = "device_info"
    private const val CACHED_FRAME_FILE = "extracted_tablet_frame.png"
    private const val CACHED_FINGERPRINT_FILE = "extracted_tablet_frame.fingerprint"

    fun resolveFrameBitmap(context: Context, extractFromDevice: Boolean): Bitmap? {
        if (extractFromDevice) {
            loadDeviceFrameFromSystem(context)?.let { return it }
        }
        return loadPrebuiltFrame(context)
    }

    fun loadPrebuiltFrame(context: Context): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(
            context.resources,
            R.drawable.about_device_tablet_frame,
            options
        )
    }

    /**
     * Find aligned `device_image*.png` headers under [deviceInfoDir], extract the tablet
     * bezel overlay via [TabletFrameExtractor.extract], and cache the resulting PNG.
     */
    fun loadDeviceFrameFromSystem(
        context: Context,
        deviceInfoDir: File = File(DEVICE_INFO_DIR)
    ): Bitmap? {
        return try {
            if (!deviceInfoDir.isDirectory) {
                Log.w(TAG, "Device info directory missing: ${deviceInfoDir.absolutePath}")
                return null
            }
            val candidateFiles = deviceInfoDir.listFiles { file ->
                file.isFile &&
                    file.canRead() &&
                    file.name.startsWith(DEVICE_IMAGE_PREFIX) &&
                    file.name.endsWith(".png", ignoreCase = true)
            }?.sortedWith(
                compareBy<File> { it.name != DEVICE_IMAGE_DEFAULT_NAME }.thenBy { it.name }
            ) ?: emptyList()

            if (candidateFiles.size < 2) {
                Log.w(
                    TAG,
                    "Need at least 2 readable $DEVICE_IMAGE_PREFIX*.png files in ${deviceInfoDir.absolutePath}, found ${candidateFiles.size}"
                )
                return null
            }

            val fingerprint = candidateFiles.joinToString("|") {
                "${it.name}:${it.length()}:${it.lastModified()}"
            }
            val cacheDir = File(context.cacheDir, CACHE_SUBDIR)
            val cachedPng = File(cacheDir, CACHED_FRAME_FILE)
            val cachedFp = File(cacheDir, CACHED_FINGERPRINT_FILE)
            if (cachedPng.isFile && cachedFp.isFile) {
                val savedFp = runCatching { cachedFp.readText() }.getOrNull()
                if (savedFp == fingerprint) {
                    val cachedBitmap = BitmapFactory.decodeFile(
                        cachedPng.absolutePath,
                        BitmapFactory.Options().apply {
                            inScaled = false
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                    )
                    if (cachedBitmap != null) {
                        return cachedBitmap
                    }
                }
            }

            val decodedImages = ArrayList<RgbaImage>(candidateFiles.size)
            // Decode non-premultiplied so RGB spread and Porter-Duff inversion match straight RGBA pixels.
            val decodeOptions = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inPremultiplied = false
            }
            for (file in candidateFiles) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: continue
                try {
                    val w = bmp.width
                    val h = bmp.height
                    val pixels = IntArray(w * h)
                    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                    decodedImages.add(RgbaImage(w, h, pixels))
                } finally {
                    bmp.recycle()
                }
            }

            val aligned = TabletFrameExtractor.selectAlignedGroup(decodedImages)
            if (aligned.size < 2) {
                Log.w(TAG, "Fewer than 2 aligned $DEVICE_IMAGE_PREFIX*.png headers in ${deviceInfoDir.absolutePath}")
                return null
            }

            val extracted = TabletFrameExtractor.extract(aligned)
            val outBitmap = Bitmap.createBitmap(
                extracted.image.width,
                extracted.image.height,
                Bitmap.Config.ARGB_8888
            )
            outBitmap.setPixels(
                extracted.image.pixels,
                0,
                extracted.image.width,
                0,
                0,
                extracted.image.width,
                extracted.image.height
            )

            writeCacheBestEffort(cacheDir, cachedPng, cachedFp, fingerprint, outBitmap)
            outBitmap
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to extract device bezel from ${deviceInfoDir.absolutePath}", t)
            null
        }
    }

    /** Composite [source] into the inner screen cutout of [frame] using [fitMode]. */
    fun compositeWithFrame(
        source: Bitmap,
        frame: Bitmap,
        fitMode: HeaderFrameFitMode
    ): Bitmap? {
        return try {
            val frameWidth = frame.width
            val frameHeight = frame.height
            val pixels = IntArray(frameWidth * frameHeight)
            frame.getPixels(pixels, 0, frameWidth, 0, 0, frameWidth, frameHeight)

            val innerBox = TabletFrameExtractor.detectInnerBoxFromOverlay(
                RgbaImage(frameWidth, frameHeight, pixels)
            )
            val placement = TabletFrameExtractor.computeImagePlacement(
                srcWidth = source.width,
                srcHeight = source.height,
                innerBox = innerBox,
                fitMode = fitMode
            )

            val output = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            canvas.save()
            canvas.clipRect(
                Rect(
                    innerBox.left,
                    innerBox.top,
                    innerBox.right + 1,
                    innerBox.bottom + 1
                )
            )
            // Fill interior behind letterboxed/pillarboxed images so the screen never shows transparent gaps.
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(
                source,
                null,
                RectF(placement.left, placement.top, placement.right, placement.bottom),
                paint
            )
            canvas.restore()

            canvas.drawBitmap(frame, 0f, 0f, paint)
            output
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to composite header image with tablet frame", t)
            null
        }
    }

    private fun writeCacheBestEffort(
        cacheDir: File,
        cachedPng: File,
        cachedFp: File,
        fingerprint: String,
        bitmap: Bitmap
    ) {
        try {
            if (!cacheDir.exists() && !cacheDir.mkdirs()) return
            val tmpPng = File(cacheDir, "$CACHED_FRAME_FILE.tmp")
            FileOutputStream(tmpPng).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    tmpPng.delete()
                    return
                }
            }
            if (!tmpPng.renameTo(cachedPng)) {
                tmpPng.delete()
                return
            }
            cachedFp.writeText(fingerprint)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to cache extracted device bezel frame", t)
        }
    }
}
