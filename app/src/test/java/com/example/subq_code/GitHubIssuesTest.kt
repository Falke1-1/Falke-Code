package com.example.subq_code

import com.example.subq_code.data.GitHubDeviceAuthManager
import com.example.subq_code.data.GitHubIssue
import com.example.subq_code.tools.TermuxRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubIssuesTest {

    private val issuesJson = """
        [
          {
            "number": 42,
            "title": "Fix settings crash",
            "body": "Steps to reproduce...",
            "state": "open",
            "html_url": "https://github.com/Falke1-1/Falke-Code/issues/42",
            "user": {"login": "Falke1-1"},
            "labels": [{"name": "bug"}, {"name": "android"}],
            "comments": 3
          },
          {
            "number": 43,
            "title": "A pull request sneaked in",
            "pull_request": {"url": "https://api.github.com/repos/Falke1-1/Falke-Code/pulls/43"}
          },
          {
            "number": 44,
            "title": "Add Termux runner",
            "body": null,
            "labels": [],
            "user": {"login": "tester"}
          }
        ]
    """.trimIndent()

    @Test
    fun parseIssuesSkipsPullRequestsAndKeepsIssueFields() {
        val issues = GitHubDeviceAuthManager.parseIssues(issuesJson)
        assertEquals(listOf(42, 44), issues.map { it.number })
        val first = issues.first()
        assertEquals("Fix settings crash", first.title)
        assertEquals("Steps to reproduce...", first.body)
        assertEquals("Falke1-1", first.userLogin)
        assertEquals(listOf("bug", "android"), first.labels)
        assertEquals(3, first.comments)
        assertEquals("https://github.com/Falke1-1/Falke-Code/issues/42", first.htmlUrl)
        assertEquals("", issues.last().body)
    }

    @Test
    fun parsePullRequestReadsUrlAndBranches() {
        val pr = GitHubDeviceAuthManager.parsePullRequest(
            """
            {"number": 77, "title": "Fix #42", "html_url": "https://github.com/Falke1-1/Falke-Code/pull/77",
             "head": {"ref": "fix/issue-42"}, "base": {"ref": "main"}}
            """.trimIndent()
        )
        assertNotNull(pr)
        assertEquals(77, pr!!.number)
        assertEquals("https://github.com/Falke1-1/Falke-Code/pull/77", pr.htmlUrl)
        assertEquals("fix/issue-42", pr.headBranch)
        assertEquals("main", pr.baseBranch)
        assertNull(GitHubDeviceAuthManager.parsePullRequest("""{"message":"bad"}"""))
    }

    @Test
    fun parseGitHubRepoSupportsHttpsAndSsh() {
        assertEquals(
            "Falke1-1" to "Falke-Code",
            GitHubDeviceAuthManager.parseGitHubRepo("https://github.com/Falke1-1/Falke-Code.git")
        )
        assertEquals(
            "Falke1-1" to "subq-sync",
            GitHubDeviceAuthManager.parseGitHubRepo("https://github.com/Falke1-1/subq-sync")
        )
        assertEquals(
            "owner" to "repo",
            GitHubDeviceAuthManager.parseGitHubRepo("git@github.com:owner/repo.git")
        )
        assertNull(GitHubDeviceAuthManager.parseGitHubRepo("https://gitlab.com/a/b.git"))
        assertNull(GitHubDeviceAuthManager.parseGitHubRepo(""))
    }

    @Test
    fun pullRequestBranchTitleAndBodyCloseTheIssue() {
        val issue = GitHubIssue(
            number = 42,
            title = "Fix settings crash",
            body = "Steps to reproduce..."
        )
        assertEquals("fix/issue-42", GitHubDeviceAuthManager.issueBranch(42))
        assertEquals("Fix #42: Fix settings crash", GitHubDeviceAuthManager.issueFixTitle(issue))
        val body = GitHubDeviceAuthManager.pullRequestBody(issue)
        assertTrue(body.startsWith("Closes #42"))
        assertTrue(body.contains("Fix settings crash"))
        assertTrue(body.contains("Steps to reproduce..."))
        assertEquals(
            "https://api.github.com/repos/o/r/issues?state=open&per_page=100",
            GitHubDeviceAuthManager.issuesUrl("o", "r")
        )
        assertEquals(
            "https://api.github.com/repos/o/r/pulls",
            GitHubDeviceAuthManager.pullsUrl("o", "r")
        )
    }

    @Test
    fun termuxRunnerDeclaresOfficialRunCommandContract() {
        assertEquals("com.termux", TermuxRunner.TERMUX_PACKAGE)
        assertEquals("com.termux.RUN_COMMAND", TermuxRunner.ACTION_RUN_COMMAND)
        assertEquals("com.termux.app.RunCommandService", TermuxRunner.SERVICE_CLASS)
        assertEquals("com.termux.RUN_COMMAND_PATH", TermuxRunner.EXTRA_COMMAND_PATH)
        assertEquals("com.termux.RUN_COMMAND_ARGUMENTS", TermuxRunner.EXTRA_ARGUMENTS)
        assertEquals("com.termux.RUN_COMMAND_WORKDIR", TermuxRunner.EXTRA_WORKDIR)
        assertEquals("com.termux.RUN_COMMAND_PENDING_INTENT", TermuxRunner.EXTRA_PENDING_INTENT)
        assertEquals("result", TermuxRunner.RESULT_BUNDLE)
        assertEquals("stdout", TermuxRunner.RESULT_STDOUT)
        assertEquals("stderr", TermuxRunner.RESULT_STDERR)
        assertEquals("exitCode", TermuxRunner.RESULT_EXIT_CODE)
        assertTrue(TermuxRunner.COMMAND_PRESETS.any { it.contains("gradlew test") })
        assertTrue(TermuxRunner.COMMAND_PRESETS.any { it.startsWith("javac") })
        assertTrue(TermuxRunner.COMMAND_PRESETS.any { it.startsWith("python") })
        assertTrue(TermuxRunner.COMMAND_PRESETS.any { it.startsWith("node") })
        assertTrue(TermuxRunner.NOT_INSTALLED_HINT.contains("Termux не установлен"))
        assertTrue(TermuxRunner.NOT_INSTALLED_HINT.contains("allow-external-apps=true"))
        assertFalse(TermuxRunner.NOT_INSTALLED_HINT.isBlank())
    }
}
