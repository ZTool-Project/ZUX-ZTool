package com.qimian233.ztool.utils

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Objects
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object FileUtils {

    /**
     * Package multiple files into a zip
     * @param files files to package
     * @param outputZip output zip file
     * @return whether it succeeded
     */
    fun createZipFromFiles(files: Array<File>?, outputZip: File?): Boolean {
        if (files == null || files.isEmpty() || outputZip == null) return false

        try {
            FileOutputStream(outputZip).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    val buffer = ByteArray(1024)

                    for (file in files) {
                        if (!file.exists() || file.isDirectory) continue

                        FileInputStream(file).use { fis ->
                            val zipEntry = ZipEntry(file.name)
                            zos.putNextEntry(zipEntry)

                            var length: Int
                            while (fis.read(buffer).also { length = it } > 0) {
                                zos.write(buffer, 0, length)
                            }
                            zos.closeEntry()
                        }
                    }
                }
            }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    /**
     * Package a directory into a zip, preserving the subdirectory structure
     * @param sourceDir source directory to package
     * @param outputZip output zip file
     * @return whether it succeeded
     */
    fun createZipFromDirectory(sourceDir: File?, outputZip: File?): Boolean =
        createZipFromDirectory(sourceDir, outputZip, emptyMap())

    /**
     * Package a directory into a zip, preserving the subdirectory structure, then append
     * [extraEntries] (entry path -> raw bytes) at the archive root. Used to ship a
     * generated system brief alongside the collected logs.
     * @param sourceDir source directory to package
     * @param outputZip output zip file
     * @param extraEntries additional root-level entries, written after the directory content
     * @return whether it succeeded
     */
    fun createZipFromDirectory(
        sourceDir: File?,
        outputZip: File?,
        extraEntries: Map<String, ByteArray>
    ): Boolean {
        if (sourceDir == null || !sourceDir.exists() || !sourceDir.isDirectory || outputZip == null) return false

        return try {
            FileOutputStream(outputZip).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    val buffer = ByteArray(1024)
                    val basePath = sourceDir.absolutePath

                    addFilesToZip(sourceDir, basePath, zos, buffer)

                    for ((entryName, content) in extraEntries) {
                        zos.putNextEntry(ZipEntry(entryName))
                        zos.write(content)
                        zos.closeEntry()
                    }
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Package selected [directories] (zip prefix -> directory) and root [extraEntries]
     * into [outputZip]. Returns false and removes [outputZip] if zero entries are written.
     */
    fun createZipFromEntries(
        directories: Map<String, File>,
        outputZip: File?,
        extraEntries: Map<String, ByteArray> = emptyMap()
    ): Boolean {
        if (outputZip == null) return false

        var writtenEntries = 0
        try {
            FileOutputStream(outputZip).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    val buffer = ByteArray(1024)

                    for ((prefix, dir) in directories) {
                        if (!dir.exists() || !dir.isDirectory) continue
                        val cleanPrefix = prefix.trim('/')
                        val basePath = dir.absolutePath
                        writtenEntries += addFilesToZip(dir, basePath, cleanPrefix, zos, buffer)
                    }

                    for ((entryName, content) in extraEntries) {
                        zos.putNextEntry(ZipEntry(entryName))
                        zos.write(content)
                        zos.closeEntry()
                        writtenEntries++
                    }
                }
            }
            if (writtenEntries == 0) {
                outputZip.delete()
                return false
            }
            return true
        } catch (e: Exception) {
            outputZip.delete()
            return false
        }
    }

    private fun addFilesToZip(dir: File, basePath: String, zos: ZipOutputStream, buffer: ByteArray) {
        addFilesToZip(dir, basePath, "", zos, buffer)
    }

    private fun addFilesToZip(
        dir: File,
        basePath: String,
        prefix: String,
        zos: ZipOutputStream,
        buffer: ByteArray
    ): Int {
        val files = dir.listFiles() ?: return 0
        var count = 0

        for (file in files) {
            if (file.isDirectory) {
                count += addFilesToZip(file, basePath, prefix, zos, buffer)
            } else {
                // Normalize path separators for zip entries
                val relativePath = file.absolutePath.substring(basePath.length + 1).replace(File.separatorChar, '/')
                val entryName = if (prefix.isEmpty()) relativePath else "$prefix/$relativePath"

                FileInputStream(file).use { fis ->
                    val zipEntry = ZipEntry(entryName)
                    zos.putNextEntry(zipEntry)

                    var length: Int
                    while (fis.read(buffer).also { length = it } > 0) {
                        zos.write(buffer, 0, length)
                    }
                    zos.closeEntry()
                    count++
                }
            }
        }
        return count
    }

    // Recursively delete a directory
    fun deleteRecursive(fileOrDirectory: File?) {
        if (fileOrDirectory == null || !fileOrDirectory.exists()) return

        if (fileOrDirectory.isDirectory) {
            fileOrDirectory.listFiles()?.forEach { child ->
                deleteRecursive(child)
            }
        }
        fileOrDirectory.delete()
    }

    // Read file content as a string
    fun readFileContent(file: File): String? {
        return try {
            FileInputStream(file).use { inputStream ->
                val buffer = ByteArray(file.length().toInt())
                val read = inputStream.read(buffer)
                if (read == -1) null else String(buffer, StandardCharsets.UTF_8)
            }
        } catch (e: Exception) {
            null
        }
    }

    // Write a string to a file
    @Throws(IOException::class)
    fun writeStringToFile(file: File, content: String) {
        FileOutputStream(file).use { fos ->
            fos.write(content.toByteArray(StandardCharsets.UTF_8))
        }
    }

    // Copy assets to a normal directory
    fun copyAssetsToDirectory(context: Context, assetsPath: String, targetDir: File): Boolean {
        val assetManager = context.assets
        return try {
            val files = assetManager.list(assetsPath)
            if (files == null || files.isEmpty()) {
                // File
                assetManager.open(assetsPath).use { input ->
                    FileOutputStream(File(targetDir, File(assetsPath).name)).use { out ->
                        val buffer = ByteArray(1024)
                        var length: Int
                        while (input.read(buffer).also { length = it } > 0) {
                            out.write(buffer, 0, length)
                        }
                    }
                }
            } else {
                // Directory
                if (!targetDir.exists() && !targetDir.mkdirs()) return true
                for (file in files) {
                    val fullAssetsPath = if (assetsPath.isEmpty()) file else assetsPath + "/" + file
                    val targetFile = File(targetDir, file)
                    if (Objects.requireNonNull(assetManager.list(fullAssetsPath)).isNotEmpty()) {
                        if (!targetFile.mkdirs()) return true
                        if (copyAssetsToDirectory(context, fullAssetsPath, targetFile)) return true
                    } else {
                        assetManager.open(fullAssetsPath).use { input ->
                            FileOutputStream(targetFile).use { out ->
                                val buffer = ByteArray(1024)
                                var length: Int
                                while (input.read(buffer).also { length = it } > 0) {
                                    out.write(buffer, 0, length)
                                }
                            }
                        }
                    }
                }
            }
            false // Success
        } catch (e: IOException) {
            true // Failure
        }
    }
}
