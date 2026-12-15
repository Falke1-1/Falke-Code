package com.example.subq_code.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File
import java.util.Locale

/** Подключённый накопитель: USB OTG-флешка, SD-карта или внутренняя память. */
data class StorageMount(
    val path: String,
    val label: String,
    val isUsb: Boolean,
    val freeBytes: Long,
    val totalBytes: Long
) {
    val name: String
        get() = File(path).name
}

/**
 * Накопители, которые Android монтирует в /storage/<UUID>/... (флешка через
 * Type-C переходник) и /storage/emulated/0 (внутренняя память). `self` не показываем.
 * Список берётся из StorageManager: сам каталог /storage приложению не читается.
 */
object ExternalStorage {

    val root: File = File("/storage")

    fun mounts(context: Context): List<StorageMount> {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            fromStorageManager(context)
        } else {
            emptyList()
        }
        val merged = if (result.isEmpty()) scanStorageDirectory() else result
        return merged.distinctBy { it.path }
            .sortedWith(compareByDescending<StorageMount> { it.isUsb }.thenBy { it.path })
    }

    private fun fromStorageManager(context: Context): List<StorageMount> {
        val manager = runCatching { context.getSystemService(StorageManager::class.java) }.getOrNull()
            ?: return emptyList()
        val volumes = runCatching { manager.storageVolumes }.getOrNull().orEmpty()
        return volumes.mapNotNull { volume ->
            if (volume.state != Environment.MEDIA_MOUNTED) return@mapNotNull null
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@mapNotNull null
            val dir = runCatching { volume.directory }.getOrNull() ?: return@mapNotNull null
            val label = runCatching { volume.getDescription(context) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: if (volume.isPrimary) "Внутренняя память" else "USB / внешний накопитель"
            mount(dir, label, isUsb = !volume.isPrimary)
        }
    }

    /** Старые Android (и запасной вариант): обычный скан /storage. */
    private fun scanStorageDirectory(): List<StorageMount> {
        val result = mutableListOf<StorageMount>()
        val children = runCatching { root.listFiles() }.getOrNull() ?: return result
        val emulated = File(root, "emulated").path
        for (child in children) {
            when {
                child.name == "self" -> continue
                child.name == "emulated" -> {
                    val shared = File(child, "0")
                    if (shared.isDirectory) result += mount(shared, "Внутренняя память", isUsb = false)
                }
                child.isDirectory -> {
                    // sdcard0 и подобные симлинки ведут во внутреннюю память — не дублируем.
                    val canonical = runCatching { child.canonicalPath }.getOrNull() ?: continue
                    if (canonical == emulated || canonical.startsWith("$emulated/")) continue
                    if (result.any { it.path == canonical }) continue
                    result += mount(File(canonical), "USB / внешний накопитель", isUsb = true)
                }
            }
        }
        return result
    }

    private fun mount(dir: File, label: String, isUsb: Boolean): StorageMount = StorageMount(
        path = dir.absolutePath,
        label = label,
        isUsb = isUsb,
        freeBytes = runCatching { dir.usableSpace }.getOrDefault(0L),
        totalBytes = runCatching { dir.totalSpace }.getOrDefault(0L)
    )

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "?"
        val gb = bytes / 1073741824.0
        return if (gb >= 1.0) String.format(Locale.US, "%.1f ГБ", gb)
        else String.format(Locale.US, "%.0f МБ", bytes / 1048576.0)
    }
}
