package com.example.subq_code.data

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.RebaseCommand
import org.eclipse.jgit.api.ResetCommand
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.RepositoryState
import org.eclipse.jgit.merge.MergeStrategy
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.eclipse.jgit.transport.CredentialsProvider
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.RemoteRefUpdate
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAIN = "main"

/** Снимок состояния репозитория для панели файлов. */
data class GitState(
    val initialized: Boolean = false,
    val branch: String = "",
    val changes: List<String> = emptyList(),
    val lastCommit: String = ""
)

/**
 * Полный локальный и облачный Git на JGit (чистая Java, без нативных бинарников).
 * Работает только внутри папки проекта, никаких системных путей не касается.
 */
class GitManager(
    private val root: File,
    private val remoteUrl: String = "",
    private val token: String = "",
    private val authorName: String = "Falke Code",
    private val authorEmail: String = "falke@code.local"
) {

    private fun isInitialized(): Boolean = File(root, ".git").isDirectory

    private fun repository(): Repository {
        if (!isInitialized()) throw IllegalStateException("Git не инициализирован. Вызовите git_init.")
        return FileRepositoryBuilder()
            .setGitDir(File(root, ".git"))
            .setWorkTree(root)
            .readEnvironment()
            .build()
    }

    private fun <T> withGit(block: (Git) -> T): T {
        val repo = repository()
        return Git(repo).use { git -> block(git) }
    }

    private fun credentials(): CredentialsProvider? =
        token.takeIf { it.isNotBlank() }
            ?.let { UsernamePasswordCredentialsProvider(authorName.ifBlank { "git" }, it) }

    private fun configureRemote(repo: Repository) {
        if (remoteUrl.isBlank()) return
        val config = repo.config
        config.setString("remote", "origin", "url", remoteUrl.trim())
        config.setString("remote", "origin", "fetch", "+refs/heads/*:refs/remotes/origin/*")
        config.save()
    }

    private fun person(): PersonIdent = PersonIdent(authorName.ifBlank { "Falke Code" }, authorEmail.ifBlank { "falke@code.local" })

    /**
     * Ветка по умолчанию — main. Если JGit когда-то создал master (или другая ветка
     * осталась в репозитории), переименовываем её в main и настраиваем upstream origin/main,
     * чтобы push и pull шли в ту же ветку, которую слушает авто-синхронизатор на ПК.
     */
    private fun ensureMainBranch(git: Git): String {
        val repo = git.repository
        val branch = repo.branch ?: MAIN
        if (branch != MAIN) {
            if (repo.resolve("refs/heads/$MAIN") == null) {
                git.branchRename().setOldName(branch).setNewName(MAIN).call()
            } else {
                git.checkout().setName(MAIN).call()
            }
        }
        val config = repo.config
        if (config.getString("branch", MAIN, "merge") != "refs/heads/$MAIN") {
            config.setString("branch", MAIN, "remote", "origin")
            config.setString("branch", MAIN, "merge", "refs/heads/$MAIN")
        }
        // Идентичность нужна merge-коммиту (rebase/merge читают её из конфига).
        config.setString("user", null, "name", authorName.ifBlank { "Falke Code" })
        config.setString("user", null, "email", authorEmail.ifBlank { "falke@code.local" })
        config.save()
        return MAIN
    }

    /** Сохраняет незакоммиченные правки, чтобы rebase/merge не потерял их. */
    private fun commitDirty(git: Git, message: String): Boolean {
        val status = git.status().call()
        val dirty = status.changed.size + status.added.size + status.modified.size +
            status.removed.size + status.untracked.size > 0
        if (!dirty) return false
        git.add().addFilepattern(".").call()
        git.commit()
            .setMessage(message)
            .setAuthor(person())
            .setCommitter(person())
            .call()
        return true
    }

    // ---------------- Чтение ----------------

    fun state(): GitState {
        if (!isInitialized()) return GitState(initialized = false)
        return runCatching {
            withGit { git ->
                runCatching { ensureMainBranch(git) }
                val status = git.status().call()
                val branch = git.repository.branch ?: MAIN
                val changed = sortedSetOf<String>()
                status.added.forEach { changed += "A $it" }
                status.changed.forEach { changed += "M $it" }
                status.modified.forEach { changed += "M $it" }
                status.removed.forEach { changed += "D $it" }
                status.missing.forEach { changed += "! $it" }
                status.untracked.forEach { changed += "? $it" }
                status.conflicting.forEach { changed += "U $it" }
                val last = git.log().setMaxCount(1).call().firstOrNull()
                GitState(
                    initialized = true,
                    branch = branch,
                    changes = changed.toList(),
                    lastCommit = last?.let { "${it.name.take(7)} ${it.shortMessage}" }.orEmpty()
                )
            }
        }.getOrElse { GitState(initialized = true) }
    }

    // ---------------- Инструменты агента ----------------

    fun init(): String {
        if (isInitialized()) return "Git уже инициализирован: ${state().branch}"
        Git.init().setDirectory(root).setInitialBranch(MAIN).call().use { git ->
            configureRemote(git.repository)
            return "Git инициализирован в ${root.name} · ветка ${git.repository.branch ?: MAIN}"
        }
    }

    fun status(): String {
        val st = state()
        if (!st.initialized) return "Git не инициализирован. Вызовите git_init."
        return buildString {
            append("Ветка: ${st.branch}")
            if (st.lastCommit.isNotBlank()) append(" · последний коммит: ${st.lastCommit}")
            append("\n")
            append(if (st.changes.isEmpty()) "Рабочее дерево чистое" else st.changes.joinToString("\n"))
        }
    }

    fun diff(): String = withGit { git ->
        val out = ByteArrayOutputStream()
        val text = DiffFormatter(out).use { formatter ->
            formatter.setRepository(git.repository)
            val entries = git.diff().call()
            entries.forEach { formatter.format(it) }
            formatter.flush()
            out.toString("UTF-8")
        }
        if (text.isBlank()) "Изменений нет" else text.take(20_000)
    }

    fun commit(message: String): String {
        val text = message.trim().ifBlank { "Update from Falke Code" }
        return withGit { git ->
            git.add().addFilepattern(".").call()
            val status = git.status().call()
            if (status.changed.isEmpty() && status.added.isEmpty() && status.modified.isEmpty() &&
                status.removed.isEmpty() && status.untracked.isEmpty()
            ) {
                "Нечего коммитить: рабочее дерево чистое"
            } else {
                val commit = git.commit()
                    .setMessage(text)
                    .setAuthor(person())
                    .setCommitter(person())
                    .call()
                "Коммит ${commit.name.take(7)}: $text"
            }
        }
    }

    fun log(limit: Int = 10): String = withGit { git ->
        val fmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val commits = git.log().setMaxCount(limit.coerceIn(1, 50)).call().toList()
        if (commits.isEmpty()) "История пуста"
        else commits.joinToString("\n") {
            "${it.name.take(7)} · ${fmt.format(Date(it.commitTime * 1000L))} · ${it.authorIdent.name} · ${it.shortMessage}"
        }
    }

    /** Откат рабочего дерева к последнему коммиту (с подтверждением в режиме «Спрашивать»). */
    fun restore(): String = withGit { git ->
        val before = git.status().call().let { it.changed.size + it.modified.size + it.untracked.size }
        git.reset().setMode(ResetCommand.ResetType.HARD).call()
        git.clean().setCleanDirectories(true).call()
        "Откат выполнен: восстановлено $before путей к последнему коммиту"
    }

    /** Прерывает незавершённый rebase, чтобы репозиторий не остался в промежуточном состоянии. */
    private fun abortRebaseIfNeeded(git: Git) {
        if (git.repository.repositoryState != RepositoryState.SAFE) {
            runCatching { git.rebase().setOperation(RebaseCommand.Operation.ABORT).call() }
        }
    }

    /**
     * Клонирует сохранённый в настройках remote в папку; если там уже репозиторий,
     * обновляет origin и делает pull. Токен и автор берутся из настроек.
     */
    fun cloneTo(target: File): String {
        if (remoteUrl.isBlank()) return "Не задан Git Remote URL в настройках проекта"
        val url = remoteUrl.trim()
        if (File(target, ".git").isDirectory) {
            val repo = FileRepositoryBuilder()
                .setGitDir(File(target, ".git"))
                .setWorkTree(target)
                .readEnvironment()
                .build()
            Git(repo).use { git ->
                configureRemote(git.repository)
                val branch = ensureMainBranch(git)
                val result = git.pull()
                    .setRemote("origin")
                    .setRemoteBranchName(branch)
                    .setRebase(true)
                    .setCredentialsProvider(credentials())
                    .call()
                return if (result.isSuccessful) {
                    "Репозиторий уже есть: ${target.path} · pull $branch выполнен"
                } else {
                    "Репозиторий уже есть: ${target.path} · pull не удался, изменения не применены"
                }
            }
        }
        if (target.exists() && target.list()?.isNotEmpty() == true) {
            return "Папка ${target.path} не пуста и не является Git-репозиторием"
        }
        target.parentFile?.mkdirs()
        Git.cloneRepository()
            .setURI(url)
            .setDirectory(target)
            .setCredentialsProvider(credentials())
            .call().use { git ->
                val branch = ensureMainBranch(git)
                return "Клонирован $url -> ${target.path} (ветка $branch)"
            }
    }

    fun push(): String = withGit { git ->
        if (remoteUrl.isBlank()) return@withGit "Не задан Git Remote URL в настройках проекта"
        configureRemote(git.repository)
        val branch = ensureMainBranch(git)
        abortRebaseIfNeeded(git)
        commitDirty(git, "auto: локальные правки перед push")
        // pull --rebase перед push, чтобы не затереть удалённые изменения.
        val pullError = runCatching {
            git.pull()
                .setRemote("origin")
                .setRemoteBranchName(branch)
                .setRebase(true)
                .setCredentialsProvider(credentials())
                .call()
        }.fold(
            onSuccess = { result -> if (result.isSuccessful) null else "конфликт при rebase" },
            onFailure = { error ->
                error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "ошибка"
            }
        )
        abortRebaseIfNeeded(git)
        val refSpec = RefSpec("refs/heads/$branch:refs/heads/$branch")
        fun pushOnce() = git.push()
            .setRemote("origin")
            .setRefSpecs(refSpec)
            .setCredentialsProvider(credentials())
            .call()
            .flatMap { it.remoteUpdates }
        var updates = pushOnce()
        var merged = false
        if (updates.any { it.status == RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD }) {
            // Ветки разошлись (например, телефон и ПК начинали независимо):
            // объединяем истории, но содержимое телефона остаётся главным.
            git.fetch().setRemote("origin").setCredentialsProvider(credentials()).call()
            val remote = git.repository.resolve("refs/remotes/origin/$branch")
                ?: return@withGit "Push отклонён: origin/$branch разошёлся, объединить не удалось"
            git.merge()
                .include(remote)
                .setStrategy(MergeStrategy.OURS)
                .setCommit(true)
                .setMessage("sync: объединение телефона с origin/$branch")
                .call()
            updates = pushOnce()
            merged = true
        }
        val failed = updates.firstOrNull {
            it.status != RemoteRefUpdate.Status.OK && it.status != RemoteRefUpdate.Status.UP_TO_DATE
        }
        if (failed != null) {
            val reason = failed.message?.takeIf { it.isNotBlank() } ?: failed.status.name
            return@withGit "Push не выполнен ($branch): $reason"
        }
        val note = pullError?.let { " (pull: $it)" }.orEmpty()
        when {
            merged -> "Push выполнен: $branch -> origin/$branch (истории объединены, файлы телефона сохранены)$note"
            updates.all { it.status == RemoteRefUpdate.Status.UP_TO_DATE } -> "Push: всё уже синхронизировано ($branch)$note"
            else -> "Push выполнен: $branch -> origin/$branch$note"
        }
    }

    /**
     * Переключается на ветку исправления Issue (создаёт от текущей, если её ещё нет).
     * Незакоммиченные правки агента переносятся в новую ветку без потерь.
     */
    fun checkoutFixBranch(branch: String): String {
        val name = branch.trim()
        if (name.isBlank()) return "Пустое имя ветки"
        return withGit { git ->
            runCatching { ensureMainBranch(git) }
            val exists = git.repository.resolve("refs/heads/$name") != null
            if (exists) {
                git.checkout().setName(name).call()
                "Ветка $name уже существует: переключён на неё"
            } else {
                git.checkout().setCreateBranch(true).setName(name).call()
                "Создана ветка $name"
            }
        }
    }

    /** Коммит всех изменений в текущей ветке (main при этом не меняется). */
    fun commitCurrentBranch(message: String): String {
        val text = message.trim().ifBlank { "Update from Falke Code" }
        return withGit { git ->
            git.add().addFilepattern(".").call()
            val status = git.status().call()
            if (status.changed.isEmpty() && status.added.isEmpty() && status.modified.isEmpty() &&
                status.removed.isEmpty() && status.untracked.isEmpty()
            ) {
                "Нечего коммитить: рабочее дерево чистое"
            } else {
                val commit = git.commit()
                    .setMessage(text)
                    .setAuthor(person())
                    .setCommitter(person())
                    .call()
                "Коммит ${commit.name.take(7)}: $text"
            }
        }
    }

    /** Публикует текущую ветку (например fix/issue-N) в origin без merge/pull main. */
    fun pushCurrentBranch(): String = withGit { git ->
        if (remoteUrl.isBlank()) return@withGit "Не задан Git Remote URL в настройках проекта"
        configureRemote(git.repository)
        val branch = git.repository.branch ?: MAIN
        val updates = git.push()
            .setRemote("origin")
            .setRefSpecs(RefSpec("refs/heads/$branch:refs/heads/$branch"))
            .setCredentialsProvider(credentials())
            .call()
            .flatMap { it.remoteUpdates }
        val failed = updates.firstOrNull {
            it.status != RemoteRefUpdate.Status.OK && it.status != RemoteRefUpdate.Status.UP_TO_DATE
        }
        if (failed != null) {
            val reason = failed.message?.takeIf { it.isNotBlank() } ?: failed.status.name
            "Push не выполнен ($branch): $reason"
        } else {
            "Push выполнен: $branch -> origin/$branch"
        }
    }

    fun pull(): String = withGit { git ->
        if (remoteUrl.isBlank()) return@withGit "Не задан Git Remote URL в настройках проекта"
        configureRemote(git.repository)
        val branch = ensureMainBranch(git)
        abortRebaseIfNeeded(git)
        commitDirty(git, "auto: локальные правки перед pull")
        val result = git.pull()
            .setRemote("origin")
            .setRemoteBranchName(branch)
            .setRebase(true)
            .setCredentialsProvider(credentials())
            .call()
        if (!result.isSuccessful) {
            abortRebaseIfNeeded(git)
            return@withGit "Pull: конфликт с origin/$branch, откат выполнен · изменения не применены"
        }
        "Pull: успешно · ${result.fetchResult?.messages?.takeIf { it.isNotBlank() } ?: "без конфликтов"}"
    }
}
