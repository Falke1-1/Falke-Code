package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.AppTheme
import com.example.subq_code.data.GitHubRepo
import com.example.subq_code.data.McpServerEntity
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.VoiceProfile
import com.example.subq_code.tools.TermuxRunner
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQScrim
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/**
 * Срез состояния, нужный только шторке настроек: каждая строка LazyColumn
 * получает свои неизменяемые поля и не зависит от остальных частей ChatUiState.
 */
@Immutable
data class SettingsUiState(
    val appTheme: AppTheme,
    val provider: ProviderProfile,
    val modelId: String,
    val baseUrl: String,
    val hasApiKey: Boolean,
    val githubLogin: String,
    val githubAvatar: String,
    val githubRepos: List<GitHubRepo>,
    val hasGitToken: Boolean,
    val gitRemoteUrl: String,
    val gitAuthorName: String,
    val gitAuthorEmail: String,
    val contextLimit: Int,
    val contextPercent: Float,
    val thinkingMode: ThinkingMode,
    val permissionMode: String,
    val externalAccess: Boolean,
    val hasElevenKey: Boolean,
    val elevenError: String?,
    val voiceId: String,
    val mcpServers: List<McpServerEntity>,
    val language: AppLanguage,
    val termuxStatus: String? = null,
    val subagentsEnabled: Boolean = true,
    val subagentModelLabel: String = ""
)

fun ChatUiState.toSettingsUiState(): SettingsUiState = SettingsUiState(
    appTheme = appTheme,
    provider = provider,
    modelId = modelId,
    baseUrl = baseUrl,
    hasApiKey = hasApiKey,
    githubLogin = githubLogin,
    githubAvatar = githubAvatar,
    githubRepos = githubRepos,
    hasGitToken = hasGitToken,
    gitRemoteUrl = gitRemoteUrl,
    gitAuthorName = gitAuthorName,
    gitAuthorEmail = gitAuthorEmail,
    contextLimit = contextLimit,
    contextPercent = contextPercent,
    thinkingMode = thinkingMode,
    permissionMode = permissionMode,
    externalAccess = externalAccess,
    hasElevenKey = hasElevenKey,
    elevenError = elevenError,
    voiceId = voiceId,
    mcpServers = mcpServers,
    language = language,
    termuxStatus = termuxStatus,
    subagentsEnabled = subagentsEnabled,
    subagentModelLabel = subagentModelLabel
)

/** Введённые, но ещё не сохранённые значения шторки; переживают пересоздание item в LazyColumn. */
@Stable
private class AccountInputs(
    initialRemote: String,
    initialAuthor: String,
    initialEmail: String
) {
    var gitRemote by mutableStateOf(initialRemote)
    var gitToken by mutableStateOf("")
    var gitAuthor by mutableStateOf(initialAuthor)
    var gitEmail by mutableStateOf(initialEmail)
}

@Stable
private class AiInputs(initialModel: String, initialBaseUrl: String) {
    var apiKey by mutableStateOf("")
    var model by mutableStateOf(initialModel)
    var baseUrl by mutableStateOf(initialBaseUrl)
}

@Stable
private class ToolsInputs {
    var elevenKey by mutableStateOf("")
    var mcpName by mutableStateOf("")
    var mcpUrl by mutableStateOf("")
    var mcpToken by mutableStateOf("")
    var mcpAuthHeader by mutableStateOf("Authorization")
    var mcpTransport by mutableStateOf("http")
}

/**
 * Положение атомарного item внутри визуальной карточки секции:
 * скругление рисуется только у верхнего первого и нижнего последнего элементов,
 * поэтому отдельные LazyColumn-item'ы визуально образуют единый контейнер с рамкой.
 */
private enum class SettingsCardPosition { FIRST, MIDDLE, LAST, ONLY }

private fun LazyListScope.settingsCardItem(
    key: String,
    contentType: String,
    position: SettingsCardPosition,
    content: @Composable () -> Unit
) {
    item(key = key, contentType = contentType) {
        SettingsCardSegment(position = position, contentType = contentType) {
            content()
        }
    }
}

/**
 * Сегмент большой карточки-секции в стиле Primer: внешний контейнер радиуса 26 dp
 * с заливкой и тонкой рамкой 1 dp, а внутри — отдельные лёгкие карточки-строки
 * радиуса 18 dp с воздухом между ними. Path-объекты кэшируются через drawWithCache.
 */
@Composable
private fun SettingsCardSegment(
    position: SettingsCardPosition,
    contentType: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val background = SubQSurface.copy(alpha = 0.55f)
    val border = SubQBorder
    val isHeader = position == SettingsCardPosition.FIRST || position == SettingsCardPosition.ONLY
    val isLast = position == SettingsCardPosition.LAST || position == SettingsCardPosition.ONLY
    // Некоторые элементы уже сами являются карточками/пилюлями — не оборачиваем их дважды.
    val boxed = !isHeader && contentType !in setOf(
        "provider_card", "label", "model_picker_row", "toggle_row"
    )
    Box(
        modifier
            .fillMaxWidth()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val radius = 26.dp.toPx().coerceAtMost(minOf(w, h) / 2f)
                val strokeWidth = 1.dp.toPx()
                val topRadius = if (position == SettingsCardPosition.FIRST ||
                    position == SettingsCardPosition.ONLY
                ) radius else 0f
                val bottomRadius = if (position == SettingsCardPosition.LAST ||
                    position == SettingsCardPosition.ONLY
                ) radius else 0f
                val fillPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            0f, 0f, w, h,
                            CornerRadius(topRadius),
                            CornerRadius(topRadius),
                            CornerRadius(bottomRadius),
                            CornerRadius(bottomRadius)
                        )
                    )
                }
                val strokePath = sectionStrokePath(position, w, h, radius, strokeWidth)
                onDrawBehind {
                    drawPath(fillPath, background)
                    drawPath(strokePath, border, style = Stroke(width = strokeWidth))
                }
            }
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = if (isHeader) 18.dp else 5.dp,
                bottom = if (isLast) 16.dp else 5.dp
            )
    ) {
        if (boxed) {
            Surface(
                color = SubQSurfaceHigh.copy(alpha = 0.42f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    content()
                }
            }
        } else {
            content()
        }
    }
}

