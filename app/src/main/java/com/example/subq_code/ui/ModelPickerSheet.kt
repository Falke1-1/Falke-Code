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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ModelCategory
import com.example.subq_code.data.ModelOption
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBlue
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlass
import com.example.subq_code.ui.theme.SubQGreen
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/**
 * Модели одного провайдера для диалога выбора:
 * - если есть живой список `/models` (или кэш по ID провайдера) — используем только его;
 * - зашитый офлайн-каталог — резервный fallback, когда ключ ещё не введён или нет сети;
 * - [pinnedIds] (openrouter/free и текущая модель) всегда остаются первыми.
 */
internal fun buildProviderModelOptions(
    provider: ProviderProfile,
    catalog: List<ModelOption>,
    remoteIds: List<String>,
    contextByModel: Map<String, Int>,
    pinnedIds: List<String> = emptyList()
): List<ModelOption> {
    val live = remoteIds
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
    val coreIds = live.ifEmpty { catalog.map { it.id } }
    val ordered = (pinnedIds + coreIds)
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
    return ordered.map { id ->
        val known = catalog.firstOrNull { it.id == id }
        val remoteLimit = contextByModel[id] ?: 0
        when {
            known == null -> ModelCatalog.toOption(provider, id, remoteLimit)
            remoteLimit > 0 && remoteLimit != known.contextWindow ->
                known.copy(contextWindow = remoteLimit)
            else -> known
        }
    }
}

/** Счётчик моделей с корректным склонением: 1 модель, 3 модели, 458 моделей. */
internal fun modelsCountText(count: Int, language: AppLanguage): String {
    if (language == AppLanguage.EN) {
        return if (count == 1) "1 model" else "$count models"
    }
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "моделей"
        mod10 == 1 -> "модель"
        mod10 in 2..4 -> "модели"
        else -> "моделей"
    }
    return "$count $word"
}

private data class ProviderOptionsCacheKey(
    val provider: ProviderProfile,
    val remoteIds: List<String>,
    val contextByModel: Map<String, Int>,
    val pinnedIds: List<String>
)

