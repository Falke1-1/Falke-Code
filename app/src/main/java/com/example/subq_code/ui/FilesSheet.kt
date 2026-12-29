package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.ExternalStorage
import com.example.subq_code.data.FileNode
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQScrim
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQText

/** Иконка USB в стиле material-icons-core (в core её нет, рисуем сами). */
private val UsbIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Usb",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(15f, 7f)
            verticalLineTo(11f)
            horizontalLineTo(16f)
            verticalLineTo(13f)
            horizontalLineTo(13f)
            verticalLineTo(5f)
            horizontalLineTo(15f)
            lineTo(12f, 1f)
            lineTo(9f, 5f)
            horizontalLineTo(11f)
            verticalLineTo(13f)
            horizontalLineTo(8f)
            verticalLineTo(10.93f)
            curveToRelative(0.7f, -0.37f, 1.2f, -1.09f, 1.2f, -1.93f)
            curveToRelative(0f, -1.21f, -0.99f, -2.2f, -2.2f, -2.2f)
            reflectiveCurveTo(4.8f, 7.79f, 4.8f, 9f)
            curveToRelative(0f, 0.84f, 0.5f, 1.56f, 1.2f, 1.93f)
            verticalLineTo(15f)
            curveToRelative(0f, 1.11f, 0.89f, 2f, 2f, 2f)
            horizontalLineTo(10f)
            verticalLineTo(18.05f)
            curveToRelative(-0.71f, 0.37f, -1.2f, 1.1f, -1.2f, 1.95f)
            curveToRelative(0f, 1.22f, 0.99f, 2.2f, 2.2f, 2.2f)
            reflectiveCurveToRelative(2.2f, -0.98f, 2.2f, -2.2f)
            curveToRelative(0f, -0.85f, -0.49f, -1.58f, -1.2f, -1.95f)
            verticalLineTo(17f)
            horizontalLineTo(16f)
            curveToRelative(1.11f, 0f, 2f, -0.89f, 2f, -2f)
            verticalLineTo(13f)
            horizontalLineTo(19f)
            verticalLineTo(7f)
            horizontalLineTo(15f)
            close()
        }
    }.build()
}

