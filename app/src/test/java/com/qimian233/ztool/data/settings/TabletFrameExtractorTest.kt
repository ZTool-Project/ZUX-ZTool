package com.qimian233.ztool.data.settings

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class TabletFrameExtractorTest {

    @Test
    fun `detectInnerBoxFromOverlay detects exact cutout of prebuilt frame asset`() {
        val frameFile = locateAssetFile("src/main/res/drawable-nodpi/about_device_tablet_frame.png")
        val image = ImageIO.read(frameFile)
        val rgba = image.toRgbaImage()

        val innerBox = TabletFrameExtractor.detectInnerBoxFromOverlay(rgba)

        assertEquals(500, rgba.width)
        assertEquals(300, rgba.height)
        assertEquals(PixelBox(left = 36, top = 16, right = 463, bottom = 283), innerBox)
        assertEquals(428, innerBox.width)
        assertEquals(268, innerBox.height)
    }

    @Test
    fun `computeImagePlacement stretches across entire inner screen box`() {
        val innerBox = PixelBox(left = 36, top = 16, right = 463, bottom = 283)

        val placement = TabletFrameExtractor.computeImagePlacement(
            srcWidth = 1920,
            srcHeight = 1080,
            innerBox = innerBox,
            fitMode = HeaderFrameFitMode.STRETCH
        )

        assertEquals(36f, placement.left, 0.001f)
        assertEquals(16f, placement.top, 0.001f)
        assertEquals(464f, placement.right, 0.001f)
        assertEquals(284f, placement.bottom, 0.001f)
    }

    @Test
    fun `computeImagePlacement fits common aspect ratios inside inner box proportionally`() {
        val innerBox = PixelBox(left = 36, top = 16, right = 463, bottom = 283)
        val specs = listOf(
            4 to 3,
            16 to 9,
            16 to 10,
            22 to 9,
            9 to 16
        )

        for ((w, h) in specs) {
            val placement = TabletFrameExtractor.computeImagePlacement(
                srcWidth = w * 100,
                srcHeight = h * 100,
                innerBox = innerBox,
                fitMode = HeaderFrameFitMode.PROPORTIONAL
            )
            val drawnW = placement.right - placement.left
            val drawnH = placement.bottom - placement.top

            assertEquals(w.toFloat() / h.toFloat(), drawnW / drawnH, 0.01f)
            assert(placement.left >= innerBox.left - 0.001f)
            assert(placement.top >= innerBox.top - 0.001f)
            assert(placement.right <= innerBox.right + 1.001f)
            assert(placement.bottom <= innerBox.bottom + 1.001f)
            assertEquals(
                (innerBox.left + innerBox.right + 1) * 0.5f,
                (placement.left + placement.right) * 0.5f,
                0.01f
            )
            assertEquals(
                (innerBox.top + innerBox.bottom + 1) * 0.5f,
                (placement.top + placement.bottom) * 0.5f,
                0.01f
            )
        }
    }

    @Test
    fun `extract recovers bezel overlay with anti-aliased inner corners and removes static icons`() {
        val w = 64
        val h = 48
        val outer = PixelBox(left = 4, top = 3, right = 59, bottom = 44)
        val inner = PixelBox(left = 10, top = 8, right = 53, bottom = 39)
        val bezelRgb = intArrayOf(17, 17, 17)

        // Two contrasting wallpapers so both dark and light corners have high contrast.
        val wallpaper1 = intArrayOf(220, 230, 240)
        val wallpaper2 = intArrayOf(40, 120, 210)

        // Quarter-alpha corner offsets (relative to each corner apex) simulating rounded AA.
        val cornerOffsets = mapOf(
            (0 to 0) to 255,
            (0 to 1) to 180,
            (1 to 0) to 180,
            (1 to 1) to 64
        )

        fun buildHeader(bg: IntArray): RgbaImage {
            val pixels = IntArray(w * h)
            for (y in outer.top..outer.bottom) {
                for (x in outer.left..outer.right) {
                    val insideScreen = x in inner.left..inner.right && y in inner.top..inner.bottom
                    if (!insideScreen) {
                        pixels[y * w + x] = (255 shl 24) or (bezelRgb[0] shl 16) or (bezelRgb[1] shl 8) or bezelRgb[2]
                    } else {
                        // Static interior UI icon (same color in all inputs) in center of screen.
                        val isStaticIcon = x in 28..35 && y in 20..26
                        val rgb = if (isStaticIcon) intArrayOf(255, 255, 255) else bg

                        val cornerAlpha = cornerAlphaForPixel(x, y, inner, cornerOffsets)
                        val alphaF = cornerAlpha / 255.0
                        val r = Math.rint(alphaF * bezelRgb[0] + (1.0 - alphaF) * rgb[0]).toInt()
                        val g = Math.rint(alphaF * bezelRgb[1] + (1.0 - alphaF) * rgb[1]).toInt()
                        val b = Math.rint(alphaF * bezelRgb[2] + (1.0 - alphaF) * rgb[2]).toInt()
                        pixels[y * w + x] = (255 shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
            }
            return RgbaImage(w, h, pixels)
        }

        val img1 = buildHeader(wallpaper1)
        val img2 = buildHeader(wallpaper2)
        val extracted = TabletFrameExtractor.extract(listOf(img1, img2))

        assertEquals(w, extracted.geometry.canvasWidth)
        assertEquals(h, extracted.geometry.canvasHeight)
        assertEquals(outer, extracted.geometry.outerBox)
        assertEquals(inner, extracted.geometry.innerBox)
        assertEquals((17 shl 16) or (17 shl 8) or 17, extracted.geometry.bezelRgb)

        // Static interior icon must be zeroed out.
        for (y in 20..26) {
            for (x in 28..35) {
                assertEquals(0, extracted.image.pixels[y * w + x])
            }
        }

        // Verify all 4 rounded inner corners were restored accurately.
        val corners = listOf(
            intArrayOf(inner.top, +1, inner.left, +1),
            intArrayOf(inner.top, +1, inner.right, -1),
            intArrayOf(inner.bottom, -1, inner.left, +1),
            intArrayOf(inner.bottom, -1, inner.right, -1)
        )
        for (c in corners) {
            for ((offset, expectedAlpha) in cornerOffsets) {
                val py = c[0] + c[1] * offset.first
                val px = c[2] + c[3] * offset.second
                val actualAlpha = extracted.image.alphaAt(px, py)
                assert(kotlin.math.abs(actualAlpha - expectedAlpha) <= 2) {
                    "Corner pixel ($px, $py) alpha $actualAlpha differed from expected $expectedAlpha"
                }
            }
        }

        // Verify detectInnerBoxFromOverlay on the extracted overlay yields the exact same inner box.
        assertEquals(inner, TabletFrameExtractor.detectInnerBoxFromOverlay(extracted.image))
    }

    @Test
    fun `selectAlignedGroup filters mismatched dimensions and alpha channels`() {
        val alignedA = RgbaImage(4, 4, IntArray(16) { (255 shl 24) or 0x111111 })
        val alignedB = RgbaImage(4, 4, IntArray(16) { (255 shl 24) or 0x222222 })
        val diffAlpha = RgbaImage(4, 4, IntArray(16) { (128 shl 24) or 0x333333 })
        val diffSize = RgbaImage(6, 4, IntArray(24) { (255 shl 24) or 0x444444 })

        val selected = TabletFrameExtractor.selectAlignedGroup(
            listOf(alignedA, diffAlpha, diffSize, alignedB)
        )

        assertEquals(2, selected.size)
        assertArrayEquals(alignedA.pixels, selected[0].pixels)
        assertArrayEquals(alignedB.pixels, selected[1].pixels)
    }

    @Test
    fun `extract rejects unaligned outer bezel differences or single input`() {
        val a = RgbaImage(20, 20, IntArray(400) { (255 shl 24) or 0x101010 })
        assertThrows(IllegalArgumentException::class.java) {
            TabletFrameExtractor.extract(listOf(a))
        }

        // Outer border pixel differs at (1, 1) while inner screen [4..15, 4..15] also differs.
        val bPixels = a.pixels.copyOf()
        bPixels[1 * 20 + 1] = (255 shl 24) or 0x555555
        for (y in 4..15) {
            for (x in 4..15) {
                bPixels[y * 20 + x] = (255 shl 24) or 0x999999
            }
        }
        val b = RgbaImage(20, 20, bPixels)
        assertThrows(IllegalArgumentException::class.java) {
            TabletFrameExtractor.extract(listOf(a, b))
        }
    }

    private fun cornerAlphaForPixel(
        x: Int,
        y: Int,
        inner: PixelBox,
        offsets: Map<Pair<Int, Int>, Int>
    ): Int {
        val corners = listOf(
            intArrayOf(inner.top, +1, inner.left, +1),
            intArrayOf(inner.top, +1, inner.right, -1),
            intArrayOf(inner.bottom, -1, inner.left, +1),
            intArrayOf(inner.bottom, -1, inner.right, -1)
        )
        for (c in corners) {
            val oy = (y - c[0]) * c[1]
            val ox = (x - c[2]) * c[3]
            val alpha = offsets[oy to ox]
            if (alpha != null) return alpha
        }
        return 0
    }

    private fun BufferedImage.toRgbaImage(): RgbaImage {
        val w = width
        val h = height
        val pixels = IntArray(w * h)
        getRGB(0, 0, w, h, pixels, 0, w)
        return RgbaImage(w, h, pixels)
    }

    private fun locateAssetFile(relativePath: String): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            val candidate = File(dir, relativePath)
            if (candidate.isFile) return candidate
            val appCandidate = File(dir, "app/$relativePath")
            if (appCandidate.isFile) return appCandidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate $relativePath from ${System.getProperty("user.dir")}")
    }
}
