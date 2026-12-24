package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.subq_code.data.AppTheme
import com.example.subq_code.data.GitHubRepo
import com.example.subq_code.data.McpServerEntity
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.VoiceProfile
import com.example.subq_code.tools.TermuxRunner
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQScrim
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/**
 * Срез состояния, нужный только шторке настроек: каждая секция получает
 * свои неизменяемые поля и не зависит от остальных частей ChatUiState.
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
    val termuxStatus: String? = null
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
    termuxStatus = termuxStatus
)

/**
 * Введённые, но ещё не сохранённые значения шторки. Живут на уровне SettingsSheet,
 * поэтому переживают выгрузку секции LazyColumn; чтение/запись свойств происходит
 * внутри соответствующей секции и не перерисовывает соседние карточки.
 */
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

@Immutable
private data class AccountSectionState(
    val githubLogin: String,
    val githubAvatar: String,
    val githubRepos: List<GitHubRepo>,
    val hasGitToken: Boolean,
    val gitRemoteUrl: String,
    val gitAuthorName: String,
    val gitAuthorEmail: String
)

@Immutable
private data class AiSectionState(
    val provider: ProviderProfile,
    val modelId: String,
    val baseUrl: String,
    val hasApiKey: Boolean
)

@Immutable
private data class AppearanceSectionState(
    val theme: AppTheme,
    val language: AppLanguage
)

@Immutable
private data class ToolsSectionState(
    val contextLimit: Int,
    val contextPercent: Float,
    val thinkingMode: ThinkingMode,
    val permissionMode: String,
    val externalAccess: Boolean,
    val hasElevenKey: Boolean,
    val elevenError: String?,
    val voiceId: String,
    val mcpServers: List<McpServerEntity>
)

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
    onGithubLogin: () -> Unit = {},
    onGithubLogout: () -> Unit = {},
    onRefreshGithubRepos: () -> Unit = {},
    onCloneGithubRepo: (GitHubRepo) -> Unit = {},
    onOpenGithubIssues: () -> Unit = {},
    onRunTermux: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val terminal = state.appTheme == AppTheme.PRO_TERMINAL

    val accountInputs = remember {
        AccountInputs(state.gitRemoteUrl, state.gitAuthorName, state.gitAuthorEmail)
    }
    val aiInputs = remember { AiInputs(state.modelId, state.baseUrl) }
    val toolsInputs = remember { ToolsInputs() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Вложенный LazyColumn сам обрабатывает вертикальный скролл и fling:
        // жест больше не спорит с drag-to-dismiss шторки на Poco M5.
        sheetGesturesEnabled = false,
        containerColor = if (terminal) SubQBlack else SubQGlassDense,
        contentColor = SubQText,
        scrimColor = SubQScrim,
        dragHandle = { BottomSheetDefaults.DragHandle(color = SubQBorder) }
    ) {
        // Ленивый список: на Helio G99 компонуются только видимые секции,
        // а не все 4 тяжёлые карточки разом при открытии шторки.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 4.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            flingBehavior = ScrollableDefaults.flingBehavior()
        ) {
            item(key = "settings_header", contentType = "header") {
                SettingsHeader()
            }

            item(key = "section_account", contentType = "section_account") {
                AccountSection(
                    state = AccountSectionState(
                        githubLogin = state.githubLogin,
                        githubAvatar = state.githubAvatar,
                        githubRepos = state.githubRepos,
                        hasGitToken = state.hasGitToken,
                        gitRemoteUrl = state.gitRemoteUrl,
                        gitAuthorName = state.gitAuthorName,
                        gitAuthorEmail = state.gitAuthorEmail
                    ),
                    inputs = accountInputs,
                    terminal = terminal,
                    onGithubLogin = onGithubLogin,
                    onGithubLogout = onGithubLogout,
                    onRefreshGithubRepos = onRefreshGithubRepos,
                    onCloneGithubRepo = onCloneGithubRepo,
                    onOpenGithubIssues = onOpenGithubIssues,
                    onSaveGit = onSaveGit
                )
            }

            item(key = "section_ai", contentType = "section_ai") {
                AiSection(
                    state = AiSectionState(
                        provider = state.provider,
                        modelId = state.modelId,
                        baseUrl = state.baseUrl,
                        hasApiKey = state.hasApiKey
                    ),
                    inputs = aiInputs,
                    terminal = terminal,
                    onSelectProvider = onSelectProvider,
                    onOpenModelPicker = onOpenModelPicker,
                    onSave = onSave,
                    onOpenOpenRouter = onOpenOpenRouter
                )
            }

            item(key = "section_appearance", contentType = "section_appearance") {
                AppearanceSection(
                    state = AppearanceSectionState(
                        theme = state.appTheme,
                        language = state.language
                    ),
                    terminal = terminal,
                    onSetTheme = onSetTheme,
                    onSetLanguage = onSetLanguage
                )
            }

            item(key = "section_tools", contentType = "section_tools") {
                ToolsSection(
                    state = ToolsSectionState(
                        contextLimit = state.contextLimit,
                        contextPercent = state.contextPercent,
                        thinkingMode = state.thinkingMode,
                        permissionMode = state.permissionMode,
                        externalAccess = state.externalAccess,
                        hasElevenKey = state.hasElevenKey,
                        elevenError = state.elevenError,
                        voiceId = state.voiceId,
                        mcpServers = state.mcpServers
                    ),
                    inputs = toolsInputs,
                    terminal = terminal,
                    checkingUpdates = checkingUpdates,
                    onCheckUpdates = onCheckUpdates,
                    onSetPermissionMode = onSetPermissionMode,
                    onOpenStorageSettings = onOpenStorageSettings,
                    onSetThinkingMode = onSetThinkingMode,
                    onSelectVoice = onSelectVoice,
                    onPreviewVoice = onPreviewVoice,
                    onSaveElevenKey = onSaveElevenKey,
                    onSaveMcp = onSaveMcp,
                    onDeleteMcp = onDeleteMcp,
                    onToggleMcp = onToggleMcp,
                    termuxStatus = state.termuxStatus,
                    onRunTermux = onRunTermux
                )
            }
        }
    }
}

