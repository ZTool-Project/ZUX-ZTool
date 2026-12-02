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

/** Loads the tablet bezel overlay and composites user header images inside its screen cutout. */
object AboutDeviceHeaderFrameProcessor {

    private const val TAG = "HeaderFrameProcessor"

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
}
