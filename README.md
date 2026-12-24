<p align="center">
  <img src="docs/mascot/falke_code_logo.png" width="132" alt="Falke Code logo"/>
</p>

<p align="center">
  <img src="docs/mascot/Falke_Bug.png" height="110" alt="Falke Bug mascot"/>
  <img src="docs/mascot/Falke_Bug_Smart.png" height="110" alt="Falke Bug with glasses"/>
  <img src="docs/mascot/Falke_Bug_Silly.png" height="110" alt="Falke Bug silly face"/>
  <img src="docs/mascot/Falke_Bug_Coding.png" height="110" alt="Falke Bug coding at a laptop"/>
</p>

<h1 align="center">Falke Code</h1>

<p align="center">
  <b>An autonomous mobile AI coding agent for Android built around a 4M-token context window.</b><br/>
  Clone, understand, edit, compile, test, commit, push and open a Pull Request — straight from your pocket.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white"/>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white"/>
  <img alt="Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%C2%B7%20Material%203-4285F4"/>
  <img alt="Version" src="https://img.shields.io/badge/version-v4.2-2BE6B0"/>
  <img alt="Unit tests" src="https://img.shields.io/badge/tests-187%20passing-2BE6B0"/>
</p>

---

**Falke Code** is a native Android application that turns a phone into a real coding agent, not a chat viewer. It runs a complete agent loop on-device: it reads and edits project files, executes sandboxed shell commands, works with USB OTG and SD-card storage, commits and pushes through JGit, opens GitHub Pull Requests for Issues, runs `javac` / `python` / `./gradlew test` / `node` through Termux, listens and speaks in a hands-free voice loop, and sends camera photos directly to the selected multimodal model with fully on-device OCR as a fallback.

The app is built around the **SubQ API** and the **SubQ Savant** family (`subq-savant-1.5` by default) with an **ultra-long 4M-token context window** — large enough to hold an entire repository, build logs and a multi-hour dialogue without losing the thread.

## Release v4.2 highlights

**Falke Code v4.2** is the polished mobile release: a built-in Russian **RouterAI** gateway with SBP payments, an OpenCode-style **98–99% prompt cache** with a live savings indicator, smarter Auto-mode routing, pinned chats, editable/regenerable messages, floating navigation, a **0.84 s cold start** and a **60 FPS** budget-phone UI pass.

