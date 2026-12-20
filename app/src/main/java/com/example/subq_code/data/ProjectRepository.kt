package com.example.subq_code.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class FileNode(
    val path: String,
    val name: String,
    val depth: Int,
    val isDirectory: Boolean
)

/**
 * Песочница проектов: только filesDir/projects/<имя_проекта>, любые пути
 * нормализуются и проверяются на выход за пределы корня проекта.
 */
class ProjectRepository(private val context: Context) {

    private val rootDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    fun listProjects(): List<String> =
        rootDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()

    fun sanitizeName(raw: String): String {
        // Пробелы и буквы (включая кириллицу) — допустимая часть имени проекта:
        // «Falke Code» должен остаться с пробелом, а не превратиться в Falke_Code.
        val cleaned = raw.trim()
            .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('_', '.', '-', ' ')
            .take(60)
        return cleaned.ifBlank { "project" }
    }

    /**
     * Безопасно вливает [sourceName] в [targetName]: файлы переносятся, конфликты
     * не перезаписываются (старый файл получает суффикс), исходная папка удаляется
     * только после успешного переноса. Чаты и ключи живут вне этих папок и не страдают.
     */
    fun mergeProject(sourceName: String, targetName: String): Boolean {
        val source = File(rootDir, sanitizeName(sourceName))
        if (!source.isDirectory) return false
        val target = File(rootDir, sanitizeName(targetName))
        if (source.canonicalFile == target.canonicalFile) return false
        if (!target.exists()) {
            if (runCatching { source.renameTo(target) }.getOrDefault(false)) return true
            return runCatching {
                source.copyRecursively(target, overwrite = false)
                source.deleteRecursively()
                true
            }.getOrDefault(false)
        }
        source.listFiles()?.forEach { child ->
            var destination = File(target, child.name)
            if (destination.exists()) {
                val base = child.name.substringBeforeLast('.', child.name)
                val ext = child.name.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }
                var index = 1
                do {
                    destination = File(target, "${base}_old${if (index > 1) "_$index" else ""}$ext")
                    index++
                } while (destination.exists())
            }
            val renamed = runCatching { child.renameTo(destination) }.getOrDefault(false)
            val moved = renamed || runCatching {
                child.copyRecursively(destination, overwrite = false)
                child.deleteRecursively()
                true
            }.getOrDefault(false)
            if (!moved) return@forEach
        }
        return runCatching { source.deleteRecursively() }.getOrDefault(false)
    }

    /**
     * Единый дефолтный проект Falke Code: старые дефолтные папки вливаются в него.
     * Возвращает список реально смигрированных имён.
     */
    fun migrateDefaultProjects(canonicalName: String, legacyNames: List<String>): List<String> {
        val migrated = mutableListOf<String>()
        legacyNames.distinct()
            .filter { it.isNotBlank() && it != canonicalName }
            .forEach { old ->
                val source = File(rootDir, sanitizeName(old))
                if (source.isDirectory && mergeProject(old, canonicalName)) migrated += old
            }
        return migrated
    }

    fun projectDir(name: String): File {
        val dir = File(rootDir, sanitizeName(name))
        dir.mkdirs()
        return dir
    }

    fun createProject(rawName: String): String {
        val name = sanitizeName(rawName)
        File(rootDir, name).mkdirs()
        return name
    }

    fun listTree(projectName: String): List<FileNode> {
        val root = projectDir(projectName)
        val result = mutableListOf<FileNode>()
        fun walk(dir: File, depth: Int) {
            if (depth > 8 || result.size >= 600) return
            val children = dir.listFiles()
                ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                ?: return
            for (child in children) {
                if (result.size >= 600) return
                // Внутренности .git не показываем в дереве, но оставляем в ZIP-экспорте.
                if (child.name == ".git") continue
                val rel = child.relativeTo(root).path.replace(File.separatorChar, '/')
                result += FileNode(rel, child.name, depth, child.isDirectory)
                if (child.isDirectory) walk(child, depth + 1)
            }
        }
        walk(root, 0)
        return result
    }

    fun readProjectFile(projectName: String, relPath: String): String? {
        val root = projectDir(projectName).canonicalFile
        val file = File(root, relPath).canonicalFile
        if (file == root || !file.path.startsWith(root.path + File.separator)) return null
        if (!file.isFile) return null
        return runCatching { file.readText() }.getOrNull()
    }

    fun zipProject(projectName: String): File {
        val root = projectDir(projectName)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(exportDir, "${root.name}.zip")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(root).path.replace(File.separatorChar, '/')
                zos.putNextEntry(ZipEntry(rel))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return zipFile
    }

    fun importTree(uri: Uri): String? {
        val resolver = context.contentResolver
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(uri, docId)
        val displayName = queryDisplayName(resolver, rootUri) ?: "imported"
        val target = projectDir(displayName)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(uri, docId)
        copyChildren(resolver, uri, childrenUri, target, 0)
        return target.name
    }

    private fun copyChildren(
        resolver: ContentResolver,
        treeUri: Uri,
        childrenUri: Uri,
        target: File,
        depth: Int
    ) {
        if (depth > 8) return
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val cursor = runCatching { resolver.query(childrenUri, projection, null, null, null) }
            .getOrNull() ?: return
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2).orEmpty()
                val safeName = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "file" }
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val dir = File(target, safeName)
                    if (!dir.canonicalPath.startsWith(target.canonicalPath + File.separator)) continue
                    dir.mkdirs()
                    copyChildren(
                        resolver,
                        treeUri,
                        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, id),
                        dir,
                        depth + 1
                    )
                } else {
                    val file = File(target, safeName)
                    if (!file.canonicalPath.startsWith(target.canonicalPath + File.separator)) continue
                    runCatching {
                        resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                            ?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                    }
                }
            }
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(
            uri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
