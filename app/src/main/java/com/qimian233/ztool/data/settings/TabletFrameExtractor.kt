package com.qimian233.ztool.data.settings

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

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

/** Detected canvas, outer bezel bounds, inner viewport bounds, and bezel RGB color (`0x00RRGGBB`). */
data class FrameGeometry(
    val canvasWidth: Int,
    val canvasHeight: Int,
    val outerBox: PixelBox,
    val innerBox: PixelBox,
    val bezelRgb: Int
)

/** Extracted RGBA bezel overlay paired with its detected [FrameGeometry]. */
data class ExtractedFrame(
    val image: RgbaImage,
    val geometry: FrameGeometry
)

/** Extracts transparent-cutout tablet bezel overlays and computes image placement geometry. */
object TabletFrameExtractor {

    private const val CORNER_PATCH_OFFSET = 4
    private const val MIN_PATCH_CONTRAST = 30.0
    private const val MIN_CHANNEL_DIFF = 20.0
    private const val MIN_CORNER_ALPHA = 0.02
    private const val MAX_RECONSTRUCTION_ERROR = 4.0

    /**
     * Select aligned images sharing `(width, height)` and identical alpha channel.
     * Prefers the group containing index 0 if size >= 2, else the largest group with size >= 2.
     */
    fun selectAlignedGroup(images: List<RgbaImage>): List<RgbaImage> {
        if (images.size < 2) return emptyList()
        val groups = ArrayList<MutableList<RgbaImage>>()
        for (img in images) {
            val match = groups.firstOrNull { group ->
                val ref = group[0]
                ref.width == img.width && ref.height == img.height && hasSameAlpha(ref, img)
            }
            if (match != null) {
                match.add(img)
            } else {
                groups.add(mutableListOf(img))
            }
        }
        val firstGroup = groups[0]
        if (firstGroup.size >= 2) return firstGroup
        return groups.filter { it.size >= 2 }.maxByOrNull { it.size } ?: emptyList()
    }

    /**
     * Extract an RGBA bezel overlay from >= 2 aligned header images differing in screen wallpaper.
     * Ports the 4-stage algorithm in `tools/extract_tablet_frame.py`.
     */
    fun extract(images: List<RgbaImage>): ExtractedFrame {
        require(images.size >= 2) {
            "At least 2 aligned header images are required, got ${images.size}"
        }
        val ref = images[0]
        for (i in 1 until images.size) {
            val other = images[i]
            require(other.width == ref.width && other.height == ref.height) {
                "Dimension mismatch at image $i: ${other.width}x${other.height} != ${ref.width}x${ref.height}"
            }
            require(hasSameAlpha(ref, other)) {
                "Alpha channel mismatch at image $i"
            }
        }

        val rgbSpread = computeRgbSpread(images)
        val geom = detectFrameGeometry(images, rgbSpread)

        val outPixels = ref.pixels.copyOf()
        val w = ref.width
        for (y in geom.innerBox.top..geom.innerBox.bottom) {
            val rowStart = y * w
            for (x in geom.innerBox.left..geom.innerBox.right) {
                outPixels[rowStart + x] = 0
            }
        }

        recoverInnerCorners(images, rgbSpread, geom, outPixels)
        return ExtractedFrame(RgbaImage(w, ref.height, outPixels), geom)
    }