private fun sectionStrokePath(
    position: SettingsCardPosition,
    w: Float,
    h: Float,
    cardRadius: Float,
    strokeWidth: Float
): Path {
    val inset = strokeWidth / 2f
    val left = inset
    val right = w - inset
    val top = inset
    val bottom = h - inset
    val r = (cardRadius - inset).coerceAtLeast(0f)
    return Path().apply {
        when (position) {
            SettingsCardPosition.FIRST -> {
                moveTo(left, h)
                lineTo(left, top + r)
                arcTo(Rect(left, top, left + r * 2f, top + r * 2f), 180f, 90f, false)
                lineTo(right - r, top)
                arcTo(Rect(right - r * 2f, top, right, top + r * 2f), 270f, 90f, false)
                lineTo(right, h)
            }

            SettingsCardPosition.MIDDLE -> {
                moveTo(left, 0f)
                lineTo(left, h)
                moveTo(right, 0f)
                lineTo(right, h)
            }

            SettingsCardPosition.LAST -> {
                moveTo(left, 0f)
                lineTo(left, bottom - r)
                arcTo(Rect(left, bottom - r * 2f, left + r * 2f, bottom), 180f, -90f, false)
                lineTo(right - r, bottom)
                arcTo(Rect(right - r * 2f, bottom - r * 2f, right, bottom), 90f, -90f, false)
                lineTo(right, 0f)
            }

            SettingsCardPosition.ONLY -> {
                addRoundRect(
                    RoundRect(
                        left, top, right, bottom,
                        CornerRadius(r)
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: SettingsUiState,
    onDismiss: () -> Unit,
    onSelectProvider: (ProviderProfile) -> Unit,
    onOpenModelPicker: () -> Unit,
    onSave: (ProviderProfile, String, String, String) -> Unit,
    onSetPermissionMode: (String) -> Unit = {},
    onOpenStorageSettings: () -> Unit = {},
    checkingUpdates: Boolean = false,
    onCheckUpdates: () -> Unit = {},
    onSelectVoice: (VoiceProfile) -> Unit = {},
    onPreviewVoice: (VoiceProfile) -> Unit = {},
    onSaveElevenKey: (String) -> Unit = {},
    onSaveGit: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onSaveMcp: (Long?, String, String, String, String, String) -> Unit =
        { _, _, _, _, _, _ -> },
    onDeleteMcp: (Long) -> Unit = {},
    onToggleMcp: (Long, Boolean) -> Unit = { _, _ -> },
    onSetLanguage: (AppLanguage) -> Unit = {},
    onSetTheme: (AppTheme) -> Unit = {},
    onSetThinkingMode: (ThinkingMode) -> Unit = {},
    onOpenOpenRouter: () -> Unit = {},
    onOpenKosarevaKey: () -> Unit = {},
    onGithubLogin: () -> Unit = {},
    onGithubLogout: () -> Unit = {},
    onRefreshGithubRepos: () -> Unit = {},
    onCloneGithubRepo: (GitHubRepo) -> Unit = {},
    onOpenGithubIssues: () -> Unit = {},
    onRunTermux: (String) -> Unit = {},
    onToggleSubagents: (Boolean) -> Unit = {},
    onOpenSubagentModelPicker: () -> Unit = {},
    onResetSubagentModel: () -> Unit = {}
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val terminal = state.appTheme == AppTheme.PRO_TERMINAL

    val accountInputs = remember {
        AccountInputs(state.gitRemoteUrl, state.gitAuthorName, state.gitAuthorEmail)
    }
    val aiInputs = remember { AiInputs(state.modelId, state.baseUrl) }
    val toolsInputs = remember { ToolsInputs() }

    var gitExpanded by rememberSaveable { mutableStateOf(false) }
    var baseUrlExpanded by rememberSaveable { mutableStateOf(false) }
    var elevenExpanded by rememberSaveable { mutableStateOf(false) }
    var mcpExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.provider.id) {
        aiInputs.apiKey = ""
        aiInputs.model = state.modelId
        aiInputs.baseUrl = state.baseUrl
    }
    LaunchedEffect(state.modelId) {
        aiInputs.model = state.modelId
    }
    LaunchedEffect(state.gitRemoteUrl, state.gitAuthorName, state.gitAuthorEmail) {
        accountInputs.gitRemote = state.gitRemoteUrl
        accountInputs.gitAuthor = state.gitAuthorName
        accountInputs.gitEmail = state.gitAuthorEmail
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Вложенный LazyColumn сам обрабатывает вертикальный скролл и fling:
        // жест не спорит с drag-to-dismiss шторки на Poco M5.
        sheetGesturesEnabled = false,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = if (terminal) Color(0xF2080E1B) else Color(0xF00A111F),
        contentColor = SubQText,
        scrimColor = SubQScrim,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = SubQBorder,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    ) {
        // Атомарный LazyColumn: каждая логическая строка/карточка/поле — отдельный
        // item с уникальным key и contentType. Compose компонует только видимое.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalEdgeFade(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 0.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.Top,
            flingBehavior = ScrollableDefaults.flingBehavior()
        ) {
            // ---------------- Шапка (в стиле GlassMenu) ----------------
            item(key = "settings_header", contentType = "header") {
                SettingsHeader(onDismiss = onDismiss)
            }

            // ---------------- 1. Аккаунт и GitHub ----------------
            settingsCardItem(key = "section_account_header", contentType = "section_header", position = SettingsCardPosition.FIRST) {
                SettingsSectionHeader(
                    title = s.t("Аккаунт и GitHub", "Account & GitHub"),
                    icon = Icons.Default.AccountCircle,
                    tint = SubQAccent
                )
            }
            settingsCardItem(key = "account_github", contentType = "github_card", position = SettingsCardPosition.MIDDLE) {
                if (state.githubLogin.isNotBlank()) {
                    ConnectedGitHubCard(
                        githubLogin = state.githubLogin,
                        githubAvatar = state.githubAvatar,
                        githubRepos = state.githubRepos,
                        onLogout = onGithubLogout,
                        onRefreshRepos = onRefreshGithubRepos,
                        onCloneRepo = onCloneGithubRepo,
                        lightweight = true
                    )
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            s.t(
                                "Войдите через свой GitHub: токен сам подставится в Git и откроет ваши репозитории.",
                                "Sign in with GitHub: the token is wired into Git and unlocks your repositories."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onGithubLogin,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.t("Войти через GitHub", "Sign in with GitHub"), color = SubQAccent)
                        }
                    }
                }
            }
            settingsCardItem(key = "account_github_issues", contentType = "action", position = SettingsCardPosition.MIDDLE) {
                Text(
                    "GitHub Issues · исправить и создать PR",
                    color = SubQAccent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenGithubIssues)
                        .padding(vertical = 3.dp)
                )
            }
            settingsCardItem(key = "account_git_toggle", contentType = "collapsible_toggle", position = if (gitExpanded) SettingsCardPosition.MIDDLE else SettingsCardPosition.LAST) {
                SettingsCollapsibleHeader(
                    title = s.t("Git проекта", "Project Git"),
                    subtitle = s.t(
                        "Remote URL, PAT, автор коммитов и email",
                        "Remote URL, PAT, commit author and email"
                    ),
                    expanded = gitExpanded,
                    onToggle = { gitExpanded = !gitExpanded }
                )
            }
            if (gitExpanded) {
                settingsCardItem(key = "git_remote", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = accountInputs.gitRemote,
                        onValueChange = { accountInputs.gitRemote = it },
                        label = "Git Remote URL (HTTPS)",
                        placeholder = "https://github.com/user/repo.git",
                        mono = true
                    )
                }
                settingsCardItem(key = "git_token", contentType = "field_secret", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = accountInputs.gitToken,
                        onValueChange = { accountInputs.gitToken = it },
                        label = "Git Token (PAT)",
                        placeholder = if (state.hasGitToken) "Токен сохранён. Введите новый, чтобы заменить" else "ghp_…",
                        secret = true,
                        mono = true
                    )
                }
                settingsCardItem(key = "git_author", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = accountInputs.gitAuthor,
                        onValueChange = { accountInputs.gitAuthor = it },
                        label = s.t("Автор коммитов", "Commit author")
                    )
                }
                settingsCardItem(key = "git_email", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = accountInputs.gitEmail,
                        onValueChange = { accountInputs.gitEmail = it },
                        label = s.t("Email автора", "Author email")
                    )
                }
                settingsCardItem(key = "git_save", contentType = "primary_button", position = SettingsCardPosition.MIDDLE) {
                    Button(
                        onClick = {
                            onSaveGit(
                                accountInputs.gitRemote,
                                accountInputs.gitToken,
                                accountInputs.gitAuthor,
                                accountInputs.gitEmail
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SubQAccent,
                            contentColor = SubQBlack
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(s.t("Сохранить Git", "Save Git"))
                    }
                }
                settingsCardItem(key = "git_hint", contentType = "hint", position = SettingsCardPosition.LAST) {
                    SettingsHint(
                        s.t(
                            "JGit работает полностью на телефоне: коммиты локально, push/pull в облако. Токен хранится в EncryptedSharedPreferences.",
                            "JGit runs fully on the phone: commits locally, push/pull to the cloud. The token is stored in EncryptedSharedPreferences."
                        )
                    )
                }
            }

            // ---------------- 2. Провайдер и модель AI ----------------
            item(key = "gap_ai", contentType = "gap") { Spacer(Modifier.height(22.dp)) }
            settingsCardItem(key = "section_ai_header", contentType = "section_header", position = SettingsCardPosition.FIRST) {
                SettingsSectionHeader(
                    title = s.t("Провайдер и модели AI", "AI providers & models"),
                    icon = Icons.Default.Star,
                    tint = state.provider.brand().accent
                )
            }
            settingsCardItem(key = "ai_choose_provider_label", contentType = "label", position = SettingsCardPosition.MIDDLE) {
                Surface(
                    color = SubQSurfaceHigh.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        s.t("Выберите провайдера", "Choose a provider"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            ProviderProfile.entries.forEach { provider ->
                settingsCardItem(key = "provider_${provider.id}", contentType = "provider_card", position = SettingsCardPosition.MIDDLE) {
                    ProviderBrandCard(
                        provider = provider,
                        selected = state.provider == provider,
                        terminal = terminal,
                        onClick = { onSelectProvider(provider) }
                    )
                }
            }
            settingsCardItem(key = "ai_api_key", contentType = "field_secret", position = SettingsCardPosition.MIDDLE) {
                SettingsField(
                    value = aiInputs.apiKey,
                    onValueChange = { aiInputs.apiKey = it },
                    label = "API-ключ ${state.provider.label}",
                    placeholder = if (state.hasApiKey) {
                        "Ключ сохранён. Введите новый, чтобы заменить"
                    } else {
                        "sk-…"
                    },
                    secret = true,
                    mono = true
                )
            }
            settingsCardItem(key = "ai_model", contentType = "model_picker_row", position = SettingsCardPosition.MIDDLE) {
                ModelPickerRow(
                    provider = state.provider,
                    model = aiInputs.model,
                    terminal = terminal,
                    onClick = onOpenModelPicker
                )
            }
            settingsCardItem(key = "ai_base_url_toggle", contentType = "toggle_row", position = SettingsCardPosition.MIDDLE) {
                Surface(
                    color = SubQSurfaceHigh.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { baseUrlExpanded = !baseUrlExpanded }
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Base URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted
                            )
                            Text(
                                state.baseUrl.ifBlank { state.provider.defaultBaseUrl },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = CodeFontFamily,
                                color = SubQText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (baseUrlExpanded) s.t("Скрыть", "Hide") else s.t("Изменить", "Edit"),
                            style = MaterialTheme.typography.labelLarge,
                            color = state.provider.brand().accent
                        )
                    }
                }
            }
            if (baseUrlExpanded) {
                settingsCardItem(key = "ai_base_url_field", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = aiInputs.baseUrl,
                        onValueChange = { aiInputs.baseUrl = it },
                        label = "Base URL",
                        placeholder = state.provider.defaultBaseUrl.ifBlank { "https://api.example.com/v1" },
                        mono = true
                    )
                }
            }
            settingsCardItem(key = "ai_base_url_hint", contentType = "hint", position = SettingsCardPosition.MIDDLE) {
                SettingsHint(
                    "Для SubQ, OpenRouter, RouterAI, Kosareva Cloud и Custom адрес можно изменить. " +
                        "Polza.ai использует https://api.polza.ai/api/v1, Kosareva Cloud — https://kosareva.cloud."
                )
            }
            if (state.provider == ProviderProfile.OPENROUTER) {
                settingsCardItem(key = "ai_openrouter_key", contentType = "action", position = SettingsCardPosition.MIDDLE) {
                    OutlinedButton(
                        onClick = onOpenOpenRouter,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Получить бесплатный ключ OpenRouter за 15 сек",
                            color = OpenRouterLime
                        )
                    }
                }
            }
            if (state.provider == ProviderProfile.KOSAREVA) {
                settingsCardItem(key = "ai_kosareva_key", contentType = "action", position = SettingsCardPosition.MIDDLE) {
                    OutlinedButton(
                        onClick = onOpenKosarevaKey,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            s.t("Получить API-ключ", "Get API key"),
                            color = KosarevaTeal
                        )
                    }
                }
            }
            settingsCardItem(key = "ai_save", contentType = "primary_button", position = SettingsCardPosition.MIDDLE) {
                Button(
                    onClick = {
                        onSave(state.provider, aiInputs.apiKey, aiInputs.model, aiInputs.baseUrl)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubQAccent,
                        contentColor = SubQBlack
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(s.t("Сохранить", "Save"))
                }
            }
            settingsCardItem(key = "ai_hint", contentType = "hint", position = SettingsCardPosition.LAST) {
                SettingsHint(
                    "Быстрое переключение: выберите профиль и нажмите «Сохранить». Ключи разных провайдеров хранятся отдельно."
                )
            }

            // ---------------- 3. Режим и внешний вид ----------------
            item(key = "gap_appearance", contentType = "gap") { Spacer(Modifier.height(22.dp)) }
            settingsCardItem(key = "section_appearance_header", contentType = "section_header", position = SettingsCardPosition.FIRST) {
                SettingsSectionHeader(
                    title = s.t("Режим и внешний вид", "Mode & appearance"),
                    icon = Icons.Default.Face,
                    tint = OpenRouterLime
                )
            }
            settingsCardItem(key = "appearance_theme", contentType = "theme_switch", position = SettingsCardPosition.MIDDLE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        s.t("Тема интерфейса", "Interface theme"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppTheme.entries.forEach { theme ->
                            ThemeOptionCard(
                                theme = theme,
                                selected = state.appTheme == theme,
                                modifier = Modifier.weight(1f),
                                onClick = { onSetTheme(theme) }
                            )
                        }
                    }
                }
            }
            settingsCardItem(key = "appearance_theme_hint", contentType = "hint", position = SettingsCardPosition.MIDDLE) {
                SettingsHint(
                    if (state.appTheme == AppTheme.PRO_TERMINAL) {
                        "Pro Terminal: плотные панели, острые углы, моноширинные акценты и сетка."
                    } else {
                        "Liquid Glass: стеклянные карточки, мягкие градиенты и скругления."
                    }
                )
            }
            settingsCardItem(key = "appearance_language", contentType = "language_switch", position = SettingsCardPosition.MIDDLE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        s.t("Язык / Language", "Language / Язык"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.language == AppLanguage.RU,
                            onClick = { onSetLanguage(AppLanguage.RU) },
                            label = { Text("Русский") }
                        )
                        FilterChip(
                            selected = state.language == AppLanguage.EN,
                            onClick = { onSetLanguage(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                    }
                }
            }
            settingsCardItem(key = "appearance_language_hint", contentType = "hint", position = SettingsCardPosition.LAST) {
                SettingsHint(
                    s.t(
                        "При первом запуске язык определяется по системе: русский → Русский, остальные → English.",
                        "On first launch the language follows the system: Russian → Русский, everything else → English."
                    )
                )
            }

            // ---------------- Субагенты ----------------
            item(key = "gap_subagents", contentType = "gap") { Spacer(Modifier.height(22.dp)) }
            settingsCardItem(key = "section_subagents_header", contentType = "section_header", position = SettingsCardPosition.FIRST) {
                SettingsSectionHeader(
                    title = s.t("Субагенты", "Subagents"),
                    icon = Icons.Default.Person,
                    tint = SubQAccent
                )
            }
            settingsCardItem(key = "subagents_toggle", contentType = "subagents_toggle", position = SettingsCardPosition.MIDDLE) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        s.t("Доступность инструмента", "Tool availability"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.subagentsEnabled,
                            onClick = { onToggleSubagents(true) },
                            label = { Text(s.t("Включены", "On")) }
                        )
                        FilterChip(
                            selected = !state.subagentsEnabled,
                            onClick = { onToggleSubagents(false) },
                            label = { Text(s.t("Выключены", "Off")) }
                        )
                    }
                    SettingsHint(
                        s.t(
                            "Главный агент вызывает субагентов только в полном доступе и вне голосового чата. Деструктивные команды в субагентах отклоняются.",
                            "The main agent calls subagents only with full access and outside voice chat. Destructive commands are rejected in subagents."
                        )
                    )
                }
            }
            settingsCardItem(key = "subagents_model", contentType = "subagents_model", position = SettingsCardPosition.LAST) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        s.t("Модель субагентов", "Subagent model"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                    Text(
                        if (state.subagentModelLabel.isBlank()) {
                            s.t(
                                "Как у главного агента · ${state.modelId.ifBlank { s.t("не выбрана", "none selected") }}",
                                "Same as main agent · ${state.modelId.ifBlank { s.t("none selected", "none selected") }}"
                            )
                        } else {
                            state.subagentModelLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQText
                    )
                    OutlinedButton(
                        onClick = onOpenSubagentModelPicker,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(s.t("Выбрать модель субагентов", "Choose subagent model"), color = SubQAccent)
                    }
                    if (state.subagentModelLabel.isNotBlank()) {
                        TextButton(
                            onClick = onResetSubagentModel,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                s.t("Использовать модель главного агента", "Use main agent model"),
                                color = SubQMuted
                            )
                        }
                    }
                }
            }

            // ---------------- 4. Инструменты и система ----------------
            item(key = "gap_tools", contentType = "gap") { Spacer(Modifier.height(22.dp)) }
            settingsCardItem(key = "section_tools_header", contentType = "section_header", position = SettingsCardPosition.FIRST) {
                SettingsSectionHeader(
                    title = s.t("Инструменты и система", "Tools & system"),
                    icon = Icons.Default.Build,
                    tint = Color(0xFF4ADE80)
                )
            }
            settingsCardItem(key = "tools_updates", contentType = "tools_updates", position = SettingsCardPosition.MIDDLE) {
                UpdatesBlock(
                    checkingUpdates = checkingUpdates,
                    onCheckUpdates = onCheckUpdates
                )
            }
            settingsCardItem(key = "tools_context", contentType = "tools_context", position = SettingsCardPosition.MIDDLE) {
                ContextBlock(
                    contextLimit = state.contextLimit,
                    contextPercent = state.contextPercent,
                    thinkingMode = state.thinkingMode,
                    onSetThinkingMode = onSetThinkingMode
                )
            }
            settingsCardItem(key = "tools_agent_access", contentType = "tools_agent_access", position = SettingsCardPosition.MIDDLE) {
                AgentAccessBlock(
                    permissionMode = state.permissionMode,
                    externalAccess = state.externalAccess,
                    onSetPermissionMode = onSetPermissionMode,
                    onOpenStorageSettings = onOpenStorageSettings
                )
            }
            settingsCardItem(key = "tools_termux", contentType = "tools_termux", position = SettingsCardPosition.MIDDLE) {
                TermuxBlock(
                    status = state.termuxStatus,
                    onRunTermux = onRunTermux
                )
            }
            settingsCardItem(key = "tools_voice_toggle", contentType = "collapsible_toggle", position = SettingsCardPosition.MIDDLE) {
                SettingsCollapsibleHeader(
                    title = s.t("Голосовой чат / ElevenLabs", "Voice chat / ElevenLabs"),
                    subtitle = s.t(
                        "Живые голоса ElevenLabs, ключ и встроенные Free API голоса",
                        "Live ElevenLabs voices, API key and built-in Free API voices"
                    ),
                    expanded = elevenExpanded,
                    onToggle = { elevenExpanded = !elevenExpanded }
                )
            }
            if (elevenExpanded) {
                settingsCardItem(key = "voice_desc", contentType = "hint", position = SettingsCardPosition.MIDDLE) {
                    SettingsHint(
                        "Живые русские голоса ElevenLabs (eleven_flash_v2_5) с MP3-кэшем: повторные фразы " +
                            "звучат мгновенно и бесплатно. Без ключа или сети жучок говорит системным TTS."
                    )
                }
                settingsCardItem(key = "voice_key", contentType = "field_secret", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = toolsInputs.elevenKey,
                        onValueChange = { toolsInputs.elevenKey = it },
                        label = "ElevenLabs API Key",
                        placeholder = if (state.hasElevenKey) {
                            "Ключ сохранён. Введите новый, чтобы заменить"
                        } else {
                            "xi-…"
                        },
                        secret = true,
                        mono = true
                    )
                }
                settingsCardItem(key = "voice_save", contentType = "primary_button", position = SettingsCardPosition.MIDDLE) {
                    Button(
                        onClick = {
                            onSaveElevenKey(toolsInputs.elevenKey)
                            toolsInputs.elevenKey = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SubQAccent,
                            contentColor = SubQBlack
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Сохранить ключ")
                    }
                }
                if (state.elevenError != null) {
                    settingsCardItem(key = "voice_error", contentType = "error", position = SettingsCardPosition.MIDDLE) {
                        Text(
                            state.elevenError,
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQError
                        )
                    }
                }
                settingsCardItem(key = "voice_builtin", contentType = "voice_list", position = SettingsCardPosition.MIDDLE) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                s.t("Встроенные (Free API)", "Built-in (Free API)"),
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                modifier = Modifier.weight(1f)
                            )
                            FreeApiBadge()
                        }
                        VoiceChipStrip(
                            selectedId = state.voiceId,
                            onSelect = { voice ->
                                onSelectVoice(voice)
                                onPreviewVoice(voice)
                            }
                        )
                    }
                }
            }
            settingsCardItem(key = "tools_mcp_toggle", contentType = "collapsible_toggle", position = if (mcpExpanded) SettingsCardPosition.MIDDLE else SettingsCardPosition.LAST) {
                SettingsCollapsibleHeader(
                    title = s.t("MCP-серверы", "MCP servers"),
                    subtitle = s.t(
                        "Streamable HTTP / SSE, токен в Android Keystore, таймаут 30 с",
                        "Streamable HTTP / SSE, token in Android Keystore, 30 s timeout"
                    ),
                    expanded = mcpExpanded,
                    onToggle = { mcpExpanded = !mcpExpanded }
                )
            }
            if (mcpExpanded) {
                settingsCardItem(key = "mcp_desc", contentType = "hint", position = SettingsCardPosition.MIDDLE) {
                    SettingsHint(
                        "Удалённые MCP-серверы (Streamable HTTP / SSE). Инструменты подключаются на старт " +
                            "хода и передаются модели только в режиме «Глубокое», чтобы не ломать Prefix Cache " +
                            "в быстром ответе. Жёсткий таймаут: 30 с."
                    )
                }
                settingsCardItem(key = "mcp_list", contentType = "mcp_list", position = SettingsCardPosition.MIDDLE) {
                    McpServersList(
                        servers = state.mcpServers,
                        onDeleteMcp = onDeleteMcp,
                        onToggleMcp = onToggleMcp
                    )
                }
                settingsCardItem(key = "mcp_name", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = toolsInputs.mcpName,
                        onValueChange = { toolsInputs.mcpName = it },
                        label = s.t("Имя сервера (namespace mcp__<имя>__)", "Server name (namespace mcp__<name>__)"),
                        placeholder = "github",
                        mono = true
                    )
                }
                settingsCardItem(key = "mcp_url", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = toolsInputs.mcpUrl,
                        onValueChange = { toolsInputs.mcpUrl = it },
                        label = s.t("URL MCP-сервера", "MCP server URL"),
                        placeholder = "https://mcp.example.com/mcp",
                        mono = true
                    )
                }
                settingsCardItem(key = "mcp_token", contentType = "field_secret", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = toolsInputs.mcpToken,
                        onValueChange = { toolsInputs.mcpToken = it },
                        label = s.t("Токен / значение заголовка", "Token / header value"),
                        placeholder = s.t("Bearer … или ghp_…", "Bearer … or ghp_…"),
                        secret = true,
                        mono = true
                    )
                }
                settingsCardItem(key = "mcp_auth_header", contentType = "field", position = SettingsCardPosition.MIDDLE) {
                    SettingsField(
                        value = toolsInputs.mcpAuthHeader,
                        onValueChange = { toolsInputs.mcpAuthHeader = it },
                        label = s.t("Заголовок авторизации", "Authorization header"),
                        placeholder = "Authorization",
                        mono = true
                    )
                }
                settingsCardItem(key = "mcp_transport", contentType = "chips", position = SettingsCardPosition.MIDDLE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = toolsInputs.mcpTransport == "http",
                            onClick = { toolsInputs.mcpTransport = "http" },
                            label = { Text("HTTP") }
                        )
                        FilterChip(
                            selected = toolsInputs.mcpTransport == "sse",
                            onClick = { toolsInputs.mcpTransport = "sse" },
                            label = { Text("SSE") }
                        )
                    }
                }
                settingsCardItem(key = "mcp_add", contentType = "primary_button", position = SettingsCardPosition.MIDDLE) {
                    Button(
                        onClick = {
                            onSaveMcp(
                                null,
                                toolsInputs.mcpName,
                                toolsInputs.mcpUrl,
                                toolsInputs.mcpTransport,
                                toolsInputs.mcpAuthHeader,
                                toolsInputs.mcpToken
                            )
                            toolsInputs.mcpName = ""
                            toolsInputs.mcpUrl = ""
                            toolsInputs.mcpToken = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SubQAccent,
                            contentColor = SubQBlack
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Добавить MCP-сервер")
                    }
                }
                settingsCardItem(key = "mcp_hint", contentType = "hint", position = SettingsCardPosition.LAST) {
                    SettingsHint(
                        "Токен шифруется Android Keystore (AES256-GCM) и никогда не пишется в логи или промпт. " +
                            "Изменяющие MCP-инструменты подтверждаются карточкой."
                    )
                }
            }
            item(key = "settings_footer_space", contentType = "footer") {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Атомарные UI-компоненты настроек (единый лёгкий стиль Pro Terminal / GlassMenu)
// ---------------------------------------------------------------------------

@Composable
private fun SettingsHeader(onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FalkeLogo(size = 22.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            "Настройки",
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            color = SubQText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = CircleShape,
            color = SubQSurface.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, SubQBorder),
            modifier = Modifier
                .size(34.dp)
                .clickable(onClick = onDismiss)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Закрыть",
                    tint = SubQText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    icon: ImageVector,
    tint: Color
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 21.sp,
            lineHeight = 27.sp,
            color = SubQText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SettingsHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
}

/**
 * Лёгкое поле ввода на BasicTextField вместо тяжёлого Material3 OutlinedTextField:
 * используется только в видимых/развёрнутых item'ах LazyColumn.
 */
@Composable
private fun SettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    secret: Boolean = false,
    mono: Boolean = false
) {
    val family = if (mono) CodeFontFamily else SerifFontFamily
    Column(modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = SubQMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Surface(
            color = SubQBlack.copy(alpha = 0.35f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = SubQText,
                    fontFamily = family
                ),
                cursorBrush = SolidColor(SubQAccent),
                visualTransformation = if (secret) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                decorationBox = { innerTextField ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = family),
                                color = SubQMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsCollapsibleHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = SubQText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (expanded) "−" else "+",
            style = MaterialTheme.typography.titleMedium,
            color = SubQAccent
        )
    }
}

