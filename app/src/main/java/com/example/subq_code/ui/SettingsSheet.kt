package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.subq_code.data.GitHubRepo
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.VoiceProfile
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQScrim
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: ChatUiState,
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
    onOpenOpenRouter: () -> Unit = {},
    onGithubLogin: () -> Unit = {},
    onGithubLogout: () -> Unit = {},
    onRefreshGithubRepos: () -> Unit = {},
    onCloneGithubRepo: (GitHubRepo) -> Unit = {}
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    var apiKey by remember { mutableStateOf("") }
    var elevenKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(state.modelId) }
    var baseUrl by remember { mutableStateOf(state.baseUrl) }
    var gitRemote by remember { mutableStateOf(state.gitRemoteUrl) }
    var gitToken by remember { mutableStateOf("") }
    var gitAuthor by remember { mutableStateOf(state.gitAuthorName) }
    var gitEmail by remember { mutableStateOf(state.gitAuthorEmail) }
    var mcpName by remember { mutableStateOf("") }
    var mcpUrl by remember { mutableStateOf("") }
    var mcpToken by remember { mutableStateOf("") }
    var mcpAuthHeader by remember { mutableStateOf("Authorization") }
    var mcpTransport by remember { mutableStateOf("http") }

    LaunchedEffect(state.provider.id) {
        apiKey = ""
        model = state.modelId
        baseUrl = state.baseUrl
    }
    LaunchedEffect(state.modelId) {
        model = state.modelId
    }
    LaunchedEffect(state.gitRemoteUrl, state.gitAuthorName, state.gitAuthorEmail) {
        gitRemote = state.gitRemoteUrl
        gitAuthor = state.gitAuthorName
        gitEmail = state.gitAuthorEmail
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SubQGlassDense,
        contentColor = SubQText,
        scrimColor = SubQScrim,
        dragHandle = { BottomSheetDefaults.DragHandle(color = SubQBorder) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(scrollState)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FalkeLogo(size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Провайдер и модель", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "API-ключи хранятся в EncryptedSharedPreferences",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQMuted
                    )
                }
                VersionBadge(compact = true)
            }
            Spacer(Modifier.height(12.dp))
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
            Spacer(Modifier.height(18.dp))
            Text(
                s.t("Язык / Language", "Language / Язык"),
                style = MaterialTheme.typography.titleMedium,
                color = SubQText
            )
            Spacer(Modifier.height(6.dp))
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
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProviderProfile.entries.forEach { provider ->
                    val selected = state.provider == provider
                    Surface(
                        color = if (selected) SubQAccentSoft else SubQSurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) SubQAccent else SubQBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectProvider(provider) }
                    ) {
                        Column(
                            Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                provider.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SubQAccent else SubQText
                            )
                            Text(
                                if (provider == ProviderProfile.CUSTOM) "любой URL"
                                else provider.defaultBaseUrl.substringAfter("//").substringBefore("/"),
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API-ключ ${state.provider.label}") },
                placeholder = {
                    Text(if (state.hasApiKey) "Ключ сохранён. Введите новый, чтобы заменить" else "sk-…")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                color = SubQSurfaceHigh.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SubQBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenModelPicker)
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
                            color = SubQText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Выбрать",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQAccent
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL") },
                placeholder = {
                    Text(state.provider.defaultBaseUrl.ifBlank { "https://api.example.com/v1" })
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Для SubQ, OpenRouter и Custom адрес можно изменить. Polza.ai использует https://api.polza.ai/api/v1.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            if (state.provider == ProviderProfile.OPENROUTER) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onOpenOpenRouter,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Получить бесплатный ключ OpenRouter за 15 сек", color = SubQAccent)
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onSave(state.provider, apiKey, model, baseUrl) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Сохранить")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Быстрое переключение: выберите профиль и нажмите «Сохранить». Ключи разных провайдеров хранятся отдельно.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(22.dp))
            Text("Доступ агента", style = MaterialTheme.typography.titleMedium, color = SubQText)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.permissionMode == "ask",
                    onClick = { onSetPermissionMode("ask") },
                    label = { Text("Спрашивать") }
                )
                FilterChip(
                    selected = state.permissionMode == "full",
                    onClick = { onSetPermissionMode("full") },
                    label = { Text("Полный доступ") }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Чтение и поиск выполняются сразу. В режиме «Спрашивать» shell, удаление файлов, запись вне " +
                    "песочницы и откат Git подтверждаются карточкой: «Разрешить один раз / в этом чате / Отклонить».",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenStorageSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (state.externalAccess) "Доступ ко всем файлам выдан ✓"
                    else "Выдать доступ ко всем файлам",
                    color = if (state.externalAccess) SubQAccent else SubQText
                )
            }
            Text(
                "Внешние папки: Documents, Download, Projects и другие. Системные разделы Android остаются закрытыми.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(22.dp))
            Text("Голосовой чат / ElevenLabs", style = MaterialTheme.typography.titleMedium, color = SubQText)
            Spacer(Modifier.height(4.dp))
            Text(
                "Живые русские голоса ElevenLabs (eleven_flash_v2_5) с MP3-кэшем: повторные фразы " +
                    "звучат мгновенно и бесплатно. Без ключа или сети жучок говорит системным TTS.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = elevenKey,
                onValueChange = { elevenKey = it },
                label = { Text("ElevenLabs API Key") },
                placeholder = {
                    Text(if (state.hasElevenKey) "Ключ сохранён. Введите новый, чтобы заменить" else "xi-…")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onSaveElevenKey(elevenKey)
                    elevenKey = ""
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
            state.elevenError?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQError
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Встроенные (Free API)", style = MaterialTheme.typography.titleSmall, color = SubQText)
                Spacer(Modifier.width(6.dp))
                FreeApiBadge()
            }
            Spacer(Modifier.height(6.dp))
            VoiceChipStrip(
                selectedId = state.voiceId,
                onSelect = { voice ->
                    onSelectVoice(voice)
                    onPreviewVoice(voice)
                }
            )
            Spacer(Modifier.height(22.dp))
            Text("Git проекта", style = MaterialTheme.typography.titleMedium, color = SubQText)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = gitRemote,
                onValueChange = { gitRemote = it },
                label = { Text("Git Remote URL (HTTPS)") },
                placeholder = { Text("https://github.com/user/repo.git") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = gitToken,
                onValueChange = { gitToken = it },
                label = { Text("Git Token (PAT)") },
                placeholder = {
                    Text(if (state.hasGitToken) "Токен сохранён. Введите новый, чтобы заменить" else "ghp_…")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = gitAuthor,
                onValueChange = { gitAuthor = it },
                label = { Text("Автор коммитов") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = gitEmail,
                onValueChange = { gitEmail = it },
                label = { Text("Email автора") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSaveGit(gitRemote, gitToken, gitAuthor, gitEmail) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Сохранить Git")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "JGit работает полностью на телефоне: коммиты локально, push/pull в облако. Токен хранится в EncryptedSharedPreferences.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(22.dp))
            Text("GitHub-аккаунт", style = MaterialTheme.typography.titleMedium, color = SubQText)
            Spacer(Modifier.height(6.dp))
            if (state.githubLogin.isNotBlank()) {
                ConnectedGitHubCard(
                    state = state,
                    onLogout = onGithubLogout,
                    onRefreshRepos = onRefreshGithubRepos,
                    onCloneRepo = onCloneGithubRepo
                )
            } else {
                Text(
                    "Войдите через свой GitHub: токен сам подставится в Git и в бесплатные GitHub Models.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onGithubLogin,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Войти через GitHub", color = SubQAccent)
                }
            }
            Spacer(Modifier.height(22.dp))
            Text("MCP-серверы", style = MaterialTheme.typography.titleMedium, color = SubQText)
            Spacer(Modifier.height(4.dp))
            Text(
                "Удалённые MCP-серверы (Streamable HTTP / SSE). Инструменты подключаются на старт " +
                    "хода и передаются модели только в режиме «Глубокое», чтобы не ломать Prefix Cache " +
                    "в быстром ответе. Жёсткий таймаут: 30 с.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(8.dp))
            if (state.mcpServers.isEmpty()) {
                Text(
                    "Пока нет серверов. Добавьте URL и токен ниже.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
            } else {
                state.mcpServers.forEach { server ->
                    Surface(
                        color = SubQSurfaceHigh.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SubQBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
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
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mcpName,
                onValueChange = { mcpName = it },
                label = { Text("Имя сервера (namespace mcp__<имя>__)") },
                placeholder = { Text("github") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = mcpUrl,
                onValueChange = { mcpUrl = it },
                label = { Text("URL MCP-сервера") },
                placeholder = { Text("https://mcp.example.com/mcp") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = mcpToken,
                onValueChange = { mcpToken = it },
                label = { Text("Токен / значение заголовка") },
                placeholder = { Text("Bearer … или ghp_…") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = mcpAuthHeader,
                onValueChange = { mcpAuthHeader = it },
                label = { Text("Заголовок авторизации") },
                placeholder = { Text("Authorization") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = subqFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mcpTransport == "http",
                    onClick = { mcpTransport = "http" },
                    label = { Text("HTTP") }
                )
                FilterChip(
                    selected = mcpTransport == "sse",
                    onClick = { mcpTransport = "sse" },
                    label = { Text("SSE") }
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onSaveMcp(null, mcpName, mcpUrl, mcpTransport, mcpAuthHeader, mcpToken)
                    mcpName = ""
                    mcpUrl = ""
                    mcpToken = ""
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
            Spacer(Modifier.height(6.dp))
            Text(
                "Токен шифруется Android Keystore (AES256-GCM) и никогда не пишется в логи или промпт. " +
                    "Изменяющие MCP-инструменты подтверждаются карточкой.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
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
