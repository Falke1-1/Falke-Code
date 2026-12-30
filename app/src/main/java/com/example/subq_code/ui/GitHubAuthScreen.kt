package com.example.subq_code.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.GitHubDeviceAuthManager
import com.example.subq_code.data.GitHubRepo
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private val avatarClient = com.example.subq_code.network.HttpConnectionPool.shared

/** Ссылка на OpenRouter: там бесплатный ключ выдаётся за 15 секунд. */
const val OPENROUTER_URL = "https://openrouter.ai"

/** Аватар GitHub без сторонних библиотек: OkHttp + BitmapFactory в фоне. */
@Composable
fun rememberGitHubAvatar(url: String, size: Int = 96): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isBlank()) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).build()
                avatarClient.newCall(request).execute().use { response -> response.body?.bytes() }
            }.getOrNull()?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?.let {
                        if (it.width > size) {
                            android.graphics.Bitmap.createScaledBitmap(it, size, size, true)
                        } else {
                            it
                        }
                    }
                    ?.asImageBitmap()
            }
        }
    }
    return bitmap
}

/** Код вида ABCD-1234 и таймер 12:34: чистые функции живут рядом с менеджером. */
fun formatUserCode(raw: String): String = GitHubDeviceAuthManager.formatUserCode(raw)

fun formatCountdown(seconds: Int): String = GitHubDeviceAuthManager.formatCountdown(seconds)

fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Экран быстрого старта Falke Code: шаг 1 — вход через GitHub (Device Flow),
 * шаг 2 — подключение AI (OpenRouter / SubQ / свой ключ). После авторизации
 * здесь же карточка аккаунта и клонирование любого репозитория в один тап.
 */
@Composable
fun GitHubAuthScreen(
    state: ChatUiState,
    onLogin: () -> Unit,
    onCancelLogin: () -> Unit,
    onLogout: () -> Unit,
    onRefreshRepos: () -> Unit,
    onCloneRepo: (GitHubRepo) -> Unit,
    onSaveOpenRouterKey: (String) -> Unit,
    onUseApiKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val device = state.githubDevice
    val code = device?.let { formatUserCode(it.userCode) }.orEmpty()
    // В буфер всегда идут ровно 8 символов без дефиса: вставка в первую ячейку
    // на github.com заполняет все 8 полей одним кликом.
    val clipboardCode = device?.let { GitHubDeviceAuthManager.clipboardUserCode(it.userCode) }.orEmpty()
    var showGuide by remember { mutableStateOf(false) }

    LaunchedEffect(clipboardCode) {
        if (clipboardCode.isNotBlank()) {
            runCatching {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("GitHub device code", clipboardCode)))
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SubQBlack.copy(alpha = 0.96f))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalEdgeFade()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FalkeLogo(size = 50.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                "Falke Code",
                fontFamily = SerifFontFamily,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.headlineMedium,
                color = SubQText
            )
            Text(
                "Репозитории GitHub и автономный AI-агент в кармане",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))

            StepHeader(
                number = "1",
                title = "Подключить GitHub",
                subtitle = "вход за 10 секунд · ваши репозитории и Git"
            )
            Spacer(Modifier.height(8.dp))
            when {
                state.githubLogin.isNotBlank() -> ConnectedGitHubCard(
                    githubLogin = state.githubLogin,
                    githubAvatar = state.githubAvatar,
                    githubRepos = state.githubRepos,
                    onLogout = onLogout,
                    onRefreshRepos = onRefreshRepos,
                    onCloneRepo = onCloneRepo
                )

                device != null -> DeviceCodeCard(
                    code = code,
                    secondsLeft = state.githubSecondsLeft,
                    onOpenGitHub = {
                        // verification_uri_complete от GitHub либо ссылка с кодом:
                        // страница открывается с уже заполненным кодом.
                        openExternalUrl(context, GitHubDeviceAuthManager.verificationUrl(device))
                    },
                    onCopy = {
                        clipboardScope.launch {
                            runCatching {
                                clipboard.setClipEntry(
                                    ClipEntry(ClipData.newPlainText("GitHub device code", clipboardCode))
                                )
                            }
                        }
                    },
                    onCancel = onCancelLogin
                )

                else -> LoginCard(
                    busy = state.githubBusy,
                    error = state.githubError,
                    showGuide = showGuide,
                    onToggleGuide = { showGuide = !showGuide },
                    onLogin = onLogin
                )
            }

            Spacer(Modifier.height(18.dp))
            StepHeader(
                number = "2",
                title = "Подключить AI",
                subtitle = "OpenRouter / SubQ / Свой ключ"
            )
            Spacer(Modifier.height(8.dp))
            OpenRouterSetupCard(
                onOpenOpenRouter = { openExternalUrl(context, OPENROUTER_URL) },
                onSaveKey = onSaveOpenRouterKey,
                onOpenSettings = onUseApiKey
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Позже",
                style = MaterialTheme.typography.labelLarge,
                color = SubQMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun StepHeader(number: String, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(SubQAccent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.labelSmall, color = SubQAccent)
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                title,
                fontFamily = SerifFontFamily,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleMedium,
                color = SubQText
            )
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SubQMuted)
        }
    }
}

