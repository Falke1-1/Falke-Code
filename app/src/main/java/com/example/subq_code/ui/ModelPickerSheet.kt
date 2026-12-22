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
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ModelCategory
import com.example.subq_code.data.ModelOption
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBlue
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlass
import com.example.subq_code.ui.theme.SubQGreen
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQNeon
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

/** Модель вместе с провайдером, которому она принадлежит, для единого списка. */
private data class GlobalModel(val provider: ProviderProfile, val option: ModelOption)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onSelect: (ProviderProfile, String) -> Unit,
    onRefresh: () -> Unit,
    onApplyManual: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<ModelCategory?>(null) }
    var manual by remember { mutableStateOf("") }

    val providers = remember(state.provider) {
        ProviderProfile.entries.filter { it != ProviderProfile.CUSTOM || it == state.provider }
    }
    val allOptions = remember(state.provider, state.cachedModels, state.cachedModelContexts, state.modelId) {
        providers.flatMap { provider ->
            val catalog = ModelCatalog.forProvider(provider)
            val extras = when {
                provider == state.provider ->
                    (state.cachedModels + state.modelId)
                        .filter { it.isNotBlank() && catalog.none { m -> m.id == it } }
                        .distinct()
                        .map { ModelCatalog.toOption(provider, it, state.cachedModelContexts[it] ?: 0) }

                // Бесплатные слоты OpenRouter видны всегда, даже если активен другой провайдер.
                provider == ProviderProfile.OPENROUTER ->
                    state.openRouterFreeModels
                        .filter { catalog.none { m -> m.id == it } }
                        .map { ModelCatalog.toOption(provider, it, 0) }

                else -> emptyList()
            }
            (catalog + extras).map { GlobalModel(provider, it) }
        }.distinctBy { "${it.provider.id}/${it.option.id}" }
    }
    val filtered = allOptions.filter { model ->
        (category == null || model.option.category == category) &&
            (query.isBlank() ||
                model.option.id.contains(query, ignoreCase = true) ||
                model.option.label.contains(query, ignoreCase = true) ||
                model.provider.label.contains(query, ignoreCase = true))
    }
    val favorites = remember(state.provider, state.modelId, allOptions) {
        providers.mapNotNull { provider ->
            val wanted = if (provider == state.provider) state.modelId else provider.defaultModel
            allOptions.firstOrNull { it.provider == provider && it.option.id == wanted }
                ?: allOptions.firstOrNull { it.provider == provider }
        }
    }

    val s = LocalAppStrings.current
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
                        s.t("Выбор модели", "Choose model"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "${state.provider.label} · ${state.modelId.ifBlank { s.t("не выбрана", "none selected") }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VersionBadge(compact = true)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                s.t("Быстрое переключение между провайдерами", "Quick switching between providers"),
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(favorites, key = { "${it.provider.id}/${it.option.id}" }) { model ->
                    val selected = model.provider == state.provider && model.option.id == state.modelId
                    Surface(
                        color = if (selected) SubQAccentSoft else SubQSurfaceHigh.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SubQAccent.copy(alpha = 0.6f) else SubQBorder
                        ),
                        modifier = Modifier.clickable { onSelect(model.provider, model.option.id) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                model.option.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) SubQAccent else SubQText,
                                maxLines = 1
                            )
                            if (selected) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = SubQAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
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
                placeholder = { Text(s.t("Поиск по модели, ID или провайдеру", "Search by model, ID or provider")) },
                shape = RoundedCornerShape(16.dp),
                colors = modelFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !state.isRefreshingModels,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SubQAccent)
                ) {
                    if (state.isRefreshingModels) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.6.dp,
                            color = SubQAccent
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        s.t("Обновить у ${state.provider.label}", "Refresh ${state.provider.label}"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    s.t("${filtered.size} моделей", "${filtered.size} models"),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 290.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                providers.forEach { provider ->
                    val providerItems = filtered.filter { it.provider == provider }
                    if (providerItems.isEmpty()) return@forEach
                    item(key = "header_${provider.id}") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProviderBadge(provider)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                provider.defaultBaseUrl.ifBlank { "свой Base URL" }
                                    .removePrefix("https://")
                                    .substringBefore('/'),
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${providerItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted
                            )
                        }
                    }
                    if (provider == ProviderProfile.OPENROUTER) {
                        // openrouter/free первым, затем актуальные бесплатные слоты,
                        // затем платные пресеты: мёртвых :free ID в коде нет.
                        val pinned = providerItems.filter { it.option.id == "openrouter/free" }
                        val free = providerItems.filter {
                            it.option.id != "openrouter/free" && it.option.id in state.openRouterFreeModels
                        }
                        val rest = providerItems.filter { it !in pinned && it !in free }
                        items(pinned, key = { "${it.provider.id}/${it.option.id}" }) { model ->
                            ModelRow(
                                model = model,
                                selected = model.provider == state.provider && model.option.id == state.modelId,
                                onClick = { onSelect(model.provider, model.option.id) }
                            )
                        }
                        if (free.isNotEmpty()) {
                            item(key = "free_header_${provider.id}") {
                                Text(
                                    "Бесплатные модели (актуальные)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubQAccent,
                                    modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                                )
                            }
                            items(free, key = { "${it.provider.id}/${it.option.id}" }) { model ->
                                ModelRow(
                                    model = model,
                                    selected = model.provider == state.provider && model.option.id == state.modelId,
                                    onClick = { onSelect(model.provider, model.option.id) }
                                )
                            }
                        }
                        items(rest, key = { "${it.provider.id}/${it.option.id}" }) { model ->
                            ModelRow(
                                model = model,
                                selected = model.provider == state.provider && model.option.id == state.modelId,
                                onClick = { onSelect(model.provider, model.option.id) }
                            )
                        }
                    } else {
                        items(providerItems, key = { "${it.provider.id}/${it.option.id}" }) { model ->
                            ModelRow(
                                model = model,
                                selected = model.provider == state.provider &&
                                    model.option.id == state.modelId,
                                onClick = { onSelect(model.provider, model.option.id) }
                            )
                        }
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
                    Text(s.t("Новая модель вручную · ${state.provider.label}", "New manual model · ${state.provider.label}"))
                },
                placeholder = { Text("provider/model-id") },
                shape = RoundedCornerShape(16.dp),
                colors = modelFieldColors()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (manual.isNotBlank()) {
                        onApplyManual(manual.trim())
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

@Composable
private fun ProviderBadge(provider: ProviderProfile) {
    val color = when (provider) {
        ProviderProfile.SUBQ -> SubQAccent
        ProviderProfile.OPENROUTER -> SubQNeon
        ProviderProfile.POLZA -> SubQBlue
        ProviderProfile.CUSTOM -> SubQMuted
    }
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
private fun ModelRow(model: GlobalModel, selected: Boolean, onClick: () -> Unit) {
    val option = model.option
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
                    ProviderBadge(model.provider)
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
