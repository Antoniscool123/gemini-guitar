package com.aiguitarcoach.ai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.aiguitarcoach.data.DeviceHardwareInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedModelResult(
    val file: File,
    val displayName: String,
    val sizeBytes: Long
)

class ModelManager(private val context: Context) {

    fun modelsDir(): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getHardwareInfo(): DeviceHardwareInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(context.filesDir.absolutePath)
        val freeStorage = stat.availableBytes

        return DeviceHardwareInfo(
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            freeStorageBytes = freeStorage
        )
    }

    suspend fun importModelFromUri(
        uri: Uri,
        onProgress: (bytesCopied: Long, totalBytes: Long) -> Unit
    ): Result<ImportedModelResult> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "model.gguf"
            if (!displayName.lowercase().endsWith(".gguf")) {
                throw IllegalArgumentException("Vælg en fil med endelsen .gguf")
            }
            val totalBytes = resolveFileSize(uri)
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(modelsDir(), safeName)
            val temp = File(modelsDir(), "$safeName.part")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    val buf = ByteArray(1024 * 256)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        copied += n
                        onProgress(copied, totalBytes)
                    }
                    output.flush()
                }
            } ?: throw IllegalStateException("Kunne ikke læse den valgte fil.")

            if (!validateGgufHeader(temp)) {
                temp.delete()
                throw IllegalArgumentException("Filen har ikke en gyldig GGUF-header.")
            }

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            ImportedModelResult(target, displayName, target.length())
        }
    }

    fun deleteModelFile(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        if (file.exists() && file.canonicalPath.startsWith(modelsDir().canonicalPath)) {
            file.delete()
        }
    }

    fun validateGgufHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 64L) return false
        return runCatching {
            file.inputStream().use { ins ->
                val magic = ByteArray(4)
                ins.read(magic) == 4 &&
                    magic[0] == 'G'.code.toByte() &&
                    magic[1] == 'G'.code.toByte() &&
                    magic[2] == 'U'.code.toByte() &&
                    magic[3] == 'F'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun resolveFileSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }
}
