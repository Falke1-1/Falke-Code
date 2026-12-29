package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.subq_code.data.GitHubIssue
import com.example.subq_code.data.GitHubPullRequest
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlass
import com.example.subq_code.ui.theme.SubQGreen
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/**
 * Вкладка/окно «GitHub Issues» подключённого репозитория:
 * список открытых Issue (PR отфильтрованы) и кнопка «Исправить и создать PR» на каждой.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubIssuesSheet(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onFixIssue: (GitHubIssue) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val issues = state.githubIssues
    val fixingNumber = state.issueFixIssue?.number
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SubQGlass,
        contentColor = SubQText,
        dragHandle = {
            Surface(
                color = SubQBorder,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 38.dp, height = 4.dp)
            ) {}
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FalkeLogo(size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "GitHub Issues",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        buildString {
                            append(state.githubIssuesRepo.ifBlank { "Репозиторий проекта" })
                            if (state.githubLogin.isNotBlank()) append(" · @${state.githubLogin}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = CodeFontFamily,
                        color = SubQMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VersionBadge(compact = true)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !state.githubIssuesBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.40f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SubQAccent)
                ) {
                    if (state.githubIssuesBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.6.dp,
                            color = SubQAccent
                        )
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Обновить", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "${issues.size} ${issuesWord(issues.size)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            state.githubIssuesError?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQError
                )
            }
            if (state.issueFixStatus.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    state.issueFixStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.issueFixStatus.startsWith("Ошибка")) SubQError else SubQAccent
                )
            }
            state.issuePullRequest?.let { pullRequest ->
                Spacer(Modifier.height(8.dp))
                PullRequestCard(
                    pullRequest = pullRequest,
                    issueNumber = state.issueFixIssue?.number,
                    onOpen = onOpenUrl
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalEdgeFade(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (issues.isEmpty() && !state.githubIssuesBusy) {
                    item(key = "issues_empty") {
                        Text(
                            when {
                                state.githubIssuesError != null -> "Не удалось загрузить Issues"
                                state.githubLogin.isBlank() -> "Войдите через GitHub, чтобы увидеть Issues"
                                else -> "Открытых Issues нет"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQMuted,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                items(issues, key = { it.number }) { issue ->
                    GitHubIssueCard(
                        issue = issue,
                        fixing = fixingNumber == issue.number,
                        onFix = { onFixIssue(issue) },
                        onOpen = { onOpenUrl(issue.htmlUrl) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Закрыть", color = SubQMuted)
            }
        }
    }
}

private fun issuesWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "issues"
        mod10 == 1 -> "issue"
        mod10 in 2..4 -> "issue"
        else -> "issues"
    }
}

@Composable
private fun GitHubIssueCard(
    issue: GitHubIssue,
    fixing: Boolean,
    onFix: () -> Unit,
    onOpen: () -> Unit
) {
    Surface(
        color = SubQSurfaceHigh.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (fixing) SubQAccent.copy(alpha = 0.7f) else SubQBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = issue.htmlUrl.isNotBlank(), onClick = onOpen)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "#${issue.number}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = CodeFontFamily,
                    color = SubQAccent,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    issue.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (issue.userLogin.isNotBlank() || issue.labels.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        if (issue.userLogin.isNotBlank()) append("@${issue.userLogin}")
                        if (issue.labels.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(issue.labels.joinToString(", ") { "#$it" })
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (issue.body.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    issue.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onFix,
                enabled = !fixing,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (fixing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.6.dp,
                        color = SubQBlack
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Исправляю…")
                } else {
                    Text("Исправить и создать PR")
                }
            }
        }
    }
}

/** Карточка созданного Pull Request со ссылкой на GitHub. */
@Composable
fun PullRequestCard(
    pullRequest: GitHubPullRequest,
    issueNumber: Int? = null,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SubQGreen.copy(alpha = 0.10f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubQGreen.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpen(pullRequest.htmlUrl) }
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Pull Request #${pullRequest.number} создан",
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQGreen,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (issueNumber != null) {
                    Text(
                        "#$issueNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = CodeFontFamily,
                        color = SubQMuted
                    )
                }
            }
            if (pullRequest.title.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    pullRequest.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SubQText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Открыть PR на GitHub ↗",
                style = MaterialTheme.typography.labelLarge,
                color = SubQAccent
            )
            Text(
                pullRequest.htmlUrl,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = CodeFontFamily,
                color = SubQMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