@OptIn(ExperimentalMaterial3Api::class)
/** Содержимое стеклянного меню «Проект»: файлы, Git, OTG, предпросмотр. */
@Composable
fun FilesSheetContent(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onOpenFile: (String) -> Unit,
    onClosePreview: () -> Unit,
    onTelegram: () -> Unit,
    onPreview: (PreviewContent) -> Unit = {},
    onGitCommit: (String) -> Unit = {},
    onGitPush: () -> Unit = {},
    onGitPull: () -> Unit = {},
    onPickExternalFolder: (String) -> Unit = {},
    onPickExternalTree: () -> Unit = {},
    onClearExternalFolder: () -> Unit = {},
    onRefreshStorages: () -> Unit = {},
    onOpenStorageAccess: () -> Unit = {},
    onRunTermux: (String) -> Unit = {}
) {
    var showExternal by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Один LazyColumn на всё окно: каждая строка — отдельный item с key/contentType,
    // без вложенного вертикального скролла и лишних контейнеров.
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 620.dp)
            .verticalEdgeFade(),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        flingBehavior = ScrollableDefaults.flingBehavior()
    ) {
        item(key = "project_header", contentType = "project_header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.previewPath != null) {
                    IconButton(onClick = onClosePreview) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = SubQText)
                    }
                }
                Text(
                    text = state.projectName,
                    fontFamily = SerifFontFamily,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val previewLanguage = state.previewPath?.let { path ->
                    when {
                        path.endsWith(".svg", ignoreCase = true) -> "svg"
                        path.endsWith(".html", ignoreCase = true) || path.endsWith(".htm", ignoreCase = true) -> "html"
                        else -> null
                    }
                }
                if (previewLanguage != null && state.previewContent.isNotBlank()) {
                    TextButton(
                        onClick = { onPreview(PreviewContent(state.previewContent, previewLanguage)) }
                    ) {
                        Text("Смотреть ▶", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                    }
                }
                IconButton(onClick = onTelegram) {
                    Icon(Icons.Default.Share, contentDescription = "Отправить в Telegram", tint = SubQAccent)
                }
            }
        }
        if (state.previewPath == null) {
            item(key = "project_git", contentType = "git_panel") {
                GitPanel(state, onGitCommit, onGitPush, onGitPull)
            }
            item(key = "project_external", contentType = "external_toggle") {
                OutlinedButton(
                    onClick = {
                        onRefreshStorages()
                        showExternal = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(UsbIcon, contentDescription = null, tint = SubQAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Внешняя папка / OTG-флешка",
                        style = MaterialTheme.typography.labelMedium,
                        color = SubQAccent
                    )
                    if (state.externalFolder.isNotBlank()) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            "подключено",
                            style = MaterialTheme.typography.labelSmall,
                            color = SubQMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (state.projectFiles.isEmpty()) {
                item(key = "project_empty", contentType = "project_empty") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Проект пока пуст.\nПопросите Falke Code создать файлы.",
                            color = SubQMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    items = state.projectFiles,
                    key = { it.path },
                    contentType = { node -> if (node.isDirectory) "project_dir" else "project_file" }
                ) { node ->
                    ProjectFileRow(node = node, onOpenFile = onOpenFile)
                }
            }
        } else {
            item(key = "project_preview", contentType = "project_preview") {
                val previewPath = state.previewPath.orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Кнопка запуска над кодом: видна сразу, без прокрутки длинного файла.
                    OutlinedButton(
                        onClick = { onRunTermux(termuxCommandFor(previewPath)) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Запустить в Termux · ${termuxCommandFor(previewPath)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SubQAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = SubQBlack,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SubQBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.previewContent,
                            fontFamily = CodeFontFamily,
                            fontSize = 11.sp,
                            color = SubQText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }

    if (showExternal) {
        ExternalStorageDialog(
            state = state,
            onDismiss = { showExternal = false },
            onPickFolder = { path ->
                onPickExternalFolder(path)
                showExternal = false
            },
            onPickTree = {
                onPickExternalTree()
                showExternal = false
            },
            onClear = onClearExternalFolder,
            onRefresh = onRefreshStorages,
            onOpenStorageAccess = onOpenStorageAccess
        )
    }
}

/** Команда запуска предпросматриваемого файла в Termux по расширению. */
internal fun termuxCommandFor(path: String): String = when {
    path.endsWith(".py", ignoreCase = true) -> "python $path"
    path.endsWith(".js", ignoreCase = true) -> "node $path"
    path.endsWith(".sh", ignoreCase = true) -> "sh $path"
    path.endsWith(".kt", ignoreCase = true) || path.endsWith(".java", ignoreCase = true) -> "./gradlew test"
    else -> "cat $path"
}

@Composable
private fun ProjectFileRow(node: FileNode, onOpenFile: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !node.isDirectory) { onOpenFile(node.path) }
            .padding(
                start = (node.depth * 14).dp,
                end = 4.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (node.isDirectory) Icons.AutoMirrored.Filled.List else Icons.Default.Create,
            contentDescription = null,
            tint = if (node.isDirectory) SubQAccent else SubQMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = node.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (node.isDirectory) SubQText else SubQMuted,
            fontFamily = if (node.isDirectory) SerifFontFamily else CodeFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExternalStorageDialog(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onPickFolder: (String) -> Unit,
    onPickTree: () -> Unit,
    onClear: () -> Unit,
    onRefresh: () -> Unit,
    onOpenStorageAccess: () -> Unit
) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onRefresh() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SubQGlassDense,
        titleContentColor = SubQText,
        textContentColor = SubQMuted,
        title = { Text("Внешняя папка / OTG-флешка") },
        text = {
            Column(Modifier.verticalEdgeFade().verticalScroll(rememberScrollState())) {
                Text(
                    "Воткните флешку в телефон через USB-C переходник и выберите её ниже: " +
                        "Falke Code сможет читать задания и записывать готовый код прямо на накопитель.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
                Spacer(Modifier.height(10.dp))
                if (!state.externalAccess) {
                    Text(
                        "Нет доступа ко всем файлам: без него Android не покажет содержимое флешки приложению.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQMuted
                    )
                    TextButton(onClick = onOpenStorageAccess) {
                        Text("Открыть настройки доступа", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (state.storageMounts.isEmpty()) {
                    Text(
                        "Накопители не найдены. Подключите флешку и нажмите «Обновить».",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQMuted
                    )
                } else {
                    state.storageMounts.forEach { mount ->
                        val selected = mount.path == state.externalFolder
                        Surface(
                            color = SubQSurface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) SubQAccent else SubQBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable { onPickFolder(mount.path) }
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    mount.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SubQText
                                )
                                Text(
                                    mount.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubQMuted,
                                    fontFamily = CodeFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "свободно ${ExternalStorage.formatSize(mount.freeBytes)} из ${ExternalStorage.formatSize(mount.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubQMuted
                                )
                            }
                        }
                    }
                }
                if (state.externalFolder.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Подключено: ${state.externalFolder}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    TextButton(onClick = onRefresh) {
                        Text("Обновить", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                    }
                    if (state.externalFolder.isNotBlank()) {
                        TextButton(onClick = onClear) {
                            Text("Отключить", style = MaterialTheme.typography.labelSmall, color = SubQMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onPickTree) {
                Text("Выбрать папку…", color = SubQAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = SubQText)
            }
        }
    )
}

@Composable
private fun GitPanel(
    state: ChatUiState,
    onCommit: (String) -> Unit,
    onPush: () -> Unit,
    onPull: () -> Unit
) {
    var message by remember { mutableStateOf("Update from Falke Code") }
    val branchLabel = remember(state.gitBranch) {
        if (state.gitBranch.isBlank()) "Git не инициализирован" else "Git · ${state.gitBranch}"
    }
    val changesCount = remember(state.gitChanges.size) { "${state.gitChanges.size} изменений" }
    val changesPreview = remember(state.gitChanges) { state.gitChanges.take(5).joinToString("  ") }
    Surface(
        color = SubQSurface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    branchLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = CodeFontFamily,
                    color = SubQAccent,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    changesCount,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            if (state.gitChanges.isNotEmpty()) {
                Text(
                    changesPreview,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = CodeFontFamily,
                    color = SubQMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                singleLine = true,
                label = { Text("Сообщение коммита") },
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onCommit(message) },
                    enabled = !state.gitBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubQAccent,
                        contentColor = SubQBlack
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Commit", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onPush,
                    enabled = !state.gitBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Push ↑", style = MaterialTheme.typography.labelMedium, color = SubQAccent)
                }
                OutlinedButton(
                    onClick = onPull,
                    enabled = !state.gitBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pull ↓", style = MaterialTheme.typography.labelMedium, color = SubQAccent)
                }
            }
        }
    }
}
