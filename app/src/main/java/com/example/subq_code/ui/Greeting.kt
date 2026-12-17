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
import java.util.Calendar

private enum class DayPart { MORNING, DAY, EVENING, NIGHT }

private data class GreetingLine(val text: String, val parts: Set<DayPart> = emptySet())

private val GreetingLines = listOf(
    // Утро
    GreetingLine("Утро — хорошее время для чистого старта. Какую задачу разберём первой?", setOf(DayPart.MORNING)),
    GreetingLine("Кофе в одной руке, идея в другой. С чего начнём сегодня?", setOf(DayPart.MORNING)),
    GreetingLine("Свежая голова — свежие решения. Что будем собирать?", setOf(DayPart.MORNING)),
    GreetingLine("Доброе утро. Какой модуль ждёт нас сегодня?", setOf(DayPart.MORNING)),
    GreetingLine("Пока город просыпается, давай набросаем план. Что первым?", setOf(DayPart.MORNING)),
    // День
    GreetingLine("Какую идею превратим в код сегодня?", setOf(DayPart.DAY)),
    GreetingLine("Готов собрать новый модуль или разобрать сложную задачу.", setOf(DayPart.DAY)),
    GreetingLine("Что сегодня в фокусе: фича, баг или рефакторинг?", setOf(DayPart.DAY)),
    GreetingLine("День продуктивный, если начать с одной ясной задачи. Какая она?", setOf(DayPart.DAY)),
    GreetingLine("Есть архитектура в голове? Давай выгрузим её в код.", setOf(DayPart.DAY)),
    // Вечер
    GreetingLine("Вечер — время подвести итоги. Что успели и что осталось?", setOf(DayPart.EVENING)),
    GreetingLine("Хороший вечер для спокойного рефакторинга. Возьмёмся?", setOf(DayPart.EVENING)),
    GreetingLine("Что сегодня отложили на потом? Может, сейчас самое время.", setOf(DayPart.EVENING)),
    GreetingLine("Смеркается, а идеи ещё светятся. Какую разберём?", setOf(DayPart.EVENING)),
    GreetingLine("Вечерний коммит — самый честный. Что дописываем?", setOf(DayPart.EVENING)),
    // Ночь
    GreetingLine("Ночь — лучшее время для чистой архитектуры. С чего начнём?", setOf(DayPart.NIGHT)),
    GreetingLine("Тишина, тёмный редактор и ни одной лишней зависимости. Что строим?", setOf(DayPart.NIGHT)),
    GreetingLine("Полночь — отличный момент, чтобы поймать тот самый баг. Где искать?", setOf(DayPart.NIGHT)),
    GreetingLine("Пока все спят, код пишется быстрее. Какой план?", setOf(DayPart.NIGHT)),
    GreetingLine("Ночная сборка без очередей. Что запустим?", setOf(DayPart.NIGHT)),
    // В любое время
    GreetingLine("Маленький шаг в коде — большой шаг к релизу. Какой план?"),
    GreetingLine("Сложное лучше разбирать руками. Что исследуем?"),
    GreetingLine("Есть задача, которую никак не удаётся начать? Давай вместе."),
    GreetingLine("Код любит ясность. Сформулируем задачу вместе?"),
    GreetingLine("Один хороший вопрос стоит сотни строк догадок. Что спросим?"),
    GreetingLine("Не торопись, но двигайся. Куда идём?"),
    GreetingLine("Покажи мне место в проекте, где что-то не так."),
    GreetingLine("Идеи приходят в любом порядке. Поймаем одну?"),
    GreetingLine("Хочешь второе мнение по коду? Просто спроси."),
    GreetingLine("Сегодня можно всё. Но лучше по одному шагу. С какого начнём?")
)

private fun dayPart(hour: Int): DayPart = when (hour) {
    in 5..11 -> DayPart.MORNING
    in 12..16 -> DayPart.DAY
    in 17..22 -> DayPart.EVENING
    else -> DayPart.NIGHT
}

private val GreetingLinesEn = listOf(
    "Morning is a good time for a clean start. What are we building first?",
    "What idea should we turn into code today?",
    "Is there a task you just can't start? Let's do it together.",
    "Code loves clarity. Shall we shape the task together?",
    "One good question beats a hundred lines of guessing. What do we ask?",
    "Don't rush, but keep moving. Where are we going?",
    "Show me the place in the project that feels wrong.",
    "Ideas arrive in any order. Shall we catch one?",
    "Want a second opinion on your code? Just ask.",
    "Anything is possible today. But one step at a time. Which one first?"
)

private fun pickGreeting(
    part: DayPart,
    previous: String? = null,
    language: AppLanguage = AppLanguage.RU
): String {
    val source = if (language == AppLanguage.EN) {
        GreetingLinesEn.map { GreetingLine(it) }
    } else {
        GreetingLines
    }
    val pool = source
        .filter { it.parts.isEmpty() || part in it.parts }
        .map { it.text }
    val candidates = pool.filter { it != previous }.ifEmpty { pool }
    return candidates.random()
}

/**
 * Живое приветствие под маскотом: редакционная антиква, учёт времени суток,
 * плавное появление (fade + slide-up) и тап для смены фразы.
 */
@Composable
fun Greeting(modifier: Modifier = Modifier) {
    val language = LocalAppStrings.current.language
    val part = remember { dayPart(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var phrase by remember(language) { mutableStateOf(pickGreeting(part, language = language)) }
    var visible by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(language) { phrase = pickGreeting(part, phrase, language) }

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
                    ) { phrase = pickGreeting(part, phrase, language) }
                    .padding(horizontal = 20.dp)
            )
        }
    }
}