    /**
     * Detect the inner transparent screen cutout of an RGBA bezel overlay by scanning
     * inward from the outer non-zero alpha bounds across the central 50% of rows/columns.
     */
    fun detectInnerBoxFromOverlay(frame: RgbaImage): PixelBox {
        val w = frame.width
        val h = frame.height
        val outer = findOuterAlphaBox(frame)

        val midYStart = outer.top + (outer.bottom - outer.top) / 4
        val midYEnd = outer.bottom - (outer.bottom - outer.top) / 4
        val midXStart = outer.left + (outer.right - outer.left) / 4
        val midXEnd = outer.right - (outer.right - outer.left) / 4

        val leftCandidates = ArrayList<Int>(max(1, midYEnd - midYStart))
        val rightCandidates = ArrayList<Int>(max(1, midYEnd - midYStart))
        for (y in midYStart until midYEnd) {
            val left = (outer.left..outer.right).firstOrNull { x -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along row $y")
            val right = (outer.right downTo outer.left).firstOrNull { x -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along row $y")
            leftCandidates.add(left)
            rightCandidates.add(right)
        }

        val topCandidates = ArrayList<Int>(max(1, midXEnd - midXStart))
        val bottomCandidates = ArrayList<Int>(max(1, midXEnd - midXStart))
        for (x in midXStart until midXEnd) {
            val top = (outer.top..outer.bottom).firstOrNull { y -> frame.alphaAt(x, y) == 0 }
                ?: error("No transparent screen interior along column $x")
            val bottom = (outer.bottom downTo outer.top).firstOrNull { y -> frame.alphaAt(x, y) == 0 }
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

    private fun hasSameAlpha(a: RgbaImage, b: RgbaImage): Boolean {
        val pa = a.pixels
        val pb = b.pixels
        for (i in pa.indices) {
            if ((pa[i] ushr 24) != (pb[i] ushr 24)) return false
        }
        return true
    }

    private fun findOuterAlphaBox(image: RgbaImage): PixelBox {
        val w = image.width
        val h = image.height
        var ox0 = w
        var oy0 = h
        var ox1 = -1
        var oy1 = -1
        for (y in 0 until h) {
            val rowStart = y * w
            for (x in 0 until w) {
                if ((image.pixels[rowStart + x] ushr 24) > 0) {
                    if (x < ox0) ox0 = x
                    if (x > ox1) ox1 = x
                    if (y < oy0) oy0 = y
                    if (y > oy1) oy1 = y
                }
            }
        }
        require(ox1 >= ox0 && oy1 >= oy0) { "Input images have an empty alpha channel" }
        return PixelBox(ox0, oy0, ox1, oy1)
    }

    private fun computeRgbSpread(images: List<RgbaImage>): IntArray {
        val count = images[0].pixels.size
        val spread = IntArray(count)
        for (i in 0 until count) {
            var minR = 255
            var maxR = 0
            var minG = 255
            var maxG = 0
            var minB = 255
            var maxB = 0
            for (img in images) {
                val px = img.pixels[i]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (r < minR) minR = r
                if (r > maxR) maxR = r
                if (g < minG) minG = g
                if (g > maxG) maxG = g
                if (b < minB) minB = b
                if (b > maxB) maxB = b
            }
            spread[i] = maxOf(maxR - minR, maxG - minG, maxB - minB)
        }
        return spread
    }

    private fun detectFrameGeometry(images: List<RgbaImage>, rgbSpread: IntArray): FrameGeometry {
        val ref = images[0]
        val w = ref.width
        val h = ref.height
        val outer = findOuterAlphaBox(ref)

        val midYStart = outer.top + (outer.bottom - outer.top) / 4
        val midYEnd = outer.bottom - (outer.bottom - outer.top) / 4
        val midXStart = outer.left + (outer.right - outer.left) / 4
        val midXEnd = outer.right - (outer.right - outer.left) / 4

        val leftCandidates = ArrayList<Int>(max(1, midYEnd - midYStart))
        val rightCandidates = ArrayList<Int>(max(1, midYEnd - midYStart))
        for (y in midYStart until midYEnd) {
            val rowStart = y * w
            val left = (outer.left..outer.right).firstOrNull { x -> rgbSpread[rowStart + x] > 0 }
                ?: error("No screen variance found along row $y")
            val right = (outer.right downTo outer.left).firstOrNull { x -> rgbSpread[rowStart + x] > 0 }
                ?: error("No screen variance found along row $y")
            leftCandidates.add(left)
            rightCandidates.add(right)
        }

        val topCandidates = ArrayList<Int>(max(1, midXEnd - midXStart))
        val bottomCandidates = ArrayList<Int>(max(1, midXEnd - midXStart))
        for (x in midXStart until midXEnd) {
            val top = (outer.top..outer.bottom).firstOrNull { y -> rgbSpread[y * w + x] > 0 }
                ?: error("No screen variance found along column $x")
            val bottom = (outer.bottom downTo outer.top).firstOrNull { y -> rgbSpread[y * w + x] > 0 }
                ?: error("No screen variance found along column $x")
            topCandidates.add(top)
            bottomCandidates.add(bottom)
        }

        val ix0 = medianInt(leftCandidates)
        val ix1 = medianInt(rightCandidates)
        val iy0 = medianInt(topCandidates)
        val iy1 = medianInt(bottomCandidates)
        require(ix0 <= ix1 && iy0 <= iy1) {
            "Invalid detected inner viewport: [$ix0..$ix1, $iy0..$iy1]"
        }

        for (y in 0 until h) {
            val rowStart = y * w
            val insideY = y in iy0..iy1
            for (x in 0 until w) {
                if (!(insideY && x in ix0..ix1) && rgbSpread[rowStart + x] > 0) {
                    throw IllegalArgumentException(
                        "Pixels outside detected inner viewport differ across inputs; inputs may not be aligned"
                    )
                }
            }
        }

        val sampleR = ArrayList<Int>()
        val sampleG = ArrayList<Int>()
        val sampleB = ArrayList<Int>()
        fun addSample(x: Int, y: Int) {
            val px = ref.pixels[y * w + x]
            sampleR.add((px ushr 16) and 0xFF)
            sampleG.add((px ushr 8) and 0xFF)
            sampleB.add(px and 0xFF)
        }

        if (iy0 > 0) {
            for (x in midXStart until midXEnd) addSample(x, iy0 - 1)
        }
        if (iy1 + 1 < h) {
            for (x in midXStart until midXEnd) addSample(x, iy1 + 1)
        }
        if (ix0 > 0) {
            for (y in midYStart until midYEnd) addSample(ix0 - 1, y)
        }
        if (ix1 + 1 < w) {
            for (y in midYStart until midYEnd) addSample(ix1 + 1, y)
        }
        require(sampleR.isNotEmpty()) { "Could not sample bezel edges around inner viewport" }

        val bezelRgb = (medianInt(sampleR) shl 16) or
            (medianInt(sampleG) shl 8) or
            medianInt(sampleB)
        return FrameGeometry(
            canvasWidth = w,
            canvasHeight = h,
            outerBox = outer,
            innerBox = PixelBox(ix0, iy0, ix1, iy1),
            bezelRgb = bezelRgb
        )
    }

    private fun selectCornerReference(
        images: List<RgbaImage>,
        bezelR: Double,
        bezelG: Double,
        bezelB: Double,
        cy: Int,
        dy: Int,
        cx: Int,
        dx: Int
    ): Pair<Int, DoubleArray> {
        val w = images[0].width
        val h = images[0].height
        val ry = (cy + dy * CORNER_PATCH_OFFSET).coerceIn(1, h - 2)
        val rx = (cx + dx * CORNER_PATCH_OFFSET).coerceIn(1, w - 2)

        var bestIdx = -1
        var bestStd = Double.POSITIVE_INFINITY
        var bestBg = DoubleArray(3)

        val patchR = IntArray(9)
        val patchG = IntArray(9)
        val patchB = IntArray(9)

        for (idx in images.indices) {
            val pixels = images[idx].pixels
            var p = 0
            for (py in (ry - 1)..(ry + 1)) {
                val rowStart = py * w
                for (px in (rx - 1)..(rx + 1)) {
                    val color = pixels[rowStart + px]
                    patchR[p] = (color ushr 16) and 0xFF
                    patchG[p] = (color ushr 8) and 0xFF
                    patchB[p] = color and 0xFF
                    p++
                }
            }

            val spatialStd = (channelStd(patchR) + channelStd(patchG) + channelStd(patchB)) / 3.0
            val bgR = patchR.sorted()[4].toDouble()
            val bgG = patchG.sorted()[4].toDouble()
            val bgB = patchB.sorted()[4].toDouble()
            val contrast = maxOf(abs(bgR - bezelR), abs(bgG - bezelG), abs(bgB - bezelB))

            if (contrast > MIN_PATCH_CONTRAST && spatialStd < bestStd) {
                bestStd = spatialStd
                bestIdx = idx
                bestBg = doubleArrayOf(bgR, bgG, bgB)
            }
        }

        require(bestIdx >= 0) {
            "No input image provides sufficient contrast at corner ($cx, $cy)"
        }
        return bestIdx to bestBg
    }

    private fun recoverInnerCorners(
        images: List<RgbaImage>,
        rgbSpread: IntArray,
        geom: FrameGeometry,
        outPixels: IntArray
    ) {
        val w = geom.canvasWidth
        val ix0 = geom.innerBox.left
        val iy0 = geom.innerBox.top
        val ix1 = geom.innerBox.right
        val iy1 = geom.innerBox.bottom

        val bezelRInt = (geom.bezelRgb ushr 16) and 0xFF
        val bezelGInt = (geom.bezelRgb ushr 8) and 0xFF
        val bezelBInt = geom.bezelRgb and 0xFF
        val bezelVec = doubleArrayOf(bezelRInt.toDouble(), bezelGInt.toDouble(), bezelBInt.toDouble())
        val bezelOpaqueRgb = geom.bezelRgb

        val searchWindow = maxOf(
            ix0 - geom.outerBox.left,
            iy0 - geom.outerBox.top,
            geom.outerBox.right - ix1,
            geom.outerBox.bottom - iy1
        )
        if (searchWindow <= 0) return

        val corners = arrayOf(
            intArrayOf(iy0, +1, ix0, +1),
            intArrayOf(iy0, +1, ix1, -1),
            intArrayOf(iy1, -1, ix0, +1),
            intArrayOf(iy1, -1, ix1, -1)
        )

        val visited = BooleanArray(searchWindow * searchWindow)
        val queue = ArrayDeque<Int>()
        val colorVec = DoubleArray(3)
        val valid = BooleanArray(3)

        for (corner in corners) {
            val cy = corner[0]
            val dy = corner[1]
            val cx = corner[2]
            val dx = corner[3]

            val (refIdx, bg) = selectCornerReference(
                images = images,
                bezelR = bezelVec[0],
                bezelG = bezelVec[1],
                bezelB = bezelVec[2],
                cy = cy,
                dy = dy,
                cx = cx,
                dx = dx
            )
            for (c in 0..2) {
                valid[c] = abs(bg[c] - bezelVec[c]) > MIN_CHANNEL_DIFF
            }
            val refPixels = images[refIdx].pixels

            visited.fill(false)
            queue.clear()
            visited[0] = true
            queue.addLast(0)

            while (queue.isNotEmpty()) {
                val packed = queue.removeFirst()
                val oy = packed / searchWindow
                val ox = packed % searchWindow
                val y = cy + dy * oy
                val x = cx + dx * ox
                val pixelIdx = y * w + x

                val alphaU8 = if (rgbSpread[pixelIdx] == 0) {
                    255
                } else {
                    val px = refPixels[pixelIdx]
                    colorVec[0] = ((px ushr 16) and 0xFF).toDouble()
                    colorVec[1] = ((px ushr 8) and 0xFF).toDouble()
                    colorVec[2] = (px and 0xFF).toDouble()

                    var ratioSum = 0.0
                    var validCount = 0
                    for (c in 0..2) {
                        if (valid[c]) {
                            ratioSum += (colorVec[c] - bezelVec[c]) / (bg[c] - bezelVec[c])
                            validCount++
                        }
                    }
                    val alphaEst = if (validCount > 0) {
                        (1.0 - ratioSum / validCount).coerceIn(0.0, 1.0)
                    } else {
                        0.0
                    }

                    var maxErr = 0.0
                    for (c in 0..2) {
                        val reconstructed = alphaEst * bezelVec[c] + (1.0 - alphaEst) * bg[c]
                        val err = abs(colorVec[c] - reconstructed)
                        if (err > maxErr) maxErr = err
                    }

                    if (alphaEst >= MIN_CORNER_ALPHA && maxErr <= MAX_RECONSTRUCTION_ERROR) {
                        Math.rint(alphaEst * 255.0).toInt().coerceIn(0, 255)
                    } else {
                        0
                    }
                }

                if (alphaU8 > 0) {
                    outPixels[pixelIdx] = (alphaU8 shl 24) or bezelOpaqueRgb
                    enqueueIfInBounds(oy + 1, ox, searchWindow, visited, queue)
                    enqueueIfInBounds(oy - 1, ox, searchWindow, visited, queue)
                    enqueueIfInBounds(oy, ox + 1, searchWindow, visited, queue)
                    enqueueIfInBounds(oy, ox - 1, searchWindow, visited, queue)
                }
            }
        }
    }

    private fun enqueueIfInBounds(
        ny: Int,
        nx: Int,
        window: Int,
        visited: BooleanArray,
        queue: ArrayDeque<Int>
    ) {
        if (ny in 0 until window && nx in 0 until window) {
            val idx = ny * window + nx
            if (!visited[idx]) {
                visited[idx] = true
                queue.addLast(idx)
            }
        }
    }

    private fun channelStd(values: IntArray): Double {
        var sum = 0.0
        for (v in values) sum += v
        val mean = sum / values.size
        var sq = 0.0
        for (v in values) {
            val diff = v - mean
            sq += diff * diff
        }
        return sqrt(sq / values.size)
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
