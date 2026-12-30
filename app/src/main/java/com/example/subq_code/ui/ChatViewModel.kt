package com.example.subq_code.ui

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.subq_code.data.AppDatabase
import com.example.subq_code.data.AppTheme
import com.example.subq_code.data.BatteryGuard
import com.example.subq_code.data.BatteryPolicy
import com.example.subq_code.data.BatterySnapshot
import com.example.subq_code.data.CachedModelEntity
import com.example.subq_code.data.ChatEntity
import com.example.subq_code.data.CurrentDateContext
import com.example.subq_code.data.QueryComplexity
import com.example.subq_code.data.SubagentCallResult
import com.example.subq_code.data.SubagentPanelState
import com.example.subq_code.data.SubagentPrompts
import com.example.subq_code.data.SubagentRole
import com.example.subq_code.data.SubagentRuntime
import com.example.subq_code.data.SubagentTool
import com.example.subq_code.data.russianLinesWord
import com.example.subq_code.data.DirectImagePayloadBuilder
import com.example.subq_code.data.ExternalStorage
import com.example.subq_code.data.FileNode
import com.example.subq_code.data.GitHubDeviceAuthManager
import com.example.subq_code.data.GitHubDeviceCode
import com.example.subq_code.data.GitHubIssue
import com.example.subq_code.data.GitHubPollResult
import com.example.subq_code.data.GitHubPullRequest
import com.example.subq_code.data.GitHubRepo
import com.example.subq_code.data.GitManager
import com.example.subq_code.data.GitState
import com.example.subq_code.data.ImageFallbackPolicy
import com.example.subq_code.data.ImagePayloadCache
import com.example.subq_code.data.ImagePreparer
import com.example.subq_code.data.LocalSyntaxValidator
import com.example.subq_code.data.SyntaxCheckResult
import com.example.subq_code.data.MessageEntity
import com.example.subq_code.data.McpServerEntity
import com.example.subq_code.data.OcrReader
import com.example.subq_code.data.ElevenLabsClient
import com.example.subq_code.data.KosarevaCloud
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ModelPricing
import com.example.subq_code.data.ProjectRepository
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.planUserMessageEdit
import com.example.subq_code.data.ReasoningEffortPolicy
import com.example.subq_code.data.PricingSettings
import com.example.subq_code.data.RequestTelemetryCollector
import com.example.subq_code.data.RequestTelemetryEntity
import com.example.subq_code.data.UsageTelemetry
import com.example.subq_code.data.SettingsStore
import com.example.subq_code.data.TelemetrySample
import com.example.subq_code.data.encodeContextLayers
import com.example.subq_code.data.isChatCapableModel
import com.example.subq_code.data.toSample
import com.example.subq_code.data.LIGHT_TOOL_NAMES
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.ThinkingModePrompt
import com.example.subq_code.data.ToolScope
import com.example.subq_code.data.TurnPlanner
import com.example.subq_code.data.WebSearchTagParser
import com.example.subq_code.data.StorageMount
import com.example.subq_code.data.TesseractOcr
import com.example.subq_code.data.VoiceCatalog
import com.example.subq_code.data.VoiceEngineKind
import com.example.subq_code.data.VoiceProfile
import com.example.subq_code.data.VoiceReplyEvent
import com.example.subq_code.data.VoiceSpeechStreamer
import com.example.subq_code.mcp.McpClient
import com.example.subq_code.mcp.McpNaming
import com.example.subq_code.tools.TermuxRunner
import com.example.subq_code.mcp.McpRemoteTool
import com.example.subq_code.mcp.McpSession
import com.example.subq_code.network.CircuitOpenException
import com.example.subq_code.network.LlmClient
import com.example.subq_code.network.LlmHttpException
import com.example.subq_code.network.RequestGate
import com.example.subq_code.network.SubagentLlmGateway
import com.example.subq_code.network.StreamChunk
import com.example.subq_code.tools.DEFENSE_SHEET_RULE
import com.example.subq_code.tools.LegacyOfficeReader
import com.example.subq_code.tools.STUDENT_JAVA8_RULE
import com.example.subq_code.tools.STUDENT_JAVA_STYLE
import com.example.subq_code.tools.TEACHER_TASK_PATTERN
import com.example.subq_code.tools.ToolExecutor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.util.Locale

enum class MessageRole { USER, ASSISTANT, TOOL, SUMMARY }

data class UiMessage(
    val id: Long,
    val role: MessageRole,
    val content: String,
    val reasoning: String = "",
    val toolName: String? = null,
    val toolArgs: String? = null,
    val toolResult: String? = null
)

data class Attachment(
    val name: String,
    val mimeType: String,
    /** Ключ в ImagePayloadCache: сам base64 живёт вне UI-состояния и очищается после отправки. */
    val cacheKey: String? = null,
    val textContent: String? = null
) {
    val isImage: Boolean get() = !cacheKey.isNullOrBlank()
    val isText: Boolean get() = textContent != null
    val kindLabel: String get() = when {
        isImage -> "IMG"
        isText -> "TXT"
        else -> "FILE"
    }
}

data class ToolCard(
    val index: Int,
    val name: String,
    val arguments: String,
    val result: String? = null
)

/** Один выполненный инструмент агента для живой карточки телеметрии. */
data class AgentAction(
    val name: String,
    val arguments: String,
    val result: String,
    val ok: Boolean = true
)

/** Запрос подтверждения действия повышенного доступа. */
data class ApprovalRequest(
    val id: Long,
    val toolName: String,
    val arguments: String,
    val reason: String
)

enum class ApprovalDecision { ONCE, CHAT, DENY }

/** Решение пользователя по карточке Loop Guard. */
enum class LoopGuardAction { CONTINUE, STOP, HINT }

data class LoopGuardPause(
    val id: Long,
    val toolName: String,
    val errorText: String,
    val reason: LoopGuardReason
)

/** Разрешённая конфигурация модели субагентов: провайдер, модель и доступ к API. */
data class SubagentModelConfig(
    val provider: ProviderProfile,
    val model: String,
    val baseUrl: String,
    val apiKey: String
)

