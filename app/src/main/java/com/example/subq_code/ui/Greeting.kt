package com.example.subq_code.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.subq_code.ui.theme.SubQText

/** Короткие живые приветствия нового чата (ровно 12 фраз). */
internal val GreetingPhrasesRu = listOf(
    "Тебе код с комментариями?",
    "Git-история спасает от Альцгеймера",
    "Соберём билд без единого костыля?",
    "Какой баг чиним сегодня?",
    "Один тап — и PR готов?",
    "Токены не горят, когда думаешь заранее",
    "Что сегодня ломаем — и чиним?",
    "Покажи место, где всё пошло не так",
    "4M контекста — почти безлимит",
    "Сегодня без галлюцинаций?",
    "Коммит — лучший сон после дедлайна",
    "Код любит ясность. Сформулируем задачу?"
)

internal val GreetingPhrasesEn = listOf(
    "Code with comments?",
    "Git history saves you from Alzheimer's",
    "Shall we build it without a single hack?",
    "Which bug are we fixing today?",
    "One tap and the PR is ready?",
    "Tokens don't burn when you think ahead",
    "What are we breaking — and fixing — today?",
    "Show me where it all went wrong",
    "4M context is almost unlimited",
    "No hallucinations today?",
    "A commit is the best sleep after a deadline",
    "Code loves clarity. Shall we shape the task?"
)

internal fun pickGreeting(
    previous: String? = null,
    language: AppLanguage = AppLanguage.RU
): String {
    val pool = if (language == AppLanguage.EN) GreetingPhrasesEn else GreetingPhrasesRu
    val candidates = pool.filter { it != previous }.ifEmpty { pool }
    return candidates.random()
}

/**
 * Живое приветствие под маскотом: фирменная антиква, плавное появление
 * (fade + slide-up) и тап для смены фразы.
 */
@Composable
fun Greeting(modifier: Modifier = Modifier) {
    val language = LocalAppStrings.current.language
    var phrase by remember(language) { mutableStateOf(pickGreeting(language = language)) }
    var visible by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(language) { phrase = pickGreeting(phrase, language) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 3 },
        modifier = modifier
    ) {
        AnimatedContent(
            targetState = phrase,
            transitionSpec = {
                (fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 2 }) togetherWith fadeOut(tween(180))
            },
            label = "greeting"
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.headlineMedium,
                color = SubQText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClickLabel = LocalAppStrings.current.t("Сменить фразу", "Change phrase")
                    ) { phrase = pickGreeting(phrase, language) }
                    .padding(horizontal = 20.dp)
            )
        }
    }
}
