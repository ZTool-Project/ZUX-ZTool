package com.qimian233.ztool.data.settings

import kotlin.math.min

/** Fit strategy for placing a user header image inside the tablet bezel screen cutout. */
enum class HeaderFrameFitMode(val prefValue: String) {
    STRETCH("stretch"),
    PROPORTIONAL("proportional");

    companion object {
        fun fromPrefValue(raw: String?): HeaderFrameFitMode =
            entries.firstOrNull { it.prefValue == raw } ?: PROPORTIONAL
    }
}

/** Inclusive pixel bounding box `[left..right, top..bottom]`. */
data class PixelBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left + 1
    val height: Int get() = bottom - top + 1
}

/** Canvas destination coordinates `[left, top, right, bottom)` for drawing the user image. */
data class ImagePlacement(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

/** Straight (non-premultiplied) ARGB_8888 pixel buffer (`0xAARRGGBB`). */
class RgbaImage(
    val width: Int,
    val height: Int,
    val pixels: IntArray
) {
    init {
        require(width > 0 && height > 0) { "Image dimensions must be positive: ${width}x$height" }
        require(pixels.size == width * height) {
            "Pixel buffer size ${pixels.size} does not match ${width}x$height"
        }
    }

    fun alphaAt(x: Int, y: Int): Int = (pixels[y * width + x] ushr 24) and 0xFF
}

/** Geometry helpers for tablet bezel overlays and screen image placement. */
object TabletFrameExtractor {

    /**
     * Detect the inner transparent screen cutout of an RGBA bezel overlay by scanning
     * inward from the outer non-zero alpha bounds across the central 50% of rows/columns.
     */
    fun detectInnerBoxFromOverlay(frame: RgbaImage): PixelBox {
        val w = frame.width
        val h = frame.height

        var ox0 = w
        var oy0 = h
        var ox1 = -1
        var oy1 = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (frame.alphaAt(x, y) > 0) {
                    if (x < ox0) ox0 = x
                    if (x > ox1) ox1 = x
                    if (y < oy0) oy0 = y
                    if (y > oy1) oy1 = y
                }
            }
        }
        require(ox1 >= ox0 && oy1 >= oy0) { "Overlay has an empty alpha channel" }

        val midYStart = oy0 + (oy1 - oy0) / 4
        val midYEnd = oy1 - (oy1 - oy0) / 4
        val midXStart = ox0 + (ox1 - ox0) / 4
        val midXEnd = ox1 - (ox1 - ox0) / 4

        val leftCandidates = ArrayList<Int>(midYEnd - midYStart)
        val rightCandidates = ArrayList<Int>(midYEnd - midYStart)
        for (y in midYStart until midYEnd) {
            val left = (ox0..ox1).firstOrNull { x -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along row $y")
            val right = (ox1 downTo ox0).firstOrNull { x -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along row $y")
            leftCandidates.add(left)
            rightCandidates.add(right)
        }

        val topCandidates = ArrayList<Int>(midXEnd - midXStart)
        val bottomCandidates = ArrayList<Int>(midXEnd - midXStart)
        for (x in midXStart until midXEnd) {
            val top = (oy0..oy1).firstOrNull { y -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along column $x")
            val bottom = (oy1 downTo oy0).firstOrNull { y -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along column $x")
            topCandidates.add(top)
            bottomCandidates.add(bottom)
        }

        val ix0 = medianInt(leftCandidates)
        val ix1 = medianInt(rightCandidates)
        val iy0 = medianInt(topCandidates)
        val iy1 = medianInt(bottomCandidates)
        require(ix0 <= ix1 && iy0 <= iy1) {
            "Invalid detected inner cutout: [$ix0..$ix1, $iy0..$iy1]"
        }
        return PixelBox(ix0, iy0, ix1, iy1)
    }

    /** Compute the target rectangle inside [innerBox] for the given [fitMode]. */
    fun computeImagePlacement(
        srcWidth: Int,
        srcHeight: Int,
        innerBox: PixelBox,
        fitMode: HeaderFrameFitMode
    ): ImagePlacement {
        require(srcWidth > 0 && srcHeight > 0) {
            "Source dimensions must be positive: ${srcWidth}x$srcHeight"
        }
        val boxLeft = innerBox.left.toFloat()
        val boxTop = innerBox.top.toFloat()
        val boxWidth = innerBox.width.toFloat()
        val boxHeight = innerBox.height.toFloat()

        return when (fitMode) {
            HeaderFrameFitMode.STRETCH -> ImagePlacement(
                left = boxLeft,
                top = boxTop,
                right = boxLeft + boxWidth,
                bottom = boxTop + boxHeight
            )
            HeaderFrameFitMode.PROPORTIONAL -> {
                val scale = min(boxWidth / srcWidth.toFloat(), boxHeight / srcHeight.toFloat())
                val drawnWidth = srcWidth.toFloat() * scale
                val drawnHeight = srcHeight.toFloat() * scale
                val offsetX = boxLeft + (boxWidth - drawnWidth) * 0.5f
                val offsetY = boxTop + (boxHeight - drawnHeight) * 0.5f
                ImagePlacement(
                    left = offsetX,
                    top = offsetY,
                    right = offsetX + drawnWidth,
                    bottom = offsetY + drawnHeight
                )
            }
        }
    }

    private fun medianInt(values: List<Int>): Int {
        require(values.isNotEmpty()) { "Cannot compute median of empty list" }
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2
        }
    }
}
