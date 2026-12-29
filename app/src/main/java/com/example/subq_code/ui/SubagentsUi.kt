package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.BatteryPolicy
import com.example.subq_code.data.SubagentAnimationPolicy
import com.example.subq_code.data.SubagentPanelState
import com.example.subq_code.data.SubagentProgress
import com.example.subq_code.data.SubagentRole
import com.example.subq_code.data.SubagentStatus
import com.example.subq_code.data.russianLinesWord
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentDim
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import com.example.subq_code.ui.theme.SubQWarning
import java.util.Locale
import kotlin.math.roundToInt

private fun subagentStatusCode(status: SubagentStatus): String = when (status) {
    SubagentStatus.RUNNING -> "RUN"
    SubagentStatus.DONE -> "OK"
    SubagentStatus.ERROR -> "ERR"
    SubagentStatus.SKIPPED -> "SKIP"
    SubagentStatus.WAITING -> "WAIT"
}

@Composable
private fun SubagentStatusLine(
    agent: SubagentProgress,
    overrideLabel: String? = null,
    warning: Boolean = false
) {
    val statusColor = when {
        warning -> SubQWarning
        agent.status == SubagentStatus.RUNNING -> SubQAccent
        agent.status == SubagentStatus.DONE -> SubQAccent
        agent.status == SubagentStatus.ERROR -> SubQError
        else -> SubQMuted
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            agent.role.label,
            fontFamily = CodeFontFamily,
            fontSize = 10.sp,
            color = statusColor,
            modifier = Modifier.width(92.dp)
        )
        Text(
            overrideLabel ?: subagentStatusCode(agent.status),
            fontFamily = CodeFontFamily,
            fontSize = 10.sp,
            color = statusColor,
            modifier = Modifier.width(44.dp)
        )
        Text(
            agent.detail.ifBlank { agent.status.label },
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SubagentAgentTile(
    role: SubagentRole,
    agent: SubagentProgress?,
    fixing: Boolean,
    batteryPercent: Int,
    panelActive: Boolean,
    modifier: Modifier = Modifier
) {
    val status = agent?.status ?: SubagentStatus.WAITING
    val animate = SubagentAnimationPolicy.shouldAnimate(status, batteryPercent, panelActive)
    val variant = when (role) {
        SubagentRole.EXPLORE -> SubagentBugVariant.EXPLORE
        SubagentRole.CODER -> SubagentBugVariant.CODER
        SubagentRole.REVIEWER -> SubagentBugVariant.REVIEWER
    }
    val fixingNow = fixing && status == SubagentStatus.RUNNING
    val statusColor = when {
        fixingNow -> SubQWarning
        status == SubagentStatus.RUNNING -> SubQAccent
        status == SubagentStatus.DONE -> SubQAccent
        status == SubagentStatus.ERROR -> SubQError
        else -> SubQMuted
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SubQSurface)
            .border(
                1.dp,
                if (status == SubagentStatus.RUNNING) SubQAccentDim else SubQBorder,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SubagentBugIcon(
            variant = variant,
            animating = animate,
            fixing = fixingNow,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            role.label,
            fontFamily = CodeFontFamily,
            fontSize = 8.sp,
            color = statusColor,
            maxLines = 1
        )
        Text(
            if (fixingNow) "Fixing" else subagentStatusCode(status),
            fontFamily = CodeFontFamily,
            fontSize = 9.sp,
            color = statusColor,
            maxLines = 1
        )
        Text(
            agent?.detail.orEmpty().ifBlank { status.label },
            style = MaterialTheme.typography.labelSmall,
            color = SubQMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Живая панель прогресса субагентов в стиле Pro Terminal. */
@Composable
fun SubagentsPanel(
    state: SubagentPanelState,
    onOpenFile: (String) -> Unit = {}
) {
    val s = LocalAppStrings.current
    val byRole = state.agents.associateBy { it.role }
    val reviewer = byRole[SubagentRole.REVIEWER]
    val fixingReviewer = reviewer?.takeIf {
        it.status == SubagentStatus.RUNNING && it.detail.startsWith("Fixing", ignoreCase = true)
    }
    val reviewerFixing = fixingReviewer != null
    val stopped = !state.active && state.agents.any { it.status == SubagentStatus.ERROR }
    val elapsedLabel = String.format(Locale.US, "%.1fс", state.elapsedMs / 1000.0)
    val headerStatus = when {
        state.active -> s.t("РАБОТАЕТ", "RUNNING")
        stopped -> s.t("ОСТАНОВЛЕНО", "STOPPED")
        else -> s.t("ГОТОВО", "DONE") + " · $elapsedLabel"
    }
    val cachePercent = state.cacheHitPercent.roundToInt().coerceIn(0, 100)
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (state.active) SubQAccent else SubQBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.active) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = SubQAccent
                    )
                } else {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = if (stopped) SubQError else SubQAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    s.t("Субагенты", "Subagents"),
                    style = MaterialTheme.typography.labelLarge,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    headerStatus,
                    fontFamily = CodeFontFamily,
                    fontSize = 10.sp,
                    color = if (stopped) SubQError else SubQAccent
                )
            }
            Text(
                "CACHE · $cachePercent%",
                fontFamily = CodeFontFamily,
                fontSize = 10.sp,
                color = SubQMuted
            )
            if (state.modelId.isNotBlank()) {
                Text(
                    "MODEL · ${state.modelId}",
                    fontFamily = CodeFontFamily,
                    fontSize = 10.sp,
                    color = SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "PARALLEL · ${state.parallelLimit} / ${BatteryPolicy.MAX}",
                fontFamily = CodeFontFamily,
                fontSize = 10.sp,
                color = SubQMuted
            )
            state.batteryNotice?.let { notice ->
                Text(
                    notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQWarning
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SubQBorder)
            )
            // Три мини-роли: EXPLORE с лупой, CODER за ноутбуком, REVIEWER с ключом.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SubagentAgentTile(
                    role = SubagentRole.EXPLORE,
                    agent = byRole[SubagentRole.EXPLORE],
                    fixing = false,
                    batteryPercent = state.batteryPercent,
                    panelActive = state.active,
                    modifier = Modifier.weight(1f)
                )
                SubagentAgentTile(
                    role = SubagentRole.CODER,
                    agent = byRole[SubagentRole.CODER],
                    fixing = false,
                    batteryPercent = state.batteryPercent,
                    panelActive = state.active,
                    modifier = Modifier.weight(1f)
                )
                SubagentAgentTile(
                    role = SubagentRole.REVIEWER,
                    agent = byRole[SubagentRole.REVIEWER],
                    fixing = reviewerFixing,
                    batteryPercent = state.batteryPercent,
                    panelActive = state.active,
                    modifier = Modifier.weight(1f)
                )
            }
            if (fixingReviewer != null) {
                SubagentStatusLine(
                    agent = fixingReviewer,
                    overrideLabel = "Fixing",
                    warning = true
                )
            }
            if (state.files.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SubQBorder)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    state.files.forEach { file ->
                        val suffix = " · ${file.lines} ${russianLinesWord(file.lines)}"
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onOpenFile(file.path) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "› ${file.path}$suffix",
                                fontFamily = CodeFontFamily,
                                fontSize = 10.sp,
                                color = SubQAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
