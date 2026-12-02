package com.qimian233.ztool.data.settings

import org.junit.Assert.assertEquals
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
            // Centered in innerBox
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