/** Кэш собранных списков моделей: повторное открытие окна не пересобирает 400+ ModelOption. */
private object ModelOptionsCache {
    private val cache = object : LinkedHashMap<ProviderOptionsCacheKey, List<ModelOption>>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<ProviderOptionsCacheKey, List<ModelOption>>?
        ): Boolean = size > 8
    }

    @Synchronized
    fun get(key: ProviderOptionsCacheKey, compute: () -> List<ModelOption>): List<ModelOption> =
        cache[key] ?: compute().also { cache[key] = it }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onSelect: (ProviderProfile, String) -> Unit,
    onRefresh: (ProviderProfile) -> Unit,
    onApplyManual: (ProviderProfile, String) -> Unit,
    onProviderSelected: (ProviderProfile) -> Unit = {},
    /** Выбор отдельной модели субагентов: другой заголовок и подсветка текущей. */
    forSubagents: Boolean = false,
    initialProvider: ProviderProfile = state.provider,
    activeModelId: String = state.modelId
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<ModelCategory?>(null) }
    var manual by remember { mutableStateOf("") }
    // При старте диалога активна вкладка текущего провайдера пользователя.
    var selectedProvider by remember { mutableStateOf(initialProvider) }

    // Собираем список только для выбранной вкладки (а не для всех 5 провайдеров сразу)
    // и переиспользуем готовый результат из памяти при повторном открытии/переключении.
    val selectedModels = remember(
        selectedProvider,
        initialProvider,
        activeModelId,
        state.cachedModelContexts,
        state.openRouterFreeModels,
        state.remoteModelsByProvider,
        state.modelContextsByKey
    ) {
        val provider = selectedProvider
        val catalog = ModelCatalog.forProvider(provider)
        val remoteIds = state.remoteModelsByProvider[provider.id].orEmpty()
        val pinnedIds = buildList {
            if (provider == ProviderProfile.OPENROUTER) add("openrouter/free")
            if (provider == initialProvider && activeModelId.isNotBlank()) {
                add(activeModelId)
            }
        }
        val contextByModel = if (provider == initialProvider) {
            state.cachedModelContexts
        } else {
            val prefix = "${provider.id}|"
            state.modelContextsByKey.mapNotNull { (key, value) ->
                if (key.startsWith(prefix)) key.removePrefix(prefix) to value else null
            }.toMap()
        }
        ModelOptionsCache.get(
            ProviderOptionsCacheKey(provider, remoteIds, contextByModel, pinnedIds)
        ) {
            buildProviderModelOptions(
                provider = provider,
                catalog = catalog,
                remoteIds = remoteIds,
                contextByModel = contextByModel,
                pinnedIds = pinnedIds
            )
        }
    }
    val filtered = remember(selectedModels, selectedProvider, category, query) {
        selectedModels.filter { option ->
            (category == null || option.category == category) &&
                (query.isBlank() ||
                    option.id.contains(query, ignoreCase = true) ||
                    option.label.contains(query, ignoreCase = true) ||
                    selectedProvider.label.contains(query, ignoreCase = true))
        }
    }
    val subtitle = if (selectedProvider == initialProvider) {
        "${selectedProvider.label} · ${activeModelId.ifBlank { s.t("не выбрана", "none selected") }}"
    } else {
        s.t("${selectedProvider.label} · выбор модели", "${selectedProvider.label} · choose model")
    }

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
                        if (forSubagents) {
                            s.t("Модель субагентов", "Subagent model")
                        } else {
                            s.t("Выбор модели", "Choose model")
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = CodeFontFamily,
                        color = SubQMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VersionBadge(compact = true)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                s.t("Провайдеры", "Providers"),
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(6.dp))
            // Переключатель именно провайдеров, а не отдельных моделей.
            // Компактные размеры позволяют видеть все 4 вкладки на телефоне без скролла
            // даже при увеличенном системном шрифте.
            LazyRow(
                modifier = Modifier.verticalEdgeFade(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(ProviderProfile.entries, key = { it.id }) { provider ->
                    ProviderTab(
                        provider = provider,
                        selected = selectedProvider == provider,
                        onClick = {
                            selectedProvider = provider
                            category = null
                            // Живой каталог выбранного провайдера: GET {baseUrl}/models.
                            onProviderSelected(provider)
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = SubQMuted)
                },
                placeholder = {
                    Text(s.t("Поиск по модели или ID", "Search by model or ID"))
                },
                shape = RoundedCornerShape(16.dp),
                colors = modelFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .verticalEdgeFade()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = category == null,
                    onClick = { category = null },
                    label = { Text(s.t("Все", "All")) },
                    colors = modelChipColors()
                )
                ModelCategory.entries.forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = if (category == item) null else item },
                        label = { Text(item.label) },
                        colors = modelChipColors()
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val isRefreshing = selectedProvider.id in state.refreshingProviderIds
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onRefresh(selectedProvider) },
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, selectedProvider.brand().accent.copy(alpha = 0.40f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = selectedProvider.brand().accent
                    )
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.6.dp,
                            color = selectedProvider.brand().accent
                        )
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        s.t(
                            "Обновить у ${selectedProvider.label}",
                            "Refresh ${selectedProvider.label}"
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    modelsCountText(filtered.size, s.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 290.dp)
                    .verticalEdgeFade(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedProvider == ProviderProfile.OPENROUTER && filtered.isNotEmpty()) {
                    // openrouter/free первым, затем актуальные бесплатные слоты,
                    // затем платные пресеты и модели из живого /models.
                    val pinned = filtered.filter { it.id == "openrouter/free" }
                    val free = filtered.filter {
                        it.id != "openrouter/free" && it.id in state.openRouterFreeModels
                    }
                    val rest = filtered.filter {
                        it.id != "openrouter/free" && it.id !in state.openRouterFreeModels
                    }
                    items(pinned, key = { "${selectedProvider.id}/${it.id}" }) { option ->
                        ModelRow(
                            provider = selectedProvider,
                            option = option,
                            selected = selectedProvider == initialProvider &&
                                option.id == activeModelId,
                            onClick = { onSelect(selectedProvider, option.id) }
                        )
                    }
                    if (free.isNotEmpty()) {
                        item(key = "free_header_${selectedProvider.id}") {
                            Text(
                                "Бесплатные модели (актуальные)",
                                style = MaterialTheme.typography.labelSmall,
                                color = selectedProvider.brand().accent,
                                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                            )
                        }
                        items(free, key = { "${selectedProvider.id}/${it.id}" }) { option ->
                            ModelRow(
                                provider = selectedProvider,
                                option = option,
                                selected = selectedProvider == initialProvider &&
                                    option.id == activeModelId,
                                onClick = { onSelect(selectedProvider, option.id) }
                            )
                        }
                    }
                    items(rest, key = { "${selectedProvider.id}/${it.id}" }) { option ->
                        ModelRow(
                            provider = selectedProvider,
                            option = option,
                            selected = selectedProvider == initialProvider &&
                                option.id == activeModelId,
                            onClick = { onSelect(selectedProvider, option.id) }
                        )
                    }
                } else {
                    items(
                        filtered,
                        key = { "${selectedProvider.id}/${it.id}" }
                    ) { option ->
                        ModelRow(
                            provider = selectedProvider,
                            option = option,
                            selected = selectedProvider == initialProvider &&
                                option.id == activeModelId,
                            onClick = { onSelect(selectedProvider, option.id) }
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            s.t("Ничего не найдено", "Nothing found"),
                            style = MaterialTheme.typography.bodySmall,
                            color = SubQMuted,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = manual,
                onValueChange = { manual = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(
                        s.t(
                            "Новая модель вручную · ${selectedProvider.label}",
                            "New manual model · ${selectedProvider.label}"
                        )
                    )
                },
                placeholder = { Text("provider/model-id", fontFamily = CodeFontFamily) },
                shape = RoundedCornerShape(16.dp),
                colors = modelFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (manual.isNotBlank()) {
                        onApplyManual(selectedProvider, manual.trim())
                        manual = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(s.t("Применить модель", "Apply model"))
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(s.t("Закрыть", "Close"), color = SubQMuted)
            }
        }
    }
}

/** Вкладка провайдера с компактной брендовой иконкой и подсветкой выбранной. */
@Composable
private fun ProviderTab(
    provider: ProviderProfile,
    selected: Boolean,
    onClick: () -> Unit
) {
    val brand = remember(provider) { provider.brand() }
    Surface(
        color = if (selected) brand.accent.copy(alpha = 0.15f)
        else SubQSurfaceHigh.copy(alpha = 0.8f),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) brand.accent else SubQBorder
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProviderBrandGlyph(provider = provider, size = 15.dp)
            Spacer(Modifier.width(3.dp))
            Text(
                text = provider.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 0.sp
                ),
                color = if (selected) brand.accent else SubQText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ProviderBadge(provider: ProviderProfile) {
    val color = remember(provider) { provider.brand().accent }
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            provider.label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ModelRow(
    provider: ProviderProfile,
    option: ModelOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) SubQAccentSoft else SubQSurfaceHigh.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (selected) SubQAccent.copy(alpha = 0.6f) else SubQBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        option.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) SubQAccent else SubQText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    ProviderBadge(provider)
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        option.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQBlue,
                        maxLines = 1
                    )
                    Text(
                        " · ${if (option.contextWindow > 0) formatTokenShort(option.contextWindow) else "авто"} контекст",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQGreen,
                        maxLines = 1
                    )
                    Text(
                        " · ${option.description}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    option.id,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = CodeFontFamily,
                    color = SubQMuted.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Выбрана",
                    tint = SubQAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun modelFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SubQAccent,
    unfocusedBorderColor = SubQBorder,
    focusedTextColor = SubQText,
    unfocusedTextColor = SubQText,
    cursorColor = SubQAccent,
    focusedLabelColor = SubQAccent,
    unfocusedLabelColor = SubQMuted,
    focusedContainerColor = SubQBlack.copy(alpha = 0.45f),
    unfocusedContainerColor = SubQBlack.copy(alpha = 0.45f),
    focusedPlaceholderColor = SubQMuted,
    unfocusedPlaceholderColor = SubQMuted
)

@Composable
private fun modelChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = SubQAccentSoft,
    selectedLabelColor = SubQAccent,
    labelColor = SubQMuted,
    containerColor = SubQSurfaceHigh
)
