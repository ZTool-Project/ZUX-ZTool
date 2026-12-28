package com.qimian233.ztool.hook.modules.tbengine

import com.qimian233.ztool.hook.modules.tbengine.OtaPayloadSigner.SignOutcome
import com.qimian233.ztool.utils.OtaCertBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class OtaPayloadSignerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun freshSign_preservesDataSectionAndProducesValidSignatures() {
        val oemKey = generateRsa2048()
        val ztoolKey = generateRsa2048()
        val data = ByteArray(4096) { i -> ((i * 31 + 7) and 0xff).toByte() }
        val now = 1_800_000_000L
        val expectedClamped = now + 5L * 365 * 24 * 60 * 60

        val zip = buildSyntheticOtaZip(
            name = "fresh.zip",
            dataSection = data,
            maxTimestamp = 1_700_000_000L,
            partitionVersion = "1700000000",
            sigBlobSize = 267,
            signerKey = oemKey
        )

        val outcome = OtaPayloadSigner.signOtaZip(
            zipFile = zip,
            privateKey = ztoolKey.private,
            publicKey = ztoolKey.public,
            nowSeconds = now
        )

        assertEquals(SignOutcome.SIGNED, outcome)

        val parsed = readPayloadFromZip(zip)
        assertEquals(2L, parsed.version)
        assertEquals(267, parsed.metadataSigSize)
        assertArrayEquals(data, parsed.dataSection)
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest,
                parsed.metadataSig
            )
        )
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest + parsed.dataSection,
                parsed.payloadSig
            )
        )
        assertEquals(expectedClamped, findVarintField(parsed.manifest, 14L))
        val partMsg = findBytesField(parsed.manifest, 13L)!!
        assertEquals(expectedClamped.toString(), String(findBytesField(partMsg, 7L)!!, Charsets.US_ASCII))

        val props = readPropertiesFromZip(zip)
        val fullHash = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(parsed.fullPayloadBytes)
        )
        val metaHash = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(parsed.header + parsed.manifest)
        )
        assertEquals(fullHash, props["FILE_HASH"])
        assertEquals(parsed.fullPayloadBytes.size.toString(), props["FILE_SIZE"])
        assertEquals(metaHash, props["METADATA_HASH"])
        assertEquals((24 + parsed.manifest.size).toString(), props["METADATA_SIZE"])
    }

    @Test
    fun resignAlreadySigned_isIdempotentAndPreservesData() {
        val oemKey = generateRsa2048()
        val ztoolKey = generateRsa2048()
        val data = ByteArray(2048) { (it xor 0x5a).toByte() }
        val now = 1_800_000_000L

        val zip = buildSyntheticOtaZip(
            name = "idempotent.zip",
            dataSection = data,
            maxTimestamp = 1_700_000_000L,
            partitionVersion = "1700000000",
            sigBlobSize = 267,
            signerKey = oemKey
        )

        assertEquals(
            SignOutcome.SIGNED,
            OtaPayloadSigner.signOtaZip(zip, ztoolKey.private, ztoolKey.public, nowSeconds = now)
        )
        val firstPayload = readPayloadFromZip(zip).fullPayloadBytes

        val secondOutcome = OtaPayloadSigner.signOtaZip(
            zip,
            ztoolKey.private,
            ztoolKey.public,
            nowSeconds = now + 60
        )
        assertEquals(SignOutcome.ALREADY_SIGNED, secondOutcome)
        val secondPayload = readPayloadFromZip(zip).fullPayloadBytes
        assertArrayEquals(firstPayload, secondPayload)
    }

    @Test
    fun resignNonStandardSigSize_rewritesHeaderAndManifestTo267() {
        val data = ByteArray(3000) { ((it * 13) and 0xff).toByte() }
        val ztoolKey = generateRsa2048()
        val zip = buildSyntheticOtaZip(
            name = "rsa4096.zip",
            dataSection = data,
            maxTimestamp = 1_700_000_000L,
            partitionVersion = "1700000000",
            sigBlobSize = 523,
            signerKey = null
        )

        val outcome = OtaPayloadSigner.signOtaZip(
            zipFile = zip,
            privateKey = ztoolKey.private,
            publicKey = ztoolKey.public,
            nowSeconds = 1_800_000_000L
        )

        assertEquals(SignOutcome.SIGNED, outcome)
        val parsed = readPayloadFromZip(zip)
        assertEquals(267, parsed.metadataSigSize)
        assertEquals(data.size.toLong(), findVarintField(parsed.manifest, 4L))
        assertEquals(267L, findVarintField(parsed.manifest, 5L))
        assertArrayEquals(data, parsed.dataSection)
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest,
                parsed.metadataSig
            )
        )
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest + parsed.dataSection,
                parsed.payloadSig
            )
        )
    }

    @Test
    fun signUnsignedPayload_addsSignatureFieldsAndSigns() {
        val data = ByteArray(2500) { ((it + 3) and 0xff).toByte() }
        val ztoolKey = generateRsa2048()
        val zip = buildSyntheticOtaZip(
            name = "unsigned.zip",
            dataSection = data,
            maxTimestamp = 1_700_000_000L,
            partitionVersion = "1700000000",
            sigBlobSize = 0,
            signerKey = null
        )

        val outcome = OtaPayloadSigner.signOtaZip(
            zipFile = zip,
            privateKey = ztoolKey.private,
            publicKey = ztoolKey.public,
            nowSeconds = 1_800_000_000L
        )

        assertEquals(SignOutcome.SIGNED, outcome)
        val parsed = readPayloadFromZip(zip)
        assertEquals(267, parsed.metadataSigSize)
        assertEquals(data.size.toLong(), findVarintField(parsed.manifest, 4L))
        assertEquals(267L, findVarintField(parsed.manifest, 5L))
        assertArrayEquals(data, parsed.dataSection)
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest,
                parsed.metadataSig
            )
        )
        assertTrue(
            OtaPayloadSigner.verifySigBlob(
                ztoolKey.public,
                parsed.header + parsed.manifest + parsed.dataSection,
                parsed.payloadSig
            )
        )
    }

    @Test
    fun corruptedStackedSigBlob_isRejected() {
        val ztoolKey = generateRsa2048()
        val fakeSigPrefix = OtaPayloadSigner.buildSigBlob(ByteArray(256) { 0x42 })
        val corruptedData = fakeSigPrefix + ByteArray(1024) { 0x11 }
        val now = 1_800_000_000L

        val zip = buildSyntheticOtaZip(
            name = "corrupted.zip",
            dataSection = corruptedData,
            maxTimestamp = now + 5L * 365 * 24 * 60 * 60,
            partitionVersion = (now + 5L * 365 * 24 * 60 * 60).toString(),
            sigBlobSize = 267,
            signerKey = ztoolKey
        )
        val beforeBytes = zip.readBytes()

        val outcome = OtaPayloadSigner.signOtaZip(
            zipFile = zip,
            privateKey = ztoolKey.private,
            publicKey = ztoolKey.public,
            nowSeconds = now
        )

        assertEquals(SignOutcome.FAILED, outcome)
        assertArrayEquals(beforeBytes, zip.readBytes())
    }

    @Test
    fun otacertsZipMatchesCertDer_andContainsPublicKey() {
        val keyA = generateRsa2048()
        val keyB = generateRsa2048()
        val certA = OtaCertBuilder.buildSelfSignedCertificate(keyA.private, keyA.public)
        val certB = OtaCertBuilder.buildSelfSignedCertificate(keyB.private, keyB.public)

        val pemA = buildString {
            append("-----BEGIN CERTIFICATE-----\n")
            Base64.getEncoder().encodeToString(certA).chunked(64).forEach { append(it).append('\n') }
            append("-----END CERTIFICATE-----\n")
        }.toByteArray(Charsets.UTF_8)

        val otacertsZip = tempFolder.newFile("otacerts.zip")
        ZipOutputStream(FileOutputStream(otacertsZip)).use { zos ->
            val entry = ZipEntry("ztool_ota.x509.pem").apply {
                method = ZipEntry.STORED
                size = pemA.size.toLong()
                crc = CRC32().apply { update(pemA) }.value
            }
            zos.putNextEntry(entry)
            zos.write(pemA)
            zos.closeEntry()
        }

        assertTrue(OtaCertBuilder.otacertsZipMatchesCertDer(otacertsZip, certA, "ztool_ota.x509.pem"))
        assertFalse(OtaCertBuilder.otacertsZipMatchesCertDer(otacertsZip, certB, "ztool_ota.x509.pem"))
        assertFalse(OtaCertBuilder.otacertsZipMatchesCertDer(otacertsZip, certA, "missing.x509.pem"))

        assertTrue(OtaCertBuilder.otacertsZipContainsPublicKey(otacertsZip, keyA.public.encoded))
        assertFalse(OtaCertBuilder.otacertsZipContainsPublicKey(otacertsZip, keyB.public.encoded))
    }

    private fun generateRsa2048(): KeyPair =
        KeyPairGenerator.getInstance("RSA").run {
            initialize(2048)
            generateKeyPair()
        }

    private fun buildSyntheticOtaZip(
        name: String,
        dataSection: ByteArray,
        maxTimestamp: Long,
        partitionVersion: String,
        sigBlobSize: Int,
        signerKey: KeyPair?
    ): File {
        val partMsg = ByteArrayOutputStream().apply {
            writeBytesField(1, "system".toByteArray(Charsets.US_ASCII))
            writeBytesField(7, partitionVersion.toByteArray(Charsets.US_ASCII))
        }.toByteArray()

        val manifest = ByteArrayOutputStream().apply {
            if (sigBlobSize > 0) {
                writeVarintField(4, dataSection.size.toLong())
                writeVarintField(5, sigBlobSize.toLong())
            }
            writeBytesField(13, partMsg)
            writeVarintField(14, maxTimestamp)
        }.toByteArray()

        val header = ByteArray(24).apply {
            "CrAU".toByteArray(Charsets.US_ASCII).copyInto(this, 0)
            putBeLong(this, 4, 2L)
            putBeLong(this, 12, manifest.size.toLong())
            putBeInt(this, 20, sigBlobSize)
        }

        val metadataSig = when {
            sigBlobSize == 0 -> ByteArray(0)
            sigBlobSize == 267 && signerKey != null -> {
                val sig = java.security.Signature.getInstance("SHA256withRSA").run {
                    initSign(signerKey.private)
                    update(header + manifest)
                    sign()
                }
                OtaPayloadSigner.buildSigBlob(sig)
            }
            else -> ByteArray(sigBlobSize) { 0x77 }
        }

        val payloadSig = when {
            sigBlobSize == 0 -> ByteArray(0)
            sigBlobSize == 267 && signerKey != null -> {
                val sig = java.security.Signature.getInstance("SHA256withRSA").run {
                    initSign(signerKey.private)
                    update(header + manifest + dataSection)
                    sign()
                }
                OtaPayloadSigner.buildSigBlob(sig)
            }
            else -> ByteArray(sigBlobSize) { 0x66 }
        }

        val payloadBytes = header + manifest + metadataSig + dataSection + payloadSig
        val propsBytes = buildString {
            append("FILE_HASH=").append(
                Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(payloadBytes))
            ).append('\n')
            append("FILE_SIZE=").append(payloadBytes.size).append('\n')
            append("METADATA_HASH=").append(
                Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(header + manifest))
            ).append('\n')
            append("METADATA_SIZE=").append(header.size + manifest.size).append('\n')
        }.toByteArray(Charsets.UTF_8)

        val zipFile = tempFolder.newFile(name)
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            writeStoredEntry(zos, "payload.bin", payloadBytes)
            writeStoredEntry(zos, "payload_properties.txt", propsBytes)
            zos.putNextEntry(ZipEntry("META-INF/com/android/metadata"))
            zos.write("ota-type=AB\n".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return zipFile
    }

    private fun writeStoredEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = data.size.toLong()
            crc = CRC32().apply { update(data) }.value
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private data class ParsedPayload(
        val version: Long,
        val metadataSigSize: Int,
        val header: ByteArray,
        val manifest: ByteArray,
        val metadataSig: ByteArray,
        val dataSection: ByteArray,
        val payloadSig: ByteArray,
        val fullPayloadBytes: ByteArray
    )

    private fun readPayloadFromZip(zip: File): ParsedPayload {
        ZipFile(zip).use { zf ->
            val bytes = zf.getInputStream(zf.getEntry("payload.bin")).readBytes()
            val header = bytes.copyOfRange(0, 24)
            val version = readBeLong(header, 4)
            val manifestSize = readBeLong(header, 12).toInt()
            val metadataSigSize = readBeInt(header, 20)
            val manifest = bytes.copyOfRange(24, 24 + manifestSize)
            val metaSigStart = 24 + manifestSize
            val metaSigEnd = metaSigStart + metadataSigSize
            val metadataSig = bytes.copyOfRange(metaSigStart, metaSigEnd)
            val sigOffset = findVarintField(manifest, 4L)!!.toInt()
            val sigSize = findVarintField(manifest, 5L)!!.toInt()
            val dataSection = bytes.copyOfRange(metaSigEnd, metaSigEnd + sigOffset)
            val payloadSig = bytes.copyOfRange(metaSigEnd + sigOffset, metaSigEnd + sigOffset + sigSize)
            return ParsedPayload(
                version = version,
                metadataSigSize = metadataSigSize,
                header = header,
                manifest = manifest,
                metadataSig = metadataSig,
                dataSection = dataSection,
                payloadSig = payloadSig,
                fullPayloadBytes = bytes
            )
        }
    }

    private fun readPropertiesFromZip(zip: File): Map<String, String> =
        ZipFile(zip).use { zf ->
            zf.getInputStream(zf.getEntry("payload_properties.txt"))
                .bufferedReader(Charsets.UTF_8)
                .readLines()
                .mapNotNull { line ->
                    val eq = line.indexOf('=')
                    if (eq > 0) line.substring(0, eq) to line.substring(eq + 1) else null
                }
                .toMap()
        }

    private fun ByteArrayOutputStream.writeVarintField(field: Int, value: Long) {
        write(encodeVarint((field.toLong() shl 3)))
        write(encodeVarint(value))
    }

    private fun ByteArrayOutputStream.writeBytesField(field: Int, bytes: ByteArray) {
        write(encodeVarint((field.toLong() shl 3) or 2L))
        write(encodeVarint(bytes.size.toLong()))
        write(bytes)
    }

    private fun encodeVarint(value: Long): ByteArray {
        var v = value
        val out = ByteArrayOutputStream()
        while (true) {
            if (v and 0x7fL.inv() == 0L) {
                out.write(v.toInt())
                return out.toByteArray()
            }
            out.write(((v and 0x7f) or 0x80).toInt())
            v = v ushr 7
        }
    }

    private fun findVarintField(buf: ByteArray, target: Long): Long? {
        var i = 0
        while (i < buf.size) {
            val (key, next) = readVarint(buf, i)
            val field = key ushr 3
            val wire = (key and 0x7).toInt()
            i = next
            when (wire) {
                0 -> {
                    val (v, n) = readVarint(buf, i)
                    i = n
                    if (field == target) return v
                }
                2 -> {
                    val (len, n) = readVarint(buf, i)
                    i = n + len.toInt()
                }
                5 -> i += 4
                1 -> i += 8
                else -> return null
            }
        }
        return null
    }

    private fun findBytesField(buf: ByteArray, target: Long): ByteArray? {
        var i = 0
        while (i < buf.size) {
            val (key, next) = readVarint(buf, i)
            val field = key ushr 3
            val wire = (key and 0x7).toInt()
            i = next
            when (wire) {
                0 -> i = readVarint(buf, i).second
                2 -> {
                    val (len, n) = readVarint(buf, i)
                    val end = n + len.toInt()
                    if (field == target) return buf.copyOfRange(n, end)
                    i = end
                }
                5 -> i += 4
                1 -> i += 8
                else -> return null
            }
        }
        return null
    }

    private fun readVarint(buf: ByteArray, start: Int): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var i = start
        while (true) {
            val b = buf[i].toInt() and 0xff
            i++
            result = result or ((b and 0x7f).toLong() shl shift)
            if (b and 0x80 == 0) break
            shift += 7
        }
        return result to i
    }

    private fun putBeLong(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) buf[offset + i] = (value ushr ((7 - i) * 8)).toByte()
    }

    private fun putBeInt(buf: ByteArray, offset: Int, value: Int) {
        for (i in 0 until 4) buf[offset + i] = (value ushr ((3 - i) * 8)).toByte()
    }

    private fun readBeLong(buf: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) result = (result shl 8) or (buf[offset + i].toLong() and 0xff)
        return result
    }

    private fun readBeInt(buf: ByteArray, offset: Int): Int {
        var result = 0
        for (i in 0 until 4) result = (result shl 8) or (buf[offset + i].toInt() and 0xff)
        return result
    }
}
