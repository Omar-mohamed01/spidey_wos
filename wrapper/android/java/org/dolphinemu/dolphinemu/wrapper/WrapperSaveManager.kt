package org.dolphinemu.dolphinemu.wrapper

import android.content.Context
import android.net.Uri
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object WrapperSaveManager {
    // Wii Title ID for Spider-Man: Web of Shadows (USA - R3SE52):
    // ASCII "R3SE" = 0x52 0x33 0x53 0x45 -> 00010000/52335345/data
    private const val WII_SAVE_REL_PATH = "Wii/title/00010000/52335345/data"

    fun suggestedExportFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "Spidey_WoS_R3SE52_Save_$stamp.zip"
    }

    fun resolveWiiSaveDir(context: Context): File? {
        val userDirPath = DirectoryInitialization.getUserDirectory()
            ?: context.getExternalFilesDir(null)?.absolutePath
            ?: return null
        return File(userDirPath, WII_SAVE_REL_PATH)
    }

    fun exportSave(context: Context, targetUri: Uri): Result<String> {
        return try {
            val saveDir = resolveWiiSaveDir(context)
                ?: return Result.failure(IllegalStateException("Dolphin user directory is not ready."))

            val files = collectFiles(saveDir)
            if (!saveDir.exists() || files.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No Wii save data found at $WII_SAVE_REL_PATH. Play and save in-game first.")
                )
            }

            var totalBytes = 0L
            context.contentResolver.openOutputStream(targetUri)?.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    for (f in files) {
                        val rel = saveDir.toURI().relativize(f.toURI()).path
                        zos.putNextEntry(ZipEntry(rel))
                        f.inputStream().use { input -> input.copyTo(zos) }
                        zos.closeEntry()
                        totalBytes += f.length()
                    }
                }
            } ?: return Result.failure(IllegalStateException("Could not open destination file for writing."))

            Result.success("Exported ${files.size} save file(s) (${(totalBytes / 1024).coerceAtLeast(1)} KB)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importSave(context: Context, sourceUri: Uri): Result<String> {
        return try {
            val saveDir = resolveWiiSaveDir(context)
                ?: return Result.failure(IllegalStateException("Dolphin user directory is not ready."))

            val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Could not open selected save file."))

            if (rawBytes.size < 4 || rawBytes[0] != 'P'.code.toByte() || rawBytes[1] != 'K'.code.toByte()) {
                return Result.failure(
                    IllegalArgumentException("Invalid Wii save archive. Expected a .zip exported from this wrapper.")
                )
            }

            if (saveDir.exists() && collectFiles(saveDir).isNotEmpty()) {
                val backupDir = File(saveDir.parentFile, "data.bak")
                if (backupDir.exists()) backupDir.deleteRecursively()
                saveDir.copyRecursively(backupDir, overwrite = true)
            }

            saveDir.mkdirs()
            val canonicalRoot = saveDir.canonicalPath
            var count = 0

            ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val outFile = File(saveDir, entry.name)
                        if (!outFile.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                            throw SecurityException("Invalid zip entry path: ${entry.name}")
                        }
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out -> zis.copyTo(out) }
                        count++
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (count == 0) {
                return Result.failure(IllegalArgumentException("The selected .zip archive contained no save files."))
            }

            Result.success("Imported $count Wii save file(s) into R3SE52. Backup saved as data.bak.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun collectFiles(dir: File): List<File> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.walkTopDown().filter { it.isFile }.toList()
    }
}