@Composable
private fun UpdatesBlock(
    checkingUpdates: Boolean,
    onCheckUpdates: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    s.t("Обновления", "Updates"),
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQText
                )
                Text(
                    s.t("Текущая версия", "Current version") + " $APP_VERSION",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
            }
            VersionBadge(compact = true)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onCheckUpdates,
            enabled = !checkingUpdates,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                if (checkingUpdates) s.t("Проверяю обновления…", "Checking for updates…")
                else s.t("Проверить обновления", "Check for updates")
            )
        }
    }
}

@Composable
private fun ContextBlock(
    contextLimit: Int,
    contextPercent: Float,
    thinkingMode: ThinkingMode,
    onSetThinkingMode: (ThinkingMode) -> Unit
) {
    val s = LocalAppStrings.current
    Column(Modifier.fillMaxWidth()) {
        Text(
            s.t("Параметры контекста", "Context parameters"),
            style = MaterialTheme.typography.titleSmall,
            color = SubQText
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ContextStat(
                label = s.t("Лимит", "Limit"),
                value = if (contextLimit > 0) formatTokenShort(contextLimit) else "авто",
                modifier = Modifier.weight(1f)
            )
            ContextStat(
                label = s.t("Занято", "Used"),
                value = "${(contextPercent * 100).toInt()}%",
                modifier = Modifier.weight(1f)
            )
            ContextStat(
                label = s.t("Режим", "Mode"),
                value = when (thinkingMode) {
                    ThinkingMode.AUTO -> s.t("Авто", "Auto")
                    ThinkingMode.FAST -> s.t("Быстро", "Fast")
                    ThinkingMode.DEEP -> s.t("Глубокое", "Deep")
                },
                modifier = Modifier.weight(1.2f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThinkingMode.entries.forEach { mode ->
                FilterChip(
                    selected = thinkingMode == mode,
                    onClick = { onSetThinkingMode(mode) },
                    label = {
                        Text(
                            when (mode) {
                                ThinkingMode.AUTO -> s.t("Авто", "Auto")
                                ThinkingMode.FAST -> s.t("Быстро", "Fast")
                                ThinkingMode.DEEP -> s.t("Глубокое", "Deep")
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        SettingsHint(
            s.t(
                "«Авто» выбирает Быстро для простого диалога и Глубокое для кода, файлов, Git и фото. Лимит контекста берётся из каталога модели или ответа API.",
                "Auto picks Fast for simple chat and Deep for code, files, Git and photos. The context limit comes from the model catalog or the API."
            )
        )
    }
}

@Composable
private fun AgentAccessBlock(
    permissionMode: String,
    externalAccess: Boolean,
    onSetPermissionMode: (String) -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Доступ агента",
            style = MaterialTheme.typography.titleSmall,
            color = SubQText
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = permissionMode == "ask",
                onClick = { onSetPermissionMode("ask") },
                label = { Text("Спрашивать") }
            )
            FilterChip(
                selected = permissionMode == "full",
                onClick = { onSetPermissionMode("full") },
                label = { Text("Полный доступ") }
            )
        }
        Spacer(Modifier.height(6.dp))
        SettingsHint(
            "Чтение и поиск выполняются сразу. В режиме «Спрашивать» shell, удаление файлов, запись вне " +
                "песочницы и откат Git подтверждаются карточкой: «Разрешить один раз / в этом чате / Отклонить»."
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenStorageSettings,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                if (externalAccess) "Доступ ко всем файлам выдан ✓"
                else "Выдать доступ ко всем файлам",
                color = if (externalAccess) SubQAccent else SubQText
            )
        }
        Spacer(Modifier.height(6.dp))
        SettingsHint(
            "Внешние папки: Documents, Download, Projects и другие. Системные разделы Android остаются закрытыми."
        )
    }
}

/**
 * Запуск кода и тестов на телефоне через Termux RUN_COMMAND.
 * Если Termux не установлен, показывает понятную подсказку с F-Droid и настройкой allow-external-apps.
 */
@Composable
private fun TermuxBlock(
    status: String?,
    onRunTermux: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("./gradlew test") }
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Запуск кода в Termux",
            style = MaterialTheme.typography.titleSmall,
            color = SubQText
        )
        Spacer(Modifier.height(4.dp))
        SettingsHint(
            "javac, python, ./gradlew test или node прямо на Android через Termux RUN_COMMAND. " +
                "Проект синхронизируется в Download/FalkeCode/<проект>."
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showDialog = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Запустить в Termux", color = SubQAccent)
        }
        if (status != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                status,
                style = MaterialTheme.typography.labelSmall,
                color = if (isTermuxError(status)) SubQError else SubQMuted
            )
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = Color(0xF00A111F),
            titleContentColor = SubQText,
            textContentColor = SubQText,
            title = { Text("Запустить в Termux") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsHint(
                        "Команда выполнится в копии проекта Download/FalkeCode/<проект>."
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TermuxRunner.COMMAND_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = command == preset,
                                onClick = { command = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    SettingsField(
                        value = command,
                        onValueChange = { command = it },
                        label = "Команда Termux",
                        mono = true
                    )
                    if (status != null) {
                        Text(
                            status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTermuxError(status)) SubQError else SubQAccent
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onRunTermux(command) }) {
                    Text("Запустить", color = SubQAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Закрыть", color = SubQMuted)
                }
            }
        )
    }
}

private fun isTermuxError(status: String): Boolean =
    status.startsWith("Termux не") || status.startsWith("Таймаут") || status.startsWith("Не удалось")

@Composable
private fun ContextStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SubQBlack.copy(alpha = 0.35f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.8f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted,
                maxLines = 1
            )
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = SubQText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProviderBrandCard(
    provider: ProviderProfile,
    selected: Boolean,
    terminal: Boolean,
    onClick: () -> Unit
) {
    val brand = remember(provider) { provider.brand() }
    val shape = remember(terminal, selected) {
        RoundedCornerShape(if (terminal) 14.dp else 18.dp)
    }
    Surface(
        color = if (selected) brand.accent.copy(alpha = 0.10f)
        else SubQSurfaceHigh.copy(alpha = 0.42f),
        shape = shape,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) brand.accent else SubQBorder.copy(alpha = 0.75f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProviderBrandIcon(
                provider = provider,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = provider.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        color = if (selected) brand.accent else SubQText,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    brand.secondaryName?.let { suffix ->
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selected) {
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        ActiveProviderBadge(brand.accent)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = brand.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) SubQText.copy(alpha = 0.86f) else SubQMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = brand.endpoint,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = CodeFontFamily,
                        color = brand.accent.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveProviderBadge(color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.75f))
    ) {
        Text(
            text = "Активен",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ModelPickerRow(
    provider: ProviderProfile,
    model: String,
    terminal: Boolean,
    onClick: () -> Unit
) {
    val brand = remember(provider) { provider.brand() }
    Surface(
        color = SubQSurfaceHigh.copy(alpha = 0.42f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Модель",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    model.ifBlank { "Выберите модель" },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = CodeFontFamily,
                    color = SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "Выбрать",
                style = MaterialTheme.typography.labelLarge,
                color = brand.accent
            )
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: AppTheme,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = if (theme == AppTheme.PRO_TERMINAL) Color(0xFF4ADE80) else SubQAccent
    val shape = remember(theme) {
        RoundedCornerShape(18.dp)
    }
    Surface(
        color = if (selected) accent.copy(alpha = 0.12f)
        else SubQSurfaceHigh.copy(alpha = 0.42f),
        shape = shape,
        border = BorderStroke(if (selected) 1.3.dp else 1.dp, if (selected) accent else SubQBorder.copy(alpha = 0.75f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (theme == AppTheme.LIQUID_GLASS) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SubQAccent.copy(alpha = 0.35f))
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SubQBlack)
                ) {
                    Text(
                        ">_",
                        fontFamily = CodeFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                theme.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else SubQText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (theme == AppTheme.LIQUID_GLASS) "Стекло" else "Терминал",
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun McpServersList(
    servers: List<McpServerEntity>,
    onDeleteMcp: (Long) -> Unit,
    onToggleMcp: (Long, Boolean) -> Unit
) {
    if (servers.isEmpty()) {
        SettingsHint("Пока нет серверов. Добавьте URL и токен ниже.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        servers.forEach { server ->
            Surface(
                color = SubQSurfaceHigh.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SubQBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            server.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubQText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${server.transport.uppercase()} · ${server.url}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = CodeFontFamily,
                            color = SubQMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        if (server.enabled) "вкл" else "выкл",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (server.enabled) SubQAccent else SubQMuted,
                        modifier = Modifier
                            .clickable { onToggleMcp(server.id, !server.enabled) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Text(
                        "✕",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQError,
                        modifier = Modifier
                            .clickable { onDeleteMcp(server.id) }
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

/** Аккуратный бейдж «Free API» для встроенных premade-голосов ElevenLabs. */
@Composable
fun FreeApiBadge(modifier: Modifier = Modifier) {
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = modifier
    ) {
        Text(
            "Free API",
            style = MaterialTheme.typography.labelSmall,
            color = SubQMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}