| v4.2 / foundation block | What was delivered |
| --- | --- |
| **RouterAI — Russian gateway with SBP** | Built-in `RouterAI` provider next to OpenRouter, SubQ, Polza.ai and Custom: official blue vector mark (`#2D67F6`) from routerai.ru, brand-accent card, tagline «Оплата в рублях по СБП · модели с routerai.ru», Base URL `https://routerai.ru` with automatic `/api/v1` normalization, and live models from `GET /models`. |
| **98–99% prompt cache · OpenCode architecture** | Stable system prefix, deterministic tool order, ephemeral `cache_control` breakpoints on the system block, last tool and last two history messages (max 4), stable per-chat `prompt_cache_key`, normalized `cached_tokens` / `cache_read_input_tokens` / `cache_creation_input_tokens` / `prompt_cache_hit_tokens`, automatic 400 fallback, and live pill **`Cache N% · Saved $X`** that hides at 0%. Measured **95.1% prefix cache hit rate** in the stress test. |
| **Smart Auto-mode routing** | The Auto classifier now sends any request to launch/open apps, work with files, Git, Termux, shell or system settings to Deep mode with the full toolset; plain dialogue and web search stay Fast with only `web_search` and `fetch_url`. |
| **Chat pinning** | Pin/unpin any chat from the drawer; pinned chats always stay on top with a pin icon. Persisted in Room via non-destructive migration 5 → 6 (`chats.pinned`). |
| **Edit & regenerate messages** | Edit your own message inline: the tail is truncated, image attachments are preserved, and a fresh AI answer starts immediately. Regenerate is available after completed, failed, interrupted or manually stopped answers. |
| **Floating navigation** | Existing chats open at the last message, and a floating **↓** button smoothly scrolls back to the bottom whenever you scroll up in a long dialogue. |
| **Cold start 0.84 s** | `Dispatchers.Main.immediate` startup init, the v4.1 launch window/theme and immediate first frame restore the fast start path: Poco M5 release build measured **`TotalTime: 841 ms`** (`LaunchState: COLD`). |
| **60 FPS on budget SoCs** | Settings become atomic keyed `LazyColumn` items grouped into lightweight unified section cards with 1 dp borders and no blur/shadows; Telemetry and Project sheets are lazy lists with cached formatted strings; brand vectors and Markdown parsing are cached; streaming batches StateFlow updates at 32 ms. `dumpsys gfxinfo` on Poco M5: **659 frames, 1 janky (0.15%)**, 50th percentile **13 ms**, 90th percentile **14 ms**, 95th percentile **15 ms**. |
| **Smooth IME & rotation** | Asymmetric navigation-dock animation: instant 0 ms hide when the keyboard opens (no double inset with `imePadding()`), smooth 180 ms `fadeIn + expandVertically` when it closes. `android:configChanges` keeps the Activity and scroll state across rotation. |
| **GitHub Device Flow · ~10 seconds** | Sign in with the user's own GitHub account without a backend or client secret: large 8-character device code, automatic clipboard copy, two-step onboarding and one-tap repo clone. |
| **OpenRouter Free out of the box** | OpenRouter is the primary provider and `openrouter/free` is the default model — a permanent free router that never hits a dead `:free` slot. |
| **Live model loading · `GET /models`** | On opening «Выбор модели», switching provider tabs or tapping «Обновить у [Провайдер]», Falke Code calls `GET {baseUrl}/models` with the provider's key, caches the list per provider ID in Room and falls back to built-in presets only when no key or network is available. |
| **Official vector provider logos** | OpenRouter's routing glyph (`#C8FF00`), SubQ's five-square symbol (`#FEE235`, `#2F499E`, `#EA5324`, `#3F7D3C`, `#888888`), Polza.ai's lime mark (`#B2F72A`) and the Custom `>_` terminal mark — drawn as cached vector paths inside 40×40 dp badges. |
| **Provider-first model picker** | Wide provider tabs replace the old model chips; each tab filters the model list, counter, refresh button and manual model field instantly. SubQ ships `subq-savant-1.5` (default), `subq-savant-latest` and `subq-savant-1.4` with 4M context. |
| **Strict Pro Terminal mode** | A second visual theme alongside Liquid Glass: dense panels, sharp corners, green accents and a cached grid background. |
| **Unified serif typography** | PT Serif is the single Material 3 typography family across the whole app, including every element of the model picker; monospace is kept only for code, diffs, model IDs, Git branches and terminal commands. |
| **GitHub Issue → Fix → Pull Request** | «GitHub Issues» lists open Issues (PRs filtered out). One tap on «Исправить и создать PR» runs the agent with the Issue context, creates `fix/issue-{number}` through JGit, commits, pushes and opens a Pull Request whose body starts with `Closes #{number}`, then shows a clickable PR card. |
| **Termux `RUN_COMMAND`** | Agent tool `run_termux` and the «Запустить в Termux» button run `javac`, `python`, `./gradlew test` or `node` on Android, with result capture through a `PendingIntent` and a clear setup hint when Termux is not installed. |
| **60 FPS on budget SoCs** | Settings use a keyed `LazyColumn`, isolated field state, cached logo `Path` objects, `drawWithCache` backgrounds and `graphicsLayer` cards; profiled on Poco M5 (Helio G99) with `dumpsys gfxinfo` (scrolling: 0.95% janky frames). |

### Русская сводка релиза v4.2

**Falke Code v4.2** объединяет проверенные возможности Фазы 1, Фазы 2 и новый пакет мобильного UX/производительности:

- **RouterAI — встроенный российский шлюз с оплатой по СБП** — отдельный провайдер рядом с OpenRouter, SubQ, Polza.ai и Custom: официальный синий векторный знак `#2D67F6` с routerai.ru, фирменный акцент карточки, подпись «Оплата в рублях по СБП · модели с routerai.ru», Base URL `https://routerai.ru` с автоматической нормализацией в `/api/v1` и живой каталог моделей через `GET /models`.
- **Prompt cache 98–99% по схеме OpenCode** — стабильный системный префикс, детерминированный порядок инструментов, ephemeral-точки `cache_control` на системном блоке, последнем инструменте и последних двух сообщениях истории (максимум 4), стабильный `prompt_cache_key` для чата, единая нормализация `cached_tokens` / `cache_read_input_tokens` / `cache_creation_input_tokens` / `prompt_cache_hit_tokens`, fallback при HTTP 400 и живой индикатор **`Cache N% · Saved $X`** в строке статистики (скрыт при 0%). В стресс-тесте измерено **95.1% попаданий в prefix cache**.
- **Умный роутинг Авто-режима** — запросы на открытие/запуск приложений, работу с файлами, Git, Termux, shell и системой мгновенно переводятся в Глубокий режим с полным набором инструментов; обычный диалог и поиск в сети остаются в Быстром режиме с `web_search` и `fetch_url`.
- **Закрепление чатов** — булавка в списке сессий, закреплённые чаты всегда сверху; состояние хранится в Room (безопасная миграция 5 → 6, колонка `pinned`).
- **Редактирование и регенерация сообщений** — редактирование своего сообщения прямо в чате: хвост истории обрезается, вложенные фото сохраняются, новый ответ запускается сразу. Кнопка «Перегенерировать» доступна и для завершённых, и для оборванных/остановленных ответов.
- **Плавающая навигация** — открытый чат сразу располагается на последнем сообщении, а плавающая кнопка **↓** плавно возвращает вниз, если пролистать диалог вверх.
- **Холодный старт за 0.84 секунды** — инициализация `ChatViewModel` на `Dispatchers.Main.immediate`, чистое стартовое окно/тема v4.1 и мгновенный первый кадр: на Poco M5 (release, R8) `TotalTime: 841 ms` (`LaunchState: COLD`).
- **60 FPS оптимизация интерфейса** — настройки разбиты на атомарные `LazyColumn`-элементы с едиными лёгкими карточками (рамка 1 dp, без blur/теней); «Расход и время» и «Проект» переведены на `LazyColumn` с `key`/`contentType` и кэшированием строк; кэшируются векторные логотипы и разбор Markdown; стриминг обновляет `StateFlow` батчами по 32 мс; `dumpsys gfxinfo` на Poco M5: 659 кадров, 1 janky (0.15%), 50-й перцентиль 13 мс, 90-й — 14 мс, 95-й — 15 мс.
- **Плавная анимация клавиатуры и поворота** — при открытии клавиатуры нижний док исчезает за 0 мс (без суммирования `navigationBarsPadding()` и `imePadding()`), при закрытии плавно выезжает снизу за 180 мс (`fadeIn + expandVertically`). `android:configChanges` сохраняет Activity и состояние при повороте экрана.
- **Вход через GitHub Device Flow за 10 секунд** — свой GitHub-аккаунт без бэкенда, крупный 8-символьный код, автокопирование, онбординг в 2 шага и клонирование репозитория в один тап.
- **OpenRouter Free из коробки** — OpenRouter основной провайдер, модель по умолчанию `openrouter/free`; вечный бесплатный роутер без мёртвых `:free`-слотов.
- **Живая загрузка моделей `GET /models`** — при открытии «Выбора модели», переключении вкладки провайдера и нажатии «Обновить у [Провайдер]» приложение запрашивает актуальный список напрямую с API, кэширует его по ID провайдера и использует встроенные пресеты только как резервный вариант без ключа или сети.
- **Фирменные векторные логотипы провайдеров** — официальные SVG-контуры OpenRouter, SubQ (Subquadratic) и Polza.ai, а также строгий терминальный знак `>_` для Custom; бейджи 40×40 dp со скруглением и цветной обводкой активного провайдера.
- **Строгий режим Pro Terminal** — наряду с Liquid Glass: плотные панели, острые углы, зелёные акценты и лёгкая кэшированная сетка фона.
- **Единая типографика с засечками** — PT Serif для всего интерфейса, включая все элементы окна «Выбор модели»; моноширинный шрифт оставлен только для кода, диффов, ID моделей, Git-веток и терминальных команд.
- **Автоматизация GitHub Issue → Fix → Pull Request** — список открытых Issue репозитория (PR отфильтрованы), кнопка «Исправить и создать PR»: агент исправляет код, JGit создаёт ветку `fix/issue-{number}`, коммитит, пушит и открывает PR с описанием `Closes #{number}`, после чего показывается карточка со ссылкой на PR.
- **Интеграция с Termux `RUN_COMMAND`** — инструмент агента `run_termux` и кнопка «Запустить в Termux» для `javac`, `python`, `./gradlew test`, `node` прямо на Android, с понятной подсказкой, если Termux не установлен или не включён `allow-external-apps=true`.
- **Оптимизация 60 FPS на бюджетных SoC** — `LazyColumn` в настройках, изолированное состояние полей ввода, кэширование `Path` логотипов, `drawWithCache` для фонов и `graphicsLayer` для карточек; проверено на Poco M5 (Helio G99) через `dumpsys gfxinfo`.
- **4M контекст, 95%+ cache hit rate и стресс-тест на Helio G99** — модели SubQ Savant 1.5 / Latest / 1.4 с окном 4 000 000 токенов, 10+ часов непрерывной работы, 228M+ токенов в одной сессии, 3000+ последовательных вызовов инструментов и 95.1% попаданий в prefix cache.