@Composable
private fun SettingsHeader() {
    val s = LocalAppStrings.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        FalkeLogo(size = 24.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Настройки", style = MaterialTheme.typography.titleLarge)
            Text(
                s.t(
                    "Провайдеры, GitHub, тема и инструменты",
                    "Providers, GitHub, theme and tools"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
        }
        VersionBadge(compact = true)
    }
}

// ---------------------------------------------------------------------------
// 1. Аккаунт и GitHub
// ---------------------------------------------------------------------------

@Composable
private fun AccountSection(
    state: AccountSectionState,
    inputs: AccountInputs,
    terminal: Boolean,
    onGithubLogin: () -> Unit,
    onGithubLogout: () -> Unit,
    onRefreshGithubRepos: () -> Unit,
    onCloneGithubRepo: (GitHubRepo) -> Unit,
    onOpenGithubIssues: () -> Unit,
    onSaveGit: (String, String, String, String) -> Unit
) {
    val s = LocalAppStrings.current
    var gitExpanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.gitRemoteUrl, state.gitAuthorName, state.gitAuthorEmail) {
        inputs.gitRemote = state.gitRemoteUrl
        inputs.gitAuthor = state.gitAuthorName
        inputs.gitEmail = state.gitAuthorEmail
    }
    SettingsSection(
        title = s.t("Аккаунт и GitHub", "Account & GitHub"),
        subtitle = s.t(
            "Статус подключения, аватар, @username и клонирование репо",
            "Connection status, avatar, @username and repo cloning"
        ),
        icon = SettingsSectionIcon.ACCOUNT,
        tint = SubQAccent,
        terminal = terminal
    ) {
        if (state.githubLogin.isNotBlank()) {
            ConnectedGitHubCard(
                githubLogin = state.githubLogin,
                githubAvatar = state.githubAvatar,
                githubRepos = state.githubRepos,
                onLogout = onGithubLogout,
                onRefreshRepos = onRefreshGithubRepos,
                onCloneRepo = onCloneGithubRepo
            )
        } else {
            Text(
                s.t(
                    "Войдите через свой GitHub: токен сам подставится в Git и откроет ваши репозитории.",
                    "Sign in with GitHub: the token is wired into Git and unlocks your repositories."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            OutlinedButton(
                onClick = onGithubLogin,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Войти через GitHub", "Sign in with GitHub"), color = SubQAccent)
            }
        }
        OutlinedButton(
            onClick = onOpenGithubIssues,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "GitHub Issues · исправить и создать PR",
                color = SubQAccent
            )
        }
        SettingsDivider()
        SettingsCollapsible(
            title = s.t("Git проекта", "Project Git"),
            subtitle = s.t(
                "Remote URL, PAT, автор коммитов и email",
                "Remote URL, PAT, commit author and email"
            ),
            expanded = gitExpanded,
            onToggle = { gitExpanded = !gitExpanded }
        ) {
            GitProjectFields(
                inputs = inputs,
                hasGitToken = state.hasGitToken,
                onSaveGit = onSaveGit
            )
        }
    }
}

/** Поля Git изолированы: ввод символа перерисовывает только этот блок. */
@Composable
private fun GitProjectFields(
    inputs: AccountInputs,
    hasGitToken: Boolean,
    onSaveGit: (String, String, String, String) -> Unit
) {
    val s = LocalAppStrings.current
    OutlinedTextField(
        value = inputs.gitRemote,
        onValueChange = { inputs.gitRemote = it },
        label = { Text("Git Remote URL (HTTPS)") },
        placeholder = { Text("https://github.com/user/repo.git") },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.gitToken,
        onValueChange = { inputs.gitToken = it },
        label = { Text("Git Token (PAT)") },
        placeholder = {
            Text(
                if (hasGitToken) "Токен сохранён. Введите новый, чтобы заменить"
                else "ghp_…"
            )
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.gitAuthor,
        onValueChange = { inputs.gitAuthor = it },
        label = { Text("Автор коммитов") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.gitEmail,
        onValueChange = { inputs.gitEmail = it },
        label = { Text("Email автора") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    Button(
        onClick = {
            onSaveGit(
                inputs.gitRemote,
                inputs.gitToken,
                inputs.gitAuthor,
                inputs.gitEmail
            )
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = SubQAccent,
            contentColor = SubQBlack
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(s.t("Сохранить Git", "Save Git"))
    }
    Text(
        s.t(
            "JGit работает полностью на телефоне: коммиты локально, push/pull в облако. Токен хранится в EncryptedSharedPreferences.",
            "JGit runs fully on the phone: commits locally, push/pull to the cloud. The token is stored in EncryptedSharedPreferences."
        ),
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
}

// ---------------------------------------------------------------------------
// 2. Провайдер и модель AI
// ---------------------------------------------------------------------------

@Composable
private fun AiSection(
    state: AiSectionState,
    inputs: AiInputs,
    terminal: Boolean,
    onSelectProvider: (ProviderProfile) -> Unit,
    onOpenModelPicker: () -> Unit,
    onSave: (ProviderProfile, String, String, String) -> Unit,
    onOpenOpenRouter: () -> Unit
) {
    val s = LocalAppStrings.current
    LaunchedEffect(state.provider.id) {
        inputs.apiKey = ""
        inputs.model = state.modelId
        inputs.baseUrl = state.baseUrl
    }
    LaunchedEffect(state.modelId) {
        inputs.model = state.modelId
    }
    SettingsSection(
        title = s.t("Провайдер и модель AI", "AI provider & model"),
        subtitle = s.t(
            "Провайдер, API-ключ, модель и Base URL",
            "Provider, API key, model and Base URL"
        ),
        icon = SettingsSectionIcon.AI,
        tint = state.provider.brand().accent,
        terminal = terminal
    ) {
        Text(
            s.t("Выберите провайдера", "Choose a provider"),
            style = MaterialTheme.typography.labelLarge,
            color = SubQMuted
        )
        ProviderBrandList(
            selectedProvider = state.provider,
            terminal = terminal,
            onSelectProvider = onSelectProvider
        )
        ApiKeyField(
            inputs = inputs,
            provider = state.provider,
            hasApiKey = state.hasApiKey
        )
        ModelPickerRow(
            provider = state.provider,
            model = inputs.model,
            terminal = terminal,
            onClick = onOpenModelPicker
        )
        BaseUrlField(
            inputs = inputs,
            provider = state.provider
        )
        Text(
            "Для SubQ, OpenRouter, RouterAI и Custom адрес можно изменить. Polza.ai использует https://api.polza.ai/api/v1.",
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
        if (state.provider == ProviderProfile.OPENROUTER) {
            OutlinedButton(
                onClick = onOpenOpenRouter,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Получить бесплатный ключ OpenRouter за 15 сек",
                    color = OpenRouterLime
                )
            }
        }
        Button(
            onClick = {
                onSave(state.provider, inputs.apiKey, inputs.model, inputs.baseUrl)
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SubQAccent,
                contentColor = SubQBlack
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(s.t("Сохранить", "Save"))
        }
        Text(
            "Быстрое переключение: выберите профиль и нажмите «Сохранить». Ключи разных провайдеров хранятся отдельно.",
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
    }
}

@Composable
private fun ProviderBrandList(
    selectedProvider: ProviderProfile,
    terminal: Boolean,
    onSelectProvider: (ProviderProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProviderProfile.entries.forEach { provider ->
            ProviderBrandCard(
                provider = provider,
                selected = selectedProvider == provider,
                terminal = terminal,
                onClick = { onSelectProvider(provider) }
            )
        }
    }
}

/** Ввод ключа живёт в отдельном composable: соседние карточки не рекомпозируются. */
@Composable
private fun ApiKeyField(
    inputs: AiInputs,
    provider: ProviderProfile,
    hasApiKey: Boolean
) {
    OutlinedTextField(
        value = inputs.apiKey,
        onValueChange = { inputs.apiKey = it },
        label = { Text("API-ключ ${provider.label}") },
        placeholder = {
            Text(
                if (hasApiKey) "Ключ сохранён. Введите новый, чтобы заменить"
                else "sk-…"
            )
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors = subqFieldColors()
    )
}

@Composable
private fun BaseUrlField(inputs: AiInputs, provider: ProviderProfile) {
    OutlinedTextField(
        value = inputs.baseUrl,
        onValueChange = { inputs.baseUrl = it },
        label = { Text("Base URL") },
        placeholder = {
            Text(provider.defaultBaseUrl.ifBlank { "https://api.example.com/v1" })
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
}

// ---------------------------------------------------------------------------
// 3. Режим и внешний вид
// ---------------------------------------------------------------------------

@Composable
private fun AppearanceSection(
    state: AppearanceSectionState,
    terminal: Boolean,
    onSetTheme: (AppTheme) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit
) {
    val s = LocalAppStrings.current
    SettingsSection(
        title = s.t("Режим и внешний вид", "Mode & appearance"),
        subtitle = s.t("Тема интерфейса и язык", "Interface theme and language"),
        icon = SettingsSectionIcon.APPEARANCE,
        tint = OpenRouterLime,
        terminal = terminal
    ) {
        Text(
            s.t("Тема интерфейса", "Interface theme"),
            style = MaterialTheme.typography.labelLarge,
            color = SubQMuted
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTheme.entries.forEach { theme ->
                ThemeOptionCard(
                    theme = theme,
                    selected = state.theme == theme,
                    modifier = Modifier.weight(1f),
                    onClick = { onSetTheme(theme) }
                )
            }
        }
        Text(
            if (state.theme == AppTheme.PRO_TERMINAL) {
                "Pro Terminal: плотные панели, острые углы, моноширинные акценты и сетка."
            } else {
                "Liquid Glass: стеклянные карточки, мягкие градиенты и скругления."
            },
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
        SettingsDivider()
        Text(
            s.t("Язык / Language", "Language / Язык"),
            style = MaterialTheme.typography.labelLarge,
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
        Text(
            s.t(
                "При первом запуске язык определяется по системе: русский → Русский, остальные → English.",
                "On first launch the language follows the system: Russian → Русский, everything else → English."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
    }
}

// ---------------------------------------------------------------------------
// 4. Инструменты и система
// ---------------------------------------------------------------------------

@Composable
private fun ToolsSection(
    state: ToolsSectionState,
    inputs: ToolsInputs,
    terminal: Boolean,
    checkingUpdates: Boolean,
    onCheckUpdates: () -> Unit,
    onSetPermissionMode: (String) -> Unit,
    onOpenStorageSettings: () -> Unit,
    onSetThinkingMode: (ThinkingMode) -> Unit,
    onSelectVoice: (VoiceProfile) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onSaveElevenKey: (String) -> Unit,
    onSaveMcp: (Long?, String, String, String, String, String) -> Unit,
    onDeleteMcp: (Long) -> Unit,
    onToggleMcp: (Long, Boolean) -> Unit,
    termuxStatus: String?,
    onRunTermux: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var elevenExpanded by rememberSaveable { mutableStateOf(false) }
    var mcpExpanded by rememberSaveable { mutableStateOf(false) }
    SettingsSection(
        title = s.t("Инструменты и система", "Tools & system"),
        subtitle = s.t(
            "Обновления, контекст, голос, файлы и MCP",
            "Updates, context, voice, files and MCP"
        ),
        icon = SettingsSectionIcon.SYSTEM,
        tint = Color(0xFF4ADE80),
        terminal = terminal
    ) {
        UpdatesBlock(
            checkingUpdates = checkingUpdates,
            onCheckUpdates = onCheckUpdates
        )
        SettingsDivider()
        ContextBlock(
            contextLimit = state.contextLimit,
            contextPercent = state.contextPercent,
            thinkingMode = state.thinkingMode,
            onSetThinkingMode = onSetThinkingMode
        )
        SettingsDivider()
        AgentAccessBlock(
            permissionMode = state.permissionMode,
            externalAccess = state.externalAccess,
            onSetPermissionMode = onSetPermissionMode,
            onOpenStorageSettings = onOpenStorageSettings
        )
        SettingsDivider()
        TermuxBlock(
            status = termuxStatus,
            onRunTermux = onRunTermux
        )
        SettingsDivider()
        // Тяжёлые поля ElevenLabs и MCP компонуются только по нажатию на заголовок,
        // чтобы скролл секций не создавал десятки OutlinedTextField разом.
        SettingsCollapsible(
            title = s.t("Голосовой чат / ElevenLabs", "Voice chat / ElevenLabs"),
            subtitle = s.t(
                "Живые голоса ElevenLabs, ключ и встроенные Free API голоса",
                "Live ElevenLabs voices, API key and built-in Free API voices"
            ),
            expanded = elevenExpanded,
            onToggle = { elevenExpanded = !elevenExpanded }
        ) {
            ElevenLabsBlock(
                hasElevenKey = state.hasElevenKey,
                elevenError = state.elevenError,
                voiceId = state.voiceId,
                inputs = inputs,
                onSelectVoice = onSelectVoice,
                onPreviewVoice = onPreviewVoice,
                onSaveElevenKey = onSaveElevenKey
            )
        }
        SettingsDivider()
        SettingsCollapsible(
            title = s.t("MCP-серверы", "MCP servers"),
            subtitle = s.t(
                "Streamable HTTP / SSE, токен в Android Keystore, таймаут 30 с",
                "Streamable HTTP / SSE, token in Android Keystore, 30 s timeout"
            ),
            expanded = mcpExpanded,
            onToggle = { mcpExpanded = !mcpExpanded }
        ) {
            McpBlock(
                servers = state.mcpServers,
                inputs = inputs,
                onSaveMcp = onSaveMcp,
                onDeleteMcp = onDeleteMcp,
                onToggleMcp = onToggleMcp
            )
        }
    }
}

@Composable
private fun UpdatesBlock(
    checkingUpdates: Boolean,
    onCheckUpdates: () -> Unit
) {
    val s = LocalAppStrings.current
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
    OutlinedButton(
        onClick = onCheckUpdates,
        enabled = !checkingUpdates,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            if (checkingUpdates) s.t("Проверяю обновления…", "Checking for updates…")
            else s.t("Проверить обновления", "Check for updates")
        )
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
    Text(
        s.t("Параметры контекста", "Context parameters"),
        style = MaterialTheme.typography.titleSmall,
        color = SubQText
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
    Text(
        s.t("Режим ответа", "Response mode"),
        style = MaterialTheme.typography.labelSmall,
        color = SubQMuted
    )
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
    Text(
        s.t(
            "«Авто» выбирает Быстро для простого диалога и Глубокое для кода, файлов, Git и фото. Лимит контекста берётся из каталога модели или ответа API.",
            "Auto picks Fast for simple chat and Deep for code, files, Git and photos. The context limit comes from the model catalog or the API."
        ),
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
}

@Composable
private fun AgentAccessBlock(
    permissionMode: String,
    externalAccess: Boolean,
    onSetPermissionMode: (String) -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    Text(
        "Доступ агента",
        style = MaterialTheme.typography.titleSmall,
        color = SubQText
    )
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
    Text(
        "Чтение и поиск выполняются сразу. В режиме «Спрашивать» shell, удаление файлов, запись вне " +
            "песочницы и откат Git подтверждаются карточкой: «Разрешить один раз / в этом чате / Отклонить».",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
    OutlinedButton(
        onClick = onOpenStorageSettings,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            if (externalAccess) "Доступ ко всем файлам выдан ✓"
            else "Выдать доступ ко всем файлам",
            color = if (externalAccess) SubQAccent else SubQText
        )
    }
    Text(
        "Внешние папки: Documents, Download, Projects и другие. Системные разделы Android остаются закрытыми.",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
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
    Text(
        "Запуск кода в Termux",
        style = MaterialTheme.typography.titleSmall,
        color = SubQText
    )
    Text(
        "javac, python, ./gradlew test или node прямо на Android через Termux RUN_COMMAND. " +
            "Проект синхронизируется в Download/FalkeCode/<проект>.",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
    OutlinedButton(
        onClick = { showDialog = true },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Запустить в Termux", color = SubQAccent)
    }
    if (status != null) {
        Text(
            status,
            style = MaterialTheme.typography.labelSmall,
            color = if (isTermuxError(status)) SubQError else SubQMuted
        )
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = SubQGlassDense,
            titleContentColor = SubQText,
            textContentColor = SubQText,
            title = { Text("Запустить в Termux") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Команда выполнится в копии проекта Download/FalkeCode/<проект>.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQMuted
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
                    OutlinedTextField(
                        value = command,
                        onValueChange = { command = it },
                        label = { Text("Команда Termux") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = CodeFontFamily
                        ),
                        colors = subqFieldColors()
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
private fun ElevenLabsBlock(
    hasElevenKey: Boolean,
    elevenError: String?,
    voiceId: String,
    inputs: ToolsInputs,
    onSelectVoice: (VoiceProfile) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onSaveElevenKey: (String) -> Unit
) {
    val s = LocalAppStrings.current
    Text(
        "Живые русские голоса ElevenLabs (eleven_flash_v2_5) с MP3-кэшем: повторные фразы " +
            "звучат мгновенно и бесплатно. Без ключа или сети жучок говорит системным TTS.",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
    OutlinedTextField(
        value = inputs.elevenKey,
        onValueChange = { inputs.elevenKey = it },
        label = { Text("ElevenLabs API Key") },
        placeholder = {
            Text(
                if (hasElevenKey) "Ключ сохранён. Введите новый, чтобы заменить"
                else "xi-…"
            )
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors = subqFieldColors()
    )
    Button(
        onClick = {
            onSaveElevenKey(inputs.elevenKey)
            inputs.elevenKey = ""
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = SubQAccent,
            contentColor = SubQBlack
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Сохранить ключ")
    }
    if (elevenError != null) {
        Text(
            elevenError,
            style = MaterialTheme.typography.bodySmall,
            color = SubQError
        )
    }
    Text(
        s.t("Встроенные (Free API)", "Built-in (Free API)"),
        style = MaterialTheme.typography.labelSmall,
        color = SubQMuted
    )
    VoiceChipStrip(
        selectedId = voiceId,
        onSelect = { voice ->
            onSelectVoice(voice)
            onPreviewVoice(voice)
        }
    )
}

@Composable
private fun McpBlock(
    servers: List<McpServerEntity>,
    inputs: ToolsInputs,
    onSaveMcp: (Long?, String, String, String, String, String) -> Unit,
    onDeleteMcp: (Long) -> Unit,
    onToggleMcp: (Long, Boolean) -> Unit
) {
    val s = LocalAppStrings.current
    Text(
        "Удалённые MCP-серверы (Streamable HTTP / SSE). Инструменты подключаются на старт " +
            "хода и передаются модели только в режиме «Глубокое», чтобы не ломать Prefix Cache " +
            "в быстром ответе. Жёсткий таймаут: 30 с.",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
    if (servers.isEmpty()) {
        Text(
            "Пока нет серверов. Добавьте URL и токен ниже.",
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
    } else {
        servers.forEach { server ->
            Surface(
                color = SubQSurfaceHigh.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubQBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
    OutlinedTextField(
        value = inputs.mcpName,
        onValueChange = { inputs.mcpName = it },
        label = { Text("Имя сервера (namespace mcp__<имя>__)") },
        placeholder = { Text("github") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.mcpUrl,
        onValueChange = { inputs.mcpUrl = it },
        label = { Text("URL MCP-сервера") },
        placeholder = { Text("https://mcp.example.com/mcp") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.mcpToken,
        onValueChange = { inputs.mcpToken = it },
        label = { Text("Токен / значение заголовка") },
        placeholder = { Text("Bearer … или ghp_…") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors = subqFieldColors()
    )
    OutlinedTextField(
        value = inputs.mcpAuthHeader,
        onValueChange = { inputs.mcpAuthHeader = it },
        label = { Text("Заголовок авторизации") },
        placeholder = { Text("Authorization") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = subqFieldColors()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = inputs.mcpTransport == "http",
            onClick = { inputs.mcpTransport = "http" },
            label = { Text("HTTP") }
        )
        FilterChip(
            selected = inputs.mcpTransport == "sse",
            onClick = { inputs.mcpTransport = "sse" },
            label = { Text("SSE") }
        )
    }
    Button(
        onClick = {
            onSaveMcp(
                null,
                inputs.mcpName,
                inputs.mcpUrl,
                inputs.mcpTransport,
                inputs.mcpAuthHeader,
                inputs.mcpToken
            )
            inputs.mcpName = ""
            inputs.mcpUrl = ""
            inputs.mcpToken = ""
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = SubQAccent,
            contentColor = SubQBlack
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Добавить MCP-сервер")
    }
    Text(
        "Токен шифруется Android Keystore (AES256-GCM) и никогда не пишется в логи или промпт. " +
            "Изменяющие MCP-инструменты подтверждаются карточкой.",
        style = MaterialTheme.typography.bodySmall,
        color = SubQMuted
    )
}

// ---------------------------------------------------------------------------
// Общие элементы секций
// ---------------------------------------------------------------------------

private enum class SettingsSectionIcon { ACCOUNT, AI, APPEARANCE, SYSTEM }

/** Карточка-секция настроек: заголовок с иконкой, воздух и отдельная поверхность. */
@Composable
private fun SettingsSection(
    title: String,
    subtitle: String,
    icon: SettingsSectionIcon,
    tint: Color,
    terminal: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = remember(terminal) {
        RoundedCornerShape(if (terminal) 12.dp else 22.dp)
    }
    Surface(
        color = if (terminal) SubQSurfaceHigh.copy(alpha = 0.86f)
        else SubQSurface.copy(alpha = 0.88f),
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = if (terminal) tint.copy(alpha = 0.34f) else SubQBorder
        ),
        // Отдельный слой для скругления/переключения темы без перерастеризации
        // содержимого: отрисовка идёт на render-thread.
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.shape = shape
                clip = true
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = tint.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(if (terminal) 6.dp else 12.dp)
                ) {
                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                        SectionGlyph(
                            icon = icon,
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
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
            }
            Spacer(Modifier.height(14.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SectionGlyph(
    icon: SettingsSectionIcon,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        when (icon) {
            SettingsSectionIcon.ACCOUNT -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.17f,
                    center = Offset(w * 0.5f, h * 0.30f),
                    style = Stroke(stroke)
                )
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.44f),
                    size = Size(w * 0.68f, h * 0.58f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            SettingsSectionIcon.AI -> {
                val star = Path().apply {
                    moveTo(w * 0.46f, h * 0.06f)
                    lineTo(w * 0.57f, h * 0.39f)
                    lineTo(w * 0.90f, h * 0.5f)
                    lineTo(w * 0.57f, h * 0.61f)
                    lineTo(w * 0.46f, h * 0.94f)
                    lineTo(w * 0.35f, h * 0.61f)
                    lineTo(w * 0.06f, h * 0.5f)
                    lineTo(w * 0.35f, h * 0.39f)
                    close()
                }
                drawPath(star, tint)
                drawCircle(
                    color = Color(0xFFF2C94C),
                    radius = w * 0.085f,
                    center = Offset(w * 0.84f, h * 0.17f)
                )
            }

            SettingsSectionIcon.APPEARANCE -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.37f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(stroke)
                )
                drawArc(
                    color = tint,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.17f, h * 0.17f),
                    size = Size(w * 0.66f, h * 0.66f)
                )
            }

            SettingsSectionIcon.SYSTEM -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.07f, h * 0.15f),
                    size = Size(w * 0.86f, h * 0.70f),
                    cornerRadius = CornerRadius(w * 0.15f, w * 0.15f),
                    style = Stroke(stroke)
                )
                val chevron = Path().apply {
                    moveTo(w * 0.27f, h * 0.36f)
                    lineTo(w * 0.41f, h * 0.5f)
                    lineTo(w * 0.27f, h * 0.64f)
                }
                drawPath(
                    chevron,
                    tint,
                    style = Stroke(
                        width = stroke,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.50f, h * 0.64f),
                    end = Offset(w * 0.72f, h * 0.64f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Лёгкий сворачиваемый блок для тяжёлых наборов полей ввода: содержимое
 * (OutlinedTextField и списки) компонуется только по явному нажатию, а не
 * в момент прокрутки секций настроек.
 */
@Composable
private fun SettingsCollapsible(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = SubQSurfaceHigh.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQBorder.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
    if (expanded) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SubQBorder.copy(alpha = 0.75f))
    )
}

/** Широкая двустрочная карточка провайдера с брендовой иконкой и цветным акцентом. */
@Composable
private fun ProviderBrandCard(
    provider: ProviderProfile,
    selected: Boolean,
    terminal: Boolean,
    onClick: () -> Unit
) {
    val brand = remember(provider) { provider.brand() }
    val shape = remember(terminal, selected) {
        RoundedCornerShape(if (terminal) 10.dp else if (selected) 20.dp else 16.dp)
    }
    Surface(
        color = if (selected) brand.accent.copy(alpha = 0.10f)
        else SubQSurfaceHigh.copy(alpha = 0.55f),
        shape = shape,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) brand.accent else SubQBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.shape = shape
                clip = true
            }
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 12.dp,
                    vertical = if (selected) 13.dp else 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProviderBrandIcon(
                provider = provider,
                size = 40.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = provider.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) brand.accent else SubQText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    brand.secondaryName?.let { suffix ->
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.labelSmall,
                            color = SubQMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (selected) {
                        Spacer(Modifier.width(8.dp))
                        ActiveProviderBadge(brand.accent)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = brand.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) SubQText.copy(alpha = 0.86f) else SubQMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (selected) {
                    Spacer(Modifier.height(4.dp))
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
        color = SubQSurfaceHigh.copy(alpha = 0.7f),
        shape = RoundedCornerShape(if (terminal) 8.dp else 16.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Модель",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
                Text(
                    model.ifBlank { "Выберите модель" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = CodeFontFamily,
                    color = SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
        RoundedCornerShape(if (theme == AppTheme.PRO_TERMINAL) 8.dp else 16.dp)
    }
    Surface(
        color = if (selected) accent.copy(alpha = 0.12f)
        else SubQSurfaceHigh.copy(alpha = 0.6f),
        shape = shape,
        border = BorderStroke(1.dp, if (selected) accent else SubQBorder),
        modifier = modifier
            .graphicsLayer {
                this.shape = shape
                clip = true
            }
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            if (theme == AppTheme.LIQUID_GLASS) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    SubQAccent.copy(alpha = 0.50f),
                                    Color.White.copy(alpha = 0.14f),
                                    SubQAccent.copy(alpha = 0.30f)
                                )
                            )
                        )
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(26.dp)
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
            Spacer(Modifier.height(7.dp))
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
private fun ContextStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SubQSurfaceHigh.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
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

@Composable
private fun subqFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SubQAccent,
    unfocusedBorderColor = SubQBorder,
    focusedTextColor = SubQText,
    unfocusedTextColor = SubQText,
    cursorColor = SubQAccent,
    focusedLabelColor = SubQAccent,
    unfocusedLabelColor = SubQMuted,
    focusedContainerColor = SubQBlack,
    unfocusedContainerColor = SubQBlack,
    focusedPlaceholderColor = SubQMuted,
    unfocusedPlaceholderColor = SubQMuted
)
