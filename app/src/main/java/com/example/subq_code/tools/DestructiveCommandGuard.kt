package com.example.subq_code.tools

/**
 * Детектор деструктивных bash-команд, которые требуют подтверждения пользователя
 * даже в режиме «Полный доступ»: rm -rf, git reset --hard, git push --force.
 *
 * Команда разбивается на сегменты по ; && || | и переводам строк, поэтому
 * безопасные команды вроде `echo "rm -rf"` не дают ложных срабатываний.
 */
object DestructiveCommandGuard {

    private val shellWrappers = setOf("sh", "bash", "zsh", "dash", "ash", "eval", "xargs")

    /** Причины, по которым команда считается деструктивной (пусто — безопасна). */
    fun reasons(command: String): List<String> {
        val text = command.trim()
        if (text.isEmpty()) return emptyList()
        val found = linkedSetOf<String>()
        collectReasons(text, found, depth = 0)
        return found.toList()
    }

    fun isDestructive(command: String): Boolean = reasons(command).isNotEmpty()

    private fun collectReasons(command: String, found: MutableSet<String>, depth: Int) {
        if (depth > 2) return
        val segments = command.split(Regex("""(?:&&|\|\||;|\||\n)+"""))
        for (rawSegment in segments) {
            var segment = rawSegment.trim()
            if (segment.isEmpty()) continue
            // Снимаем внешние кавычки сегмента и ведущие переменные окружения / sudo.
            segment = segment.removeSurrounding("\"").removeSurrounding("'").trim()
            val tokens = segment.split(Regex("""\s+""")).filter { it.isNotBlank() }
                .map { it.trim('"', '\'') }
                .filter { it.isNotEmpty() }
            if (tokens.isEmpty()) continue
            var index = 0
            while (index < tokens.size && (tokens[index] == "sudo" ||
                    tokens[index].matches(Regex("""[A-Za-z_][A-Za-z0-9_]*=.*""")) ||
                    tokens[index] == "env")
            ) {
                index++
            }
            val binary = tokens.getOrNull(index)?.substringAfterLast('/') ?: continue
            val args = tokens.drop(index + 1)

            if (binary == "rm") {
                checkRm(args, found)
            } else if (binary == "git") {
                checkGit(args, found)
            } else if (binary in shellWrappers) {
                // bash -c "rm -rf ..." / eval "...": проверяем вложенную команду.
                val nestedArgs = if (args.firstOrNull() == "-c") args.drop(1) else args
                val nested = nestedArgs.joinToString(" ").trim()
                if (nested.isNotEmpty()) collectReasons(nested, found, depth + 1)
            }
        }
    }

    private fun checkRm(args: List<String>, found: MutableSet<String>) {
        var recursive = false
        var force = false
        for (arg in args) {
            if (arg == "--") break
            if (!arg.startsWith("-")) continue
            if (arg == "--recursive") {
                recursive = true
            } else if (arg == "--force") {
                force = true
            } else if (arg.startsWith("--")) {
                continue
            } else {
                val flags = arg.drop(1)
                if (flags.any { it == 'r' || it == 'R' }) recursive = true
                if (flags.contains('f')) force = true
            }
        }
        if (recursive && force) {
            found += "rm -rf: рекурсивное удаление файлов"
        } else if (recursive) {
            found += "rm -r: рекурсивное удаление файлов"
        }
    }

    private fun checkGit(args: List<String>, found: MutableSet<String>) {
        // Пропускаем глобальные опции git до подкоманды (-C path, --git-dir=...).
        var i = 0
        while (i < args.size && args[i].startsWith("-")) {
            val opt = args[i]
            i++
            if (opt == "-C" || opt == "-c" || opt == "--git-dir" || opt == "--work-tree") i++
        }
        val subcommand = args.getOrNull(i)?.lowercase() ?: return
        val rest = args.drop(i + 1)
        when (subcommand) {
            "reset" -> {
                if (rest.any { it == "--hard" }) {
                    found += "git reset --hard: жёсткий сброс рабочей копии"
                }
            }
            "push" -> {
                val force = rest.any { arg ->
                    arg == "--force" || arg == "--force-with-lease" ||
                        arg.startsWith("--force-with-lease=") ||
                        (arg.startsWith("-") && !arg.startsWith("--") && arg.drop(1).contains('f'))
                }
                if (force) {
                    found += "git push --force: принудительная перезапись удалённой ветки"
                }
            }
            "clean" -> {
                val force = rest.any { arg ->
                    arg.startsWith("-") && !arg.startsWith("--") && arg.drop(1).contains('f')
                } || rest.any { it == "--force" }
                if (force) {
                    found += "git clean: удаление неотслеживаемых файлов"
                }
            }
        }
    }
}