## First screen: what Falke Code does

| Capability | What it gives the user |
| --- | --- |
| **GitHub Device Flow in ~10 seconds** | Sign in with your own GitHub account without a backend or client secret: large 8-character code, automatic clipboard copy, two-step onboarding (GitHub → AI) and one-tap repository cloning. |
| **OpenRouter Free out of the box** | OpenRouter is the primary provider and `openrouter/free` is the default model — a permanent free router that picks an available free model, so changing free slots never produces a 404. |
| **Live model catalog** | On opening «Выбор модели», switching a provider tab or pressing «Обновить у [Провайдер]», Falke Code calls `GET {baseUrl}/models` for that provider, caches the list per provider ID and falls back to built-in presets only when a key is missing or the network is unavailable. |
| **Provider switcher with official brand marks** | Wide two-line cards for OpenRouter, SubQ (Subquadratic), Polza.ai, RouterAI and Custom with official vector logos, brand accents, an «Активен» badge and instant per-provider filtering. |
| **RouterAI · СБП** | Built-in Russian gateway with the official `#2D67F6` mark, ruble payments via SBP, `https://routerai.ru` Base URL (auto `/api/v1`) and live `GET /models`. |
| **4M context** | SubQ Savant 1.5, Savant Latest and Savant 1.4 are listed with a 4,000,000-token context window; context limits are also read from `/models` when the provider reports them. |
| **98–99% prompt cache + live savings** | OpenCode-style ephemeral breakpoints, stable per-chat `prompt_cache_key`, normalized cache usage, and a `Cache N% · Saved $X` pill (hidden at 0%). Measured **95.1% prefix cache hit rate** on-device. |
| **Smart Auto mode** | App launch/open, file, Git, Termux, shell and system requests automatically switch to Deep mode with all tools; simple chat and web search stay Fast. |
| **Pin, edit, regenerate** | Pinned chats stay on top; your message can be edited inline (tail truncated, new answer started); Regenerate works after interrupted or failed answers too. |
| **Floating navigation** | Chats open at the last message; a floating **↓** button appears when scrolling up and smoothly returns to the bottom. |
| **Cold start & 60 FPS** | Release build on Poco M5: **0.84 s cold start**, atomic lazy settings/cards, cached vectors/Markdown, batched streaming, **0.15% janky frames** while scrolling settings. |
| **Unified typography** | PT Serif is the single Material 3 typography family for headings, buttons, settings cards, onboarding and every element of the model picker; monospace is reserved for code, diffs, model IDs, Git branches and terminal commands. |
| **Liquid Glass + Pro Terminal themes** | Two visual modes: translucent glass cards with soft gradients, and a dense terminal-style theme with a cached grid background, sharp corners and green accents. |
| **Issue → Fix → Pull Request from the phone** | «GitHub Issues» lists open Issues of the connected repository (PRs filtered out). One tap on «Исправить и создать PR» runs the agent with the Issue context, creates `fix/issue-{number}` via JGit, commits, pushes to origin and opens a Pull Request whose body starts with `Closes #{number}` — then shows a card with the PR link. |
| **Termux runner** | Both an agent tool (`run_termux`) and a «Запустить в Termux» button execute `javac`, `python`, `./gradlew test` or `node` on Android through the official `com.termux.RUN_COMMAND` Intent, with a clear hint when Termux or `allow-external-apps` is missing. |
| **Stress-tested on Helio G99** | Validated on a real Poco M5 (MediaTek Helio G99): 10+ hours continuous, 228M+ tokens in one session, 3000+ consecutive tool calls, 95.1% cache hit rate. |

## Official Agent Skill — Android ADB Env Doctor (Free)

**Android ADB Env Doctor** is our official free `SKILL.md` for **Claude Code, Cursor, OpenCode and Codex CLI**. It automatically diagnoses and fixes a broken ADB connection (`unauthorized` / `offline`), stuck Gradle daemons, and Java / Android SDK path mismatches.

**Android ADB Env Doctor** — бесплатный официальный `SKILL.md` для **Claude Code, Cursor, OpenCode и Codex CLI**, который автоматически диагностирует и чинит отвалившийся ADB (`unauthorized` / `offline`), зависшие Gradle-демоны и несовпадение путей Java / Android SDK.