@Composable
private fun LoginCard(
    busy: Boolean,
    error: String?,
    showGuide: Boolean,
    onToggleGuide: () -> Unit,
    onLogin: () -> Unit
) {
    GlassCard(borderColor = SubQAccent.copy(alpha = 0.35f)) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = onLogin,
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = SubQBlack
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Войти через GitHub", fontWeight = FontWeight.SemiBold)
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = SubQError, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (showGuide) "▾ Нет аккаунта GitHub? Как создать бесплатно за 30 секунд"
                else "▸ Нет аккаунта GitHub? Как создать бесплатно за 30 секунд",
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleGuide)
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            )
            if (showGuide) {
                Spacer(Modifier.height(4.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SubQSurfaceHigh.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "1. Откройте github.com/signup в браузере.",
                        "2. Введите почту, пароль и имя пользователя.",
                        "3. Подтвердите почту кодом из письма — аккаунт готов."
                    ).forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = SubQText)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCodeCard(
    code: String,
    secondsLeft: Int,
    onOpenGitHub: () -> Unit,
    onCopy: () -> Unit,
    onCancel: () -> Unit
) {
    GlassCard(borderColor = SubQAccent.copy(alpha = 0.5f)) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Введите этот код на GitHub",
                fontFamily = SerifFontFamily,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleMedium,
                color = SubQText
            )
            Spacer(Modifier.height(8.dp))
            Text(
                code,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                color = SubQAccent,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "8 символов скопированы · действует ${formatCountdown(secondsLeft)}",
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenGitHub,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubQAccent,
                        contentColor = SubQBlack
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("Открыть github.com") }
                OutlinedButton(onClick = onCopy, shape = RoundedCornerShape(12.dp)) {
                    Text("Копировать")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = SubQAccent
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Жду подтверждения на GitHub…",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Отмена",
                style = MaterialTheme.typography.labelSmall,
                color = SubQError,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun OpenRouterSetupCard(
    onOpenOpenRouter: () -> Unit,
    onSaveKey: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var key by remember { mutableStateOf("") }
    GlassCard(borderColor = SubQAccent.copy(alpha = 0.35f)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "Бесплатные модели OpenRouter работают без банковской карты.",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenOpenRouter,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Получить бесплатный ключ OpenRouter за 15 сек", color = SubQAccent)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim() },
                label = { Text("Ключ OpenRouter (sk-or-v1-…)") },
                placeholder = { Text("Вставьте ключ из буфера") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onSaveKey(key) },
                enabled = key.startsWith("sk-or-"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Сохранить ключ и начать") }
            Spacer(Modifier.height(4.dp))
            Text(
                "У меня уже есть свой API-ключ (SubQ / OpenRouter / DeepSeek / OpenAI)",
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(vertical = 6.dp)
            )
        }
    }
}

/** Карточка вошедшего аккаунта + быстрый выбор репозитория для клонирования. */
@Composable
fun ConnectedGitHubCard(
    githubLogin: String,
    githubAvatar: String,
    githubRepos: List<GitHubRepo>,
    onLogout: () -> Unit,
    onRefreshRepos: () -> Unit,
    onCloneRepo: (GitHubRepo) -> Unit,
    /** true: лёгкая карточка без градиентов GlassCard (для LazyColumn настроек). */
    lightweight: Boolean = false
) {
    val avatar = rememberGitHubAvatar(githubAvatar)
    Column(Modifier.fillMaxWidth()) {
        val accountRow: @Composable () -> Unit = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SubQSurfaceHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatar != null) {
                        Image(
                            bitmap = avatar,
                            contentDescription = "Аватар GitHub",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("GH", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        "@$githubLogin",
                        fontFamily = SerifFontFamily,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.titleMedium,
                        color = SubQText
                    )
                    Text(
                        "GitHub подключён · Git и репозитории",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
                Surface(
                    color = SubQError.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SubQError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onLogout)
                ) {
                    Text(
                        "Выйти",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQError,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        if (lightweight) {
            // Внутри общей карточки настроек: без вложенной рамки и градиентов.
            Column(Modifier.fillMaxWidth()) {
                accountRow()
            }
        } else {
            GlassCard(borderColor = SubQAccent.copy(alpha = 0.45f)) {
                accountRow()
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Ваши репозитории",
                fontFamily = SerifFontFamily,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.titleMedium,
                color = SubQText,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = SubQAccent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRefreshRepos)
            ) {
                Text(
                    "Обновить",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (githubRepos.isEmpty()) {
            Text(
                "Список пуст · нажмите «Обновить» или создайте репозиторий на GitHub",
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalEdgeFade()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                githubRepos.forEach { repo ->
                    RepoRow(repo = repo, onClone = { onCloneRepo(repo) })
                }
            }
        }
    }
}

@Composable
private fun RepoRow(repo: GitHubRepo, onClone: () -> Unit) {
    Surface(
        color = SubQSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQBorder)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    repo.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(if (repo.private) "private" else "public")
                        if (repo.language.isNotBlank()) append(" · ${repo.language}")
                        if (repo.description.isNotBlank()) append(" · ${repo.description}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "Клонировать",
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClone)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}
