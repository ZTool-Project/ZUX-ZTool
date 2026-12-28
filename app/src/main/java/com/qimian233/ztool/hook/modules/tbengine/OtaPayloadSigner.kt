package com.qimian233.ztool.hook.modules.tbengine

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Pure-JVM AOSP v2 OTA payload re-signer.
 * Replaces metadata and payload signature blocks in place while streaming
 * the data section untouched in a single pass.
 */
object OtaPayloadSigner {

    enum class SignOutcome {
        SIGNED,
        ALREADY_SIGNED,
        FAILED
    }

    const val LOG_DEBUG = 3
    const val LOG_INFO = 4
    const val LOG_WARN = 5
    const val LOG_ERROR = 6

    private const val PAYLOAD_ENTRY = "payload.bin"
    private const val PROPERTY_ENTRY = "payload_properties.txt"
    private const val PAYLOAD_MAGIC = "CrAU"
    private const val PAYLOAD_VERSION_2 = 2L
    private const val HEADER_SIZE = 24
    internal const val SIG_BLOB_SIZE = 267
    private const val RSA_2048_SIG_BYTES = 256
    private const val SIG_BLOB_SIG_OFFSET = 6
    private val SIG_BLOB_OUTER_HEAD = byteArrayOf(0x0a, 0x88.toByte(), 0x02)
    private val SIG_BLOB_INNER_HEAD = byteArrayOf(0x12, 0x80.toByte(), 0x02)
    private val SIG_BLOB_TAIL = byteArrayOf(0x1d, 0x00, 0x01, 0x00, 0x00)
    private const val FIELD_SIGNATURES_OFFSET = 4L
    private const val FIELD_SIGNATURES_SIZE = 5L
    private const val FIELD_PARTITIONS = 13L
    private const val FIELD_MAX_TIMESTAMP = 14L

    // Threshold below which anti-rollback timestamps are bumped to now + 5 years.
    private const val MIN_FUTURE_MARGIN_SECONDS = 1L * 365 * 24 * 60 * 60
    private const val FUTURE_TIMESTAMP_MARGIN_SECONDS = 5L * 365 * 24 * 60 * 60
    private const val STREAM_BUFFER_SIZE = 1 shl 20