data class ChatUiState(
    val chats: List<ChatEntity> = emptyList(),
    val activeChatId: Long? = null,
    /** ID чата, к которому относится текущий список [messages] (нуль при загрузке). */
    val messagesChatId: Long? = null,
    val activeChatTitle: String = "",
    val messages: List<UiMessage> = emptyList(),
    val streamingText: String = "",
    val streamingReasoning: String = "",
    val streamingTools: List<ToolCard> = emptyList(),
    val isStreaming: Boolean = false,
    val status: String? = null,
    val error: String? = null,
    val notice: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val contextTokens: Int = 0,
    val contextPercent: Float = 0f,
    val contextLimit: Int = 0,
    /** Разбивка контекста по слоям для расширенного попапа. */
    val contextLayers: List<ContextLayer> = emptyList(),
    /** Карточка ask_user ждёт ответа пользователя. */
    val askUser: AskUserRequest? = null,
    /** Loop Guard приостановил агента и ждёт решения. */
    val loopGuardPause: LoopGuardPause? = null,
    /** Живая панель субагентов (инструмент spawn_subagent). */
    val subagents: SubagentPanelState? = null,
    /** Субагенты включены: главный агент получает инструмент spawn_subagent. */
    val subagentsEnabled: Boolean = true,
    /** Подпись выбранной модели субагентов ("" — модель главного агента). */
    val subagentModelLabel: String = "",
    /** Метка запроса фокуса в поле ввода (кнопка «Дать подсказку»). */
    val focusInputAt: Long = 0L,
    val isCompressing: Boolean = false,
    val provider: ProviderProfile = ProviderProfile.SUBQ,
    val modelId: String = "",
    val thinkingMode: ThinkingMode = ThinkingMode.AUTO,
    val projectName: String = "",
    val projects: List<String> = emptyList(),
    val projectFiles: List<FileNode> = emptyList(),
    val previewPath: String? = null,
    val previewContent: String = "",
    val baseUrl: String = "",
    val hasApiKey: Boolean = false,
    val cachedModels: List<String> = emptyList(),
    /** Удалённые MCP-серверы из таблицы настроек. */
    val mcpServers: List<McpServerEntity> = emptyList(),
    /** Телеметрия запросов для панели «Расход и время». */
    val telemetrySamples: List<TelemetrySample> = emptyList(),
    /** Тариф и курс валюты для счётчика денег. */
    val pricing: PricingSettings = PricingSettings(),
    /** Потрачено на активный чат по завершённым запросам, USD. */
    val chatCostUsd: Double = 0.0,
    /** Сэкономлено Prefix Cache в этом чате, USD. */
    val chatSavedUsd: Double = 0.0,
    /** Живая оценка текущего незавершённого запроса, USD. */
    val liveCostUsd: Double = 0.0,
    /** Последний запрос: prompt-токены и попадания в кэш для индикатора Cache N% · Saved $X. */
    val lastPromptTokens: Int = 0,
    val lastCachedTokens: Int = 0,
    val lastCacheHitPercent: Float = 0f,
    /** Реальные лимиты контекста, полученные от API для кэшированных моделей. */
    val cachedModelContexts: Map<String, Int> = emptyMap(),
    /**
     * Модели из /models по всем провайдерам (providerId → список id):
     * позволяет переключать вкладку провайдера в «Выборе модели» без потери списка.
     */
    val remoteModelsByProvider: Map<String, List<String>> = emptyMap(),
    /** Реальные лимиты контекста из /models по ключу "providerId|modelId". */
    val modelContextsByKey: Map<String, Int> = emptyMap(),
    /** Цены из /v1/models по ключу "providerId|modelId": приоритет 2 для биллинга. */
    val apiPricing: Map<String, ModelPricing> = emptyMap(),
    /** Актуальные бесплатные модели OpenRouter из живого /v1/models (без мёртвых слотов). */
    val openRouterFreeModels: List<String> = emptyList(),
    /** ID провайдеров, у которых прямо сейчас запрашивается живой /models. */
    val refreshingProviderIds: Set<String> = emptySet(),
    val permissionMode: String = "ask",
    val externalAccess: Boolean = false,
    val approval: ApprovalRequest? = null,
    val agentStage: String = "",
    val agentStartedAt: Long = 0L,
    val agentElapsedMs: Long = 0L,
    val agentActions: List<AgentAction> = emptyList(),
    val gitBranch: String = "",
    val gitChanges: List<String> = emptyList(),
    val gitBusy: Boolean = false,
    val gitRemoteUrl: String = "",
    val gitAuthorName: String = "",
    val gitAuthorEmail: String = "",
    val hasGitToken: Boolean = false,
    val externalFolder: String = "",
    val storageMounts: List<StorageMount> = emptyList(),
    /** Голосовой чат открыт: ответы кратко и разговорно, финальный текст уходит в озвучку. */
    val voiceMode: Boolean = false,
    val voiceId: String = "sol",
    val hasElevenKey: Boolean = false,
    /** Точная ошибка ElevenLabs (HTTP-код и причина), чтобы не падать молча в системный TTS. */
    val elevenError: String? = null,
    /** Язык интерфейса: автоопределённый при первом запуске или выбранный в настройках. */
    val language: AppLanguage = AppLanguage.RU,
    /** Тема интерфейса: Liquid Glass или Pro Terminal. */
    val appTheme: AppTheme = AppTheme.LIQUID_GLASS,
    /** У активного провайдера есть ключ и Base URL: доступен резервный Whisper-STT. */
    val voiceSttAvailable: Boolean = false,
    /** Номер голосового раунда: старые субтитры и токены после сброса отбрасываются. */
    val voiceRoundId: Long = 0,
    // ---------------- GitHub Device Flow ----------------
    /** Логин подключённого GitHub-аккаунта ("" — не вошли). */
    val githubLogin: String = "",
    val githubAvatar: String = "",
    /** Репозитории пользователя для клонирования в один тап. */
    val githubRepos: List<GitHubRepo> = emptyList(),
    /** Активный код входа: показывается крупным 8-значным кодом. */
    val githubDevice: GitHubDeviceCode? = null,
    /** Идёт запрос кода/поллинг токена/загрузка профиля. */
    val githubBusy: Boolean = false,
    /** Сколько секунд ещё действует код. */
    val githubSecondsLeft: Int = 0,
    val githubError: String? = null,
    // ---------------- GitHub Issues → Fix → PR ----------------
    /** Открытые Issues подключённого репозитория (PR отфильтрованы). */
    val githubIssues: List<GitHubIssue> = emptyList(),
    /** "owner/repo", для которого загружены Issues. */
    val githubIssuesRepo: String = "",
    val githubIssuesBusy: Boolean = false,
    val githubIssuesError: String? = null,
    /** Issue, который сейчас исправляет агент. */
    val issueFixIssue: GitHubIssue? = null,
    val issueFixStatus: String = "",
    /** Созданный Pull Request для карточки со ссылкой. */
    val issuePullRequest: GitHubPullRequest? = null,
    // ---------------- Termux ----------------
    /** Последний ответ Termux для кнопки «Запустить в Termux». */
    val termuxStatus: String? = null,
    /** Первый запуск без единого ключа: экран входа. */
    val showOnboarding: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val settings = SettingsStore(app)
    private val projects = ProjectRepository(app)
    private val llm = LlmClient()
    private val mcp = McpClient(settings)
    private val githubAuth = GitHubDeviceAuthManager()
    private var githubPollJob: Job? = null
    private val gate = RequestGate()
    private val imageCache = ImagePayloadCache()
    private val warmedHosts = mutableSetOf<String>()
    private val reasoningUnsupportedModels = mutableSetOf<String>()

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    /** Поток фраз ассистента для озвучки: говорим по предложениям, не ждём весь ответ. */
    private val _voiceReplies = MutableSharedFlow<VoiceReplyEvent>(extraBufferCapacity = 64)
    val voiceReplies: SharedFlow<VoiceReplyEvent> = _voiceReplies.asSharedFlow()

    /** Инкрементальный резак потока на фразы для TTS. */
    private val voiceStreamer = VoiceSpeechStreamer()

    /** Текущая озвучка голосового чата: переживает поворот экрана вместе с ViewModel. */
    val voicePlayback = VoicePlaybackState()

    private val activeChatId = MutableStateFlow<Long?>(null)
    private var streamJob: Job? = null
    private var lastSentText = ""
    private var lastSentAt = 0L
    /** Точное число prompt-токенов из usage последнего ответа API (приоритетнее локальной оценки). */
    private var lastApiUsageTokens: Int? = null
    /** Текст текущего раунда до сохранения в чат: при перебивании дописывается в Room. */
    private val partialAnswer = StringBuilder()
    /** Текущий голосовой раунд: каждое событие несёт его номер. */
    private var voiceRound = 0L
    private var approvalDeferred: CompletableDeferred<ApprovalDecision>? = null
    private var askUserDeferred: CompletableDeferred<AskUserResponse>? = null
    private var loopGuardDeferred: CompletableDeferred<LoopGuardAction>? = null
    private val chatApprovals = mutableSetOf<String>()

    init {
        launchSafe {
            db.chatDao().observeChats().collect { chats ->
                _state.update { it.copy(chats = sortChatsForDisplay(chats)) }
            }
        }
        launchSafe {
            db.mcpServerDao().observeAll().collect { servers ->
                _state.update { it.copy(mcpServers = servers) }
            }
        }
        launchSafe {
            db.telemetryDao().observeAll().collect { rows ->
                _state.update { it.copy(telemetrySamples = rows.map { row -> row.toSample() }) }
                recomputeChatCost()
            }
        }
        launchSafe {
            activeChatId.flatMapLatest { id ->
                if (id == null) flowOf(emptyList()) else db.messageDao().observeMessages(id)
            }.collect { messages ->
                val tokens = lastApiUsageTokens ?: estimateTokens(messages)
                val loadedChatId = activeChatId.value
                _state.update {
                    it.copy(
                        messages = messages.map { message -> message.toUi() },
                        messagesChatId = loadedChatId,
                        contextTokens = tokens,
                        contextPercent = contextPercentFor(tokens, it.contextLimit)
                    )
                }
                val scope = if (_state.value.thinkingMode == ThinkingMode.FAST) ToolScope.LIGHT else ToolScope.FULL
                updateContextLayers(messages, scope, toolsJson = null)
            }
        }
        launchSafe {
            // v4.0: единый дефолтный проект Falke Code. Старые дефолтные папки
            // вливаются в него, чаты перепривязываются, ключи и настройки не трогаются.
            val legacy = LEGACY_DEFAULT_PROJECTS
            projects.migrateDefaultProjects(DEFAULT_PROJECT_NAME, legacy)
            db.chatDao().renameProjects(legacy, DEFAULT_PROJECT_NAME)
            if (settings.activeProject.isBlank() || settings.activeProject in legacy) {
                settings.activeProject = DEFAULT_PROJECT_NAME
            }
            val existing = projects.listProjects()
            val saved = settings.activeProject
            val projectName = existing.firstOrNull { it == saved }
                ?: existing.firstOrNull { it == DEFAULT_PROJECT_NAME }
                ?: projects.createProject(saved)
            settings.activeProject = projectName
            _state.update {
                it.copy(
                    projectName = projectName,
                    projects = projects.listProjects(),
                    projectFiles = projects.listTree(projectName)
                )
            }
        }
        runCatching { loadSettings() }
            .onFailure { Log.e("FalkeChat", "Не удалось загрузить настройки", it) }
        launchSafe {
            val existing = db.chatDao().observeChats().first()
            if (existing.isEmpty()) createChat() else selectChat(existing.first().id)
        }
    }

    /** Стартовая инициализация не должна ронять приложение: ошибку логируем, отмену пробрасываем. */
    private fun launchSafe(block: suspend () -> Unit) {
        // Как в v4.1: Main.immediate отдаёт первый кадр с готовым состоянием
        // (Room/файловые вызовы внутри и так suspend и уходят с UI-потока).
        viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("FalkeChat", "Ошибка инициализации", t)
            }
        }
    }

    private fun loadSettings() {
        // Старые дефолтные подписи Git → Falke Code (ручные значения сохраняются).
        settings.migrateBrandDefaults()
        val provider = settings.provider
        // Мёртвые :free слоты прошлых версий больше не существуют:
        // мягко переводим сохранённый выбор на вечный openrouter/free.
        var modelId = settings.selectedModel(provider)
        if (provider == ProviderProfile.OPENROUTER &&
            modelId in ModelCatalog.LEGACY_OPENROUTER_FREE_IDS
        ) {
            modelId = ProviderProfile.OPENROUTER.defaultModel
            settings.setModelId(provider, modelId)
        }
        val limit = resolveContextLimit(provider, modelId)
        _state.update {
            it.copy(
                provider = provider,
                modelId = modelId,
                contextLimit = limit,
                contextPercent = contextPercentFor(it.contextTokens, limit),
                thinkingMode = ThinkingMode.fromId(settings.thinkingMode),
                baseUrl = settings.baseUrl(provider),
                hasApiKey = settings.hasApiKey(provider),
                permissionMode = settings.permissionMode,
                subagentsEnabled = settings.subagentsEnabled,
                subagentModelLabel = describeSubagentModel(
                    settings.subagentProviderId,
                    settings.subagentModelId
                ),
                externalAccess = hasAllFilesAccess(),
                gitRemoteUrl = settings.gitRemoteUrl,
                gitAuthorName = settings.gitAuthorName,
                gitAuthorEmail = settings.gitAuthorEmail,
                hasGitToken = settings.hasGitToken(),
                externalFolder = settings.externalFolder,
                voiceId = settings.voiceId,
                hasElevenKey = settings.hasElevenLabsApiKey(),
                language = resolveAppLanguage(),
                appTheme = AppTheme.fromId(settings.appTheme),
                pricing = settings.pricingSettings(),
                voiceSttAvailable = settings.apiKey(provider).isNotBlank() &&
                    settings.baseUrl(provider).isNotBlank(),
                githubLogin = settings.githubLogin,
                githubAvatar = settings.githubAvatar,
                // Первый запуск без единого ключа и без GitHub: показываем вход.
                showOnboarding = !settings.hasGithubToken() &&
                    ProviderProfile.entries.none { settings.hasApiKey(it) }
            )
        }
        recomputeChatCost()
        loadCachedModels(provider)
        warmUpConnection(settings.baseUrl(provider))
    }

    /**
     * Язык интерфейса: ручной выбор пользователя важнее всего; иначе один раз
     * определяется по системе (русский хотя бы в ресурсах или Locale) и
     * сохраняется, чтобы не меняться при смене системного языка.
     */
    private fun resolveAppLanguage(): AppLanguage {
        val saved = AppLanguage.fromCode(settings.appLanguage)
        if (saved != null) return saved
        val resourcesLanguage = ConfigurationCompat
            .getLocales(android.content.res.Resources.getSystem().configuration)[0]
            ?.language
        val detected = detectAppLanguage(resourcesLanguage, Locale.getDefault().language)
        settings.appLanguage = detected.code
        return detected
    }

    /** Переключатель «Язык / Language» в настройках: UI сразу, запись prefs на IO. */
    fun setAppLanguage(language: AppLanguage) {
        _state.update { it.copy(language = language) }
        viewModelScope.launch(Dispatchers.IO) {
            settings.appLanguage = language.code
            settings.languageChosen = true
        }
    }

    /** Переключатель темы «Режим и внешний вид»: UI сразу, запись prefs на IO. */
    fun setAppTheme(theme: AppTheme) {
        _state.update { it.copy(appTheme = theme) }
        viewModelScope.launch(Dispatchers.IO) {
            settings.appTheme = theme.id
        }
    }

    // ---------------- Субагенты ----------------

    /** Переключатель субагентов в настройках и чипе ввода. */
    fun setSubagentsEnabled(enabled: Boolean) {
        settings.subagentsEnabled = enabled
        _state.update {
            it.copy(
                subagentsEnabled = enabled,
                notice = if (enabled) "Субагенты включены" else "Субагенты отключены"
            )
        }
    }

    fun toggleSubagents() {
        setSubagentsEnabled(!_state.value.subagentsEnabled)
    }

    /** Отдельная модель субагентов: провайдер и id модели (сохраняются в prefs). */
    fun selectSubagentModel(provider: ProviderProfile, modelId: String) {
        val id = modelId.trim()
        if (id.isEmpty()) return
        settings.subagentProviderId = provider.id
        settings.subagentModelId = id
        _state.update {
            it.copy(
                subagentModelLabel = describeSubagentModel(provider.id, id),
                notice = "Модель субагентов: $id · ${provider.label}"
            )
        }
    }

    /** Сброс отдельной модели субагентов: снова используется модель главного агента. */
    fun resetSubagentModel() {
        settings.clearSubagentModel()
        _state.update {
            it.copy(
                subagentModelLabel = "",
                notice = "Субагенты используют модель главного агента"
            )
        }
    }

    /** Подпись модели субагентов для настроек и чипа; пусто — модель главного агента. */
    fun describeSubagentModel(
        providerId: String = settings.subagentProviderId,
        modelId: String = settings.subagentModelId
    ): String {
        val id = modelId.trim()
        if (id.isEmpty()) return ""
        val ownerId = providerId.trim()
        if (ownerId.isEmpty()) return id
        return "${ProviderProfile.fromId(ownerId).label} · $id"
    }

    /** Итоговая конфигурация модели субагентов на текущий момент. */
    fun resolveSubagentModelConfig(): SubagentModelConfig {
        val snapshot = _state.value
        val customProviderId = settings.subagentProviderId
        val customModel = settings.subagentModelId
        val provider = if (customProviderId.isNotBlank()) {
            ProviderProfile.fromId(customProviderId)
        } else {
            snapshot.provider
        }
        val model = when {
            customModel.isNotBlank() -> customModel
            provider == snapshot.provider ->
                snapshot.modelId.ifBlank { settings.selectedModel(provider) }.trim()
            else -> settings.selectedModel(provider).trim()
        }
        return SubagentModelConfig(
            provider = provider,
            model = model,
            baseUrl = settings.baseUrl(provider).trim(),
            apiKey = settings.apiKey(provider).trim()
        )
    }

    /** Однократный прогрев TLS для активного хоста: вход в чат или смена провайдера. */
    private fun warmUpConnection(baseUrl: String) {
        val host = runCatching { URI(baseUrl).host }.getOrNull().orEmpty()
        if (host.isBlank() || !warmedHosts.add(host)) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { llm.warmUp(baseUrl) }
        }
    }

    // ---------------- Чаты ----------------

    fun newChat() {
        viewModelScope.launch { createChat() }
    }

    private suspend fun createChat() {
        stop()
        lastApiUsageTokens = null
        val project = _state.value.projectName.ifBlank { settings.activeProject }
        val now = System.currentTimeMillis()
        val id = db.chatDao().insertChat(
            ChatEntity(title = "Новый чат", projectName = project, createdAt = now, updatedAt = now)
        )
        activeChatId.value = id
        _state.update {
            it.copy(
                activeChatId = id,
                activeChatTitle = "Новый чат",
                messagesChatId = null,
                streamingText = "",
                streamingReasoning = "",
                streamingTools = emptyList(),
                agentStage = "",
                agentStartedAt = 0L,
                agentElapsedMs = 0L,
                agentActions = emptyList(),
                approval = null,
                subagents = null,
                error = null,
                lastPromptTokens = 0,
                lastCachedTokens = 0,
                lastCacheHitPercent = 0f
            )
        }
        chatApprovals.clear()
        recomputeChatCost()
    }

    fun selectChat(id: Long) {
        activeChatId.value = id
        lastApiUsageTokens = null
        chatApprovals.clear()
        warmUpConnection(settings.baseUrl(settings.provider))
        viewModelScope.launch {
            val chat = db.chatDao().getChat(id)
            _state.update {
                it.copy(
                    activeChatId = id,
                    activeChatTitle = chat?.title.orEmpty(),
                    messagesChatId = null,
                    agentStage = "",
                    agentStartedAt = 0L,
                    agentElapsedMs = 0L,
                    agentActions = emptyList(),
                    approval = null,
                    subagents = null,
                    error = null,
                    lastPromptTokens = 0,
                    lastCachedTokens = 0,
                    lastCacheHitPercent = 0f
                )
            }
            chat?.projectName?.takeIf { it.isNotBlank() }?.let { selectProject(it) }
        }
        recomputeChatCost()
    }

    fun deleteChat(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_state.value.activeChatId == id) stop()
            db.chatDao().deleteChat(id)
            if (_state.value.activeChatId == id) createChat()
        }
    }

    /** Закрепляет/открепляет чат: Room-flow сразу пересортирует список (pinned сверху). */
    fun toggleChatPinned(chatId: Long) {
        val current = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            db.chatDao().setPinned(chatId, !current.pinned)
        }
    }

    /**
     * Редактирование своего сообщения: текст заменяется (фото сохраняются),
     * все сообщения ниже удаляются, затем сразу запускается новый ответ ИИ.
     */
    fun editUserMessage(messageId: Long, newText: String) {
        val text = newText.trim()
        if (text.isEmpty()) return
        val chatId = activeChatId.value ?: _state.value.activeChatId ?: return
        if (_state.value.isStreaming) stop()
        viewModelScope.launch(Dispatchers.IO) {
            val history = db.messageDao().getMessages(chatId)
            val plan = planUserMessageEdit(history, messageId, text) ?: return@launch
            db.messageDao().updateMessageContent(plan.messageId, plan.updatedContent)
            if (plan.deleteIdsAfter.isNotEmpty()) {
                db.messageDao().deleteMessagesByIds(plan.deleteIdsAfter)
            }
            lastApiUsageTokens = null
            _state.update {
                it.copy(lastPromptTokens = 0, lastCachedTokens = 0, lastCacheHitPercent = 0f)
            }
            regenerate()
        }
    }

    // ---------------- Проекты ----------------

    fun selectProject(name: String) {
        if (name.isBlank()) return
        // Старое имя дефолтного проекта всегда ведёт в единый Falke Code.
        val normalized = if (name in LEGACY_DEFAULT_PROJECTS) DEFAULT_PROJECT_NAME else name
        val sanitized = projects.createProject(normalized)
        settings.activeProject = sanitized
        _state.update {
            it.copy(
                projectName = sanitized,
                projects = projects.listProjects(),
                projectFiles = projects.listTree(sanitized),
                previewPath = null,
                previewContent = ""
            )
        }
        gitRefresh()
    }

    fun createProject(name: String) {
        if (name.isBlank()) return
        selectProject(projects.createProject(name))
    }

    fun importProject(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val imported = projects.importTree(uri)
            withContext(Dispatchers.Main) {
                if (imported != null) {
                    selectProject(imported)
                    _state.update { it.copy(notice = "Папка импортирована: $imported") }
                } else {
                    _state.update { it.copy(error = "Не удалось импортировать папку") }
                }
            }
        }
    }

    fun refreshProjectFiles() {
        val name = _state.value.projectName
        viewModelScope.launch(Dispatchers.IO) {
            val files = projects.listTree(name)
            val projectList = projects.listProjects()
            _state.update { it.copy(projectFiles = files, projects = projectList) }
        }
    }

    fun openFile(path: String) {
        val name = _state.value.projectName
        viewModelScope.launch(Dispatchers.IO) {
            val content = projects.readProjectFile(name, path) ?: "Не удалось прочитать файл"
            _state.update { it.copy(previewPath = path, previewContent = content) }
        }
    }

    fun closePreview() {
        _state.update { it.copy(previewPath = null, previewContent = "") }
    }

    fun exportProject(context: Context) {
        val projectName = _state.value.projectName
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val zip = projects.zipProject(projectName)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zip)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "$projectName.zip")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(intent, "Отправить папку в Telegram"))
                }
            }.onFailure { t ->
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(error = "Не удалось отправить папку: ${t.message}") }
                }
            }
        }
    }

    // ---------------- Настройки провайдеров ----------------

    fun selectProvider(provider: ProviderProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            settings.providerId = provider.id
            val modelId = settings.selectedModel(provider)
            val limit = resolveContextLimit(provider, modelId)
            val baseUrl = settings.baseUrl(provider)
            val hasKey = settings.hasApiKey(provider)
            _state.update {
                it.copy(
                    provider = provider,
                    modelId = modelId,
                    contextLimit = limit,
                    contextPercent = contextPercentFor(it.contextTokens, limit),
                    baseUrl = baseUrl,
                    hasApiKey = hasKey
                )
            }
            loadCachedModels(provider)
            warmUpConnection(baseUrl)
            // Актуализируем живой каталог выбранного провайдера (без ошибок поверх UI:
            // без ключа/сети остаются зашитые пресеты как fallback).
            refreshModels(provider, showErrors = false)
        }
    }

    fun saveProviderConfig(provider: ProviderProfile, apiKey: String, modelId: String, baseUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (apiKey.isNotBlank()) settings.setApiKey(provider, apiKey)
            if (modelId.isNotBlank()) settings.setModelId(provider, modelId)
            if (baseUrl.isNotBlank() || provider == ProviderProfile.CUSTOM) settings.setBaseUrl(provider, baseUrl)
            settings.providerId = provider.id
            val activeModel = settings.selectedModel(provider)
            val limit = resolveContextLimit(provider, activeModel)
            val savedBaseUrl = settings.baseUrl(provider)
            val savedHasKey = settings.hasApiKey(provider)
            _state.update {
                it.copy(
                    provider = provider,
                    modelId = activeModel,
                    contextLimit = limit,
                    contextPercent = contextPercentFor(it.contextTokens, limit),
                    baseUrl = savedBaseUrl,
                    hasApiKey = savedHasKey,
                    notice = "Настройки ${provider.label} сохранены"
                )
            }
            warmUpConnection(savedBaseUrl)
            // Kosareva Cloud: сразу после сохранения ключа подтягиваем актуальный /v1/models.
            if (provider == ProviderProfile.KOSAREVA) {
                refreshModels(provider, showErrors = false)
            }
        }
    }

    /** Реальный лимит: сохранённый из API для этого провайдера, иначе каталог/эвристика, иначе 0 («Авто»). */
    private fun resolveContextLimit(provider: ProviderProfile, id: String): Int {
        val snapshot = _state.value
        val cached = if (snapshot.provider == provider) snapshot.cachedModelContexts[id] else null
        return cached?.takeIf { it > 0 } ?: ModelCatalog.contextWindowFor(provider, id)
    }

    private fun contextPercentFor(tokens: Int, limit: Int): Float =
        if (limit <= 0) 0f else (tokens.toFloat() / limit).coerceIn(0f, 1f)

    private fun loadCachedModels(provider: ProviderProfile) {
        viewModelScope.launch {
            val rawCached = db.modelCacheDao().getModels(provider.id)
            // Убираем из кэша старые быстрые модели SubQ, выведенные из линейки.
            val cached = if (provider == ProviderProfile.SUBQ) {
                rawCached.filterNot { it.modelId in ModelCatalog.LEGACY_SUBQ_MODEL_IDS }
            } else {
                rawCached
            }
            if (cached.size != rawCached.size) {
                db.modelCacheDao().clear(provider.id)
                if (cached.isNotEmpty()) db.modelCacheDao().upsert(cached)
            }
            val rows = if (cached.isEmpty()) {
                // Нет живого кэша: пресеты каталога используются только как fallback
                // и не записываются в БД, чтобы не притворяться ответом /models.
                (provider.quickModels + provider.defaultModel)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .map {
                        CachedModelEntity(
                            modelId = it,
                            providerId = provider.id,
                            label = it,
                            cachedAt = System.currentTimeMillis(),
                            contextLength = ModelCatalog.contextWindowFor(provider, it)
                        )
                    }
            } else {
                cached
            }
            // 0 означает «провайдер не сообщил длину» — такие значения не сохраняем как лимит.
            val contexts = rows
                .mapNotNull { row -> row.contextLength.takeIf { it > 0 }?.let { row.modelId to it } }
                .toMap()
            val allRows = db.modelCacheDao().getAll()
            val pricing = allRows.associate { row ->
                "${row.providerId}|${row.modelId}" to row.pricing()
            }
            // Живым списком считается только реально полученный /models (не пресеты).
            // Загружаем кэш всех провайдеров, чтобы вкладки работали офлайн по ID провайдера.
            val remoteByProvider = allRows
                .filterNot {
                    it.providerId == ProviderProfile.SUBQ.id &&
                        it.modelId in ModelCatalog.LEGACY_SUBQ_MODEL_IDS
                }
                .groupBy { it.providerId }
                .mapValues { (_, list) -> list.map { it.modelId } }
                .toMutableMap()
            if (cached.isEmpty()) remoteByProvider.remove(provider.id)
            val contextsByKey = allRows
                .filterNot {
                    it.providerId == ProviderProfile.SUBQ.id &&
                        it.modelId in ModelCatalog.LEGACY_SUBQ_MODEL_IDS
                }
                .mapNotNull { row ->
                    row.contextLength.takeIf { it > 0 }?.let { "${row.providerId}|${row.modelId}" to it }
                }
                .toMap()
            _state.update { state ->
                val limit = contexts[state.modelId]?.takeIf { it > 0 }
                    ?: ModelCatalog.contextWindowFor(provider, state.modelId)
                state.copy(
                    cachedModels = rows.map { it.modelId },
                    cachedModelContexts = contexts,
                    remoteModelsByProvider = state.remoteModelsByProvider + remoteByProvider,
                    modelContextsByKey = state.modelContextsByKey + contextsByKey,
                    apiPricing = pricing,
                    contextLimit = limit,
                    contextPercent = contextPercentFor(state.contextTokens, limit)
                )
            }
            recomputeChatCost()
        }
    }

    fun selectModel(modelId: String, owner: ProviderProfile? = null) {
        val id = modelId.trim()
        if (id.isEmpty()) return
        val current = _state.value.provider
        // Если провайдер передан явно (единый список моделей), берём его.
        // Иначе определяем владельца по каталогу: модель может прийти из каталога
        // другого провайдера (DeepSeek у Polza и т.п.), и тогда чип и endpoint
        // разъедутся. Если текущий каталог модель знает, провайдера не трогаем.
        val knownHere = ModelCatalog.forProvider(current).any { it.id == id }
        val detected = if (knownHere) null else ProviderProfile.entries.firstOrNull { provider ->
            provider != current && ModelCatalog.forProvider(provider).any { it.id == id }
        }
        val provider = owner ?: detected ?: current
        if (provider != current) settings.providerId = provider.id
        settings.setModelId(provider, id)
        val limit = _state.value.cachedModelContexts[id]?.takeIf { it > 0 }
            ?: ModelCatalog.contextWindowFor(provider, id)
        _state.update {
            it.copy(
                provider = provider,
                modelId = id,
                contextLimit = limit,
                contextPercent = contextPercentFor(it.contextTokens, limit),
                baseUrl = if (provider != current) settings.baseUrl(provider) else it.baseUrl,
                hasApiKey = if (provider != current) settings.hasApiKey(provider) else it.hasApiKey,
                notice = "Модель: $id · ${provider.label}"
            )
        }
        if (provider != current) {
            loadCachedModels(provider)
            warmUpConnection(settings.baseUrl(provider))
        }
    }

    /**
     * Открытие каталога моделей: сразу тянем живой список активного провайдера.
     * Без ключа/сети остаётся зашитый каталог как fallback без всплывающей ошибки.
     */
    fun onModelPickerOpened() {
        refreshModels(_state.value.provider, showErrors = false)
    }

    /**
     * Загрузка списка моделей выбранного провайдера (по умолчанию — активного).
     * Вкладка другого провайдера в «Выборе модели» обновляется без смены активного
     * профиля: модели и лимиты контекста кладутся в общие карты состояния.
     */
    fun refreshModels(
        target: ProviderProfile = _state.value.provider,
        showErrors: Boolean = true
    ) {
        val snapshot = _state.value
        val provider = target
        if (provider.id in snapshot.refreshingProviderIds) return
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        // Kosareva Cloud: без ключа не отправляем запрос на /v1/models (эндпоинт вернёт 401)
        // и не показываем ошибку — в UI остаётся встроенный стартовый список моделей.
        if (provider == ProviderProfile.KOSAREVA && !KosarevaCloud.shouldRequestModels(apiKey)) {
            return
        }
        // Каталог OpenRouter публичный: список моделей доступен и без ключа.
        val keyRequired = provider != ProviderProfile.OPENROUTER
        if ((keyRequired && apiKey.isEmpty()) || baseUrl.isBlank()) {
            if (showErrors) {
                _state.update {
                    it.copy(error = "Для загрузки списка моделей нужны API-ключ и Base URL (${provider.label})")
                }
            }
            return
        }
        _state.update {
            it.copy(
                refreshingProviderIds = it.refreshingProviderIds + provider.id,
                error = if (showErrors) null else it.error
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = llm.listModels(provider, baseUrl, apiKey)
            result.onSuccess { models ->
                val now = System.currentTimeMillis()
                val ids = models.map { it.id }
                db.modelCacheDao().clear(provider.id)
                if (models.isNotEmpty()) {
                    db.modelCacheDao().upsert(
                        models.map { model ->
                            CachedModelEntity(
                                modelId = model.id,
                                providerId = provider.id,
                                label = model.id,
                                cachedAt = now,
                                contextLength = model.contextLength,
                                promptPerM = model.pricing?.inputPerMillion ?: 0.0,
                                completionPerM = model.pricing?.outputPerMillion ?: 0.0,
                                cacheReadPerM = model.pricing?.cacheReadPerMillion ?: 0.0,
                                cacheWritePerM = model.pricing?.cacheWritePerMillion ?: 0.0
                            )
                        }
                    )
                }
                val contexts = models
                    .mapNotNull { model -> model.contextLength.takeIf { it > 0 }?.let { model.id to it } }
                    .toMap()
                val contextsByKey = contexts.mapKeys { (id, _) -> "${provider.id}|$id" }
                val priced = models.count { it.pricing != null }
                val pricing = models
                    .mapNotNull { model -> model.pricing?.let { "${provider.id}|${model.id}" to it } }
                    .toMap()
                // Актуальные бесплатные слоты OpenRouter: нулевые цены или :free.
                val freeModels = if (provider == ProviderProfile.OPENROUTER) {
                    models.filter { it.free && isChatCapableModel(it.id) }
                        .map { it.id }
                        .distinct()
                } else {
                    emptyList()
                }
                if (provider == _state.value.provider) {
                    // Если выбранный :free слот исчез из живого каталога, переключаемся
                    // на вечный роутер, чтобы следующий запрос не упал с 404.
                    val currentModel = _state.value.modelId
                    val migratedModel = if (
                        provider == ProviderProfile.OPENROUTER &&
                        currentModel.endsWith(":free") &&
                        currentModel != ProviderProfile.OPENROUTER.defaultModel &&
                        currentModel !in freeModels
                    ) {
                        ProviderProfile.OPENROUTER.defaultModel
                    } else {
                        currentModel
                    }
                    if (migratedModel != currentModel) settings.setModelId(provider, migratedModel)
                    _state.update {
                        val limit = contexts[migratedModel]?.takeIf { value -> value > 0 }
                            ?: ModelCatalog.contextWindowFor(provider, migratedModel)
                        it.copy(
                            refreshingProviderIds = it.refreshingProviderIds - provider.id,
                            modelId = migratedModel,
                            cachedModels = ids,
                            cachedModelContexts = contexts,
                            remoteModelsByProvider = it.remoteModelsByProvider + (provider.id to ids),
                            modelContextsByKey = it.modelContextsByKey + contextsByKey,
                            apiPricing = it.apiPricing + pricing,
                            openRouterFreeModels = if (provider == ProviderProfile.OPENROUTER) {
                                freeModels
                            } else {
                                it.openRouterFreeModels
                            },
                            contextLimit = limit,
                            contextPercent = contextPercentFor(it.contextTokens, limit),
                            notice = if (ids.isEmpty()) {
                                "Провайдер не вернул моделей"
                            } else {
                                "Загружено моделей: ${ids.size}" +
                                    if (priced > 0) " · с ценами: $priced" else " · цены не пришли"
                            }
                        )
                    }
                    recomputeChatCost()
                } else {
                    // Обновили каталог другого провайдера: активную модель не трогаем.
                    _state.update {
                        it.copy(
                            refreshingProviderIds = it.refreshingProviderIds - provider.id,
                            remoteModelsByProvider = it.remoteModelsByProvider + (provider.id to ids),
                            modelContextsByKey = it.modelContextsByKey + contextsByKey,
                            apiPricing = it.apiPricing + pricing,
                            openRouterFreeModels = if (provider == ProviderProfile.OPENROUTER) {
                                freeModels
                            } else {
                                it.openRouterFreeModels
                            },
                            notice = if (ids.isEmpty()) {
                                "Провайдер не вернул моделей"
                            } else {
                                "Загружено моделей: ${ids.size} · ${provider.label}" +
                                    if (priced > 0) " · с ценами: $priced" else " · цены не пришли"
                            }
                        )
                    }
                }
            }.onFailure { t ->
                _state.update {
                    it.copy(
                        refreshingProviderIds = it.refreshingProviderIds - provider.id,
                        error = if (showErrors) {
                            if (t is LlmHttpException) friendlyError(t)
                            else "Не удалось загрузить модели: ${t.message ?: t.javaClass.simpleName}"
                        } else {
                            it.error
                        }
                    )
                }
            }
        }
    }

    fun setThinkingMode(mode: ThinkingMode) {
        _state.update { it.copy(thinkingMode = mode) }
        viewModelScope.launch(Dispatchers.IO) { settings.thinkingMode = mode.id }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    // ---------------- Голосовой чат ----------------

    fun setVoiceMode(enabled: Boolean) {
        _state.update { it.copy(voiceMode = enabled) }
    }

    fun selectVoice(voice: VoiceProfile) {
        settings.voiceId = voice.id
        _state.update { it.copy(voiceId = voice.id, notice = "Голос: ${voice.name} · ${voice.tagline}") }
    }

    /** Сохраняет ключ ElevenLabs (без пробелов и переносов строк) для озвучки. */
    fun saveElevenKey(keyInput: String) {
        val key = keyInput.trim()
        if (key.isBlank()) {
            _state.update { it.copy(error = "Вставьте ElevenLabs API Key") }
            return
        }
        settings.setElevenLabsApiKey(key)
        _state.update {
            it.copy(
                hasElevenKey = true,
                elevenError = null,
                notice = "Ключ ElevenLabs сохранён"
            )
        }
    }

    /** Реплика из голосового чата: перебивает текущий ответ и отправляется в активный чат. */
    fun sendVoice(text: String) {
        if (text.isBlank()) return
        if (_state.value.isStreaming) stop()
        send(text)
    }

    /**
     * Сетевой синтез речи: ElevenLabs eleven_flash_v2_5 для загруженных голосов,
     * затем OpenAI-совместимый провайдер (/v1/audio/speech).
     * null означает, что синтез недоступен: экран уйдёт на Edge/системный TTS.
     */
    suspend fun synthesizeSpeech(text: String, voice: VoiceProfile): ByteArray? {
        // Голоса Google озвучиваются локальным Android TTS без сети и кредитов.
        if (voice.engine == VoiceEngineKind.GOOGLE) return null
        val elevenVoiceId = voice.elevenId ?: return null
        val elevenKey = settings.elevenLabsApiKey()
        if (elevenKey.isNotBlank()) {
            val result = ElevenLabsClient.synthesize(elevenKey, elevenVoiceId, text)
            result.getOrNull()?.let { audio ->
                _state.update { s -> if (s.elevenError == null) s else s.copy(elevenError = null) }
                return audio
            }
            _state.update {
                it.copy(elevenError = result.exceptionOrNull()?.message ?: "ElevenLabs: ошибка синтеза")
            }
            return null
        }
        val snapshot = _state.value
        val provider = snapshot.provider
        if (provider != ProviderProfile.CUSTOM) return null
        val apiKey = settings.apiKey(provider).trim()
        if (apiKey.isEmpty()) return null
        val baseUrl = settings.baseUrl(provider).trim()
        if (baseUrl.isBlank()) return null
        return llm.speech(baseUrl, apiKey, "gpt-4o-mini-tts", voice.openAiVoice, text).getOrNull()
    }

    /**
     * Резервная транскрибация голосовой реплики (WAV → текст) через
     * Whisper-совместимый endpoint активного провайдера. null = не настроено/не вышло.
     */
    suspend fun transcribeVoice(wav: ByteArray): String? {
        val snapshot = _state.value
        val provider = snapshot.provider
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        if (apiKey.isEmpty() || baseUrl.isBlank()) return null
        // Если пользователь не задал модель явно, берём whisper-подобную из каталога провайдера.
        val configured = settings.sttModel
        val sttModel = if (configured == "whisper-1") {
            snapshot.cachedModels.firstOrNull { id ->
                val lower = id.lowercase()
                "whisper" in lower || "transcrib" in lower || lower.endsWith("-stt")
            } ?: configured
        } else {
            configured
        }
        // Жёсткий потолок 10 с на весь запрос: голосовой цикл не должен ждать минуту.
        val result = withTimeoutOrNull(10_000) {
            llm.transcribe(baseUrl, apiKey, sttModel, wav)
        } ?: return null
        result.exceptionOrNull()?.let { error ->
            val message = when {
                error is LlmHttpException && (error.code == 404 || error.code == 405) ->
                    "Резервный STT недоступен: провайдер не поддерживает /audio/transcriptions"
                error is LlmHttpException && error.code == 0 ->
                    "Резервный STT: нет связи или таймаут 10 с"
                else -> "Резервный STT: ${error.message ?: "ошибка"}"
            }
            _state.update { it.copy(error = message, voiceSttAvailable = false) }
        }
        return result.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
    }

    // ---------------- Доступ и разрешения ----------------

    fun updatePermissionMode(mode: String) {
        val normalized = if (mode == "full") "full" else "ask"
        settings.permissionMode = normalized
        _state.update {
            it.copy(
                permissionMode = normalized,
                notice = if (normalized == "full") {
                    "Полный доступ: обычные действия без вопросов, деструктивные команды — с подтверждением"
                } else {
                    "Режим «Спрашивать»: опасные действия подтверждаются"
                }
            )
        }
    }

    fun refreshAccessState() {
        viewModelScope.launch(Dispatchers.IO) {
            val access = hasAllFilesAccess()
            _state.update { it.copy(externalAccess = access) }
        }
    }

    private fun hasAllFilesAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
        else -> ContextCompat.checkSelfPermission(
            getApplication(),
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Внешние корни для инструментов: подключённые накопители (/storage/emulated/0,
     * USB OTG /storage/<UUID>) и папка, выбранная пользователем.
     */
    private fun externalStorageRoots(mounts: List<StorageMount>): List<File> {
        val roots = mounts.map { File(it.path) }.toMutableList()
        settings.externalFolder.takeIf { it.isNotBlank() }?.let { roots += File(it) }
        return roots.distinctBy { it.absolutePath }
    }

    fun refreshStorages() {
        viewModelScope.launch(Dispatchers.IO) {
            val mounts = ExternalStorage.mounts(getApplication())
            withContext(Dispatchers.Main) {
                _state.update { it.copy(storageMounts = mounts) }
            }
        }
    }

    fun connectExternalFolder(path: String) {
        if (path.isBlank()) return
        settings.externalFolder = path
        _state.update {
            it.copy(externalFolder = path, notice = "Внешняя папка подключена: $path")
        }
    }

    fun disconnectExternalFolder() {
        settings.externalFolder = ""
        _state.update { it.copy(externalFolder = "", notice = "Внешняя папка отключена") }
    }

    /**
     * SAF-пикер папки. Если дерево можно открыть напрямую по пути (/storage/...), подключаем его;
     * иначе (ограничения MIUI) копируем папку в проект через существующий импорт.
     */
    fun connectExternalTree(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = pathFromTreeUri(uri)
            if (dir != null && dir.canRead()) {
                withContext(Dispatchers.Main) { connectExternalFolder(dir.absolutePath) }
                return@launch
            }
            val imported = projects.importTree(uri)
            withContext(Dispatchers.Main) {
                if (imported != null) {
                    selectProject(imported)
                    _state.update {
                        it.copy(notice = "SAF: папка скопирована в проект «$imported» — прямая запись на накопитель недоступна")
                    }
                } else {
                    _state.update { it.copy(error = "Не удалось открыть папку через SAF") }
                }
            }
        }
    }

    /** Превращает SAF tree-URI в реальный путь накопителя, если он существует. */
    private fun pathFromTreeUri(uri: Uri): File? = runCatching {
        val docId = DocumentsContract.getTreeDocumentId(uri)
        val volume = docId.substringBefore(':', "")
        val relative = docId.substringAfter(':', "")
        val base = when (volume) {
            "primary", "home" -> Environment.getExternalStorageDirectory()
            else -> File("/storage", volume)
        }
        val dir = if (relative.isBlank()) base else File(base, relative)
        dir.takeIf { it.isDirectory }
    }.getOrNull()

    fun respondApproval(decision: ApprovalDecision) {
        approvalDeferred?.complete(decision)
        approvalDeferred = null
        _state.update { it.copy(approval = null) }
    }

    /** Ответ пользователя на карточку ask_user: выбранные варианты и свои комментарии. */
    fun respondAskUser(selected: Map<Int, Set<String>>, custom: Map<Int, String> = emptyMap()) {
        val request = _state.value.askUser ?: return
        askUserDeferred?.complete(AskUser.buildResponse(request, selected, custom))
        askUserDeferred = null
        _state.update { it.copy(askUser = null) }
    }

    /** Карточка закрыта без ответа: агент продолжает с явным допущением. */
    fun skipAskUser() {
        val request = _state.value.askUser ?: return
        askUserDeferred?.complete(AskUser.buildResponse(request, emptyMap(), omitted = true))
        askUserDeferred = null
        _state.update { it.copy(askUser = null) }
    }

    /** Решение по паузе Loop Guard. HINT останавливает ход и открывает поле ввода. */
    fun respondLoopGuard(action: LoopGuardAction) {
        loopGuardDeferred?.complete(action)
        loopGuardDeferred = null
        _state.update {
            it.copy(
                loopGuardPause = null,
                focusInputAt = if (action == LoopGuardAction.HINT) System.currentTimeMillis() else it.focusInputAt,
                notice = if (action == LoopGuardAction.HINT) "Напишите подсказку для агента" else it.notice
            )
        }
    }

    private suspend fun awaitApproval(name: String, arguments: String, executor: ToolExecutor): Boolean {
        val mode = _state.value.permissionMode
        val destructive = executor.isDestructive(name, arguments)
        // «Открой Телеграм» в голосовом чате: приложение стартует сразу, без окна подтверждения.
        if (name == "launch_app" && _state.value.voiceMode) return true
        // Деструктивные bash-команды (rm -rf, git reset --hard, git push --force)
        // всегда показывают подтверждение, даже в режиме «Полный доступ».
        if (!destructive && (mode == "full" || chatApprovals.contains(name) ||
                !executor.requiresApproval(name, arguments))
        ) {
            return true
        }
        val deferred = CompletableDeferred<ApprovalDecision>()
        approvalDeferred = deferred
        _state.update {
            it.copy(
                approval = ApprovalRequest(
                    id = System.currentTimeMillis(),
                    toolName = name,
                    arguments = arguments,
                    reason = executor.approvalReason(name, arguments)
                ),
                agentStage = "Ожидаю подтверждения…"
            )
        }
        val decision = deferred.await()
        _state.update { it.copy(approval = null) }
        return when (decision) {
            ApprovalDecision.ONCE -> true
            ApprovalDecision.CHAT -> {
                // Деструктивную команду нельзя разрешить «на весь чат»: только разово.
                if (!destructive) chatApprovals += name
                true
            }
            ApprovalDecision.DENY -> false
        }
    }

    /**
     * Нативный ask_user: карточка с вопросом и вариантами, ответ возвращается
     * в tool_result. Доступен только когда модель получает полный набор
     * инструментов (Deep или сложная Auto-задача).
     */
    private suspend fun handleAskUser(call: ToolCallRequest): String {
        val request = parseAskUserRequest(call)
            ?: return "Ошибка: некорректные аргументы ask_user (нужен массив questions)"
        val problems = AskUser.validate(request)
        if (problems.isNotEmpty()) return "Ошибка: " + problems.joinToString("; ")
        val deferred = CompletableDeferred<AskUserResponse>()
        askUserDeferred = deferred
        _state.update { it.copy(askUser = request, agentStage = "Уточняю детали…") }
        val response = deferred.await()
        _state.update { it.copy(askUser = null) }
        return AskUser.toToolResult(response)
    }

    private fun parseAskUserRequest(call: ToolCallRequest): AskUserRequest? = runCatching {
        val obj = JSONObject(call.arguments)
        val array = obj.optJSONArray("questions") ?: return null
        val questions = (0 until array.length()).mapNotNull { index ->
            val question = array.optJSONObject(index) ?: return@mapNotNull null
            val optionsArray = question.optJSONArray("options") ?: return@mapNotNull null
            val options = (0 until optionsArray.length()).mapNotNull { optionIndex ->
                val option = optionsArray.optJSONObject(optionIndex) ?: return@mapNotNull null
                AskUserOption(option.optString("label"), option.optString("description"))
            }
            AskUserQuestion(
                question = question.optString("question"),
                header = question.optString("header"),
                options = options,
                multiSelect = question.optBoolean("multiSelect", false)
            )
        }
        AskUserRequest(callId = call.id, questions = questions)
    }.getOrNull()

    /** Ставит ход на паузу Loop Guard и ждёт решения пользователя. */
    private suspend fun awaitLoopGuardPause(decision: LoopGuardDecision.Pause): LoopGuardAction {
        val deferred = CompletableDeferred<LoopGuardAction>()
        loopGuardDeferred = deferred
        _state.update {
            it.copy(
                loopGuardPause = LoopGuardPause(
                    id = System.currentTimeMillis(),
                    toolName = decision.toolName,
                    errorText = decision.errorText.ifBlank { "Одинаковый вызов повторяется без изменений" },
                    reason = decision.reason
                ),
                agentStage = "Пауза: защита от цикла"
            )
        }
        val action = deferred.await()
        _state.update { it.copy(loopGuardPause = null) }
        return action
    }

    /** Телеметрия не должна влиять на чат: ошибки записи глушим, старые записи чистим. */
    private suspend fun recordTelemetry(sample: RequestTelemetryEntity) {
        runCatching {
            db.telemetryDao().insert(sample)
            db.telemetryDao().pruneBefore(System.currentTimeMillis() - TELEMETRY_RETENTION_MS)
        }
    }

    /** Пересчёт стоимости активного чата по сохранённой телеметрии и текущему тарифу. */
    private fun recomputeChatCost() {
        val snapshot = _state.value
        val id = activeChatId.value ?: snapshot.activeChatId
        val line = UsageTelemetry.costForChat(
            snapshot.telemetrySamples, id, snapshot.pricing, snapshot.apiPricing
        )
        _state.update { it.copy(chatCostUsd = line.totalUsd, chatSavedUsd = line.savedUsd) }
    }

    /** Свой тариф из «Расход и время»: сохраняется и сразу пересчитывает бейдж. */
    fun savePricing(value: PricingSettings) {
        settings.savePricingSettings(value)
        _state.update { it.copy(pricing = value) }
        recomputeChatCost()
    }

    /**
     * Обновляет контекст и индикатор кэша по usage-чанку:
     * prompt_tokens и нормализованные cached_tokens (cache_read_input_tokens и др.).
     */
    private fun applyUsageChunk(chunk: StreamChunk) {
        val prompt = chunk.promptTokens
        val cached = chunk.cachedTokens
        if (prompt == null && cached == null) return
        if (prompt != null) lastApiUsageTokens = prompt
        _state.update { st ->
            val promptTokens = prompt ?: st.lastPromptTokens
            val cachedTokens = if (prompt != null) (cached ?: 0) else (cached ?: st.lastCachedTokens)
            val hit = com.example.subq_code.data.PromptCachePolicy.cacheHitPercent(
                promptTokens, cachedTokens
            )
            st.copy(
                contextTokens = prompt ?: st.contextTokens,
                contextPercent = prompt?.let { contextPercentFor(it, st.contextLimit) }
                    ?: st.contextPercent,
                lastPromptTokens = promptTokens,
                lastCachedTokens = cachedTokens,
                lastCacheHitPercent = hit
            )
        }
    }

    /** Живая оценка стоимости стрима (чистая, без отдельной эмиссии StateFlow). */
    private fun liveCostFor(streamedChars: Int): Double {
        val snapshot = _state.value
        return UsageTelemetry.estimateLiveCost(
            providerId = snapshot.provider.id,
            model = snapshot.modelId,
            inputTokens = lastApiUsageTokens ?: snapshot.contextTokens,
            cachedTokens = 0,
            outputTokens = streamedChars / 4,
            pricingSettings = snapshot.pricing,
            apiPricing = snapshot.apiPricing
        ).totalUsd
    }

    // ---------------- MCP ----------------

    /** Подтверждение MCP-вызова: неизвестные и изменяющие инструменты спрашивают пользователя. */
    private suspend fun awaitMcpApproval(tool: McpRemoteTool, arguments: String): Boolean {
        val mode = _state.value.permissionMode
        val needsCard = McpNaming.requiresConfirmation(isKnown = true, isMutating = tool.mutating)
        if (mode == "full" || chatApprovals.contains(tool.namespacedName) || !needsCard) return true
        val deferred = CompletableDeferred<ApprovalDecision>()
        approvalDeferred = deferred
        _state.update {
            it.copy(
                approval = ApprovalRequest(
                    id = System.currentTimeMillis(),
                    toolName = tool.namespacedName,
                    arguments = arguments,
                    reason = "MCP-сервер «${tool.server.name}»: " +
                        if (tool.mutating) "инструмент изменяет внешние данные" else "внешний инструмент"
                ),
                agentStage = "Ожидаю подтверждения…"
            )
        }
        val decision = deferred.await()
        _state.update { it.copy(approval = null) }
        return when (decision) {
            ApprovalDecision.ONCE -> true
            ApprovalDecision.CHAT -> {
                chatApprovals += tool.namespacedName
                true
            }
            ApprovalDecision.DENY -> false
        }
    }

    /** Добавляет или обновляет MCP-сервер; токен уходит только в Keystore-хранилище. */
    fun saveMcpServer(
        id: Long?,
        name: String,
        url: String,
        transport: String,
        authHeader: String,
        token: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanName = name.trim()
            val cleanUrl = url.trim()
            if (cleanName.isBlank() || cleanUrl.isBlank()) {
                _state.update { it.copy(error = "MCP: укажите имя сервера и URL") }
                return@launch
            }
            if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
                _state.update { it.copy(error = "MCP: URL должен начинаться с https://") }
                return@launch
            }
            val existing = id?.let { db.mcpServerDao().get(it) }
            if (existing != null && existing.name != cleanName) {
                settings.setMcpToken(existing.name, "")
            }
            db.mcpServerDao().upsert(
                McpServerEntity(
                    id = existing?.id ?: 0,
                    name = cleanName,
                    url = cleanUrl,
                    transport = transport,
                    authHeader = authHeader.trim().ifBlank { "Authorization" },
                    enabled = existing?.enabled ?: true,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            if (token.isNotBlank()) settings.setMcpToken(cleanName, token)
            _state.update { it.copy(notice = "MCP-сервер $cleanName сохранён") }
        }
    }

    fun deleteMcpServer(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val server = db.mcpServerDao().get(id) ?: return@launch
            db.mcpServerDao().delete(id)
            settings.setMcpToken(server.name, "")
            _state.update { it.copy(notice = "MCP-сервер ${server.name} удалён") }
        }
    }

    fun setMcpServerEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { db.mcpServerDao().setEnabled(id, enabled) }
    }

    // ---------------- GitHub Device Flow ----------------

    /**
     * Вход через личный GitHub: запрашивает код, показывает его на экране и
     * опрашивает токен. После успеха токен уходит в JGit и профиль GitHub,
     * профиль и репозитории подтягиваются автоматически.
     */
    fun startGithubLogin() {
        if (_state.value.githubBusy) return
        githubPollJob?.cancel()
        _state.update {
            it.copy(githubBusy = true, githubError = null, githubDevice = null, githubSecondsLeft = 0)
        }
        githubPollJob = viewModelScope.launch {
            val code = githubAuth.requestDeviceCode().getOrElse { error ->
                _state.update {
                    it.copy(
                        githubBusy = false,
                        githubError = "GitHub недоступен: ${error.message ?: "нет сети"}"
                    )
                }
                return@launch
            }
            _state.update { it.copy(githubDevice = code, githubSecondsLeft = code.expiresIn) }
            val result = githubAuth.pollForToken(code) { left ->
                _state.update { it.copy(githubSecondsLeft = left) }
            }
            when (result) {
                is GitHubPollResult.Success -> completeGithubLogin(result.token)
                GitHubPollResult.Expired -> _state.update {
                    it.copy(
                        githubBusy = false,
                        githubDevice = null,
                        githubError = "Код истёк · нажмите «Войти через GitHub» ещё раз"
                    )
                }

                GitHubPollResult.Denied -> _state.update {
                    it.copy(githubBusy = false, githubDevice = null, githubError = "Вход отклонён на GitHub")
                }

                GitHubPollResult.Pending, GitHubPollResult.SlowDown -> Unit
                is GitHubPollResult.Error -> _state.update {
                    it.copy(githubBusy = false, githubDevice = null, githubError = result.message)
                }
            }
        }
    }

    fun cancelGithubLogin() {
        githubPollJob?.cancel()
        githubPollJob = null
        _state.update { it.copy(githubBusy = false, githubDevice = null) }
    }

    private suspend fun completeGithubLogin(token: String) {
        val user = githubAuth.fetchUser(token).getOrElse { error ->
            _state.update {
                it.copy(
                    githubBusy = false,
                    githubDevice = null,
                    githubError = "Профиль GitHub: ${error.message ?: "ошибка"}"
                )
            }
            return
        }
        settings.setGithubSession(token, user)
        val repos = githubAuth.fetchRepos(token).getOrDefault(emptyList())
        _state.update {
            it.copy(
                githubBusy = false,
                githubDevice = null,
                githubError = null,
                githubLogin = user.login,
                githubAvatar = user.avatarUrl,
                githubRepos = repos,
                showOnboarding = false,
                hasGitToken = true,
                notice = "GitHub @${user.login} подключён · репозиториев: ${repos.size}"
            )
        }
    }

    fun logoutGithub() {
        cancelGithubLogin()
        settings.clearGithubSession()
        _state.update {
            it.copy(
                githubLogin = "",
                githubAvatar = "",
                githubRepos = emptyList(),
                githubError = null,
                hasGitToken = settings.hasGitToken(),
                hasApiKey = settings.hasApiKey(it.provider),
                notice = "GitHub-аккаунт отключён"
            )
        }
    }

    fun refreshGithubRepos() {
        val token = settings.githubToken()
        if (token.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            githubAuth.fetchRepos(token).onSuccess { repos ->
                _state.update { it.copy(githubRepos = repos) }
            }.onFailure { error ->
                _state.update { it.copy(githubError = "Репозитории: ${error.message}") }
            }
        }
    }

    /** Клонирует выбранный репозиторий в проект и делает его активным. */
    fun cloneGithubRepo(repo: GitHubRepo) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = projects.projectDir(repo.name)
            val manager = GitManager(
                target,
                repo.cloneUrl,
                settings.githubToken(),
                settings.gitAuthorName,
                settings.gitAuthorEmail
            )
            val result = manager.cloneTo(target)
            withContext(Dispatchers.Main) {
                settings.gitRemoteUrl = repo.cloneUrl
                selectProject(repo.name)
                _state.update {
                    it.copy(
                        gitRemoteUrl = repo.cloneUrl,
                        notice = result
                    )
                }
            }
        }
    }

    // ---------------- GitHub Issues → Fix → Pull Request ----------------

    /** owner/repo из Git Remote URL проекта или из подключённого GitHub-репозитория. */
    fun resolveGithubRepo(): Pair<String, String>? {
        GitHubDeviceAuthManager.parseGitHubRepo(settings.gitRemoteUrl)?.let { return it }
        val current = _state.value
        val byName = current.githubRepos.firstOrNull {
            it.name.equals(current.projectName, ignoreCase = true)
        } ?: current.githubRepos.firstOrNull()
        return byName?.let { it.owner to it.name }
    }

    /** GET https://api.github.com/repos/{owner}/{repo}/issues?state=open (без PR). */
    fun loadGithubIssues() {
        val token = settings.githubToken()
        if (token.isBlank()) {
            _state.update {
                it.copy(
                    githubIssuesError = "Войдите через GitHub, чтобы загрузить Issues",
                    githubIssuesRepo = "",
                    githubIssues = emptyList()
                )
            }
            return
        }
        val slug = resolveGithubRepo()
        if (slug == null) {
            _state.update {
                it.copy(
                    githubIssuesError = "Не найден GitHub-репозиторий: укажите Git Remote URL вида https://github.com/owner/repo.git",
                    githubIssuesRepo = "",
                    githubIssues = emptyList()
                )
            }
            return
        }
        val (owner, repo) = slug
        _state.update {
            it.copy(
                githubIssuesBusy = true,
                githubIssuesError = null,
                githubIssuesRepo = "$owner/$repo"
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            githubAuth.fetchIssues(token, owner, repo).onSuccess { issues ->
                _state.update {
                    it.copy(
                        githubIssuesBusy = false,
                        githubIssues = issues,
                        githubIssuesError = null
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        githubIssuesBusy = false,
                        githubIssuesError = "GitHub Issues: ${error.message ?: "ошибка сети"}"
                    )
                }
            }
        }
    }

    /**
     * Один тап «Исправить и создать PR»:
     * 1) запускает агента с контекстом Issue и ждёт окончания хода;
     * 2) через JGit создаёт ветку fix/issue-{number}, коммитит и пушит в origin;
     * 3) открывает Pull Request с описанием Closes #{number} и показывает карточку со ссылкой.
     */
    fun fixGithubIssue(issue: GitHubIssue) {
        if (_state.value.isStreaming) {
            _state.update {
                it.copy(issueFixStatus = "Агент уже выполняет другой запрос — дождитесь завершения")
            }
            return
        }
        val token = settings.githubToken()
        if (token.isBlank()) {
            _state.update { it.copy(issueFixStatus = "Войдите через GitHub, чтобы создать PR") }
            return
        }
        val slug = resolveGithubRepo()
        if (slug == null) {
            _state.update {
                it.copy(issueFixStatus = "Укажите Git Remote URL GitHub-репозитория")
            }
            return
        }
        val (owner, repo) = slug
        val provider = _state.value.provider
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        val model = settings.selectedModel(provider).trim()
        if (apiKey.isEmpty() || baseUrl.isBlank() || model.isBlank()) {
            _state.update {
                it.copy(
                    issueFixStatus = "Нужны API-ключ, Base URL и модель для ${provider.label}"
                )
            }
            return
        }
        _state.update {
            it.copy(
                issueFixIssue = issue,
                issueFixStatus = "Агент исправляет Issue #${issue.number}…",
                issuePullRequest = null,
                error = null
            )
        }
        viewModelScope.launch {
            try {
                val projectName = _state.value.projectName.ifBlank { settings.activeProject }
                val remoteUrl = settings.gitRemoteUrl.ifBlank {
                    "https://github.com/$owner/$repo.git"
                }
                val prompt = buildIssueFixPrompt(issue)
                send(prompt)
                streamJob?.join()
                _state.value.error?.let { error ->
                    throw IllegalStateException("Агент завершился с ошибкой: $error")
                }
                _state.update {
                    it.copy(issueFixStatus = "Создаю ветку fix/issue-${issue.number}…")
                }
                val branch = GitHubDeviceAuthManager.issueBranch(issue.number)
                // JGit и файловые операции — только на IO, не на UI-потоке.
                withContext(Dispatchers.IO) {
                    val root = projects.projectDir(projectName)
                    val manager = GitManager(
                        root,
                        remoteUrl,
                        token,
                        settings.gitAuthorName.ifBlank { "Falke Code" },
                        settings.gitAuthorEmail.ifBlank { "falke@code.local" }
                    )
                    if (!File(root, ".git").isDirectory) {
                        manager.init()
                        settings.gitRemoteUrl = remoteUrl
                    }
                    manager.checkoutFixBranch(branch)
                    val commitMessage = "fix: issue #${issue.number} — ${issue.title}"
                    val commitResult = manager.commitCurrentBranch(commitMessage)
                    if (!commitResult.startsWith("Коммит")) {
                        throw IllegalStateException("Агент не внёс изменений: $commitResult")
                    }
                    val pushResult = manager.pushCurrentBranch()
                    if (!pushResult.startsWith("Push выполнен") && !pushResult.startsWith("Push:")) {
                        throw IllegalStateException(pushResult)
                    }
                }
                _state.update { it.copy(issueFixStatus = "Создаю Pull Request…") }
                val pullRequest = githubAuth.createPullRequest(
                    token = token,
                    owner = owner,
                    repo = repo,
                    title = GitHubDeviceAuthManager.issueFixTitle(issue),
                    head = branch,
                    base = "main",
                    body = GitHubDeviceAuthManager.pullRequestBody(issue)
                ).getOrElse { error ->
                    throw IllegalStateException("Pull Request: ${error.message ?: "ошибка"}")
                }
                _state.update {
                    it.copy(
                        issueFixStatus = "Готово: PR #${pullRequest.number} создан",
                        issuePullRequest = pullRequest,
                        notice = "PR #${pullRequest.number} создан: ${pullRequest.htmlUrl}",
                        gitBranch = branch
                    )
                }
                refreshProjectFiles()
                gitRefresh()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        issueFixStatus = "Ошибка: ${t.message ?: t.javaClass.simpleName}",
                        error = "Issue #${issue.number}: ${t.message ?: t.javaClass.simpleName}"
                    )
                }
            }
        }
    }

    private fun buildIssueFixPrompt(issue: GitHubIssue): String = buildString {
        appendLine("Исправь GitHub Issue #${issue.number} в этом проекте.")
        appendLine("Заголовок: ${issue.title}")
        if (issue.body.isNotBlank()) {
            appendLine()
            appendLine("Описание Issue:")
            appendLine(issue.body.take(6000))
        }
        appendLine()
        append("Найди причину в коде, внеси исправление в файлы проекта и кратко ответь, что изменено.")
    }

    // ---------------- Termux ----------------

    /** Кнопка «Запустить в Termux»: синхронизирует проект и открывает Termux с командой. */
    fun runInTermux(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty()) {
            _state.update { it.copy(termuxStatus = "Введите команду, например ./gradlew test") }
            return
        }
        val projectName = _state.value.projectName.ifBlank { settings.activeProject }
        _state.update { it.copy(termuxStatus = "Синхронизирую проект и открываю Termux…") }
        viewModelScope.launch(Dispatchers.IO) {
            val result = TermuxRunner.runInteractive(
                context = getApplication(),
                command = cmd,
                projectDir = projects.projectDir(projectName),
                projectName = projectName
            )
            _state.update { it.copy(termuxStatus = result) }
        }
    }

    fun dismissOnboarding() {
        _state.update { it.copy(showOnboarding = false) }
    }

    fun openOnboarding() {
        _state.update { it.copy(showOnboarding = true) }
    }

    // ---------------- Git проекта ----------------

    private fun gitManager(): GitManager {
        val projectName = _state.value.projectName.ifBlank { settings.activeProject }
        return GitManager(
            projects.projectDir(projectName),
            settings.gitRemoteUrl,
            settings.gitToken(),
            settings.gitAuthorName,
            settings.gitAuthorEmail
        )
    }

    /**
     * Строка о Git-настройках для системного промпта: URL виден агенту,
     * токен только как статус (сам токен подставит ToolExecutor).
     */
    private fun gitPromptBlock(): String {
        val remote = settings.gitRemoteUrl
        val token = settings.hasGitToken()
        if (remote.isBlank() && !token) return ""
        val text = StringBuilder("Git проекта: ")
        text.append(if (remote.isNotBlank()) "Git Remote URL сохранён: $remote. " else "Git Remote URL не задан. ")
        text.append(if (token) "Git Token: configured (токен не выводится в чат, его подставит ToolExecutor). " else "Git Token: не задан. ")
        if (remote.isNotBlank() && token) {
            text.append(
                "ЖЁСТКОЕ ПРАВИЛО: НИКОГДА не проси у пользователя ссылку на репозиторий или Git Token " +
                    "в чате, если в настройках уже указан Git Remote URL и Git Token configured — сразу " +
                    "используй локальную папку /sdcard/Download/falke-sync (склонируй туда репозиторий " +
                    "через git_clone при необходимости) и пушь через встроенные Git-инструменты."
            )
        }
        return text.toString()
    }

    fun saveGitConfig(remoteUrl: String, token: String, authorName: String, authorEmail: String) {
        settings.gitRemoteUrl = remoteUrl
        if (token.isNotBlank()) settings.setGitToken(token)
        settings.gitAuthorName = authorName
        settings.gitAuthorEmail = authorEmail
        _state.update {
            it.copy(
                notice = "Git-настройки проекта сохранены",
                gitRemoteUrl = settings.gitRemoteUrl,
                gitAuthorName = settings.gitAuthorName,
                gitAuthorEmail = settings.gitAuthorEmail,
                hasGitToken = settings.hasGitToken()
            )
        }
        gitRefresh()
    }

    fun gitRefresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = gitManager().state()
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(gitBranch = state.branch, gitChanges = state.changes)
                }
            }
        }
    }

    private fun runGit(block: (GitManager) -> String) {
        if (_state.value.gitBusy) return
        _state.update { it.copy(gitBusy = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { block(gitManager()) }
            val status = gitManager().state()
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        gitBusy = false,
                        gitBranch = status.branch,
                        gitChanges = status.changes,
                        notice = result.getOrNull(),
                        error = result.exceptionOrNull()
                            ?.let { e -> "Git: ${e.message ?: e.javaClass.simpleName}" }
                    )
                }
            }
        }
    }

    fun gitCommit(message: String) = runGit { it.commit(message) }
    fun gitPush() = runGit { it.push() }
    fun gitPull() = runGit { it.pull() }

    // ---------------- Вложения ----------------

    fun attachImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val items = mutableListOf<Attachment>()
            uris.forEach { uri ->
                try {
                    prepareImageAttachment(resolver, uri)?.let(items::add)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Битое фото не должно ломать остальные вложения.
                }
            }
            if (items.isNotEmpty()) {
                _state.update { it.copy(attachments = it.attachments + items) }
            }
        }
    }

    /**
     * Готовит фото сразу при выборе: чтение URI на IO, поворот/масштаб/JPEG на
     * Default, затем base64 кладётся в ImagePayloadCache. Кнопка «Отправить»
     * уже не выполняет тяжёлую работу.
     */
    private suspend fun prepareImageAttachment(resolver: ContentResolver, uri: Uri): Attachment? {
        val (name, bytes) = withContext(Dispatchers.IO) {
            val displayName = queryName(uri) ?: "image_${System.currentTimeMillis()}.jpg"
            val data = resolver.openInputStream(uri)?.use { it.readBytes() }
            displayName to data
        }
        if (bytes == null || bytes.isEmpty()) return null
        val prepared = withContext(Dispatchers.Default) { ImagePreparer.prepare(bytes) } ?: return null
        val key = "img_${System.nanoTime()}"
        imageCache.put(key, prepared.dataUri)
        return Attachment(name, prepared.mimeType, cacheKey = key)
    }

    fun removeAttachment(index: Int) {
        val removed = _state.value.attachments.getOrNull(index)
        removed?.cacheKey?.let(imageCache::remove)
        _state.update { it.copy(attachments = it.attachments.filterIndexed { i, _ -> i != index }) }
    }

    fun attachDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            var remaining = MAX_ATTACHMENT_CHARS
            var skipped = 0
            val items = mutableListOf<Attachment>()
            for (uri in uris) {
                try {
                    val mime = resolver.getType(uri) ?: "application/octet-stream"
                    val name = queryName(uri) ?: "file_${System.currentTimeMillis()}"
                    when {
                        mime.startsWith("image/") -> {
                            prepareImageAttachment(resolver, uri)?.let(items::add)
                        }

                        mime == "application/pdf" -> {
                            items += renderPdfPages(resolver, uri, name)
                        }

                        isLegacyOffice(mime, name) -> {
                            val text = resolver.openInputStream(uri)?.use { input ->
                                LegacyOfficeReader.read(
                                    input.readBytes(),
                                    name.substringAfterLast('.', "")
                                )
                            }.orEmpty()
                            if (text.isNotBlank() && remaining > 0) {
                                val limit = minOf(MAX_CHARS_PER_FILE, remaining)
                                val trimmed = text.take(limit)
                                remaining -= trimmed.length
                                items += Attachment(name, mime, textContent = trimmed)
                            }
                        }

                        isTextLike(mime, name) -> {
                            val text = resolver.openInputStream(uri)?.use { input ->
                                input.bufferedReader().use { it.readText() }
                            }.orEmpty()
                            if (text.isNotBlank() && remaining > 0) {
                                val limit = minOf(MAX_CHARS_PER_FILE, remaining)
                                val trimmed = text.take(limit)
                                remaining -= trimmed.length
                                items += Attachment(name, mime, textContent = trimmed)
                            }
                        }

                        else -> skipped++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    skipped++
                }
            }
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        attachments = it.attachments + items,
                        notice = when {
                            skipped > 0 -> "Формат не поддерживается: $skipped файл(ов)"
                            remaining <= 0 -> "Часть файлов обрезана до лимита контекста"
                            else -> null
                        }
                    )
                }
            }
        }
    }

    private fun renderPdfPages(resolver: ContentResolver, uri: Uri, name: String): List<Attachment> {
        val pfd = resolver.openFileDescriptor(uri, "r") ?: return emptyList()
        val result = mutableListOf<Attachment>()
        try {
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                try {
                    val pages = minOf(renderer.pageCount, 3)
                    for (i in 0 until pages) {
                        renderer.openPage(i).use { page ->
                            val width = 900
                            val height = (width * page.height.toFloat() / page.width)
                                .toInt()
                                .coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val out = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
                                val key = "pdf_${System.nanoTime()}_$i"
                                imageCache.put(
                                    key,
                                    "data:image/jpeg;base64," +
                                        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                                )
                                result += Attachment(
                                    name = "$name · стр.${i + 1}",
                                    mimeType = "image/jpeg",
                                    cacheKey = key
                                )
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                } finally {
                    renderer.close()
                }
            }
        } catch (t: Throwable) {
            // Битый или защищённый PDF — молча пропускаем.
        }
        return result
    }

    private fun isLegacyOffice(mime: String, name: String): Boolean {
        if (mime in setOf("application/msword", "application/vnd.ms-excel")) return true
        return name.substringAfterLast('.', "").lowercase() in setOf("doc", "xls")
    }

    private fun isTextLike(mime: String, name: String): Boolean {
        if (mime.startsWith("text/")) return true
        if (mime in setOf(
                "application/json",
                "application/javascript",
                "application/xml",
                "application/x-yaml",
                "application/x-sh"
            )
        ) {
            return true
        }
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf(
            "py", "kt", "kts", "java", "html", "htm", "css", "js", "ts", "json", "txt", "md",
            "csv", "xml", "yaml", "yml", "gradle", "sh", "toml", "ini", "sql", "c", "cpp", "h",
            "rs", "go", "swift", "php", "rb"
        )
    }

    private fun queryName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    // ---------------- Отправка ----------------

    fun send(text: String) = sendInternal(text)

    private fun sendInternal(text: String) {
        val trimmed = text.trim()
        val snapshot = _state.value
        if (snapshot.isStreaming) return
        if (trimmed.isEmpty() && snapshot.attachments.isEmpty()) return
        val now = System.currentTimeMillis()
        if (trimmed == lastSentText && now - lastSentAt < 2500 && snapshot.attachments.isEmpty()) return
        lastSentText = trimmed
        lastSentAt = now

        val chatId = snapshot.activeChatId ?: return
        val provider = snapshot.provider
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        val model = settings.selectedModel(provider).trim()
        if (apiKey.isEmpty()) {
            _state.update {
                it.copy(error = "Укажите API-ключ в Настройках для ${provider.label}")
            }
            return
        }
        if (baseUrl.isBlank()) {
            _state.update { it.copy(error = "Укажите Base URL для ${provider.label}") }
            return
        }
        if (model.isBlank()) {
            _state.update { it.copy(error = "Выберите модель для ${provider.label}") }
            return
        }
        // Фото убираем из панели ввода и блокируем повторную отправку сразу,
        // до сетевого запроса: разбор изображения может занять секунды.
        beginTurn()
        startTurn(
            chatId = chatId,
            now = now,
            userText = trimmed,
            attachments = snapshot.attachments,
            provider = provider,
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = model,
            insertUser = true
        )
    }

    /** Повторяет последний запрос: ответы после последнего сообщения пользователя отбрасываются. */
    fun regenerate() {
        val snapshot = _state.value
        if (snapshot.isStreaming) return
        val chatId = snapshot.activeChatId ?: return
        val provider = snapshot.provider
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        val model = settings.selectedModel(provider).trim()
        if (apiKey.isEmpty() || baseUrl.isBlank() || model.isBlank()) {
            _state.update {
                it.copy(error = "Для перегенерации нужны API-ключ, Base URL и модель (${provider.label})")
            }
            return
        }
        beginTurn()
        startTurn(
            chatId = chatId,
            now = System.currentTimeMillis(),
            userText = "",
            attachments = emptyList(),
            provider = provider,
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = model,
            insertUser = false
        )
    }

    /** Старт хода: чистая лента стрима, сброс вложений и защита от двойной отправки. */
    private fun beginTurn() {
        voiceStreamer.reset()
        // Новый раунд: субтитры и озвучка прошлого ответа больше не принимаются.
        voiceRound++
        _state.update {
            it.copy(
                voiceRoundId = voiceRound,
                attachments = emptyList(),
                isStreaming = true,
                error = null,
                status = "Подключение…",
                streamingText = "",
                streamingReasoning = "",
                streamingTools = emptyList(),
                agentStage = "Думаю…",
                agentStartedAt = System.currentTimeMillis(),
                agentElapsedMs = 0L,
                agentActions = emptyList(),
                approval = null,
                // Старая панель субагентов не должна зависать над новым ответом.
                subagents = null
            )
        }
    }

    private fun startTurn(
        chatId: Long,
        now: Long,
        userText: String,
        attachments: List<Attachment>,
        provider: ProviderProfile,
        baseUrl: String,
        apiKey: String,
        model: String,
        insertUser: Boolean
    ) {
        val projectName = _state.value.projectName
        val voiceTurn = _state.value.voiceMode
        partialAnswer.clear()
        streamJob = viewModelScope.launch {
            if (_state.value.contextPercent >= AUTO_COMPRESS_THRESHOLD) {
                _state.update { it.copy(status = "Контекст заполнен · автоматическое сжатие…") }
                if (!compressContextInternal()) {
                    _state.update { it.copy(isStreaming = false, status = null) }
                    return@launch
                }
            }
            val imagePayloads = attachments.mapNotNull { attachment ->
                attachment.cacheKey?.let { key -> imageCache.get(key)?.let { key to it } }
            }.toMap()
            if (insertUser) {
                // Фото всегда уходит выбранной модели напрямую; офлайн OCR включается
                // только если провайдер ответил 400 «изображения не поддерживаются».
                val userContent = buildUserContent(userText, attachments, imagePayloads)
                db.messageDao().insertMessage(
                    MessageEntity(chatId = chatId, role = "user", content = userContent, createdAt = now)
                )
                // Кэш подготовленных base64 больше не нужен: payload уже в сообщении.
                imageCache.removeAll(imagePayloads.keys)
                val currentTitle = _state.value.activeChatTitle
                if (currentTitle.isBlank() || currentTitle == "Новый чат") {
                    val title = autoTitleFor(userText, attachments)
                    db.chatDao().updateChat(chatId, title, now)
                    _state.update { it.copy(activeChatTitle = title) }
                }
            } else {
                // Перегенерация: всё после последнего вопроса пользователя отбрасываем.
                val history = db.messageDao().getMessages(chatId)
                val lastUser = history.indexOfLast { it.role == "user" }
                if (lastUser < 0) {
                    _state.update { it.copy(isStreaming = false, status = null) }
                    return@launch
                }
                val tail = history.drop(lastUser + 1)
                if (tail.isNotEmpty()) db.messageDao().deleteMessagesByIds(tail.map { it.id })
            }
            var completed = false
            var subagentRuntime: SubagentRuntime? = null
            var subagentUnavailableReason: String? = null
            try {
                val mounts = ExternalStorage.mounts(getApplication())
                val executor = ToolExecutor(
                    projects.projectDir(projectName),
                    externalStorageRoots(mounts),
                    gitManager(),
                    mounts,
                    getApplication(),
                    voiceMode = _state.value.voiceMode
                )
                val profileText = userText.ifBlank {
                    _state.value.messages.lastOrNull { it.role == MessageRole.USER }?.content.orEmpty()
                }
                val profileAttachments = if (attachments.isNotEmpty()) {
                    attachments.size
                } else if (profileText.contains("\"image_url\"")) {
                    1
                } else {
                    0
                }
                val turnPlan = TurnPlanner.plan(
                    _state.value.thinkingMode,
                    profileText,
                    profileAttachments
                )
                val fullTools = executor.toolDefinitions()
                // Быстро: тяжёлые схемы не отправляются, но интернет-инструменты остаются
                // (фото уходят обычным image_url), иначе модель печатает вызов поиска сырым XML.
                val toolsForTurn = when (turnPlan.toolScope) {
                    ToolScope.FULL -> fullTools
                    ToolScope.NONE -> JSONArray()
                    ToolScope.LIGHT -> JSONArray().apply {
                        for (i in 0 until fullTools.length()) {
                            val item = fullTools.optJSONObject(i) ?: continue
                            val name = item.optJSONObject("function")?.optString("name").orEmpty()
                            if (name in LIGHT_TOOL_NAMES) put(item)
                        }
                    }
                }
                // Субагенты — только в полном доступе и вне голосового чата (никогда в LIGHT).
                val subagentsAvailableForTurn = turnPlan.toolScope == ToolScope.FULL &&
                    _state.value.subagentsEnabled && !_state.value.voiceMode
                if (subagentsAvailableForTurn) {
                    toolsForTurn.put(SubagentTool.definition())
                }
                if (subagentsAvailableForTurn) {
                    val config = resolveSubagentModelConfig()
                    val configError = when {
                        config.model.isBlank() -> "Субагенты: не выбрана модель"
                        config.baseUrl.isBlank() ->
                            "Субагенты: укажите Base URL для ${config.provider.label}"
                        config.apiKey.isBlank() ->
                            "Субагенты: укажите API-ключ для ${config.provider.label}"
                        else -> null
                    }
                    if (configError != null) {
                        subagentUnavailableReason = configError
                    } else {
                        val battery: BatterySnapshot =
                            withContext(Dispatchers.IO) { BatteryGuard.snapshot(getApplication()) }
                        subagentRuntime = SubagentRuntime(
                            gateway = SubagentLlmGateway(
                                llm = llm,
                                baseUrl = config.baseUrl,
                                apiKey = config.apiKey,
                                fastMode = false
                            ),
                            modelId = config.model,
                            toolRunner = { name, arguments ->
                                // Деструктивные команды в субагентах не выполняются:
                                // подтверждение пользователя доступно только главному агенту.
                                if (executor.isDestructive(name, arguments)) {
                                    "Отклонено в субагентах: " +
                                        executor.approvalReason(name, arguments)
                                } else {
                                    withContext(Dispatchers.IO) { executor.execute(name, arguments) }
                                }
                            },
                            battery = battery,
                            projectName = projectName,
                            toolDefinitions = fullTools,
                            onUpdate = { panel ->
                                _state.update { it.copy(subagents = panel) }
                            },
                            lineCountProvider = { path ->
                                val content = projects.readProjectFile(projectName, path) ?: ""
                                if (content.isEmpty()) {
                                    0
                                } else {
                                    content.count { it == '\n' } +
                                        if (content.endsWith("\n")) 0 else 1
                                }
                            },
                            localValidator = { path ->
                                val content = projects.readProjectFile(projectName, path)
                                if (content == null) {
                                    SyntaxCheckResult(
                                        false,
                                        path,
                                        message = "Файл не найден: $path"
                                    )
                                } else {
                                    LocalSyntaxValidator.validate(path, content)
                                }
                            },
                            fileReader = { path ->
                                projects.readProjectFile(projectName, path)
                            }
                        )
                    }
                } else {
                    subagentUnavailableReason = if (!_state.value.subagentsEnabled) {
                        "Субагенты отключены в настройках/чипе"
                    } else {
                        "Субагенты недоступны в этом режиме"
                    }
                }
                // MCP-инструменты фиксируются на старт хода и идут только в Deep/FULL:
                // в Fast их описания сломали бы Prefix Cache и быстрый ответ.
                val mcpSession = if (turnPlan.toolScope == ToolScope.FULL) {
                    mcp.openSession(db.mcpServerDao().getEnabled())
                } else {
                    McpSession()
                }
                val mcpToolsJson = mcpSession.toolDefinitions()
                for (index in 0 until mcpToolsJson.length()) {
                    mcpToolsJson.optJSONObject(index)?.let { toolsForTurn.put(it) }
                }
                // В голосовом чате карточки ask_user нет — не даём модели зависнуть на вопросе.
                if (_state.value.voiceMode) {
                    for (index in toolsForTurn.length() - 1 downTo 0) {
                        val name = toolsForTurn.optJSONObject(index)
                            ?.optJSONObject("function")?.optString("name").orEmpty()
                        if (name == ASK_USER_TOOL) toolsForTurn.remove(index)
                    }
                }
                var rounds = 0
                var announcedVoiceSearch = false
                val loopGuard = ToolLoopGuard()
                val completedCalls = mutableSetOf<String>()
                var needsFinalAnswer = true
                var ocrFallbackDone = false
                while (rounds < MAX_TOOL_ITERATIONS) {
                    val history = db.messageDao().getMessages(chatId)
                    val payload = buildMessagesJson(history, projectName, turnPlan.toolScope, turnPlan.complexity)
                    updateContextLayers(history, turnPlan.toolScope, toolsForTurn, mcpToolsJson, turnPlan.complexity)
                    val toolAcc = sortedMapOf<Int, MutableToolCall>()
                    val textBuf = SanitizedBuffer()
                    val reasonBuf = SanitizedBuffer()
                    var roundToolMs = 0L
                    var roundToolCalls = 0
                    var roundToolFailures = 0

                    val requestStartedAt = System.currentTimeMillis()
                    val layersSnapshot = encodeContextLayers(
                        _state.value.contextLayers.map { it.id.name to it.tokens }
                    )
                    val telemetry = RequestTelemetryCollector(chatId, provider.id, model, requestStartedAt)
                    val result = runWithRetry(
                        baseUrl, apiKey, model, payload, toolsForTurn, turnPlan.reasoningEffort,
                        fastMode = _state.value.voiceMode,
                        chatId = chatId
                    ) { chunk ->
                        telemetry.onChunk(chunk, System.currentTimeMillis())
                        applyUsageChunk(chunk)
                        var nextText: String? = null
                        var nextReasoning: String? = null
                        var nextStage: String? = null
                        var nextLiveCost: Double? = null
                        chunk.content?.let {
                            textBuf.append(it)
                            partialAnswer.append(it)
                            if (_state.value.voiceMode) {
                                voiceStreamer.append(it) { sentence ->
                                    _voiceReplies.tryEmit(VoiceReplyEvent.Say(sentence, voiceRound))
                                }
                            }
                            nextStage = when {
                                it.contains("```") -> "Пишу код…"
                                _state.value.agentStage == "Думаю…" -> "Размышление завершено"
                                else -> _state.value.agentStage
                            }
                            nextText = WebSearchTagParser.stripForDisplay(textBuf.toString())
                            nextLiveCost = liveCostFor(textBuf.length)
                        }
                        chunk.reasoning?.let {
                            reasonBuf.append(it)
                            nextReasoning = WebSearchTagParser.stripForDisplay(reasonBuf.toString())
                            nextStage = "Думаю…"
                        }
                        // Одна эмиссия StateFlow на батч вместо двух-трёх (текст + reasoning + стоимость).
                        if (nextText != null || nextReasoning != null) {
                            _state.update { st ->
                                st.copy(
                                    streamingText = nextText ?: st.streamingText,
                                    streamingReasoning = nextReasoning ?: st.streamingReasoning,
                                    agentStage = nextStage ?: st.agentStage,
                                    liveCostUsd = nextLiveCost ?: st.liveCostUsd
                                )
                            }
                        }
                        chunk.toolCall?.let { delta ->
                            val acc = toolAcc.getOrPut(delta.index) { MutableToolCall(delta.index) }
                            delta.id?.let { acc.id = it }
                            delta.name?.let { acc.name = it }
                            delta.arguments?.let { acc.arguments.append(it) }
                            _state.update { st ->
                                st.copy(
                                    streamingTools = toolAcc.values.map { t ->
                                        ToolCard(t.index, t.name ?: "tool", t.arguments.toString())
                                    }
                                )
                            }
                        }
                    }
                    val roundApiMs = System.currentTimeMillis() - requestStartedAt
                    if (result.isFailure) {
                        recordTelemetry(
                            telemetry.finish(
                                now = System.currentTimeMillis(),
                                apiMs = roundApiMs,
                                toolMs = 0,
                                toolCalls = 0,
                                toolFailures = 0,
                                status = "error",
                                contextLayers = layersSnapshot
                            )
                        )
                        val error = result.exceptionOrNull() ?: IllegalStateException("Ошибка запроса")
                        val http = error as? LlmHttpException
                        if (!ocrFallbackDone && http != null &&
                            ImageFallbackPolicy.shouldUseOcr(http.code, http.message) &&
                            replaceLastUserImageWithOcr(chatId)
                        ) {
                            ocrFallbackDone = true
                            _state.update {
                                it.copy(
                                    status = "Модель не приняла фото · офлайн OCR…",
                                    streamingText = "",
                                    streamingReasoning = ""
                                )
                            }
                            continue
                        }
                        throw error
                    }
                    if (_state.value.voiceMode) {
                        voiceStreamer.flush { sentence ->
                            _voiceReplies.tryEmit(VoiceReplyEvent.Say(sentence, voiceRound))
                        }
                    }

                    // Не исполняем call с битым/пустым JSON-аргументами. Повторы
                    // контролирует ToolLoopGuard: успешный вызов не повторяется,
                    // упавший — может быть повторён один раз, после двух ошибок блокируется.
                    val nativeCalls = toolAcc.values.mapNotNull { t ->
                        val name = t.name ?: return@mapNotNull null
                        val args = t.arguments.toString().trim().ifBlank { "{}" }
                        if (runCatching { JSONObject(args) }.isFailure) return@mapNotNull null
                        ToolCallRequest(t.id ?: "call_${t.index}", name, args)
                    }
                    // Модель напечатала вызов поиска сырым XML вместо JSON tool_calls:
                    // вынимаем запросы, выполняем их настоящим web_search и вырезаем теги.
                    val contentParsed = WebSearchTagParser.parse(textBuf.toString())
                    val reasoningParsed = WebSearchTagParser.parse(reasonBuf.toString())
                    val xmlQueries = if (turnPlan.toolScope.sendsWebSearch) {
                        (contentParsed.queries + reasoningParsed.queries)
                            .distinctBy { it.lowercase() }
                            .take(MAX_XML_WEB_SEARCH_CALLS)
                    } else {
                        emptyList()
                    }
                    val xmlCalls = xmlQueries.mapIndexed { index, query ->
                        ToolCallRequest(
                            "call_xml_${rounds}_$index",
                            "web_search",
                            JSONObject().put("query", query).toString()
                        )
                    }
                    val calls = nativeCalls + xmlCalls
                    val toolCallsJson = if (calls.isEmpty()) null else JSONArray().apply {
                        calls.forEach { call ->
                            put(
                                JSONObject().apply {
                                    put("id", call.id)
                                    put("type", "function")
                                    put(
                                        "function",
                                        JSONObject().apply {
                                            put("name", call.name)
                                            put("arguments", call.arguments)
                                        }
                                    )
                                }
                            )
                        }
                    }.toString()
                    val assistantText = contentParsed.text.trim()
                    val assistantReasoning = reasoningParsed.text.trim()
                    if (calls.isNotEmpty() || assistantText.isNotBlank() || assistantReasoning.isNotBlank()) {
                        db.messageDao().insertMessage(
                            MessageEntity(
                                chatId = chatId,
                                role = "assistant",
                                content = assistantText,
                                reasoning = assistantReasoning,
                                toolCallsJson = toolCallsJson,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        // Текст этого раунда уже в чате: при перебивании дубля не будет.
                        partialAnswer.clear()
                    }
                    if (calls.isEmpty()) {
                        // Финальный текст уже есть — завершающий запрос не нужен.
                        needsFinalAnswer = assistantText.isBlank()
                        recordTelemetry(
                            telemetry.finish(
                                now = System.currentTimeMillis(),
                                apiMs = roundApiMs,
                                toolMs = roundToolMs,
                                toolCalls = roundToolCalls,
                                toolFailures = roundToolFailures,
                                contextLayers = layersSnapshot
                            )
                        )
                        break
                    }

                    // Несколько вызовов spawn_subagent в одном ответе модели запускаются
                    // параллельно (общий Semaphore(3) внутри SubagentRuntime); результаты
                    // затем вставляются в историю в исходном порядке вызовов.
                    val subagentResults = java.util.Collections.synchronizedMap(mutableMapOf<String, String>())
                    val subagentCalls = calls.filter { it.name == SubagentTool.NAME }
                    if (subagentCalls.isNotEmpty()) {
                        coroutineScope {
                            subagentCalls.forEach { call ->
                                launch {
                                    subagentResults[call.id] = runSubagentTool(
                                        arguments = call.arguments,
                                        runtime = subagentRuntime,
                                        unavailableReason = subagentUnavailableReason
                                    )
                                }
                            }
                        }
                    }
                    for (call in calls) {
                        val voiceTurn = _state.value.voiceMode
                        _state.update { st ->
                            st.copy(
                                status = if (voiceTurn) voiceStatusFor(call.name) else "Инструмент: ${call.name}",
                                agentStage = stageForTool(call.name)
                            )
                        }
                        // Голосом предупреждаем один раз за ход, чтобы не было тишины.
                        if (voiceTurn && call.name == "web_search" && !announcedVoiceSearch) {
                            announcedVoiceSearch = true
                            _voiceReplies.tryEmit(VoiceReplyEvent.Say("Секунду, гляну новости.", voiceRound))
                        }
                        roundToolCalls++
                        val callKey = loopGuard.key(call.name, call.arguments)
                        val blocked = loopGuard.isBlocked(call.name, call.arguments)
                        val alreadyCompleted = callKey in completedCalls
                        val toolResult: String = when {
                            blocked -> ToolLoopGuard.BLOCKED_MESSAGE
                            alreadyCompleted ->
                                "Повторный вызов уже выполнен в этом ходе. Используй полученный ранее результат."
                            call.name == ASK_USER_TOOL -> handleAskUser(call)
                            call.name == SubagentTool.NAME ->
                                subagentResults[call.id] ?: runSubagentTool(
                                    arguments = call.arguments,
                                    runtime = subagentRuntime,
                                    unavailableReason = subagentUnavailableReason
                                )
                            else -> {
                                val mcpTool = mcpSession.byName[call.name]
                                val approved = if (mcpTool != null) {
                                    awaitMcpApproval(mcpTool, call.arguments)
                                } else {
                                    awaitApproval(call.name, call.arguments, executor)
                                }
                                if (!approved) {
                                    "Отклонено пользователем"
                                } else {
                                    val toolStartedAt = System.currentTimeMillis()
                                    val runTool: suspend () -> String = {
                                        withContext(Dispatchers.IO) {
                                            if (mcpTool != null) {
                                                mcp.callTool(
                                                    mcpTool.server,
                                                    mcpSession.sessionIds[mcpTool.server.id],
                                                    mcpTool.toolName,
                                                    call.arguments
                                                )
                                            } else {
                                                executor.execute(call.name, call.arguments)
                                            }
                                        }
                                    }
                                    // Голосовой чат: сетевой инструмент не держит ответ дольше 15 с.
                                    val networkTool = mcpTool != null ||
                                        call.name == "web_search" || call.name == "fetch_url"
                                    val executed = if (_state.value.voiceMode && networkTool) {
                                        val task = viewModelScope.async(Dispatchers.IO) { runTool() }
                                        withTimeoutOrNull(VOICE_TOOL_TIMEOUT_MS) { task.await() }
                                            ?: "Инструмент не ответил за 15 с · отвечаю без него"
                                    } else {
                                        runTool()
                                    }
                                    roundToolMs += System.currentTimeMillis() - toolStartedAt
                                    executed
                                }
                            }
                        }
                        if (!blocked && !alreadyCompleted) {
                            loopGuard.record(call.name, call.arguments, toolResult)
                            if (ToolLoopGuard.isToolFailure(toolResult)) {
                                roundToolFailures++
                            } else {
                                completedCalls.add(callKey)
                            }
                            val decision = loopGuard.observe(call.name, call.arguments, toolResult)
                            if (decision is LoopGuardDecision.Pause) {
                                // В голосовом чате нет карточки паузы: не подвешиваем ход.
                                val action =
                                    if (_state.value.voiceMode) LoopGuardAction.CONTINUE
                                    else awaitLoopGuardPause(decision)
                                if (action != LoopGuardAction.CONTINUE) {
                                    recordTelemetry(
                                        telemetry.finish(
                                            now = System.currentTimeMillis(),
                                            apiMs = roundApiMs,
                                            toolMs = roundToolMs,
                                            toolCalls = roundToolCalls,
                                            toolFailures = roundToolFailures,
                                            status = "paused",
                                            contextLayers = layersSnapshot
                                        )
                                    )
                                    _state.update { it.copy(status = null) }
                                    return@launch
                                }
                                // «Продолжить ещё 3 попытки»: окно и счётчики обнуляются.
                                loopGuard.reset()
                            }
                        }
                        db.messageDao().insertMessage(
                            MessageEntity(
                                chatId = chatId,
                                role = "tool",
                                content = toolResult,
                                toolName = call.name,
                                toolArgs = call.arguments,
                                toolResult = toolResult,
                                toolCallId = call.id,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        _state.update { st ->
                            st.copy(
                                agentActions = st.agentActions + AgentAction(
                                    name = call.name,
                                    arguments = call.arguments,
                                    result = toolResult.take(4000),
                                    ok = !blocked && !alreadyCompleted &&
                                        !ToolLoopGuard.isToolFailure(toolResult)
                                )
                            )
                        }
                        // В голосовом чате не задерживаем разговор: карточку и так видно.
                        delay(if (_state.value.voiceMode) 250L else 1600L)
                    }
                    recordTelemetry(
                        telemetry.finish(
                            now = System.currentTimeMillis(),
                            apiMs = roundApiMs,
                            toolMs = roundToolMs,
                            toolCalls = roundToolCalls,
                            toolFailures = roundToolFailures,
                            contextLayers = layersSnapshot
                        )
                    )
                    rounds++
                    _state.update {
                        it.copy(
                            streamingText = "",
                            streamingReasoning = "",
                            streamingTools = emptyList(),
                            status = "Продолжение…"
                        )
                    }
                    delay(if (_state.value.voiceMode) 150L else 1600L)
                }
                if (needsFinalAnswer) {
                    // Лимит раундов исчерпан (или модель замолчала): один запрос
                    // без инструментов, чтобы пользователь гарантированно получил текст.
                    _state.update { it.copy(status = "Формирую итоговый ответ…") }
                    val history = db.messageDao().getMessages(chatId)
                    val payload = buildMessagesJson(history, projectName, ToolScope.NONE, turnPlan.complexity)
                    val finalText = SanitizedBuffer()
                    val finalReason = SanitizedBuffer()
                    val finalStartedAt = System.currentTimeMillis()
                    val finalLayersSnapshot = encodeContextLayers(
                        _state.value.contextLayers.map { it.id.name to it.tokens }
                    )
                    val finalTelemetry = RequestTelemetryCollector(chatId, provider.id, model, finalStartedAt)
                    // tools = emptyList(): провайдер не получает описаний инструментов.
                    val result = runWithRetry(
                        baseUrl, apiKey, model, payload, JSONArray(), null,
                        fastMode = _state.value.voiceMode,
                        chatId = chatId
                    ) { chunk ->
                        finalTelemetry.onChunk(chunk, System.currentTimeMillis())
                        applyUsageChunk(chunk)
                        var nextText: String? = null
                        var nextReasoning: String? = null
                        var nextLiveCost: Double? = null
                        chunk.content?.let {
                            finalText.append(it)
                            partialAnswer.append(it)
                            if (_state.value.voiceMode) {
                                voiceStreamer.append(it) { sentence ->
                                    _voiceReplies.tryEmit(VoiceReplyEvent.Say(sentence, voiceRound))
                                }
                            }
                            nextText = WebSearchTagParser.stripForDisplay(finalText.toString())
                            nextLiveCost = liveCostFor(finalText.length)
                        }
                        chunk.reasoning?.let {
                            finalReason.append(it)
                            nextReasoning = WebSearchTagParser.stripForDisplay(finalReason.toString())
                        }
                        if (nextText != null || nextReasoning != null) {
                            _state.update { st ->
                                st.copy(
                                    streamingText = nextText ?: st.streamingText,
                                    streamingReasoning = nextReasoning ?: st.streamingReasoning,
                                    liveCostUsd = nextLiveCost ?: st.liveCostUsd
                                )
                            }
                        }
                    }
                    recordTelemetry(
                        finalTelemetry.finish(
                            now = System.currentTimeMillis(),
                            apiMs = System.currentTimeMillis() - finalStartedAt,
                            toolMs = 0,
                            toolCalls = 0,
                            toolFailures = 0,
                            status = if (result.isFailure) "error" else "ok",
                            contextLayers = finalLayersSnapshot
                        )
                    )
                    if (result.isFailure) {
                        throw result.exceptionOrNull() ?: IllegalStateException("Ошибка запроса")
                    }
                    if (_state.value.voiceMode) {
                        voiceStreamer.flush { sentence ->
                            _voiceReplies.tryEmit(VoiceReplyEvent.Say(sentence, voiceRound))
                        }
                    }
                    val answer = WebSearchTagParser.parse(finalText.toString()).text.trim().ifBlank {
                        "Готово. Внешний ресурс оказался недоступен, поэтому задача решена " +
                            "на основе уже имеющихся данных."
                    }
                    db.messageDao().insertMessage(
                        MessageEntity(
                            chatId = chatId,
                            role = "assistant",
                            content = answer,
                            reasoning = WebSearchTagParser.parse(finalReason.toString()).text.trim(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    partialAnswer.clear()
                }
                _state.update { it.copy(status = null) }
                completed = true
            } catch (e: CircuitOpenException) {
                _state.update {
                    it.copy(error = "Защита аккаунта: серия ошибок провайдера. Повторите через ${(e.remainingMs / 1000) + 1} с.")
                }
            } catch (e: LlmHttpException) {
                _state.update { it.copy(error = friendlyError(e)) }
            } catch (e: CancellationException) {
                // остановлено пользователем
            } catch (e: Exception) {
                _state.update { it.copy(error = "Ошибка: ${e.message ?: e.javaClass.simpleName}") }
            } finally {
                // Панель субагентов завершается ровно один раз за ход: отмена
                // помечает зависшие RUNNING как «Остановлено» и снимает active.
                subagentRuntime?.finishTurn(cancelled = !completed)
                // Перебили жучка посреди ответа или сеть оборвалась: недописанный текст
                // всё равно сохраняется в чат, чтобы его можно было перегенерировать.
                if (!completed && partialAnswer.isNotBlank()) {
                    val text = partialAnswer.toString().trim()
                    partialAnswer.clear()
                    withContext(NonCancellable) {
                        runCatching {
                            db.messageDao().insertMessage(
                                MessageEntity(
                                    chatId = chatId,
                                    role = "assistant",
                                    content = "$text\n\n… ответ прерван",
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }
                partialAnswer.clear()
                val startedAt = _state.value.agentStartedAt
                _state.update {
                    it.copy(
                        isStreaming = false,
                        status = null,
                        streamingText = "",
                        streamingReasoning = "",
                        streamingTools = emptyList(),
                        approval = null,
                        liveCostUsd = 0.0,
                        agentStage = if (it.agentActions.isEmpty()) "" else "Готово",
                        agentElapsedMs = if (startedAt > 0) {
                            System.currentTimeMillis() - startedAt
                        } else {
                            it.agentElapsedMs
                        }
                    )
                }
                approvalDeferred = null
                refreshProjectFiles()
                // Голосовой чат: сообщаем, что поток фраз закончился (или был перебит).
                if (_state.value.voiceMode) {
                    if (completed && isActive) {
                        voiceStreamer.flush { sentence ->
                            _voiceReplies.tryEmit(VoiceReplyEvent.Say(sentence, voiceRound))
                        }
                        _voiceReplies.tryEmit(VoiceReplyEvent.Done(voiceRound))
                    } else {
                        _voiceReplies.tryEmit(VoiceReplyEvent.Cancelled(voiceRound))
                    }
                }
            }
        }
    }

    /**
     * Вызов spawn_subagent из главного агента: разбор аргументов, запуск
     * субагентов через [SubagentRuntime] и сжатый текст результата для модели.
     */
    private suspend fun runSubagentTool(
        arguments: String,
        runtime: SubagentRuntime?,
        unavailableReason: String?
    ): String {
        if (!_state.value.subagentsEnabled) {
            return "Субагенты отключены в настройках/чипе"
        }
        if (runtime == null) {
            return unavailableReason ?: "Субагенты недоступны в этом режиме"
        }
        val calls = try {
            SubagentTool.parse(arguments)
        } catch (e: IllegalArgumentException) {
            return e.message ?: "spawn_subagent: некорректные аргументы"
        }
        return try {
            val results = runtime.run(calls)
            formatSubagentResults(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Ошибка субагентов: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    /** Сжатая сводка по результатам субагентов для главного агента. */
    private fun formatSubagentResults(results: List<SubagentCallResult>): String {
        if (results.isEmpty()) return "Субагенты: нет результатов"
        return results.joinToString("\n\n") { result ->
            val elapsed = String.format(Locale.US, "%.1fс", result.elapsedMs / 1000.0)
            val status = if (result.ok) "OK" else "ОШИБКА"
            val header = "[${result.role.label}] $status · $elapsed"
            val body = if (result.ok) {
                result.summary.trim()
            } else {
                result.error.orEmpty().ifBlank { result.summary }.trim()
            }
            val files = if (result.files.isNotEmpty()) {
                "Файлы: " + result.files.joinToString(", ") { file ->
                    if (file.lines > 0) {
                        "${file.path} (${file.lines} ${russianLinesWord(file.lines)})"
                    } else {
                        file.path
                    }
                }
            } else {
                ""
            }
            listOf(header, body.take(3500), files)
                .filter { it.isNotBlank() }
                .joinToString("\n")
        }
    }

    fun stop() {
        llm.cancel()
        streamJob?.cancel()
        streamJob = null
        voiceStreamer.reset()
        // Перебивание: номер раунда растёт, запоздавшие токены старого ответа отбрасываются.
        voiceRound++
        if (_state.value.voiceMode) {
            _voiceReplies.tryEmit(VoiceReplyEvent.Cancelled(voiceRound))
        }
        approvalDeferred?.cancel()
        approvalDeferred = null
        askUserDeferred?.cancel()
        askUserDeferred = null
        loopGuardDeferred?.cancel()
        loopGuardDeferred = null
        _state.update {
            it.copy(
                isStreaming = false,
                status = null,
                approval = null,
                askUser = null,
                loopGuardPause = null,
                streamingText = "",
                voiceRoundId = voiceRound,
                subagents = it.subagents?.copy(active = false)
            )
        }
    }

    /**
     * Голосовой экран снова слушает: старые субтитры мгновенно очищаются,
     * а запоздавшие события прошлого раунда гарантированно отбрасываются.
     */
    fun resetVoiceRound() {
        voiceRound++
        _state.update { it.copy(voiceRoundId = voiceRound, streamingText = "") }
    }

    /** Заголовок нового чата: первые 1–4 слова запроса без служебных тегов и markdown. */
    private fun autoTitleFor(text: String, attachments: List<Attachment>): String {
        val cleaned = text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\[[^\\]]*]"), " ")
            .replace(Regex("[#*_>`~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return attachments.firstOrNull()?.name ?: "Вложение"
        val words = cleaned.split(' ').filter { it.isNotBlank() }.take(4)
        val title = words.joinToString(" ").take(60)
        return title.replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase() else char.toString()
        }
    }

    private fun stageForTool(name: String): String = when {
        name.startsWith("git_") -> "Работаю с Git…"
        name == "run_shell" -> "Выполняю команду…"
        name == "run_termux" -> "Запускаю в Termux…"
        name == "search_text" -> "Ищу по проекту…"
        name == "read_file" || name == "list_files" -> "Читаю файлы…"
        name == "write_file" || name == "edit_file" || name == "delete_file" -> "Пишу код…"
        else -> "Работаю с инструментом…"
    }

    // ---------------- Сжатие контекста ----------------

    fun compressContext() {
        viewModelScope.launch { compressContextInternal() }
    }

    private suspend fun compressContextInternal(): Boolean {
        val snapshot = _state.value
        if (snapshot.isCompressing || snapshot.isStreaming) return false
        val chatId = snapshot.activeChatId ?: return false
        val provider = snapshot.provider
        val apiKey = settings.apiKey(provider).trim()
        val baseUrl = settings.baseUrl(provider).trim()
        val model = settings.selectedModel(provider).trim()
        if (apiKey.isEmpty() || baseUrl.isBlank() || model.isBlank()) {
            _state.update {
                it.copy(error = "Для сжатия контекста нужны API-ключ, Base URL и модель (${provider.label})")
            }
            return false
        }

        val all = db.messageDao().getMessages(chatId)
        if (all.size <= KEEP_LAST_MESSAGES + 1) {
            _state.update { it.copy(notice = "История ещё небольшая — сжимать нечего") }
            return true
        }
        var keepFrom = (all.size - KEEP_LAST_MESSAGES).coerceAtLeast(0)
        // Не разрываем пару assistant(tool_calls) + tool-результаты на границе сжатия.
        while (keepFrom > 0 && all[keepFrom].role == "tool") keepFrom--
        val toCompress = all.take(keepFrom)
        if (toCompress.isEmpty()) {
            _state.update { it.copy(notice = "История ещё небольшая — сжимать нечего") }
            return true
        }

        _state.update { it.copy(isCompressing = true, status = "Сжатие контекста…", error = null) }
        return try {
            val transcript = toCompress.joinToString("\n\n") { message ->
                val role = when (message.role) {
                    "user" -> "Пользователь"
                    "assistant" -> "Falke"
                    "tool" -> "Инструмент ${message.toolName ?: ""}"
                    "summary" -> "Сводка"
                    else -> message.role
                }
                buildString {
                    append("[").append(role).append("]\n")
                    append(message.content.take(4000))
                    if (message.reasoning.isNotBlank()) {
                        append("\nРассуждения: ").append(message.reasoning.take(600))
                    }
                    if (!message.toolResult.isNullOrBlank()) {
                        append("\nРезультат инструмента: ").append(message.toolResult.take(800))
                    }
                }
            }
            val instruction =
                "Сожми историю диалога разработчика в компактную техническую сводку. Сохрани архитектуру " +
                    "проекта, созданные и изменённые файлы (пути), ключевые решения, открытые задачи, " +
                    "используемые технологии и важные детали окружения. Убери воду, повторы и полные " +
                    "листинги кода. Пиши по-русски, структурированно, максимум 900 слов."
            val payload = JSONArray().apply {
                put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", instruction + "\n\nИСТОРИЯ:\n" + transcript.take(60_000))
                    }
                )
            }
            val summary = StringBuilder()
            val result = runWithRetry(
                baseUrl, apiKey, model, payload, null, null, chatId = chatId
            ) { chunk ->
                chunk.content?.let { summary.append(it) }
            }
            if (result.isFailure) {
                throw result.exceptionOrNull() ?: IllegalStateException("Ошибка сжатия")
            }
            val summaryText = summary.toString().trim()
            if (summaryText.isEmpty()) {
                throw IllegalStateException("Провайдер вернул пустую сводку")
            }
            db.messageDao().insertMessage(
                MessageEntity(
                    chatId = chatId,
                    role = "summary",
                    content = summaryText,
                    createdAt = toCompress.first().createdAt - 1
                )
            )
            db.messageDao().deleteMessagesByIds(toCompress.map { it.id })
            // usage относится к несжатой истории — сбрасываем и сразу показываем
            // реальный размер после сжатия, не дожидаясь наблюдателя базы.
            lastApiUsageTokens = null
            val remainingTokens = estimateTokens(db.messageDao().getMessages(chatId))
            _state.update {
                it.copy(
                    notice = "Контекст сжат: ${toCompress.size} сообщений → сводка (${summaryText.length} символов)",
                    contextTokens = remainingTokens,
                    contextPercent = contextPercentFor(remainingTokens, it.contextLimit)
                )
            }
            true
        } catch (e: CircuitOpenException) {
            _state.update {
                it.copy(error = "Защита аккаунта: серия ошибок. Повторите через ${(e.remainingMs / 1000) + 1} с.")
            }
            false
        } catch (e: LlmHttpException) {
            _state.update { it.copy(error = friendlyError(e)) }
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = "Не удалось сжать контекст: ${e.message ?: e.javaClass.simpleName}") }
            false
        } finally {
            _state.update { it.copy(isCompressing = false, status = null) }
        }
    }

    private suspend fun runWithRetry(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: JSONArray,
        tools: JSONArray?,
        reasoningEffort: String?,
        /** Голосовой чат: без долгих повторов и с коротким таймаутом первого токена. */
        fastMode: Boolean = false,
        /** ID чата для стабильного prompt_cache_key. */
        chatId: Long? = null,
        onChunk: (StreamChunk) -> Unit
    ): Result<Unit> {
        val delays = if (fastMode) emptyList() else listOf(2_000L, 5_000L, 12_000L)
        var attempt = 0
        // Модель, единожды ответившая 400 на reasoning_effort, больше его не получает.
        var effort = if (model in reasoningUnsupportedModels) null else reasoningEffort
        // OpenCode-style prompt cache: стабильный ключ сессии + ephemeral breakpoints.
        // Если провайдер отверг разметку кэша (400), один раз повторяем без неё.
        var promptCacheEnabled = true
        while (true) {
            gate.acquire()
            var emitted = false
            val result = llm.streamChat(
                baseUrl = baseUrl,
                apiKey = apiKey,
                model = model,
                messages = messages,
                tools = tools,
                reasoningEffort = effort,
                fastMode = fastMode,
                promptCacheKey = if (promptCacheEnabled) {
                    com.example.subq_code.data.PromptCachePolicy.sessionCacheKey(chatId)
                } else {
                    null
                },
                promptCacheBreakpoints = promptCacheEnabled
            ) { chunk ->
                emitted = true
                onChunk(chunk)
            }
            if (result.isSuccess) {
                gate.onSuccess()
                return result
            }
            val error = result.exceptionOrNull()
            val http = error as? LlmHttpException
            gate.onFailure()
            if (http != null && effort != null &&
                ReasoningEffortPolicy.isUnsupported(http.code, http.message)
            ) {
                reasoningUnsupportedModels += model
                effort = null
                continue
            }
            if (http != null && http.code == 400 && promptCacheEnabled) {
                promptCacheEnabled = false
                continue
            }
            if (http != null && http.retryable && !emitted && attempt < delays.size) {
                val wait = http.retryAfterMs ?: delays[attempt]
                attempt++
                _state.update {
                    it.copy(status = "Провайдер ограничил запросы · пауза ${wait / 1000} с · попытка $attempt/3")
                }
                delay(wait)
                continue
            }
            return result
        }
    }

    /**
     * Собирает содержимое запроса: фото всегда уходит выбранной модели напрямую
     * стандартным мультимодальным content-массивом. Сторонние vision-модели не
     * ищутся и текущий провайдер не подменяется.
     */
    private fun buildUserContent(
        text: String,
        attachments: List<Attachment>,
        imagePayloads: Map<String, String>
    ): String {
        val textFiles = attachments.mapNotNull { attachment ->
            attachment.textContent?.let { content -> attachment.name to content }
        }
        val imageDataUris = attachments.mapNotNull { attachment ->
            attachment.cacheKey?.let { imagePayloads[it] }
        }
        val payload = DirectImagePayloadBuilder.build(text, textFiles, imageDataUris)
        if (!payload.hasImages) return payload.text
        return JSONArray().apply {
            if (payload.text.isNotBlank()) {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", payload.text)
                })
            }
            payload.imageDataUris.forEach { uri ->
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply { put("url", uri) })
                })
            }
        }.toString()
    }

    /**
     * Запасной путь на случай 400 «изображения не поддерживаются»: один раз
     * распознаём фото последнего вопроса офлайн (ML Kit OCR) и заменяем
     * мультимодальное сообщение текстом, чтобы запрос мог пройти.
     */
    private suspend fun replaceLastUserImageWithOcr(chatId: Long): Boolean {
        val lastUser = db.messageDao().getMessages(chatId).lastOrNull { it.role == "user" }
            ?: return false
        val array = runCatching { JSONArray(lastUser.content) }.getOrNull() ?: return false
        val texts = mutableListOf<String>()
        val ocrBlocks = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            when (item.optString("type")) {
                "text" -> item.optString("text").takeIf { it.isNotBlank() }?.let(texts::add)
                "image_url" -> {
                    val url = item.optJSONObject("image_url")?.optString("url").orEmpty()
                    val base64 = url.substringAfter("base64,", "")
                    if (base64.isBlank()) continue
                    val ocr = withContext(Dispatchers.IO) { readWithOcr(base64) }
                    ocrBlocks += if (ocr.isBlank()) {
                        "[Изображение: текст не распознан]"
                    } else {
                        "[Текст с изображения, офлайн OCR]\n$ocr"
                    }
                }
            }
        }
        if (ocrBlocks.isEmpty()) return false
        db.messageDao().updateMessageContent(lastUser.id, (texts + ocrBlocks).joinToString("\n\n"))
        return true
    }

    /**
     * Офлайн OCR ML Kit + Tesseract. ML Kit быстрее и точнее для латиницы, но не
     * знает кириллицу, поэтому русский результат Tesseract имеет приоритет.
     */
    private suspend fun readWithOcr(base64: String): String {
        val bitmap = ImagePreparer.decode(base64) ?: return ""
        return try {
            val mlkit = OcrReader.read(bitmap)
            val tesseract = TesseractOcr.read(getApplication(), bitmap)
            val raw = when {
                tesseract.any { it in '\u0400'..'\u04FF' } -> tesseract
                mlkit.isNotBlank() -> mlkit
                else -> tesseract
            }
            if (raw.isBlank()) "" else "Офлайн OCR (ML Kit + Tesseract, блоки и строки сохранены):\n$raw"
        } finally {
            bitmap.recycle()
        }
    }

    private fun buildMessagesJson(
        history: List<MessageEntity>,
        projectName: String,
        toolScope: ToolScope? = null,
        complexity: QueryComplexity? = null
    ): JSONArray {
        val array = JSONArray()
        val system = SYSTEM_PROMPT.replace("{project}", projectName).replace("{git_settings}", gitPromptBlock())
        val dateBlock = CurrentDateContext.promptBlock()
        array.put(JSONObject().apply {
            put("role", "system")
            // Режимная приписка и актуальная дата стоят в самом конце: статичный префикс
            // не меняется и по-прежнему попадает в Prefix Cache.
            put(
                "content",
                if (toolScope == null) {
                    system + "\n\n" + dateBlock
                } else {
                    val base = system + "\n\n" + ThinkingModePrompt.instruction(toolScope, complexity)
                    val withSubagents = if (toolScope == ToolScope.FULL &&
                        _state.value.subagentsEnabled &&
                        !_state.value.voiceMode
                    ) {
                        base + "\n\n" + SubagentPrompts.MAIN_AGENT_INSTRUCTION
                    } else {
                        base
                    }
                    withSubagents + "\n\n" + dateBlock
                }
            )
        })
        history.filter { it.role == "summary" }.forEach { summary ->
            array.put(JSONObject().apply {
                put("role", "system")
                put("content", "Сводка предыдущей части диалога:\n${summary.content}")
            })
        }
        if (_state.value.voiceMode) {
            array.put(JSONObject().apply {
                put("role", "system")
                put("content", VOICE_MODE_INSTRUCTION)
            })
        }
        history.filter { it.role != "summary" }.forEach { message ->
            array.put(JSONObject().apply {
                when (message.role) {
                    "user" -> {
                        put("role", "user")
                        val parsed = runCatching { JSONArray(message.content) }.getOrNull()
                        if (parsed != null) put("content", parsed) else put("content", message.content)
                    }

                    "assistant" -> {
                        put("role", "assistant")
                        // Сырые XML-теги из истории (от нестандартных моделей) не должны
                        // подсказывать модели повторять их вместо настоящего вызова.
                        put("content", WebSearchTagParser.stripOnly(message.content))
                        message.toolCallsJson?.let { put("tool_calls", JSONArray(it)) }
                    }

                    "tool" -> {
                        put("role", "tool")
                        put("tool_call_id", message.toolCallId ?: "")
                        put("content", message.content)
                    }

                    else -> {
                        put("role", message.role)
                        put("content", message.content)
                    }
                }
            })
        }
        return array
    }

    private fun friendlyError(e: LlmHttpException): String = when (e.code) {
        401, 403 -> "Ключ отклонён провайдером (HTTP ${e.code}). Проверьте API-ключ в настройках."
        429 -> "Лимит запросов провайдера (429). Подождите немного и повторите."
        in 500..599 -> "Провайдер временно недоступен (HTTP ${e.code}). Повторите позже."
        else -> e.message
    }

    private fun MessageEntity.toUi(): UiMessage = UiMessage(
        id = id,
        role = when (role) {
            "user" -> MessageRole.USER
            "tool" -> MessageRole.TOOL
            "summary" -> MessageRole.SUMMARY
            else -> MessageRole.ASSISTANT
        },
        content = content,
        reasoning = reasoning,
        toolName = toolName,
        toolArgs = toolArgs,
        toolResult = toolResult
    )

    private fun estimateTokens(messages: List<MessageEntity>): Int {
        var chars = 0
        var images = 0
        messages.forEach { message ->
            chars += stripImagePayloads(message.content).length + message.reasoning.length +
                (message.toolArgs?.length ?: 0) + (message.toolResult?.length ?: 0)
            // Одно изображение считаем фиксированно, как Vision API, а не по длине base64.
            val dataImages = Regex("data:image/").findAll(message.content).count()
            val urlImages = Regex("\"image_url\"").findAll(message.content).count()
            images += maxOf(dataImages, urlImages)
        }
        return chars / 4 + images * IMAGE_TOKEN_ESTIMATE
    }

    /**
     * Раскладка контекста по слоям для попапа. Оценка по длинам частей
     * запроса; если API уже сообщил точное число prompt-токенов, слои
     * масштабируются под него.
     */
    private fun updateContextLayers(
        history: List<MessageEntity>,
        toolScope: ToolScope?,
        toolsJson: JSONArray?,
        mcpToolsJson: JSONArray? = null,
        complexity: QueryComplexity? = null
    ) {
        var chars = 0
        var images = 0
        history.filter { it.role != "summary" }.forEach { message ->
            chars += stripImagePayloads(message.content).length + message.reasoning.length +
                (message.toolArgs?.length ?: 0) + (message.toolResult?.length ?: 0)
            val dataImages = Regex("data:image/").findAll(message.content).count()
            val urlImages = Regex("\"image_url\"").findAll(message.content).count()
            images += maxOf(dataImages, urlImages)
        }
        val summaryChars = history.filter { it.role == "summary" }.sumOf { it.content.length }
        val gitBlock = gitPromptBlock()
        val systemChars = SYSTEM_PROMPT
            .replace("{project}", _state.value.projectName)
            .replace("{git_settings}", gitBlock)
            .length + CurrentDateContext.promptBlock().length
        val input = ContextLayerInput(
            messagesChars = chars,
            messageImages = images,
            builtinToolsChars = toolsJson?.toString()?.length ?: 0,
            autoMemoryChars = 0,
            systemPromptChars = systemChars,
            skillsModesChars = toolScope?.let { ThinkingModePrompt.instruction(it, complexity).length } ?: 0,
            startupContextChars = summaryChars +
                if (_state.value.voiceMode) VOICE_MODE_INSTRUCTION.length else 0,
            mcpToolsChars = mcpToolsJson?.toString()?.length ?: 0,
            instructionFilesChars = gitBlock.length
        )
        val scaled = lastApiUsageTokens?.let { exact ->
            ContextLayers.scaledTo(ContextLayers.breakdown(input), exact)
        } ?: ContextLayers.breakdown(input)
        _state.update { it.copy(contextLayers = scaled.layers) }
    }

    /**
     * Убирает base64-хвост data:image/...;base64,... из текста сообщения.
     * Кавычки JSON сохраняются, поэтому оставшийся текст остаётся валидным.
     */
    private fun stripImagePayloads(text: String): String {
        if (!text.contains("base64,")) return text
        val sb = StringBuilder(minOf(text.length, 8192))
        var i = 0
        while (i < text.length) {
            val marker = text.indexOf("base64,", i)
            if (marker < 0) {
                sb.append(text, i, text.length)
                break
            }
            val payloadStart = marker + "base64,".length
            sb.append(text, i, payloadStart)
            var j = payloadStart
            // base64-алфавит не содержит кавычек и обратного слэша.
            while (j < text.length && text[j] != '"' && text[j] != '\\') j++
            i = j
        }
        return sb.toString()
    }

    private class MutableToolCall(val index: Int) {
        var id: String? = null
        var name: String? = null
        val arguments = SanitizedBuffer()
    }

    /**
     * Накапливает фрагменты потока, отбрасывая пустые куски и серии "null"
     * (артефакт Android org.json, где JSON null читается как строка "null").
     */
    private class SanitizedBuffer {
        private val sb = StringBuilder()
        private var pendingNulls = 0

        /** Длина без материализации строки: нужна для живой оценки стоимости. */
        val length: Int get() = sb.length

        fun append(part: String?) {
            if (part.isNullOrEmpty()) return
            if (part == "null") {
                pendingNulls++
                return
            }
            releasePending()
            sb.append(part)
        }

        // Одиночный "null" может быть реальным словом модели, серия из двух и
        // более — всегда артефакт JSON null, поэтому её выбрасываем.
        private fun releasePending() {
            if (pendingNulls == 1) sb.append("null")
            pendingNulls = 0
        }

        override fun toString(): String =
            sb.toString() + if (pendingNulls == 1) "null" else ""
    }

    private data class ToolCallRequest(val id: String, val name: String, val arguments: String)

    companion object {
        /** Голосовой режим: потолок одного сетевого инструмента, чтобы ответ не ждался минуту. */
        private const val VOICE_TOOL_TIMEOUT_MS = 15_000L

        /** Статус под жучком, пока инструмент работает в голосовом чате. */
        private fun voiceStatusFor(name: String): String = when (name) {
            "web_search" -> "Ищу свежие новости…"
            "fetch_url" -> "Открываю страницу…"
            "read_file", "list_files", "search_text" -> "Смотрю проект…"
            else -> "Выполняю $name…"
        }

        /** Единый дефолтный проект бренда: с пробелом, без подчёркивания. */
        const val DEFAULT_PROJECT_NAME = "Falke Code"

        /** Старые дефолтные имена, которые вливаются в [DEFAULT_PROJECT_NAME]. */
        val LEGACY_DEFAULT_PROJECTS = listOf(
            "subq-code", "SubQ Code", "SubQ_Code", "Falke_Code", "FalkeCode", "falke-code"
        )

        private const val AUTO_COMPRESS_THRESHOLD = 0.8f
        private const val KEEP_LAST_MESSAGES = 6
        private const val MAX_CHARS_PER_FILE = 40_000
        private const val MAX_ATTACHMENT_CHARS = 120_000

        /** Фиксированная оценка одного изображения (как у реальных Vision API). */
        private const val IMAGE_TOKEN_ESTIMATE = 1200

        /** Сколько последовательных раундов вызовов инструментов допускается в одном ответе. */
        private const val MAX_TOOL_ITERATIONS = 30

        /** Имя нативного инструмента уточнения у пользователя. */
        const val ASK_USER_TOOL = "ask_user"

        /** Телеметрия хранится 30 дней, затем удаляется при следующей записи. */
        private const val TELEMETRY_RETENTION_MS = 30L * 24 * 60 * 60 * 1000

        /** Потолок поисков, вынутых из сырого XML одного ответа модели. */
        private const val MAX_XML_WEB_SEARCH_CALLS = 3

        /** Голосовой режим: ответ будет озвучен, поэтому он короткий и разговорный. */
        private const val VOICE_MODE_INSTRUCTION =
            "Голосовой режим: твой ответ будет озвучен вслух. Отвечай кратко и разговорно " +
                "(1–3 предложения). Без эмодзи и смайликов, без списков со звёздочками, " +
                "без markdown-таблиц и без кода. Если нужен код, назови файл и суть " +
                "изменения одной фразой."

        /**
         * Многошаговые задачи доводятся до конца за один ход: агент не имеет права
         * остановиться, пока не выполнены все пункты задания.
         */
        private const val MULTI_STEP_RULE =
            "ЖЁСТКОЕ ПРАВИЛО О ПОЛНОТЕ: если задача состоит из нескольких пунктов или файлов " +
                "(например, решить 8 задач из методички, создать несколько документов на флешке, " +
                "исправить несколько файлов), КАТЕГОРИЧЕСКИ ЗАПРЕЩЕНО завершать ход и отвечать " +
                "пользователю, пока не выполнены и не сохранены ВСЕ пункты до единого. " +
                "Не останавливайся после первого файла или промежуточного текста: сверься со " +
                "списком пунктов, выполни оставшиеся вызовами инструментов и только потом дай " +
                "итоговый ответ. Если ты уже выдал промежуточный текст, а задача не выполнена, " +
                "продолжай работу до полного завершения."

        private const val SYSTEM_PROMPT =
            "Ты Falke Code — персональный мобильный ИИ-агент разработчика. Работаешь в песочнице проекта " +
                "«{project}» на Android-телефоне, при разрешении пользователя можешь читать и писать внешние " +
                "папки (/storage/emulated/0/Documents, Download, Projects и др.) и USB OTG-флешки, " +
                "подключённые через переходник (/storage/<UUID>/...); список накопителей показывает " +
                "инструмент list_storages. Инструменты: read_file, " +
                "write_file, edit_file, list_files, list_storages, search_text, delete_file, run_shell (shell проекта, " +
                "системные команды заблокированы защитой), run_termux (запуск javac/python/./gradlew test/node на телефоне через Termux), " +
                "web_search и fetch_url (поиск в интернете и чтение сайтов), " +
                "launch_app (открыть приложение на телефоне: app_name — название, query — трек, видео, канал @name, " +
                "адрес или раздел настроек, uri — прямой диплинк tg://, https://, tel:, mailto:) " +
                "и git_init/status/diff/commit/log/push/pull/restore. " +
                "Для учебных практических по Java есть create_netbeans_project(base_dir, project_name, " +
                "package_name?, main_class?, java_code): он создаёт полноценный проект Apache NetBeans " +
                "(Java 8 / Ant) с src, nbproject и build.xml, готовый к запуску по F6. ЖЁСТКОЕ ПРАВИЛО: " +
                "вызывай его ТОЛЬКО когда пользователь прямо просит выполнить практическую или лабораторную " +
                "работу по Java / NetBeans (например: «найди на флешке практическую №13 в Word, прочитай " +
                "задание, сделай отдельную папку со структурой NetBeans и сохрани решение на флешку»); " +
                "НИКОГДА не используй его в обычных диалогах, при создании сайтов, скриптов или " +
                "произвольного кода. " +
                STUDENT_JAVA_STYLE + " " + STUDENT_JAVA8_RULE + " " + TEACHER_TASK_PATTERN + " " +
                DEFENSE_SHEET_RULE +
                " Эти правила стиля, Java 8, шаблон заданий и блок «На защиту» применяй только внутри учебной работы и никогда в обычных ответах. " +
                MULTI_STEP_RULE + " " +
                SubagentPrompts.WEB_APP_STRUCTURE_RULE + " " +
                "{git_settings} " +
                "Всегда указывай пути относительно корня проекта (или абсолютный путь для внешней папки). " +
                "Если пользователь прислал изображение с учебной задачей или примером и просит решение " +
                "текстом, сразу дай понятное текстовое решение и ответ, не подменяя его кодом программы, " +
                "если пользователь не просил написать код. " +
                "Когда просят начертить математический или геометрический чертёж, построить график функции, " +
                "физическую схему, диаграмму или сделать визуальный интерфейс/сайт — всегда генерируй " +
                "самодостаточный блок ```html (или ```svg) с тёмным фоном и аккуратной сеткой, чёткими " +
                "подписями осей, углов и формул, адаптивной вёрсткой и интерактивными элементами, если уместно: " +
                "пользователь откроет его кнопкой «Смотреть ▶» прямо в приложении. " +
                "Отвечай кратко и по делу, код оформляй в ```-блоках. " +
                "Пиши тезисно и структурированно: запрещены длинные самоповторы, пересказ своих же " +
                "мыслей и вода."
    }
}