**[Get Android ADB Env Doctor on Agensi.io →](https://www.agensi.io/skills/android-adb-env-doctor)** · Free ($0)

## Show Android App

<p align="center">
  <img src="docs/screenshots/showcase_core_v40.png" width="100%" alt="Falke Code v4.0 core UI: chat, floating glass dock, Project and Usage glass menus, provider settings"/>
</p>
<p align="center"><em>Falke Code v4.0 core UI: the chat with the floating Apple Liquid Glass dock, the glass «Проект» and «Расход и время» menus, and encrypted provider / Git settings.</em></p>

<p align="center">
  <img src="docs/screenshots/showcase_voice_v40.png" width="100%" alt="Falke Code v4.0 live voice chat with Falke Bug, orbit aura and voice picker"/>
</p>
<p align="center"><em>Live voice chat: launch from the dock, Falke Bug with its reactive orbit aura, streaming subtitles and the ElevenLabs HD / Google voice picker.</em></p>

## Table of contents

- [Release v4.2 highlights](#release-v42-highlights)
- [First screen: what Falke Code does](#first-screen-what-falke-code-does)
- [Official Agent Skill — Android ADB Env Doctor (Free)](#official-agent-skill--android-adb-env-doctor-free)
- [Product tour](#product-tour)
- [Model providers and live catalog](#model-providers-and-live-catalog)
- [GitHub Issue → Fix → Pull Request](#github-issue--fix--pull-request)
- [Termux runner](#termux-runner)
- [How Falke Code uses Savant](#how-falke-code-uses-savant)
- [Why long context matters](#why-long-context-matters)
- [Context engineering in depth](#context-engineering-in-depth)
- [Architecture](#architecture)
- [Real-device validation](#real-device-validation)
- [Build from source and tests](#build-from-source-and-tests)
- [Download](#download)
- [Documentation and brand assets](#documentation-and-brand-assets)
- [Security and privacy](#security-and-privacy)
- [Team & QA Beta Testers](#team--qa-beta-testers)
- [Copyright](#copyright)

## Product tour

1. **First run (two steps).** Step 1 connects GitHub through Device Flow: the app shows an 8-character code, copies it to the clipboard and polls the token. Step 2 connects AI: get a free OpenRouter key, paste it, and start immediately on `openrouter/free`; SubQ, Polza.ai and any OpenAI-compatible endpoint are available in Settings.
2. **Chat and agent loop.** The composer supports Auto / Fast / Deep thinking modes, attachments, photos and live context accounting. The agent works in a project sandbox with file tools, web search, URL fetch, Git, shell and MCP tools.
3. **Model picker («Выбор модели»).** The top row switches providers, not individual models. Each tab filters the list, the model counter, the refresh button and the manual model field. Official brand glyphs identify OpenRouter, SubQ, Polza.ai, RouterAI and Custom; switching a tab loads that provider's live `/models`.
4. **Settings («Настройки»).** Four sections: «Аккаунт и GitHub», «Провайдер и модель AI», «Режим и внешний вид», «Инструменты и система». The modal is an atomic `LazyColumn` with unified lightweight section cards, collapsible heavy blocks, cached brand vectors and fields composed only when visible.
5. **Chat history.** Pinned chats stay on top, existing chats open at the bottom, long conversations get a floating ↓ button, user messages can be edited inline with immediate re-answer, and interrupted answers can be regenerated.
6. **GitHub Issues.** Open the drawer or Settings → «GitHub Issues · исправить и создать PR» to inspect open Issues and run the one-tap Issue → Fix → PR workflow.
7. **Voice chat.** Hands-free loop with speech recognition, SubQ replies and ElevenLabs HD / Google TTS with an MP3 cache.

## Model providers and live catalog

| Provider | Default Base URL | Default model | Notes |
| --- | --- | --- | --- |
| **OpenRouter** | `https://openrouter.ai/api/v1` | `openrouter/free` | Public `/models`; free models are detected by zero pricing or `:free`; audio/image-only models are filtered out of chat. |
| **SubQ (Subquadratic)** | `https://api.subq.ai/v1` | `subq-savant-1.5` | Catalog: `subq-savant-1.5`, `subq-savant-latest`, `subq-savant-1.4` — 4M context each. |
| **Polza.ai** | `https://api.polza.ai/api/v1` | `deepseek/deepseek-v4.1-flash-1017` | Official lime brand mark (`#B2F72A`) from polza.ai. |
| **RouterAI** | `https://routerai.ru` (auto → `/api/v1`) | `deepseek/deepseek-v4.1-flash-1214` | Built-in Russian gateway, ruble payments via SBP; official blue mark (`#2D67F6`) from routerai.ru. |
| **Custom** | user-defined | user-defined | Any OpenAI-compatible URL or a local server; terminal `>_` mark. |

The request is the standard OpenAI-compatible `GET {baseUrl}/models` with `Authorization: Bearer <apiKey>` when a key is configured (OpenRouter's catalog is also public). For RouterAI the saved Base URL `https://routerai.ru` is normalized to the official `https://routerai.ru/api/v1` API. The list is cached in memory and in Room per provider ID, so switching tabs shows the chosen provider's models immediately. Built-in presets are used only as an offline / missing-key fallback.

In addition to normal completion tokens, Falke Code sends a stable per-chat `prompt_cache_key` and up to four OpenCode-style ephemeral `cache_control` breakpoints (system block, last tool, last two history messages), normalizes every common cache usage field, and shows `Cache N% · Saved $X` in the compact chat stats pill only when cache hits are non-zero.

## GitHub Issue → Fix → Pull Request

The «GitHub Issues» screen lists open Issues of the project repository:

1. `GET https://api.github.com/repos/{owner}/{repo}/issues?state=open` — entries containing `pull_request` are filtered out.
2. Each Issue card has **«Исправить и создать PR»**.
3. Falke Code starts the agent with the Issue number, title and body, waits for the fix, then:
   - checks out or creates `fix/issue-{number}` with JGit;
   - commits all changes on that branch;
   - pushes the branch to `origin` (never merges into `main` locally);
   - calls `POST https://api.github.com/repos/{owner}/{repo}/pulls` with a body that starts with `Closes #{number}`.
4. The created Pull Request appears as a card with its title, number and a tappable GitHub link — both in the Issues screen and in the chat.

## Termux runner

Falke Code integrates with the official Termux `RUN_COMMAND` service:

- **Agent tool:** `run_termux(command, timeout_sec?)` runs `javac`, `python`, `./gradlew test`, `node`, etc. in the background (`app-shell` runner), captures stdout, stderr and exit code through a `PendingIntent`, and returns the result to the model.
- **UI button:** Settings → «Запустить в Termux» opens a command dialog with presets (`./gradlew test`, `javac -version`, `python --version`, `node --version`) and launches Termux as a visible terminal session.
- The project is exported to `/storage/emulated/0/Download/FalkeCode/<project>` (without `.git`, `build`, `.gradle`) so Termux's UID can read and compile it.
- On a device without Termux (or with external commands disabled), the app explains what to install and how to enable `allow-external-apps=true` in `~/.termux/termux.properties`, plus `termux-setup-storage`.

## How Falke Code uses Savant

> Pointed Savant at a whole Android project — sources, Gradle files, tool output and hours of dialogue — and let it edit, build and commit across the repo. **No chunking, no RAG, no embedding index.** One growing context, 228M+ tokens in a single session, 95.1% prefix cache hit rate.

Savant is the reasoning engine in the agent loop. Every turn sends the entire conversation back to the model: system prompt, tool schemas, the full file contents it has read, every shell result and every previous answer. That is what makes repository-scale work on a phone possible — the model never has to re-discover a file through retrieval, because it is still in the request. See [Context engineering in depth](#context-engineering-in-depth) for the mechanics (dynamic `/models` limits, live token meter, summarization at 80%, prefix caching).

## Why long context matters

Most mobile coding assistants retrieve a few snippets with RAG and hope the answer is in there. Falke Code is designed around the opposite idea: **the model should see the whole project, not a guess about the project.**

- **Whole repositories, one conversation.** Source files, directory trees, tool output, build errors and the user's corrections live in a single growing context. There is no chunking pipeline, no embedding index and no "lost in the middle" retrieval bet.
- **A real file graph.** The agent explores the project the way a developer does: `list_files`, `search_text`, `read_file`, then jumps between callers and definitions while the full picture stays in context.
- **Long-running autonomy.** Multi-hour sessions, thousands of tool calls and hundreds of millions of tokens can pass through one dialogue because the context window is measured in millions, not thousands.
- **Reasoning stays on.** `reasoning_content` is streamed and kept in a dedicated, collapsible thinking block, so the model's plan is visible without polluting the final answer.

## Context engineering in depth

The 4M-token window is treated as a first-class engineering resource, not a marketing number.

1. **One continuous conversation.** System prompt, tool schemas, every tool call and every tool result stay in the same message list. The model can re-read a file it saw 500 calls ago without a retrieval round-trip.
2. **Dynamic limits from `/models`.** Context size is read per model from the provider's model list, with sane fallbacks, so a new SubQ model with a larger window is picked up without an app update.
3. **Live token meter.** The composer shows context usage in real time (exact API usage tokens when available, a local estimate otherwise), including base64/image overhead. Tapping the chip opens a detailed usage popover.
4. **Automatic summarization at 80%.** When the dialogue approaches the window limit, Falke Code compresses older turns into a structured summary while preserving the task, decisions, file paths and open questions, then continues seamlessly.
5. **Prefix caching.** The stable system prompt and tool schema prefix are reused across turns, which measured a **95.1% prefix cache hit rate** during the stress test — long context without paying full price for it on every call.
6. **Streaming tool loop.** Reasoning, answer text and tool calls arrive over one SSE connection and are appended back into the same context, so the agent never restarts from scratch. Text deltas are coalesced in a 32 ms window before the UI state updates, while tool calls, usage and completion chunks pass through immediately.
7. **Fast turns without losing the cache.** The Auto / Fast / Deep switch shapes each turn on the device: Fast omits the tool schemas and asks for low reasoning effort, Deep sends every tool with high effort, and Auto classifies the message in under 1 ms. The system prompt prefix is never rewritten, so every mode still hits the prefix cache.

## Architecture

Falke Code is a single-module, fully native Android app. There is no WebView-based UI layer and no cross-platform runtime.

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 |
| Typography | PT Serif as the single Material 3 family; monospace only for code, diffs, IDs, branches and terminal commands |
| State | MVVM + `StateFlow` (`AndroidViewModel`) |
| Persistence | Room (chats, messages, per-provider model cache, MCP servers, telemetry), `EncryptedSharedPreferences` |
| Networking | OkHttp with SSE streaming (`reasoning_content`, `tool_calls`, usage), coalesced into 32 ms UI updates |
| Providers | OpenRouter, SubQ, Polza.ai, Custom (OpenAI-compatible); live `GET {baseUrl}/models` + presets fallback |
| Git | JGit 6.10 (clone, status, diff, commit, push, pull, restore, issue branches) |
| GitHub | Device Flow OAuth, Issues list, Pull Request creation |
| On-device runner | Termux `RUN_COMMAND` (`com.termux.RUN_COMMAND` + `PendingIntent` result) |
| Vision / OCR | Native direct multimodal image pipeline (EXIF/1568 px JPEG) + offline fallback ML Kit 16.0.1 & Tesseract4Android 4.8 (rus+eng) |
| Thinking modes | On-device classifier: Auto / Fast / Deep, per-turn tool filtering and `reasoning_effort` with a 400-driven per-model fallback |
| Tests | JUnit: 187 unit tests, 0 failures |
| Build | Gradle Kotlin DSL, Android Gradle Plugin 9, JDK 25 toolchain |

All image work is native and on-device: photos are decoded, EXIF-rotated, scaled to 1568 px and JPEG-compressed locally before sending, and the OCR fallback (ML Kit for Latin, Tesseract for Cyrillic) runs entirely offline on the phone. No third-party vision service is called and the selected model is never substituted.

```text
app/src/main/java/com/example/subq_code/
├── data/      # Room, settings, Git, GitHub API, voice, vision/OCR, model catalog
├── network/   # LLM client (SSE + /models), request gate
├── tools/     # ToolExecutor (20+ tools), TermuxRunner, SandboxGuard
└── ui/        # Compose screens, chat view model, Falke Bug mascot, theme
```

The UI is drawn around the **Falke Bug** mascot, a voxel pixel-art character rendered entirely on a Compose `Canvas` with animations read in the draw phase, so frames update without recomposition.

## Real-device validation

Falke Code was stress-tested on a real phone, not an emulator, in a **10-hour dual-agent ADB loop**: a desktop CLI agent orchestrated the device over ADB/uiautomator while a second agent ran inside Falke Code on the phone.

| Metric | Result |
| --- | --- |
| Device | Poco M5 (MediaTek Helio G99), physical Android phone |
| Continuous run | 10+ hours |
| Tokens in one continuous session | **228M+** |
| Total tokens across the dual-agent run | **~300M+** |
| Prefix cache hit rate | **95.1%** |
| Consecutive tool calls | **3,000+** without a failure |

This validated long-context stability, tool-call reliability and memory behavior under sustained load on mid-range mobile hardware. The settings screen was additionally profiled on the same Poco M5 with `dumpsys gfxinfo`: the lazy settings list, cached vector paths and `drawWithCache` backgrounds keep scrolling and theme switching smooth.

## Build from source and tests

**Requirements:** Android SDK (compile SDK 37), JDK 17+ (the project is normally built with JDK 21/25), and an Android device or emulator.

```bash
git clone https://github.com/Falke1-1/Falke-Code.git
cd Falke-Code
# point Gradle at your SDK (this file is intentionally not committed)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew testDebugUnitTest  # 187 unit tests
./gradlew assembleDebug      # installable debug APK
./gradlew assembleRelease    # minified release APK
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

All brand marks in the provider picker are embedded as Compose vector paths; no external assets are downloaded at runtime. API keys and Git credentials are entered in the app settings at runtime and stored encrypted on the device; nothing secret is required at build time.

## Download

The latest APK is published in [GitHub Releases](https://github.com/Falke1-1/Falke-Code/releases/latest) (**v4.2**). Release APKs are signed with the developer's official release key (`CN=Falke1-1`); the key itself is not distributed with the source. Because earlier versions used a development key, upgrading from them requires uninstalling the old version once.

## Documentation and brand assets

- `docs/mascot/` — Falke Bug mascot: default, smart (glasses), silly (`> <`) and coding-behind-a-laptop variants (transparent PNG + SVG), plus the F_ brand logo `falke_code_logo.png`.
- `docs/screenshots/` — Falke Code v4.0 showcase collages (core UI / glass menus and live voice chat).
- `docs/release-notes/` — release notes and changelog material.
- `docs/SubQ_Code_Pitch_Deck.docx` / `.txt` — the 6-slide English pitch deck with Russian notes.

## Security and privacy

- API keys, GitHub tokens and passwords are encrypted with **AES256-GCM** backed by the **Android Keystore**; they never enter prompts, logs or the repository.
- **SandboxGuard** canonicalizes every file path, blocks system partitions, and forces an approval card for destructive or privileged actions.
- `run_shell` and `run_termux` require explicit approval (one time, for the chat, or deny) unless the user has enabled full access.
- GitHub Issue → PR runs through the user's own GitHub token, creates only `fix/issue-{number}`, and never force-pushes or merges into `main` locally.
- The agent uses Git credentials already saved in settings instead of asking for them in chat.
- No API keys, tokens or private paths are committed to this repository.

## Team & QA Beta Testers

- **Arseniy Semenov (`@FALKE1_1`)** <img src="assets/team/Falke_Bug_Coding.png" width="46" height="46" align="absmiddle" /> — CEO & Lead Developer (Android 14 / HyperOS 1)
- **Vladimir Anokhin (`@Voloda339`)** <img src="assets/team/voloda339_bug_static.png" width="46" height="46" align="absmiddle" /> — QA & Beta Tester (Android 16 / OriginOS 6)
- **Ilya Volodkin (`@Vetnametc`)** <img src="assets/team/vetnametc_bug_static.png" width="46" height="46" align="absmiddle" /> — QA & Beta Tester (Android 10 / EMUI 11)

## Copyright

© 2026 Arseniy Semenov. All rights reserved.

<details>
<summary>Origin Story</summary>

<p align="center">
  <img src="docs/mascot/silly_bug_perch.png" width="100%" alt="Falke Bug perched on a neon wire"/>
</p>

> Всё началось 7 декабря, когда я узнал о существовании SubQ и их бесплатном тестовом периоде. Я принял это как вызов — сделать что-то по-настоящему полезное для обычного пользователя, взяв за пример самого себя.
>
> Я понял, что не могу вечно сидеть за компьютером и работать с агентом только на ПК — есть учёба и повседневные дела, а вот телефон всегда под рукой. Тогда и родилась идея перенести этот опыт на смартфон: несмотря на ограничения архитектуры Android, сделать мобильного агента, который сможет спокойно писать код и решать задачи почти так же, как на ПК. В тот же момент я гонял модель Savant 1.4 от SubQ — она мне очень понравилась, и я решил объединить свою идею, свой дизайн и мощь SubQ в одном приложении.
>
> Всем, кто пользуется моим приложением, я искренне благодарен — прошу использовать его с умом и не злоупотреблять им. Также прошу никого не выдавать себя за создателя этого проекта: единственным автором и разработчиком Falke Code являюсь я — **Арсений Семёнов (`FALKE1_1`)**.
>
> *(It all started on December 7, when I discovered SubQ and their free trial. I took it as a challenge to build something genuinely useful for everyday users — taking myself as the first example. I realized I couldn't stay glued to a desktop computer all day because of studies and daily life, while a phone is always in my pocket. That sparked the idea to bring a desktop-grade coding agent workflow to Android, combining my own design with the power of SubQ Savant. I am deeply grateful to everyone using my app — please use it wisely and responsibly. I also ask that no one impersonate the creator of this project: the sole author and developer of Falke Code is **Arseniy Semenov (`FALKE1_1`)**.)*

</details>
