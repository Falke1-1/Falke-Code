package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/**
 * Неизменяемый срез состояния для боковой шторки: стриминг токенов и прочие
 * поля ChatUiState больше не рекомпозируют DrawerContent.
 */
@Immutable
data class DrawerUiState(
    val chats: List<com.example.subq_code.data.ChatEntity> = emptyList(),
    val activeChatId: Long? = null,
    val projects: List<String> = emptyList(),
    val projectName: String = "",
    val provider: com.example.subq_code.data.ProviderProfile = com.example.subq_code.data.ProviderProfile.OPENROUTER,
    val modelId: String = "",
    val githubLogin: String = ""
)

private val PushPinIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PushPin",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M16,9V4l1,0c0.55,0,1,-0.45,1,-1v0c0,-0.55,-0.45,-1,-1,-1H7C6.45,1,6,1.45,6,2v0" +
                    "c0,0.55,0.45,1,1,1l1,0v5c0,1.66,-1.34,3,-3,3v2h5.2v8h1.6v-8H18v-2C16.34,12,15,10.66,15,9z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawerContent(
    state: DrawerUiState,
    onNewChat: () -> Unit,
    onVoiceChat: () -> Unit = {},
    onUsage: () -> Unit = {},
    onGithubIssues: () -> Unit = {},
    onSelectChat: (Long) -> Unit,
    onDeleteChat: (Long) -> Unit,
    onTogglePin: (Long) -> Unit = {},
    onSelectProject: (String) -> Unit,
    onCreateProject: (String) -> Unit,
    onImportProject: () -> Unit
) {
    val s = LocalAppStrings.current
    var showCreateProject by remember { mutableStateOf(false) }

    ModalDrawerSheet(
        drawerContainerColor = SubQGlassDense,
        drawerContentColor = SubQText,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FalkeLogo(size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Text("Falke Code", style = MaterialTheme.typography.displaySmall, color = SubQText)
                Spacer(Modifier.weight(1f))
                VersionBadge(compact = true)
            }
            Button(
                onClick = onNewChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.t("Новый чат", "New chat"))
            }
            Spacer(Modifier.height(8.dp))
            // Стеклянная кнопка голосового чата.
            Surface(
                color = SubQAccent.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onVoiceChat)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoiceMicIcon(tint = SubQAccent, iconSize = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.t("Голосовой чат", "Voice chat"),
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQAccent,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        s.t("10 голосов", "10 voices"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                color = SubQAccent.copy(alpha = 0.06f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubQBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onUsage)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("▥", style = MaterialTheme.typography.labelLarge, color = SubQAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.t("Расход и время", "Usage & speed"),
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQText,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        s.t("телеметрия", "telemetry"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                color = SubQAccent.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onGithubIssues)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("◎", style = MaterialTheme.typography.labelLarge, color = SubQAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "GitHub Issues",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQText,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (state.githubLogin.isBlank()) "войдите в GitHub" else "fix → PR",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(s.t("ПРОЕКТ", "PROJECT"), Modifier.weight(1f))
                Icon(
                    Icons.Default.Add,
                    contentDescription = s.t("Новая папка", "New folder"),
                    tint = SubQMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { showCreateProject = true }
                )
                Spacer(Modifier.width(14.dp))
                Icon(
                    Icons.Default.Create,
                    contentDescription = s.t("Импорт папки с телефона", "Import folder from phone"),
                    tint = SubQMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onImportProject)
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.projects, key = { it }) { project ->
                    FilterChip(
                        selected = project == state.projectName,
                        onClick = { onSelectProject(project) },
                        label = { Text(project, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SubQAccentSoft,
                            selectedLabelColor = SubQAccent,
                            labelColor = SubQMuted,
                            containerColor = SubQSurfaceHigh
                        )
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            SectionLabel(s.t("ЧАТЫ", "CHATS"), Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.weight(1f).verticalEdgeFade()) {
                items(state.chats, key = { it.id }) { chat ->
                    val active = chat.id == state.activeChatId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) SubQSurfaceHigh else Color.Transparent)
                            .clickable { onSelectChat(chat.id) }
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = chat.title,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) SubQAccent else SubQText
                        )
                        IconButton(
                            onClick = { onTogglePin(chat.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                PushPinIcon,
                                contentDescription = if (chat.pinned) "Открепить чат" else "Закрепить чат",
                                tint = if (chat.pinned) SubQAccent else SubQMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteChat(chat.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Удалить чат",
                                tint = SubQMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "${state.provider.label} · ${state.modelId.ifBlank { s.t("модель не выбрана", "no model selected") }}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = com.example.subq_code.ui.theme.CodeFontFamily,
                    color = SubQMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = s.t(
                        "Falke Code $APP_VERSION · Falke Bug · песочница",
                        "Falke Code $APP_VERSION · Falke Bug · sandbox"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
            }
        }
    }

    if (showCreateProject) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateProject = false },
            title = { Text(s.t("Новая папка проекта", "New project folder")) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.t("Имя проекта", "Project name")) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreateProject(name)
                        name = ""
                        showCreateProject = false
                    }
                }) { Text(s.t("Создать", "Create")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProject = false }) {
                    Text(s.t("Отмена", "Cancel"))
                }
            },
            containerColor = SubQGlassDense,
            titleContentColor = SubQText,
            textContentColor = SubQText
        )
    }
}
