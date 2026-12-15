package com.example.subq_code.tools

import java.io.File

/**
 * Жёсткий предохранитель системы: ни один инструмент агента не может
 * коснуться системных разделов Android или выполнить разрушительную
 * системную команду. Проверка идёт до любого действия с файлами и shell.
 * Пользовательские накопители (/storage/emulated/0 и USB OTG /storage/<UUID>)
 * при этом остаются доступными для чтения и записи.
 */
object SandboxGuard {

    /** Корень пользовательских накопителей: /storage/emulated/0 и /storage/<UUID>. */
    const val EXTERNAL_STORAGE_ROOT = "/storage"

    /** Системные разделы, закрытые для агента на уровне кода. */
    val SYSTEM_ROOTS = listOf(
        "/system", "/vendor", "/data", "/proc", "/dev", "/root", "/etc",
        "/sys", "/apex", "/odm", "/product", "/sbin", "/bin", "/usr",
        "/init", "/init.rc", "/lost+found"
    )

    private val dangerousBinaries = setOf(
        "su", "sudo", "reboot", "shutdown", "halt", "poweroff", "mount", "umount",
        "mkfs", "mkfs.ext4", "dd", "insmod", "rmmod", "flash", "fastboot",
        "pm", "am", "settings", "cmd", "service", "iptables", "ip6tables",
        "setprop", "magisk", "twrp", "chroot"
    )

    private val dangerousPatterns = listOf(
        Regex("""rm\s+(-[a-zA-Z]*[rf][a-zA-Z]*\s+)+/(\s|\*|$)"""),
        Regex("""rm\s+(-[a-zA-Z]*[rf][a-zA-Z]*\s+)+/\*"""),
        Regex("""chmod\s+(-R\s+)?777\s+/"""),
        Regex(""">\s*/dev/block"""),
        Regex("""dd\s+.*of=/dev/block"""),
        Regex("""(^|\s)chown\s+.*\s+/\s""")
    )

    private fun normalize(path: String): String =
        path.replace('\\', '/').trimEnd('/').ifEmpty { "/" }

    private fun inside(path: String, root: String): Boolean {
        val r = normalize(root)
        return path == r || path.startsWith("$r/")
    }

    /**
     * true для путей пользовательских накопителей: /storage/emulated/0, /storage/<UUID>.
     * Путь канонизируется, поэтому /storage/self/primary раскрывается в /storage/emulated/0,
     * а симлинк с накопителя в /data или /system остаётся заблокированным.
     */
    fun isExternalStorage(path: String): Boolean {
        val canonical = normalize(runCatching { File(path).canonicalPath }.getOrElse { path })
        return inside(canonical, EXTERNAL_STORAGE_ROOT) &&
            SYSTEM_ROOTS.none { inside(canonical, it) }
    }

    /** Проверяет, что путь лежит внутри одного из разрешённых корней или на внешнем накопителе. */
    fun checkPath(path: String, allowedRoots: List<File>) {
        val canonical = normalize(runCatching { File(path).canonicalPath }.getOrElse { path })
        val blockedRoot = SYSTEM_ROOTS.firstOrNull { inside(canonical, it) }
        if (blockedRoot != null && allowedRoots.none { inside(canonical, it.absolutePath) }) {
            throw SecurityException("Доступ к системному пути заблокирован: $path")
        }
        if (allowedRoots.any { inside(canonical, it.absolutePath) }) return
        // USB OTG-флешки и внешние накопители (/storage/<UUID>) разрешены как данные пользователя.
        if (isExternalStorage(canonical)) return
        throw SecurityException("Путь вне песочницы проекта и внешних папок: $path")
    }

    /**
     * Проверяет shell-команду. Возвращает текст ошибки или null, если команда безопасна.
     * Разрешённые корни (проект и внешние папки пользователя) не считаются системными.
     */
    fun validateCommand(command: String, allowedRoots: List<File>): String? {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "Пустая команда"
        if (trimmed.length > 8_000) return "Команда слишком длинная"

        for (pattern in dangerousPatterns) {
            if (pattern.containsMatchIn(trimmed)) {
                return "Защита системы: разрушительная команда заблокирована"
            }
        }

        // Каждый сегмент между ; && || | проверяем на опасный бинарник.
        val segments = trimmed.split(Regex("""[;&|]+"""))
        for (segment in segments) {
            val tokens = segment.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) continue
            var i = 0
            while (i < tokens.size && tokens[i].matches(Regex("""[A-Za-z_][A-Za-z0-9_]*=.*"""))) i++
            val binary = tokens.getOrNull(i)?.substringAfterLast('/')?.removeSurrounding("\"") ?: continue
            if (binary in dangerousBinaries) {
                return "Защита системы: команда «$binary» заблокирована"
            }
        }

        // Любой абсолютный путь в команде обязан лежать в разрешённом корне или на накопителе.
        val pathRegex = Regex("""(^|[\s'"=<>])(/[^\s'";&|<>]+)""")
        for (match in pathRegex.findAll(trimmed)) {
            val raw = match.groupValues[2]
            // Канонизация раскрывает .. и симлинки, чтобы /storage/... не увёл в /data.
            val path = normalize(runCatching { File(raw).canonicalPath }.getOrElse { raw })
            if (path == "/dev/null" || path == "/dev/stdin" || path == "/dev/stdout" ||
                path == "/dev/stderr" || path == "/dev/urandom"
            ) {
                continue
            }
            if (path == "/") return "Защита системы: корень файловой системы запрещён"
            if (isExternalStorage(path)) continue
            val blockedRoot = SYSTEM_ROOTS.firstOrNull { inside(path, it) }
            if (blockedRoot != null && allowedRoots.none { inside(path, it.absolutePath) }) {
                return "Защита системы: путь $path заблокирован"
            }
        }
        return null
    }
}