    /**
     * Re-signs [zipFile] atomically using [privateKey].
     * Skips rewriting if [publicKey] verifies the existing payload signatures and metadata.
     */
    fun signOtaZip(
        zipFile: File,
        privateKey: PrivateKey,
        publicKey: PublicKey?,
        nowSeconds: Long = System.currentTimeMillis() / 1000,
        log: (level: Int, msg: String, err: Throwable?) -> Unit = { _, _, _ -> }
    ): SignOutcome {
        val tmpZip = File(zipFile.parentFile, "${zipFile.name}.ztool.tmp")
        val tmpPayload = File(zipFile.parentFile, "${zipFile.name}.ztool.payload.tmp")
        try {
            ZipFile(zipFile).use { zf ->
                val payloadEntry = zf.getEntry(PAYLOAD_ENTRY)
                val propsEntry = zf.getEntry(PROPERTY_ENTRY)
                if (payloadEntry == null) {
                    log(LOG_WARN, "No payload.bin entry in OTA zip", null)
                    return SignOutcome.FAILED
                }
                val originalSize = payloadEntry.size
                if (originalSize < HEADER_SIZE) {
                    log(LOG_WARN, "Payload too small: $originalSize", null)
                    return SignOutcome.FAILED
                }

                zf.getInputStream(payloadEntry).use { src ->
                    val header = readFully(src, HEADER_SIZE)
                    if (!header.copyOfRange(0, 4).contentEquals(PAYLOAD_MAGIC.toByteArray(Charsets.US_ASCII))) {
                        log(
                            LOG_WARN,
                            "Unrecognized payload magic: ${header.copyOfRange(0, 4).decodeToString()}",
                            null
                        )
                        return SignOutcome.FAILED
                    }
                    val version = readBeLong(header, 4)
                    if (version != PAYLOAD_VERSION_2) {
                        log(LOG_WARN, "Unsupported payload version: $version", null)
                        return SignOutcome.FAILED
                    }
                    val manifestSize = readBeLong(header, 12)
                    val metadataSigSize = readBeInt(header, 20)
                    if (manifestSize !in 1L..Int.MAX_VALUE || metadataSigSize !in 0L..Int.MAX_VALUE) {
                        log(
                            LOG_WARN,
                            "Invalid manifest/signature sizes: manifest=$manifestSize metaSig=$metadataSigSize",
                            null
                        )
                        return SignOutcome.FAILED
                    }

                    val manifest = readFully(src, manifestSize.toInt())
                    // Consume original metadata signature so src aligns with byte 0 of the data section.
                    val origMetadataSig = if (metadataSigSize > 0L) {
                        readFully(src, metadataSigSize.toInt())
                    } else {
                        ByteArray(0)
                    }
                    val metaSize = HEADER_SIZE.toLong() + manifestSize + metadataSigSize

                    val sigOffset = findManifestField(manifest, FIELD_SIGNATURES_OFFSET)
                    val sigSize = findManifestField(manifest, FIELD_SIGNATURES_SIZE)
                    val dataLength: Long = when {
                        sigOffset != null && sigSize != null -> {
                            if (sigOffset < 0L || sigSize < 0L || sigOffset + sigSize != originalSize - metaSize) {
                                log(
                                    LOG_WARN,
                                    "Unexpected signatures layout: offset=$sigOffset size=$sigSize " +
                                        "metaSize=$metaSize payloadSize=$originalSize",
                                    null
                                )
                                return SignOutcome.FAILED
                            }
                            sigOffset
                        }
                        sigOffset == null && sigSize == null && metadataSigSize == 0L -> {
                            originalSize - metaSize
                        }
                        else -> {
                            log(
                                LOG_WARN,
                                "Incomplete signature fields: offset=$sigOffset size=$sigSize metaSig=$metadataSigSize",
                                null
                            )
                            return SignOutcome.FAILED
                        }
                    }

                    val firstChunkLen = minOf(dataLength, STREAM_BUFFER_SIZE.toLong()).toInt()
                    val firstChunk = if (firstChunkLen > 0) readFully(src, firstChunkLen) else ByteArray(0)
                    if (isSignatureBlobPrefix(firstChunk, firstChunk.size)) {
                        log(
                            LOG_ERROR,
                            "Payload data section starts with a stacked signature blob; " +
                                "this ota.zip was corrupted by a previous run and must be replaced with a clean package",
                            null
                        )
                        return SignOutcome.FAILED
                    }

                    val minTimestampThreshold = nowSeconds + MIN_FUTURE_MARGIN_SECONDS
                    val futureTimestamp = nowSeconds + FUTURE_TIMESTAMP_MARGIN_SECONDS
                    val maxTimestamp = findManifestField(manifest, FIELD_MAX_TIMESTAMP)
                    val oldPropsText = propsEntry?.let {
                        zf.getInputStream(it).bufferedReader(Charsets.UTF_8).readText()
                    }

                    if (isAlreadySigned(
                            header = header,
                            manifest = manifest,
                            origMetadataSig = origMetadataSig,
                            sigSize = sigSize,
                            originalSize = originalSize,
                            maxTimestamp = maxTimestamp,
                            minTimestampThreshold = minTimestampThreshold,
                            futureTimestamp = futureTimestamp,
                            oldPropsText = oldPropsText,
                            publicKey = publicKey
                        )
                    ) {
                        log(LOG_INFO, "OTA package is already signed with current ZTool key; skipping re-sign", null)
                        return SignOutcome.ALREADY_SIGNED
                    }

                    var newManifest = manifest
                    if (maxTimestamp != null && maxTimestamp < minTimestampThreshold) {
                        log(
                            LOG_INFO,
                            "Bumping manifest max_timestamp $maxTimestamp -> $futureTimestamp (anti-rollback clamp)",
                            null
                        )
                        newManifest = rewriteManifestField(newManifest, FIELD_MAX_TIMESTAMP, futureTimestamp)
                    }
                    val clampedManifest = clampPartitionVersions(newManifest, minTimestampThreshold, futureTimestamp)
                    if (!clampedManifest.contentEquals(newManifest)) {
                        log(LOG_INFO, "Partition version timestamps clamped to $futureTimestamp", null)
                        newManifest = clampedManifest
                    }
                    if (sigOffset != dataLength) {
                        newManifest = rewriteManifestField(newManifest, FIELD_SIGNATURES_OFFSET, dataLength)
                    }
                    if (sigSize != SIG_BLOB_SIZE.toLong()) {
                        newManifest = rewriteManifestField(newManifest, FIELD_SIGNATURES_SIZE, SIG_BLOB_SIZE.toLong())
                    }

                    val newHeader = if (!newManifest.contentEquals(manifest) || metadataSigSize != SIG_BLOB_SIZE.toLong()) {
                        header.copyOf().also {
                            putBeLong(it, 12, newManifest.size.toLong())
                            putBeInt(it, 20, SIG_BLOB_SIZE)
                        }
                    } else {
                        header
                    }

                    val metadataInput = concat(newHeader, newManifest)
                    val metadataDigest = MessageDigest.getInstance("SHA-256").digest(metadataInput)
                    log(
                        LOG_INFO,
                        "Signing metadata digest: ${metadataDigest.joinToString("") { "%02x".format(it) }}",
                        null
                    )
                    val newMetadataSig = buildSigBlob(signData(privateKey, metadataInput))

                    // Payload signature excludes both metadataSig and trailing payloadSig.
                    val payloadHashBeforeSig = MessageDigest.getInstance("SHA-256")
                    val fullPayloadHash = MessageDigest.getInstance("SHA-256")
                    val crc32 = CRC32()
                    var written = 0L

                    FileOutputStream(tmpPayload).use { out ->
                        out.write(newHeader); written += newHeader.size
                        out.write(newManifest); written += newManifest.size
                        out.write(newMetadataSig); written += newMetadataSig.size

                        payloadHashBeforeSig.update(newHeader)
                        payloadHashBeforeSig.update(newManifest)

                        fullPayloadHash.update(newHeader)
                        fullPayloadHash.update(newManifest)
                        fullPayloadHash.update(newMetadataSig)

                        crc32.update(newHeader)
                        crc32.update(newManifest)
                        crc32.update(newMetadataSig)

                        var copied = 0L
                        if (firstChunk.isNotEmpty()) {
                            out.write(firstChunk)
                            payloadHashBeforeSig.update(firstChunk)
                            fullPayloadHash.update(firstChunk)
                            crc32.update(firstChunk)
                            written += firstChunk.size
                            copied += firstChunk.size
                        }

                        val buffer = ByteArray(STREAM_BUFFER_SIZE)
                        while (copied < dataLength) {
                            val chunk = src.read(
                                buffer,
                                0,
                                minOf(buffer.size.toLong(), dataLength - copied).toInt()
                            )
                            if (chunk <= 0) {
                                log(LOG_ERROR, "Payload data section ended early", null)
                                return SignOutcome.FAILED
                            }
                            out.write(buffer, 0, chunk)
                            payloadHashBeforeSig.update(buffer, 0, chunk)
                            fullPayloadHash.update(buffer, 0, chunk)
                            crc32.update(buffer, 0, chunk)
                            written += chunk
                            copied += chunk
                        }

                        val payloadDigest = payloadHashBeforeSig.digest()
                        log(
                            LOG_INFO,
                            "Signing payload digest (header+manifest+data, excl. metadata sig): " +
                                payloadDigest.joinToString("") { "%02x".format(it) },
                            null
                        )
                        val payloadSig = buildSigBlob(signDigest(privateKey, payloadDigest))
                        out.write(payloadSig)
                        written += payloadSig.size
                        fullPayloadHash.update(payloadSig)
                        crc32.update(payloadSig)
                    }

                    log(
                        LOG_INFO,
                        "New payload.bin staged: $written bytes (original $originalSize), crc=${crc32.value}",
                        null
                    )

                    val fileHash = fullPayloadHash.digest()
                    val newProps = oldPropsText?.let { old ->
                        updateProperties(
                            old,
                            fileHash to written,
                            metadataDigest to (HEADER_SIZE.toLong() + newManifest.size)
                        )
                    }

                    ZipOutputStream(FileOutputStream(tmpZip)).use { zos ->
                        for (entry in zf.entries()) {
                            when (entry.name) {
                                PAYLOAD_ENTRY -> {
                                    val ne = ZipEntry(PAYLOAD_ENTRY).apply {
                                        method = ZipEntry.STORED
                                        size = written
                                        crc = crc32.value
                                        time = entry.time
                                    }
                                    zos.putNextEntry(ne)
                                    FileInputStream(tmpPayload).use { it.copyTo(zos, STREAM_BUFFER_SIZE) }
                                    zos.closeEntry()
                                }
                                PROPERTY_ENTRY -> {
                                    val bytes = (newProps ?: "").toByteArray(Charsets.UTF_8)
                                    val ne = ZipEntry(PROPERTY_ENTRY).apply {
                                        method = ZipEntry.STORED
                                        size = bytes.size.toLong()
                                        crc = CRC32().apply { update(bytes) }.value
                                        time = entry.time
                                    }
                                    zos.putNextEntry(ne)
                                    zos.write(bytes)
                                    zos.closeEntry()
                                }
                                else -> {
                                    val bytes = zf.getInputStream(entry).readBytes()
                                    val ne = ZipEntry(entry.name).apply {
                                        method = entry.method
                                        if (entry.method == ZipEntry.STORED) {
                                            size = bytes.size.toLong()
                                            crc = CRC32().apply { update(bytes) }.value
                                        }
                                        time = entry.time
                                    }
                                    zos.putNextEntry(ne)
                                    zos.write(bytes)
                                    zos.closeEntry()
                                }
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            log(LOG_ERROR, "Failed to sign OTA zip", t)
            tmpZip.delete()
            return SignOutcome.FAILED
        } finally {
            tmpPayload.delete()
        }

        try {
            Files.move(tmpZip.toPath(), zipFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (t: Throwable) {
            log(LOG_ERROR, "Failed to replace original OTA zip with signed one", t)
            tmpZip.delete()
            return SignOutcome.FAILED
        }
        log(LOG_INFO, "Signed OTA zip written: ${zipFile.absolutePath} (${zipFile.length()} bytes)", null)
        return SignOutcome.SIGNED
    }

    private fun isAlreadySigned(
        header: ByteArray,
        manifest: ByteArray,
        origMetadataSig: ByteArray,
        sigSize: Long?,
        originalSize: Long,
        maxTimestamp: Long?,
        minTimestampThreshold: Long,
        futureTimestamp: Long,
        oldPropsText: String?,
        publicKey: PublicKey?
    ): Boolean {
        if (publicKey == null || sigSize != SIG_BLOB_SIZE.toLong()) return false
        val metadataInput = concat(header, manifest)
        if (!verifySigBlob(publicKey, metadataInput, origMetadataSig)) return false
        if (maxTimestamp != null && maxTimestamp < minTimestampThreshold) return false
        if (!clampPartitionVersions(manifest, minTimestampThreshold, futureTimestamp).contentEquals(manifest)) {
            return false
        }
        if (oldPropsText != null) {
            val props = parseProperties(oldPropsText)
            val expectedMetaSize = (HEADER_SIZE.toLong() + manifest.size).toString()
            val expectedMetaHash = base64(MessageDigest.getInstance("SHA-256").digest(metadataInput))
            if (props["FILE_SIZE"] != originalSize.toString()) return false
            if (props["METADATA_SIZE"] != expectedMetaSize) return false
            if (props["METADATA_HASH"] != expectedMetaHash) return false
        }
        return true
    }

    internal fun isSignatureBlobPrefix(buf: ByteArray, length: Int): Boolean {
        if (length < SIG_BLOB_SIZE) return false
        for (i in SIG_BLOB_OUTER_HEAD.indices) {
            if (buf[i] != SIG_BLOB_OUTER_HEAD[i]) return false
        }
        for (i in SIG_BLOB_INNER_HEAD.indices) {
            if (buf[SIG_BLOB_OUTER_HEAD.size + i] != SIG_BLOB_INNER_HEAD[i]) return false
        }
        val tailOffset = SIG_BLOB_SIZE - SIG_BLOB_TAIL.size
        for (i in SIG_BLOB_TAIL.indices) {
            if (buf[tailOffset + i] != SIG_BLOB_TAIL[i]) return false
        }
        return true
    }

    internal fun verifySigBlob(publicKey: PublicKey, data: ByteArray, sigBlob: ByteArray): Boolean {
        if (sigBlob.size != SIG_BLOB_SIZE || !isSignatureBlobPrefix(sigBlob, sigBlob.size)) {
            return false
        }
        val rawSig = sigBlob.copyOfRange(SIG_BLOB_SIG_OFFSET, SIG_BLOB_SIG_OFFSET + RSA_2048_SIG_BYTES)
        return try {
            Signature.getInstance("SHA256withRSA").run {
                initVerify(publicKey)
                update(data)
                verify(rawSig)
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun parseProperties(text: String): Map<String, String> =
        buildMap {
            for (line in text.lines()) {
                val eq = line.indexOf('=')
                if (eq > 0) {
                    put(line.substring(0, eq).trim(), line.substring(eq + 1).trim())
                }
            }
        }

    private fun updateProperties(
        old: String,
        fileHashAndSize: Pair<ByteArray, Long>,
        metadataHashAndSize: Pair<ByteArray, Long>
    ): String {
        val replacements = mapOf(
            "FILE_HASH" to base64(fileHashAndSize.first),
            "FILE_SIZE" to fileHashAndSize.second.toString(),
            "METADATA_HASH" to base64(metadataHashAndSize.first),
            "METADATA_SIZE" to metadataHashAndSize.second.toString()
        )
        return old.lines().joinToString("\n") { line ->
            val key = line.substringBefore('=', "")
            if (key in replacements) "$key=${replacements[key]}" else line
        }
    }

    private fun base64(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)

    /** Builds the 267-byte signature block: 0a8802 128002 <256B signature> 1d00010000. */
    internal fun buildSigBlob(signature: ByteArray): ByteArray {
        require(signature.size == RSA_2048_SIG_BYTES) { "RSA-2048 signature must be 256 bytes" }
        return ByteArrayOutputStream(SIG_BLOB_SIZE).use { out ->
            out.write(SIG_BLOB_OUTER_HEAD)
            out.write(SIG_BLOB_INNER_HEAD)
            out.write(signature)
            out.write(SIG_BLOB_TAIL)
            out.toByteArray()
        }
    }

    private fun signData(privateKey: PrivateKey, data: ByteArray): ByteArray =
        Signature.getInstance("SHA256withRSA").run {
            initSign(privateKey)
            update(data)
            sign()
        }

    /** Signs a pre-computed SHA-256 digest via NONEwithRSA + DigestInfo(SHA-256). */
    private fun signDigest(privateKey: PrivateKey, digest: ByteArray): ByteArray {
        require(digest.size == 32) { "Expected SHA-256 digest" }
        val digestInfo = byteArrayOf(
            0x30, 0x31, 0x30, 0x0d, 0x06, 0x09, 0x60.toByte(), 0x86.toByte(),
            0x48, 0x01, 0x65, 0x03, 0x04, 0x02, 0x01, 0x05, 0x00, 0x04, 0x20
        ) + digest
        return Signature.getInstance("NONEwithRSA").run {
            initSign(privateKey)
            update(digestInfo)
            sign()
        }
    }

    private fun findManifestField(manifest: ByteArray, target: Long): Long? {
        var i = 0
        while (i < manifest.size) {
            val (key, next) = readVarint(manifest, i)
            val field = key ushr 3
            val wireType = (key and 0x7).toInt()
            i = next
            when (wireType) {
                0 -> {
                    val (v, n) = readVarint(manifest, i)
                    i = n
                    if (field == target) return v
                }
                2 -> {
                    val (len, n) = readVarint(manifest, i)
                    i = n + len.toInt()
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
            require(i < buf.size) { "varint out of bounds" }
            val b = buf[i].toInt() and 0xff
            i++
            result = result or ((b and 0x7f).toLong() shl shift)
            if (b and 0x80 == 0) break
            shift += 7
        }
        return result to i
    }

    private fun rewriteManifestField(manifest: ByteArray, field: Long, value: Long): ByteArray {
        val out = ByteArrayOutputStream(manifest.size + 16)
        var i = 0
        var replaced = false
        while (i < manifest.size) {
            val keyStart = i
            val (key, afterKey) = readVarint(manifest, i)
            val fieldNum = key ushr 3
            val wireType = (key and 0x7).toInt()
            i = afterKey
            when (wireType) {
                0 -> {
                    val (_, afterValue) = readVarint(manifest, i)
                    if (fieldNum == field) {
                        out.write(encodeVarint(field shl 3))
                        out.write(encodeVarint(value))
                        replaced = true
                    } else {
                        out.write(manifest, keyStart, afterValue - keyStart)
                    }
                    i = afterValue
                }
                2 -> {
                    val (len, afterLen) = readVarint(manifest, i)
                    val end = afterLen + len.toInt()
                    out.write(manifest, keyStart, end - keyStart)
                    i = end
                }
                5 -> {
                    out.write(manifest, keyStart, i + 4 - keyStart)
                    i += 4
                }
                1 -> {
                    out.write(manifest, keyStart, i + 8 - keyStart)
                    i += 8
                }
                else -> return manifest
            }
        }
        if (!replaced) {
            out.write(encodeVarint(field shl 3))
            out.write(encodeVarint(value))
        }
        return out.toByteArray()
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

    private fun putBeLong(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            buf[offset + i] = (value ushr ((7 - i) * 8)).toByte()
        }
    }

    private fun putBeInt(buf: ByteArray, offset: Int, value: Int) {
        for (i in 0 until 4) {
            buf[offset + i] = (value ushr ((3 - i) * 8)).toByte()
        }
    }

    /** Clamps 9-11 digit timestamp strings in PartitionUpdate sub-messages below [minThreshold] to [futureTimestamp]. */
    private fun clampPartitionVersions(
        manifest: ByteArray,
        minThreshold: Long,
        futureTimestamp: Long
    ): ByteArray {
        val out = ByteArrayOutputStream(manifest.size + 64)
        var i = 0
        var changed = false
        while (i < manifest.size) {
            val keyStart = i
            val (key, afterKey) = readVarint(manifest, i)
            val fieldNum = key ushr 3
            val wireType = (key and 0x7).toInt()
            i = afterKey
            when (wireType) {
                0 -> {
                    val (_, afterValue) = readVarint(manifest, i)
                    out.write(manifest, keyStart, afterValue - keyStart)
                    i = afterValue
                }
                2 -> {
                    val (len, afterLen) = readVarint(manifest, i)
                    val end = afterLen + len.toInt()
                    val content = manifest.copyOfRange(afterLen, end)
                    val rewritten = if (fieldNum == FIELD_PARTITIONS) {
                        clampTimestampStrings(content, minThreshold, futureTimestamp)
                    } else {
                        content
                    }
                    if (!rewritten.contentEquals(content)) {
                        changed = true
                    }
                    out.write(manifest, keyStart, afterKey - keyStart)
                    out.write(encodeVarint(rewritten.size.toLong()))
                    out.write(rewritten)
                    i = end
                }
                5 -> {
                    out.write(manifest, keyStart, i + 4 - keyStart)
                    i += 4
                }
                1 -> {
                    out.write(manifest, keyStart, i + 8 - keyStart)
                    i += 8
                }
                else -> return manifest
            }
        }
        return if (changed) out.toByteArray() else manifest
    }

    private fun clampTimestampStrings(
        message: ByteArray,
        minThreshold: Long,
        futureTimestamp: Long
    ): ByteArray {
        val out = ByteArrayOutputStream(message.size + 16)
        var i = 0
        var changed = false
        while (i < message.size) {
            val keyStart = i
            val (key, afterKey) = readVarint(message, i)
            val wireType = (key and 0x7).toInt()
            i = afterKey
            when (wireType) {
                0 -> {
                    val (_, afterValue) = readVarint(message, i)
                    out.write(message, keyStart, afterValue - keyStart)
                    i = afterValue
                }
                2 -> {
                    val (len, afterLen) = readVarint(message, i)
                    val end = afterLen + len.toInt()
                    val content = message.copyOfRange(afterLen, end)
                    val asText = content.toString(Charsets.US_ASCII)
                    val numeric = asText.length in 9..11 && asText.all { it.isDigit() }
                    if (numeric && asText.toLong() < minThreshold) {
                        val newText = futureTimestamp.toString().toByteArray(Charsets.US_ASCII)
                        out.write(message, keyStart, afterKey - keyStart)
                        out.write(encodeVarint(newText.size.toLong()))
                        out.write(newText)
                        changed = true
                    } else {
                        out.write(message, keyStart, end - keyStart)
                    }
                    i = end
                }
                5 -> {
                    out.write(message, keyStart, i + 4 - keyStart)
                    i += 4
                }
                1 -> {
                    out.write(message, keyStart, i + 8 - keyStart)
                    i += 8
                }
                else -> return message
            }
        }
        return if (changed) out.toByteArray() else message
    }

    private fun readFully(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(out, read, count - read)
            require(n > 0) { "unexpected EOF" }
            read += n
        }
        return out
    }

    private fun readBeLong(buf: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (buf[offset + i].toLong() and 0xff)
        }
        return result
    }

    private fun readBeInt(buf: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 4) {
            result = (result shl 8) or (buf[offset + i].toLong() and 0xff)
        }
        return result
    }

    private fun concat(a: ByteArray, b: ByteArray): ByteArray = a + b
}
