package com.example.subq_code.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.subq_code.data.KosarevaCloud
import com.example.subq_code.data.ProjectRepository
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.UpdateChecker
import com.example.subq_code.data.UpdateResult
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlass
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQScrim
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

/** Иконка папки проекта (в material-icons-core её нет, рисуем сами). */
val FolderIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
            lineTo(2f, 18f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(8f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-8f)
            lineToRelative(-2f, -2f)
            close()
        }
    }.build()
}

/** Открывает системные настройки «Доступ ко всем файлам» для приложения. */
private fun openAllFilesSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    runCatching {
        context.startActivity(
            Intent(
                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }.onFailure {
        runCatching {
            context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}

/** Открывает ссылку (страницу релиза или APK) во внешнем браузере. */
private fun openInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Log.w("FalkeUpdate", "Не удалось открыть $url", it)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubQApp(viewModel: ChatViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var showSettings by remember { mutableStateOf(false) }
    var showGithubIssues by remember { mutableStateOf(false) }
    var showFiles by remember { mutableStateOf(false) }
    var showUsage by remember { mutableStateOf(false) }
    // Голосовой чат переживает поворот экрана: иначе Activity пересоздаётся и режим теряется.
    var showVoiceChat by rememberSaveable { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var pickSubagentModel by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<PreviewContent?>(null) }
    val projectDirPath = remember(state.projectName, context) {
        runCatching { ProjectRepository(context).projectDir(state.projectName).absolutePath }.getOrNull()
    }
    var updateDialog by remember { mutableStateOf<UpdateDialogState?>(null) }
    var checkingUpdates by remember { mutableStateOf(false) }
    // Один источник размытия на корень: шапка, приборка и стеклянные меню.
    val hazeState = rememberHazeState()

    // Тихая проверка обновлений при запуске: сеть уходит на IO, ошибки не мешают UI.
    LaunchedEffect(Unit) {
        val result = UpdateChecker.check()
        if (result is UpdateResult.Available) {
            updateDialog = UpdateDialogState.Available(result.update)
        }
    }

    LaunchedEffect(showVoiceChat) {
        viewModel.setVoiceMode(showVoiceChat)
    }

    // Системный «Назад» в голосовом чате закрывает только голосовой режим
    // и возвращает в обычный чат, а не убивает приложение.
    BackHandler(enabled = showVoiceChat) { showVoiceChat = false }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris -> viewModel.attachImages(uris) }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.attachDocuments(uris) }

    val treePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) viewModel.importProject(uri) }

    val externalTreePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) viewModel.connectExternalTree(uri) }

    CompositionLocalProvider(LocalAppStrings provides AppStrings(state.language)) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = SubQScrim,
        drawerContent = {
            DrawerContent(
                state = DrawerUiState(
                    chats = state.chats,
                    activeChatId = state.activeChatId,
                    projects = state.projects,
                    projectName = state.projectName,
                    provider = state.provider,
                    modelId = state.modelId,
                    githubLogin = state.githubLogin
                ),
                onNewChat = {
                    viewModel.newChat()
                    scope.launch { drawerState.close() }
                },
                onVoiceChat = {
                    showVoiceChat = true
                    scope.launch { drawerState.close() }
                },
                onUsage = {
                    showUsage = true
                    scope.launch { drawerState.close() }
                },
                onGithubIssues = {
                    showGithubIssues = true
                    viewModel.loadGithubIssues()
                    scope.launch { drawerState.close() }
                },
                onSelectChat = { id ->
                    viewModel.selectChat(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteChat = { id -> viewModel.deleteChat(id) },
                onTogglePin = { id -> viewModel.toggleChatPinned(id) },
                onSelectProject = { name -> viewModel.selectProject(name) },
                onCreateProject = { name -> viewModel.createProject(name) },
                onImportProject = { treePicker.launch(null) }
            )
        }
    ) {
        val density = LocalDensity.current
        var topBarHeight by remember { mutableStateOf(0.dp) }
        var bottomOverlayHeight by remember { mutableStateOf(0.dp) }
        // Активная вкладка не хранится отдельно: она вычисляется из реально
        // открытого окна, поэтому при возврате в чат подсветка всегда на «Чат».
        val dockTab = when {
            showVoiceChat -> DockTab.VOICE
            showFiles -> DockTab.PROJECT
            showUsage -> DockTab.USAGE
            else -> DockTab.CHAT
        }
        val imeVisible = WindowInsets.isImeVisible

        Box(Modifier.fillMaxSize()) {
            // Источник размытия один раз на корне: фон и лента чата.
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
            ) {
                AmbientBackground(theme = state.appTheme)
                ChatScreen(
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                    onDismissError = { viewModel.dismissError() },
                    onDismissNotice = { viewModel.dismissNotice() },
                    onApproval = { viewModel.respondApproval(it) },
                    onAskUser = { selected, custom -> viewModel.respondAskUser(selected, custom) },
                    onSkipAskUser = { viewModel.skipAskUser() },
                    onLoopGuard = { viewModel.respondLoopGuard(it) },
                    onOpenSubagentFile = { path ->
                        viewModel.openFile(path)
                        showFiles = true
                    },
                    onRegenerate = { viewModel.regenerate() },
                    onPreview = { code, language ->
                        preview = PreviewContent(code, language, projectDir = projectDirPath)
                    },
                    onOpenPullRequest = { url -> openExternalUrl(context, url) },
                    onEditMessage = { id, text -> viewModel.editUserMessage(id, text) },
                    topInset = topBarHeight,
                    // Полная занятая нижняя зона: поле ввода + док (без капсулы контекста)
                    // + высота открытой клавиатуры (imePadding), чтобы последнее
                    // сообщение не уходило под панель ввода, но и не висело с лишним зазором.
                    bottomInset = bottomOverlayHeight +
                        with(density) { WindowInsets.ime.getBottom(density).toDp() }
                )
            }

            // Слой 1: верхняя шапка с живым стеклом.
            TopBar(
                title = state.activeChatTitle.ifBlank { "Falke Code" },
                projectName = state.projectName,
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onGloballyPositioned { coordinates ->
                        topBarHeight = with(density) { coordinates.size.height.toDp() }
                    },
                onMenu = { scope.launch { drawerState.open() } },
                onFiles = {
                    viewModel.refreshStorages()
                    showFiles = true
                },
                onTelegram = { viewModel.exportProject(context) },
                onSettings = {
                    viewModel.refreshAccessState()
                    showSettings = true
                }
            )

            // Слой 2: поле ввода и плавающая стеклянная приборка.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Column(
                    Modifier.onGloballyPositioned { coordinates ->
                        bottomOverlayHeight = with(density) { coordinates.size.height.toDp() }
                    }
                ) {
                    InputCapsule(
                        text = input,
                        onTextChange = { input = it },
                        attachments = state.attachments,
                        thinkingMode = state.thinkingMode,
                        modelId = state.modelId,
                        isStreaming = state.isStreaming,
                        status = state.status,
                        bugMood = state.bugMood(),
                        onAttach = { showAttachMenu = true },
                        onRemoveAttachment = { viewModel.removeAttachment(it) },
                        onSelectThinkingMode = { viewModel.setThinkingMode(it) },
                        onOpenModelPicker = {
                            pickSubagentModel = false
                            showModelPicker = true
                            viewModel.onModelPickerOpened()
                        },
                        focusRequestAt = state.focusInputAt,
                        subagentsEnabled = state.subagentsEnabled,
                        onToggleSubagents = { viewModel.toggleSubagents() },
                        showStatusRow = state.subagents?.active != true,
                        applyInsets = false,
                        onSend = {
                            viewModel.send(input)
                            input = ""
                        },
                        onStop = { viewModel.stop() }
                    )
                    // Асимметричная анимация дока:
                    // - клавиатура открывается: ExitTransition.None — док исчезает за 0 мс,
                    //   его высота и navigationBarsPadding() не складываются с imePadding(),
                    //   капсула ввода поднимается строго с клавиатурой без подскока;
                    // - клавиатура закрывается: плавный fadeIn + expandVertically снизу (180 мс).
                    AnimatedVisibility(
                        visible = !imeVisible,
                        enter = fadeIn(animationSpec = tween(180)) +
                            expandVertically(
                                animationSpec = tween(180),
                                expandFrom = Alignment.Bottom
                            ),
                        exit = ExitTransition.None
                    ) {
                        FalkeGlassDock(
                            selected = dockTab,
                            onSelect = { tab ->
                                when (tab) {
                                    DockTab.CHAT -> Unit
                                    DockTab.VOICE -> showVoiceChat = true
                                    DockTab.PROJECT -> {
                                        viewModel.refreshStorages()
                                        showFiles = true
                                    }
                                    DockTab.USAGE -> showUsage = true
                                }
                            },
                            hazeState = hazeState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        val previewVoice = rememberVoicePreview { text, voice ->
            viewModel.synthesizeSpeech(text, voice)
        }
        SettingsSheet(
            state = state.toSettingsUiState(),
            onDismiss = { showSettings = false },
            onSelectProvider = { viewModel.selectProvider(it) },
            onOpenModelPicker = {
                showSettings = false
                pickSubagentModel = false
                showModelPicker = true
                viewModel.onModelPickerOpened()
            },
            onSave = { provider, key, model, url ->
                viewModel.saveProviderConfig(provider, key, model, url)
            },
            onSetPermissionMode = { viewModel.updatePermissionMode(it) },
            onOpenStorageSettings = { openAllFilesSettings(context) },
            checkingUpdates = checkingUpdates,
            onCheckUpdates = {
                if (!checkingUpdates) {
                    checkingUpdates = true
                    scope.launch {
                        val result = UpdateChecker.check()
                        checkingUpdates = false
                        updateDialog = when (result) {
                            is UpdateResult.Available -> UpdateDialogState.Available(result.update)
                            UpdateResult.UpToDate -> UpdateDialogState.UpToDate
                            is UpdateResult.Failed -> UpdateDialogState.Failed(result.message)
                        }
                    }
                }
            },
            onSelectVoice = { viewModel.selectVoice(it) },
            onPreviewVoice = previewVoice,
            onSaveElevenKey = { viewModel.saveElevenKey(it) },
            onSaveGit = { remote, token, name, email ->
                viewModel.saveGitConfig(remote, token, name, email)
            },
            onSaveMcp = { id, name, url, transport, header, token ->
                viewModel.saveMcpServer(id, name, url, transport, header, token)
            },
            onDeleteMcp = { viewModel.deleteMcpServer(it) },
            onToggleMcp = { id, enabled -> viewModel.setMcpServerEnabled(id, enabled) },
            onSetLanguage = { viewModel.setAppLanguage(it) },
            onSetTheme = { viewModel.setAppTheme(it) },
            onSetThinkingMode = { viewModel.setThinkingMode(it) },
            onOpenOpenRouter = { openExternalUrl(context, OPENROUTER_URL) },
            onOpenKosarevaKey = { openExternalUrl(context, KosarevaCloud.API_KEY_URL) },
            // Вход из настроек открывает тот же экран авторизации с крупным кодом.
            onGithubLogin = {
                showSettings = false
                viewModel.openOnboarding()
                viewModel.startGithubLogin()
            },
            onGithubLogout = { viewModel.logoutGithub() },
            onRefreshGithubRepos = { viewModel.refreshGithubRepos() },
            onCloneGithubRepo = { viewModel.cloneGithubRepo(it) },
            onOpenGithubIssues = {
                showSettings = false
                showGithubIssues = true
                viewModel.loadGithubIssues()
            },
            onRunTermux = { command -> viewModel.runInTermux(command) },
            onToggleSubagents = { enabled -> viewModel.setSubagentsEnabled(enabled) },
            onOpenSubagentModelPicker = {
                showSettings = false
                pickSubagentModel = true
                showModelPicker = true
                viewModel.onModelPickerOpened()
            },
            onResetSubagentModel = { viewModel.resetSubagentModel() }
        )
    }
    if (showGithubIssues) {
        GitHubIssuesSheet(
            state = state,
            onDismiss = { showGithubIssues = false },
            onRefresh = { viewModel.loadGithubIssues() },
            onFixIssue = { issue ->
                showGithubIssues = false
                viewModel.fixGithubIssue(issue)
            },
            onOpenUrl = { url -> openExternalUrl(context, url) }
        )
    }
    if (showVoiceChat) {
        VoiceChatScreen(
            state = state,
            playback = viewModel.voicePlayback,
            replies = viewModel.voiceReplies,
            onClose = { showVoiceChat = false },
            onSelectVoice = { viewModel.selectVoice(it) },
            onUserUtterance = { viewModel.sendVoice(it) },
            onStopAgent = { viewModel.stop() },
            onApproval = { viewModel.respondApproval(it) },
            onSynthesize = { text, voice -> viewModel.synthesizeSpeech(text, voice) },
            onTranscribe = { wav -> viewModel.transcribeVoice(wav) },
            onNewRound = { viewModel.resetVoiceRound() }
        )
    }
    // Первый запуск без ключей: вход через GitHub или свой API-ключ.
    if (state.showOnboarding) {
        GitHubAuthScreen(
            state = state,
            onLogin = { viewModel.startGithubLogin() },
            onCancelLogin = { viewModel.cancelGithubLogin() },
            onLogout = { viewModel.logoutGithub() },
            onRefreshRepos = { viewModel.refreshGithubRepos() },
            onCloneRepo = { viewModel.cloneGithubRepo(it) },
            onSaveOpenRouterKey = { key ->
                viewModel.saveProviderConfig(
                    ProviderProfile.OPENROUTER,
                    key,
                    ProviderProfile.OPENROUTER.defaultModel,
                    ProviderProfile.OPENROUTER.defaultBaseUrl
                )
                viewModel.dismissOnboarding()
            },
            onUseApiKey = {
                viewModel.dismissOnboarding()
                showSettings = true
            },
            onDismiss = { viewModel.dismissOnboarding() }
        )
    }
    // Стеклянные меню в стиле Liquid Glass вместо глухих серых ModalBottomSheet.
    GlassMenu(
        visible = showUsage,
        onDismiss = { showUsage = false },
        title = "Расход и время",
        icon = { FalkeLogo(size = 20.dp) }
    ) {
        UsagePanel(
            samples = state.telemetrySamples,
            chatTitles = state.chats.associate { it.id to it.title },
            activeChatId = state.activeChatId,
            pricing = state.pricing,
            apiPricing = state.apiPricing,
            onSavePricing = { viewModel.savePricing(it) }
        )
    }
    GlassMenu(
        visible = showFiles,
        onDismiss = { showFiles = false },
        title = state.previewPath ?: "Проект",
        icon = { FalkeLogo(size = 20.dp) }
    ) {
        FilesSheetContent(
            state = state,
            onDismiss = { showFiles = false },
            onOpenFile = { viewModel.openFile(it) },
            onClosePreview = { viewModel.closePreview() },
            onTelegram = { viewModel.exportProject(context) },
            onPreview = { content -> preview = content.copy(projectDir = projectDirPath) },
            onGitCommit = { viewModel.gitCommit(it) },
            onGitPush = { viewModel.gitPush() },
            onGitPull = { viewModel.gitPull() },
            onPickExternalFolder = { viewModel.connectExternalFolder(it) },
            onPickExternalTree = { externalTreePicker.launch(null) },
            onClearExternalFolder = { viewModel.disconnectExternalFolder() },
            onRefreshStorages = {
                viewModel.refreshAccessState()
                viewModel.refreshStorages()
            },
            onOpenStorageAccess = { openAllFilesSettings(context) },
            onRunTermux = { command -> viewModel.runInTermux(command) }
        )
    }
    if (showAttachMenu) {
        AttachSheet(
            onDismiss = { showAttachMenu = false },
            onImage = {
                showAttachMenu = false
                imagePicker.launch("image/*")
            },
            onFile = {
                showAttachMenu = false
                documentPicker.launch(arrayOf("*/*"))
            }
        )
    }
    if (showModelPicker) {
        val subagentConfig = if (pickSubagentModel) viewModel.resolveSubagentModelConfig() else null
        ModelPickerSheet(
            state = state,
            onDismiss = {
                showModelPicker = false
                pickSubagentModel = false
            },
            onSelect = { provider, id ->
                if (pickSubagentModel) {
                    viewModel.selectSubagentModel(provider, id)
                } else {
                    viewModel.selectModel(id, provider)
                }
                pickSubagentModel = false
                showModelPicker = false
            },
            onRefresh = { provider -> viewModel.refreshModels(provider) },
            onApplyManual = { provider, id ->
                if (pickSubagentModel) {
                    viewModel.selectSubagentModel(provider, id)
                } else {
                    viewModel.selectModel(id, provider)
                }
                pickSubagentModel = false
                showModelPicker = false
            },
            onProviderSelected = { provider ->
                viewModel.refreshModels(provider, showErrors = false)
            },
            forSubagents = pickSubagentModel,
            initialProvider = subagentConfig?.provider ?: state.provider,
            activeModelId = subagentConfig?.model ?: state.modelId
        )
    }
    preview?.let { content ->
        ArtifactPreviewSheet(
            content = content,
            onClose = { preview = null },
            onFixError = { errorText ->
                preview = null
                viewModel.send(
                    "Исправь ошибку в предпросмотре проекта (открой нужные файлы и почини):\n$errorText"
                )
            }
        )
    }
    updateDialog?.let { dialog ->
        UpdateDialog(
            state = dialog,
            currentVersion = UpdateChecker.currentVersion,
            onOpenLink = { url ->
                openInBrowser(context, url)
                updateDialog = null
            },
            onDismiss = { updateDialog = null }
        )
    }
    }
}

@Composable
private fun TopBar(
    title: String,
    projectName: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onMenu: () -> Unit,
    onFiles: () -> Unit,
    onTelegram: () -> Unit,
    onSettings: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box {
            Surface(
                color = SubQSurface.copy(alpha = 0.42f),
                shape = RoundedCornerShape(20.dp),
                // Живое стекло только на статичном слое шапки.
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .falkeGlass(hazeState)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TopBarIcon(Icons.Default.Menu, s.t("Чаты", "Chats"), onMenu)
                    FalkeLogo(size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = SerifFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = SubQText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(6.dp))
                            VersionBadge(compact = true)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .background(SubQAccent, CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = projectName,
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    TopBarIcon(FolderIcon, s.t("Файлы проекта", "Project files"), onFiles)
                    TopBarIcon(
                        Icons.Default.Share,
                        s.t("Отправить папку в Telegram", "Send folder to Telegram"),
                        onTelegram
                    )
                    TopBarIcon(
                        Icons.Default.Settings,
                        s.t("Настройки провайдеров", "Provider settings"),
                        onSettings
                    )
                }
            }
            TuiFrameBorder(
                active = false,
                radius = 20.dp,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBarIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    // Касание ловит весь слот 56 dp: у IconButton кликабельная зона была 48 dp,
    // и тапы у края иконки не срабатывали. Ripple остаётся прежним, 40 dp.
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(56.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .indication(interaction, ripple()),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = description, tint = SubQText)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachSheet(
    onDismiss: () -> Unit,
    onImage: () -> Unit,
    onFile: () -> Unit
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SubQGlass,
        contentColor = SubQText,
        dragHandle = { BottomSheetHandle() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                s.t("Прикрепить к сообщению", "Attach to message"),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                s.t(
                    "Изображения уходят модели как изображения, текстовые и кодовые файлы — в контекст сообщения.",
                    "Images are sent to the model as images; text and code files go into the message context."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            AttachOption(
                title = s.t("Фото / Скриншот", "Photo / Screenshot"),
                subtitle = s.t("Из галереи · PNG, JPG, WEBP", "From gallery · PNG, JPG, WEBP"),
                icon = Icons.Default.Add,
                onClick = onImage
            )
            AttachOption(
                title = s.t("Файл / Документ", "File / Document"),
                subtitle = s.t(
                    "OpenDocument · .py, .kt, .html, .css, .js, .json, .txt, .md, .csv, .pdf и др.",
                    "OpenDocument · .py, .kt, .html, .css, .js, .json, .txt, .md, .csv, .pdf and more"
                ),
                icon = Icons.Default.Create,
                onClick = onFile
            )
        }
    }
}

@Composable
private fun AttachOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = SubQSurfaceHigh.copy(alpha = 0.7f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = SubQAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = SubQAccent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = SubQText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SubQMuted)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomSheetHandle() {
    Surface(
        color = SubQBorder,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .padding(top = 10.dp)
            .size(width = 38.dp, height = 4.dp)
    ) {}
}
