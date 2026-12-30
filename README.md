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
  <b>Автономный мобильный AI-агент для разработки на Android — Falke Code v4.4.</b><br/>
  Читает, понимает, редактирует, собирает, тестирует, коммитит и пушит — прямо с телефона.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white"/>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white"/>
  <img alt="Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%C2%B7%20Material%203-4285F4"/>
  <img alt="Version" src="https://img.shields.io/badge/version-v4.4-2BE6B0"/>
  <img alt="Unit tests" src="https://img.shields.io/badge/tests-270%20passing-2BE6B0"/>
  <img alt="minSdk" src="https://img.shields.io/badge/minSdk-24-3DDC84"/>
</p>

---

**Falke Code** — нативное Android-приложение, которое превращает телефон в настоящего агента-разработчика, а не во вьюер чата. В приложении работает полный агентский цикл: чтение и правка файлов проекта, выполнение shell-команд, доступ к USB OTG и SD-карте, работа с GitHub через Device Flow, Issues → Fix → Pull Request, запуск скриптов через Termux, голосовой ввод и голосовой чат, удалённые MCP-серверы и нативная система субагентов Explore / Coder / Reviewer.

Приложение построено вокруг **SubQ API** и семейства **SubQ Savant** (`subq-savant-1.5` по умолчанию) с окном **4 000 000 токенов** — но при этом поддерживает и другие OpenAI-совместимые провайдеры из коробки.

## Поддерживаемые провайдеры из коробки

Список взят строго из `ProviderProfile` в `app/src/main/java/com/example/subq_code/data/SettingsStore.kt`:

| Провайдер | Base URL по умолчанию | Нормализация адреса | Модель / стартовый каталог |
| --- | --- | --- | --- |
| **OpenRouter** | `https://openrouter.ai/api/v1` | без изменений | `openrouter/free` по умолчанию |
| **SubQ** | `https://api.subq.ai/v1` | без изменений | `subq-savant-1.5` по умолчанию; также `subq-savant-latest`, `subq-savant-1.4` (4M контекста) |
| **Polza.ai** | `https://api.polza.ai/api/v1` | без изменений | `deepseek/deepseek-v4.1-flash-1017` по умолчанию |
| **RouterAI** | `https://routerai.ru` | автоматически добавляется `/api/v1` | `deepseek/deepseek-v4.1-flash-1214` по умолчанию; также `openai/gpt-4o-mini`, `anthropic/claude-sonnet-4.5` |
| **Kosareva Cloud** | `https://kosareva.cloud` | автоматически добавляется `/v1` | `openai/gpt-4o` по умолчанию; стартовый список: `openai/gpt-4o`, `anthropic/claude-sonnet-4-5`, `google/gemini-2.5-pro`, `deepseek/deepseek-chat` |
| **Custom** | задаётся пользователем | как указано | любой OpenAI-совместимый URL и модель вручную; список моделей можно получить через `/models` |

Дополнительно:
- Для всех провайдеров работает живой каталог `GET {baseUrl}/models` с заголовком `Authorization: Bearer <apiKey>`; список кэшируется в Room по ID провайдера, а встроенные пресеты используются как резервный вариант, если ключ не задан или сеть недоступна.
- RouterAI и Kosareva Cloud понимают короткий Base URL без версии API: `https://routerai.ru` → `/api/v1`, `https://kosareva.cloud` → `/v1` (`LlmClient.normalizeBaseUrl`).
- Kosareva Cloud без API-ключа не отправляет сетевой запрос на `/v1/models` и не показывает ошибку 401 — сразу используется стартовый список моделей (`KosarevaCloud.shouldRequestModels`).
- Для Custom можно указать любой свой OpenAI-совместимый URL, включая локальный сервер; модель задаётся вручную или выбирается из `GET /models`.

## Быстрый старт за 1 минуту (на примере RouterAI)

1. Скачайте `Falke-Code-v4.4-release.apk` из раздела [GitHub Releases v4.4](https://github.com/Falke1-1/Falke-Code/releases/tag/v4.4) и установите APK на Android 7.0+ (`minSdk 24`).
2. Откройте Falke Code → **Настройки** → раздел **«Провайдер и модель AI»** → **«Выбрать провайдера»** → выберите **RouterAI** (Base URL `https://routerai.ru` уже подставлен; `/api/v1` добавляется автоматически).
3. Вставьте API-ключ из личного кабинета `routerai.ru` в поле **«API-ключ RouterAI»**.
4. Нажмите строку модели → в окне **«Выбор модели»** выберите модель (например, `deepseek/deepseek-v4.1-flash-1214`) или обновите список с `GET /models` → нажмите **«Сохранить»**.
5. Вернитесь в чат, напишите первую задачу и отправьте сообщение. При желании отдельную модель для субагентов можно выбрать в **Настройки → Субагенты → «Модель субагентов» → «Выбрать модель субагентов»**.

## Что нового в Falke Code v4.4

**Falke Code v4.4** (`versionCode 63`, `versionName "4.4"`) — релиз с обязательной сверкой актуальной даты и года перед веб-поиском, прокачанным живым предпросмотром (склейка HTML + CSS + JS, локальный HTTP-сервер 127.0.0.1, mock/proxy `/api/...`, перехват JS-ошибок с кнопкой «Исправить ошибку»), минималистичным экраном настроек по макету Primer и обновлённым экраном автообновления в стиле Falke Code.

| Возможность v4.4 | Что именно реализовано в коде |
| --- | --- |
| **Актуальная дата и год перед поиском** | `data/CurrentDateContext.kt`: база — системная дата Android, при первом сетевом ответе дата уточняется по HTTP-заголовку `Date` (`parseHttpDate` / `observeHttpDate`, допуск расхождения `CLOCK_SKEW_TOLERANCE_MS = 10 минут`; если часы устройства сбиты сильнее — используется дата сервера). Блок «АКТУАЛЬНАЯ ДАТА И ГОД» с жёстким правилом добавлен в системный промпт главного агента (`ChatViewModel.buildMessagesJson`) и всех субагентов Explore / Coder / Reviewer, включая Reviewer Fixing (`SubagentPrompts.withCurrentDateContext`). `ToolExecutor.webSearch()` автоматически подставляет текущий год в запросы о свежих версиях SDK, моделей, новостей и документации, заменяет устаревший год, повторяет поиск, если первый HTTP-ответ уточнил дату, и печатает в результате актуальную дату/год/источник. `ToolExecutor.httpGet` и `LlmClient` фиксируют `Date` первого ответа. |
| **Живой предпросмотр: склейка блоков кода** | `data/PreviewAssembler.kt`: отдельные блоки `html` + `css` + `js` склеиваются в единый HTML-документ (`<style>` в `<head>`, `<script>` перед `</body>`); большой файл, разорванный на несколько последовательных блоков, собирается без дублей на стыке и без обрыва посреди тега/строки; точные повторные блоки и уже встроенные CSS/JS не дублируются; оборванный HTML автоматически достраивается (`repairTruncatedDocument` — закрывает незакрытые `<style>`, `<script>`, `<head>`, `<body>`, `<html>`). Предпросмотр собирается по полному тексту сообщения, а не по обрезанному фрагменту `splitMarkdownChunks` (`MarkdownLite(previewSource = …)`, `AssistantBubble`, `StreamingTextChunk`), поэтому длинные ответы больше не дают белый экран. |
| **Живой предпросмотр: локальный HTTP-сервер 127.0.0.1** | `data/PreviewLocalServer.kt`: лёгкий HTTP-сервер на `java.net.ServerSocket` только на `127.0.0.1` отдаёт все файлы рабочей папки проекта (`.html`, `.css`, `.js`, `.json`, изображения, аудио, видео, шрифты) с корректными MIME-типами; `/__preview.html` — склеенный документ из чата; `/__falke/status` — диагностика; `/api/...` проксируется на локальный бэкенд, а если его нет или он не ответил — отвечает mock-роутер `{ok:true, mock:true, method, path, body}`. `tools/PreviewBackendLauncher.kt` находит `server.py` / `app.py` / `server.js` в корне проекта и при наличии Termux запускает его на свободном порту с переменной `PORT=<port>`. `res/xml/network_security_config.xml` разрешает cleartext только для `127.0.0.1` и `localhost`. WebView в `ui/ArtifactPreview.kt` загружает страницу с этого сервера вместо статичного `loadDataWithBaseURL`. |
| **Живой предпросмотр: перехват ошибок и кнопка «Исправить ошибку»** | `data/PreviewErrorBridge.kt` внедряет в каждый HTML-ответ перехват `window.onerror`, `unhandledrejection` и ошибок загрузки ресурсов; `ArtifactPreview.kt` принимает их через JS-мост `window.FalkePreview.reportError(message)` и `WebViewClient` (`onReceivedError` / `onReceivedHttpError`), показывает компактную панель «Ошибка в предпросмотре» с кнопкой **«Исправить ошибку»**, которая сразу отправляет текст ошибки агенту в чат (`viewModel.send(...)`, работает и в голосовом предпросмотре). Дополнительно shim `__falke_root_background` дублирует градиентный фон `html`/`body` фиксированным слоем с пиксельными размерами — обходит особенность WebView, который не рисовал градиент на корне страницы. В системный промпт агента и субагентов добавлено правило `WEB_APP_STRUCTURE_RULE`: писать веб-проекты структурированно (`index.html`, при необходимости `style.css`, `app.js`, `server.py` с чтением `PORT`). |
| **Минималистичный экран настроек по макету Primer** | `ui/SettingsSheet.kt` и `ui/GitHubAuthScreen.kt`: лаконичная шапка `F_` + «Настройки» + круглая кнопка закрытия; крупные карточки-секции радиуса 26 dp с вложенными карточками-строками радиуса 18 dp, увеличенными отступами и промежутками 22 dp; «Выберите провайдера» — мягкая пилюля; фирменные иконки провайдеров `ProviderBrandIcon` (OpenRouter, SubQ, Polza.ai, RouterAI, Kosareva Cloud, Custom) сохранены; кнопки «Выйти» и «Обновить» — аккуратные пилюли, «Выйти» выровнена по правому краю с «Обновить» и по центру строки профиля. Сохранены все разделы и логика: провайдеры, модели, API-ключи, Base URL, субагенты и модель субагентов, контекст, доступ агента, Termux, голоса, MCP, тема, язык, сброс модели субагентов. |
| **Экран обновления в стиле Falke Code** | `ui/UpdateDialog.kt`: шапка с логотипом `F_`, названием «Falke Code» и пилюлей текущей версии; все три состояния («Вышло обновление», «Установлена последняя версия», «Не удалось проверить обновления») в палитре Falke Code (`#4C8DFF`, тёмное стекло, PT Serif); список изменений в отдельной карточке; кнопки «Скачать обновление» и «Позже». `UpdateChecker.RELEASES_API` переведён на официальный репозиторий `Falke1-1/Falke-Code`. |
| **Версия 4.4 и тесты** | `versionCode 63`, `versionName "4.4"`, `APP_VERSION = "4.4"`, `APP_VERSION_LABEL = "v4.4"`. Юнит-тесты: **270**, `0` падений, `0` ошибок — включая `CurrentDateContextTest` (9), `PreviewAssemblerTest` (13), `PreviewErrorBridgeTest` (3), `PreviewLocalServerTest` (6), `UpdateCheckerTest` (3). |

Все возможности v4.3 сохранены: нативные субагенты Explore / Coder / Reviewer, отдельная модель субагентов, живая карточка прогресса, кэширование контекста, Termux, MCP-серверы, голосовой ввод и голосовой чат, SKILL.md как обычный файл проекта, провайдеры OpenRouter / SubQ / Polza.ai / RouterAI / Kosareva Cloud / Custom.

### Русская сводка релиза v4.4

- **Сверка даты и года перед поиском**: главный агент и все субагенты получают актуальную дату и год в системном промпте; при первом сетевом запросе дата уточняется по HTTP-заголовку `Date`, если время на устройстве сбито. В поисковые запросы о свежих версиях SDK, моделей, новостей и документации автоматически подставляется текущий год, устаревший год заменяется.
- **Склейка кода для предпросмотра**: отдельные блоки HTML, CSS и JavaScript, а также разорванный на несколько блоков большой файл автоматически собираются в единый целый документ без дублей и обрывов; длинные ответы больше не обрезаются фрагментом ленты.
- **Живой предпросмотр с локальным сервером**: вместо статичного `loadData` поднимается HTTP-сервер на `127.0.0.1`, отдающий все файлы проекта; `/api/...` уходит на локальный бэкенд (`server.py` / `app.py` / `server.js` в Termux) или в mock-роутер.
- **Перехват ошибок предпросмотра**: `window.onerror` и `unhandledrejection` показываются в окне предпросмотра, кнопка «Исправить ошибку» сразу отправляет текст ошибки агенту в чат. Градиентный фон на `html`/`body` корректно отображается в WebView.
- **Минималистичные настройки**: экран настроек приведён к архитектуре макета Primer — крупные секции, вложенные скруглённые карточки, «воздух», лаконичная типографика; фирменные иконки провайдеров и все существующие пункты сохранены.
- **Экран обновлений Falke Code**: обновлённый диалог с логотипом `F_`, PT Serif, синим `#4C8DFF` и карточкой списка изменений; проверка идёт по официальному репозиторию `Falke1-1/Falke-Code`.
- **Версия и тесты**: Falke Code v4.4 (`versionCode 63`, `versionName "4.4"`), **270 юнит-тестов**, 0 падений.

## First screen: what Falke Code does

| Capability | What it gives the user |
| --- | --- |
| **GitHub Device Flow** | Вход в собственный GitHub-аккаунт без бэкенда и client secret: крупный 8-символьный код, автокопирование, двухшаговый онбординг (GitHub → AI) и клонирование репозитория в один тап. |
| **Provider switcher** | Карточки провайдеров OpenRouter, SubQ, Polza.ai, RouterAI, Kosareva Cloud и Custom с фирменными векторными логотипами, акцентами и бейджем активного провайдера. |
| **Live model catalog** | `GET {baseUrl}/models` по нажатию «Обновить у [Провайдер]», при открытии окна выбора модели и переключении вкладки провайдера; кэш в Room по ID провайдера. |
| **4M context** | SubQ Savant 1.5, Savant Latest и Savant 1.4 — окно 4 000 000 токенов; лимиты других моделей берутся из каталога. |
| **Prompt cache** | Стабильный `prompt_cache_key` на чат, ephemeral `cache_control`, нормализация cached tokens и индикатор `Cache N% · Saved $X`. |
| **Smart Auto mode** | Auto выбирает Fast для простого диалога и Deep для кода, файлов, Git, Termux, shell и работы с системой. |
| **Pin, edit, regenerate** | Закрепление чатов в списке, редактирование своего сообщения на месте с немедленным ответом, регенерация после завершённых и остановленных ответов. |
| **Termux runner** | Инструмент `run_termux` и кнопка «Запустить в Termux» для `javac`, `python`, `./gradlew test`, `node` с понятной подсказкой при отсутствии Termux. |
| **Issue → Fix → Pull Request** | «GitHub Issues» показывает открытые Issues (PR отфильтрованы), кнопка «Исправить и создать PR» создаёт ветку `fix/issue-{number}`, коммитит, пушит и открывает PR с телом, начинающимся с `Closes #{number}`. |
| **Voice** | Кнопка голосового ввода в поле сообщения и отдельный голосовой чат с озвучкой и hands-free циклом. |

## Official Agent Skill — Android ADB Env Doctor (Free)

**Android ADB Env Doctor** is our official free `SKILL.md` for **Claude Code, Cursor, OpenCode and Codex CLI**. It automatically diagnoses and fixes a broken ADB connection (`unauthorized` / `offline`), stuck Gradle daemons, and Java / Android SDK path mismatches.

**Android ADB Env Doctor** — бесплатный официальный `SKILL.md` для **Claude Code, Cursor, OpenCode и Codex CLI**, который автоматически диагностирует и чинит отвалившийся ADB (`unauthorized` / `offline`), зависшие Gradle-демоны и несовпадение путей Java / Android SDK.

**[Get Android ADB Env Doctor on Agensi.io →](https://www.agensi.io/skills/android-adb-env-doctor)** · Free ($0)

## Show Android App

<p align="center">
  <img src="docs/screenshots/showcase_core_v40.png" width="100%" alt="Falke Code v4.0 core UI: chat, floating dock, Project and Usage menus, provider settings"/>
</p>
<p align="center"><em>Основной интерфейс Falke Code: чат, плавающий док, меню «Проект» и «Расход и время», настройки провайдера и Git.</em></p>

<p align="center">
  <img src="docs/screenshots/showcase_voice_v40.png" width="100%" alt="Falke Code live voice chat with Falke Bug, orbit aura and voice picker"/>
</p>
<p align="center"><em>Голосовой чат: Falke Bug с реактивной аурой, потоковые субтитры и выбор голоса ElevenLabs HD / Google.</em></p>

## Table of contents

- [Поддерживаемые провайдеры из коробки](#поддерживаемые-провайдеры-из-коробки)
- [Быстрый старт за 1 минуту (на примере RouterAI)](#быстрый-старт-за-1-минуту-на-примере-routerai)
- [Что нового в Falke Code v4.4](#что-нового-в-falke-code-v44)
- [First screen: what Falke Code does](#first-screen-what-falke-code-does)
- [Official Agent Skill — Android ADB Env Doctor (Free)](#official-agent-skill--android-adb-env-doctor-free)
- [Product tour](#product-tour)
- [Model providers and live catalog](#model-providers-and-live-catalog)
- [GitHub Issue → Fix → Pull Request](#github-issue--fix--pull-request)
- [Termux runner](#termux-runner)
- [Voice input and voice chat](#voice-input-and-voice-chat)
- [MCP servers](#mcp-servers)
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

1. **Первый запуск (два шага).** Шаг 1 подключает GitHub через Device Flow: приложение показывает 8-символьный код, копирует его в буфер и опрашивает токен. Шаг 2 подключает AI: можно сразу вставить ключ OpenRouter и начать на `openrouter/free`, либо выбрать SubQ, Polza.ai, RouterAI, Kosareva Cloud или Custom в настройках.
2. **Чат и агентский цикл.** Композер поддерживает режимы Auto / Fast / Deep, вложения, фото и живой учёт контекста. Агент работает в песочнице проекта с файловыми инструментами, веб-поиском, загрузкой URL, Git, shell, Termux и MCP-инструментами, а при полном доступе — ещё и с субагентами.
3. **Выбор модели («Выбор модели»).** Верхний ряд переключает провайдеров, а не отдельные модели. Каждая вкладка фильтрует список, счётчик моделей, кнопку обновления и поле ручного ввода модели. При переключении вкладки загружается живой каталог `/models` этого провайдера.
4. **Настройки («Настройки»).** Пять разделов в минималистичной сетке Primer: «Аккаунт и GitHub», «Провайдер и модели AI», «Режим и внешний вид», «Субагенты», «Инструменты и система». Список настроек построен на `LazyColumn`, секции — крупные карточки с вложенными лёгкими карточками-строками, тяжёлые блоки сворачиваются, фирменные иконки провайдеров и поля кэшируются.
5. **История чатов.** Закреплённые чаты сверху, открытый чат сразу на последнем сообщении, плавающая кнопка ↓ для возврата вниз, редактирование своего сообщения и регенерация ответа.
6. **Субагенты.** В полном доступе главный агент может вызвать Explore / Coder / Reviewer через `spawn_subagent`; в чате появляется живая карточка субагентов с таймером, кэшем контекста и списком изменённых файлов.
7. **GitHub Issues.** Из меню или Настройки → «GitHub Issues · исправить и создать PR» можно посмотреть открытые Issues и запустить сценарий Issue → Fix → PR.
8. **Голосовой чат.** Hands-free цикл с распознаванием речи, ответами агента и озвучкой ElevenLabs HD / Google TTS.
9. **Живой предпросмотр («Смотреть ▶»).** Код из ответа (в том числе несколько блоков HTML + CSS + JS) склеивается в единый документ и открывается на локальном HTTP-сервере `127.0.0.1`: сервер отдаёт файлы текущего проекта, проксирует `/api/...` на локальный бэкенд или mock-роутер, а ошибки JS и сети показываются с кнопкой «Исправить ошибку» для отправки агенту.

## Model providers and live catalog

| Provider | Default Base URL | Default model | Notes |
| --- | --- | --- | --- |
| **OpenRouter** | `https://openrouter.ai/api/v1` | `openrouter/free` | Публичный `/models`; бесплатные модели определяются по нулевой цене или `:free`; аудио/только-картиночные модели фильтруются из чата. |
| **SubQ (Subquadratic)** | `https://api.subq.ai/v1` | `subq-savant-1.5` | Каталог: `subq-savant-1.5`, `subq-savant-latest`, `subq-savant-1.4` — у каждой 4M контекста. |
| **Polza.ai** | `https://api.polza.ai/api/v1` | `deepseek/deepseek-v4.1-flash-1017` | Официальный лаймовый знак (`#B2F72A`) с polza.ai. |
| **RouterAI** | `https://routerai.ru` (авто → `/api/v1`) | `deepseek/deepseek-v4.1-flash-1214` | Встроенный российский шлюз; официальный синий знак (`#2D67F6`) с routerai.ru. |
| **Kosareva Cloud** | `https://kosareva.cloud` (авто → `/v1`) | `openai/gpt-4o` | Оплата в рублях · GPT, Claude, Gemini и другие модели; стартовый список из 4 моделей, `/v1/models` только с ключом. |
| **Custom** | задаётся пользователем | задаётся пользователем | Любой OpenAI-совместимый URL или локальный сервер; терминальный знак `>_`. |

Запрос списка моделей — стандартный OpenAI-совместимый `GET {baseUrl}/models` с `Authorization: Bearer <apiKey>`, если ключ задан. Для RouterAI сохранённый Base URL `https://routerai.ru` нормализуется в `https://routerai.ru/api/v1`, для Kosareva Cloud `https://kosareva.cloud` — в `https://kosareva.cloud/v1`. Список кэшируется в памяти и в Room по ID провайдера, поэтому переключение вкладок сразу показывает модели выбранного провайдера. Встроенные пресеты используются только как офлайн/без-ключа fallback.

## GitHub Issue → Fix → Pull Request

Экран «GitHub Issues» показывает открытые Issues репозитория проекта:
1. `GET https://api.github.com/repos/{owner}/{repo}/issues?state=open` — записи с `pull_request` отфильтровываются.
2. У каждой Issue есть кнопка **«Исправить и создать PR»**.
3. Falke Code запускает агента с номером, заголовком и текстом Issue, ждёт исправления, затем:
   - создаёт или переключается на ветку `fix/issue-{number}` через JGit;
   - коммитит все изменения в этой ветке;
   - пушит ветку в `origin` (никогда не делает merge в `main` локально);
   - вызывает `POST https://api.github.com/repos/{owner}/{repo}/pulls` с телом, начинающимся с `Closes #{number}`.
4. Созданный Pull Request показывается карточкой с заголовком, номером и кликабельной ссылкой на GitHub — и в экране Issues, и в чате.

## Termux runner

Falke Code интегрирован с официальным сервисом Termux `RUN_COMMAND`:
- **Инструмент агента:** `run_termux(command, timeout_sec?)` запускает `javac`, `python`, `./gradlew test`, `node` и другие команды в фоне (`app-shell` runner), перехватывает stdout, stderr и код возврата через `PendingIntent` и отдаёт результат модели.
- **Кнопка в интерфейсе:** Настройки → «Запустить в Termux» открывает диалог команд с пресетами (`./gradlew test`, `javac -version`, `python --version`, `node --version`) и запускает Termux как видимую терминальную сессию. В просмотре файла доступна кнопка «Запустить в Termux · <команда>» с подбором команды через `termuxCommandFor(path)`.
- Проект экспортируется в `/storage/emulated/0/Download/FalkeCode/<project>` (без `.git`, `build`, `.gradle`), чтобы UID Termux мог читать и компилировать его.
- На устройстве без Termux (или с отключёнными внешними командами) приложение объясняет, что установить и как включить `allow-external-apps=true` в `~/.termux/termux.properties`, а также выполнить `termux-setup-storage`.

## Voice input and voice chat

- **Голосовой ввод в поле сообщения:** `VoiceInputButton` (`ui/VoiceInput.kt`) использует Android `SpeechRecognizer` (`RecognizerIntent.ACTION_RECOGNIZE_SPEECH`) с partial results и языком устройства; распознанный текст аккуратно добавляется к уже набранному тексту.
- **Голосовой чат:** `VoiceChatScreen` (`ui/VoiceChatScreen.kt`) ведёт hands-free цикл «слушаю → думаю → говорю». При недоступности `SpeechRecognizer` включается резервный режим `AudioRecord` + VAD → WAV → Whisper/STT endpoint (`data/VoiceAudio.kt`, `transcribeVoice`).
- **Озвучка:** ElevenLabs `eleven_flash_v2_5` (MP3-кэш), системный Google TTS и Edge Neural TTS как fallback (`data/VoiceEngine.kt`); `BargeInMonitor` позволяет перебить озвучку голосом.

## MCP servers

- В **Настройки → Инструменты и система → «MCP-серверы»** добавляются удалённые MCP-серверы: имя (namespace `mcp__<имя>__`), URL, токен, заголовок авторизации (по умолчанию `Authorization`) и транспорт **Streamable HTTP** (`http`) или legacy **SSE** (`sse`).
- Токены хранятся в Android Keystore (AES256-GCM, ключ `subq_mcp_token_key`).
- MCP-инструменты подключаются только в режиме полного доступа (`ToolScope.FULL`); мутирующие и неизвестные вызовы требуют подтверждения через карточку одобрения.

## How Falke Code uses Savant

> Направьте Savant на целый Android-проект — исходники, Gradle-файлы, вывод инструментов и часы диалога — и дайте ему править, собирать и коммитить по репозиторию. **Без чанкинга, без RAG и без индекса эмбеддингов.** Один растущий контекст, 228M+ токенов в одной сессии, 95.1% попаданий в prefix cache.

Savant — движок рассуждений в агентском цикле. Каждый ход отправляет в модель всю переписку: системный промпт, схемы инструментов, полное содержимое прочитанных файлов, каждый результат shell-команды и каждый предыдущий ответ. Поэтому модель не должна заново искать файл через retrieval — он всё ещё в запросе. Механика описана в разделе [Context engineering in depth](#context-engineering-in-depth).

## Why long context matters

Most mobile coding assistants retrieve a few snippets with RAG and hope the answer is in there. Falke Code is designed around the opposite idea: **the model should see the whole project, not a guess about the project.**

- **Whole repositories, one conversation.** Source files, directory trees, tool output, build errors and the user's corrections live in a single growing context. There is no chunking pipeline, no embedding index and no "lost in the middle" retrieval bet.
- **A real file graph.** The agent explores the project the way a developer does: `list_files`, `search_text`, `read_file`, then jumps between callers and definitions while the full picture stays in context.
- **Long-running autonomy.** Multi-hour sessions, thousands of tool calls and hundreds of millions of tokens can pass through one dialogue because the context window is measured in millions, not thousands.
- **Reasoning stays on.** `reasoning_content` is streamed and kept in a dedicated, collapsible thinking block, so the model's plan is visible without polluting the final answer.

## Context engineering in depth

1. **One continuous conversation.** System prompt, tool schemas, every tool call and every tool result stay in the same message list. The model can re-read a file it saw 500 calls ago without a retrieval round-trip.
2. **Dynamic limits from `/models`.** Context size is read per model from the provider's model list, with sane fallbacks, so a new SubQ model with a larger window is picked up without an app update.
3. **Live token meter.** The composer shows context usage in real time (exact API usage tokens when available, a local estimate otherwise), including base64/image overhead. Tapping the chip opens a detailed usage popover.
4. **Automatic summarization at 80%.** When the dialogue approaches the window limit (`AUTO_COMPRESS_THRESHOLD = 0.8f`), Falke Code compresses older turns into a structured summary while preserving the task, decisions, file paths and open questions, then continues seamlessly.
5. **Prefix caching.** The stable system prompt and tool schema prefix are reused across turns; `PromptCachePolicy` uses a stable per-chat `prompt_cache_key` and up to four ephemeral `cache_control` breakpoints, which measured a **95.1% prefix cache hit rate** during the stress test.
6. **Streaming tool loop.** Reasoning, answer text and tool calls arrive over one SSE connection and are appended back into the same context, so the agent never restarts from scratch. Text deltas are coalesced in a 32 ms window before the UI state updates, while tool calls, usage and completion chunks pass through immediately.
7. **Fast turns without losing the cache.** The Auto / Fast / Deep switch shapes each turn on the device: Fast omits the tool schemas and asks for low reasoning effort, Deep sends every tool with high effort, and Auto classifies the message in under 1 ms. The system prompt prefix is never rewritten, so every mode still hits the prefix cache.

## Architecture

Falke Code is a single-module, fully native Android app. There is no WebView-based UI layer and no cross-platform runtime; the system WebView is used only for the live HTML/SVG artifact preview powered by the local `127.0.0.1` server.

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.2.10 |
| UI | Jetpack Compose, Material 3; system WebView only for the live artifact preview |
| Typography | PT Serif as the single Material 3 family; monospace only for code, diffs, IDs, branches and terminal commands |
| State | MVVM + `StateFlow` (`AndroidViewModel`) |
| Persistence | Room (chats, messages, per-provider model cache, MCP servers, telemetry), `EncryptedSharedPreferences` |
| Networking | OkHttp with SSE streaming (`reasoning_content`, `tool_calls`, usage), coalesced into 32 ms UI updates |
| Providers | OpenRouter, SubQ, Polza.ai, RouterAI, Kosareva Cloud, Custom (OpenAI-compatible); live `GET {baseUrl}/models` + presets fallback |
| Git | JGit 6.10 (clone, status, diff, commit, push, pull, restore, issue branches) |
| GitHub | Device Flow OAuth, Issues list, Pull Request creation |
| On-device runner | Termux `RUN_COMMAND` (`com.termux.RUN_COMMAND` + `PendingIntent` result) |
| Vision / OCR | Native direct multimodal image pipeline (EXIF/1568 px JPEG) + offline fallback ML Kit 16.0.1 & Tesseract4Android 4.8 (rus+eng) |
| Subagents | Native `spawn_subagent` runtime: Explore / Coder / Reviewer, up to 3 parallel, battery-aware (`BatteryPolicy`), optional separate provider/model |
| Artifact preview | System WebView fed by a local `127.0.0.1` HTTP server (`PreviewLocalServer`): merged multi-block HTML/CSS/JS, project files, mock/proxy `/api/...`, JS error bridge |
| Current date context | `CurrentDateContext`: Android system date + first-response HTTP `Date` verification, current-year injection into web-search queries and agent/subagent prompts |
| MCP | Remote MCP over Streamable HTTP / SSE, tokens in Android Keystore |
| Voice | `SpeechRecognizer` voice input, hands-free voice chat, `AudioRecord` + VAD + Whisper/STT fallback, ElevenLabs / Google / Edge TTS |
| Thinking modes | On-device classifier: Auto / Fast / Deep, per-turn tool filtering and `reasoning_effort` with a 400-driven per-model fallback |
| Tests | JUnit: **270 unit tests, 0 failures** (`./gradlew :app:testDebugUnitTest`) |
| Build | Gradle Kotlin DSL, Android Gradle Plugin 9.5.3, Kotlin 2.2.10, compileSdk 37, minSdk 24, targetSdk 35, versionCode 63, versionName 4.4 |

All image work is native and on-device: photos are decoded, EXIF-rotated, scaled to 1568 px and JPEG-compressed locally before sending, and the OCR fallback (ML Kit for Latin, Tesseract for Cyrillic) runs entirely offline on the phone. No third-party vision service is called and the selected model is never substituted.

```text
app/src/main/java/com/example/subq_code/
├── data/      # Room, settings, Git, GitHub API, voice, vision/OCR, model catalog, Subagents, PromptCachePolicy,
│              # CurrentDateContext, PreviewAssembler, PreviewLocalServer, PreviewErrorBridge
├── network/   # LLM client (SSE + /models), request gate, SubagentLlmGateway
├── mcp/       # remote MCP client (Streamable HTTP / SSE)
├── tools/     # ToolExecutor, TermuxRunner, PreviewBackendLauncher, SandboxGuard, DestructiveCommandGuard
└── ui/        # Compose screens, chat view model, SubagentsPanel, UpdateDialog, ArtifactPreview, Falke Bug mascot, theme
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

This validated long-context stability, tool-call reliability and memory behavior under sustained load on mid-range mobile hardware.

## Build from source and tests

**Requirements:** Android SDK (compile SDK 37), JDK 17+ (the project is normally built with JDK 21/25), and an Android device or emulator.

```bash
git clone https://github.com/Falke1-1/Falke-Code.git
cd Falke-Code
# point Gradle at your SDK (this file is intentionally not committed)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew :app:testDebugUnitTest  # 270 unit tests
./gradlew :app:assembleDebug      # installable debug APK
./gradlew :app:assembleRelease    # minified R8 release APK (signed with CN=Falke1-1)
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

All brand marks in the provider picker are embedded as Compose vector paths; no external assets are downloaded at runtime. API keys and Git credentials are entered in the app settings at runtime and stored encrypted on the device; nothing secret is required at build time.

## Download

The latest APK is published in [GitHub Releases](https://github.com/Falke1-1/Falke-Code/releases/latest) (**v4.4**, asset `Falke-Code-v4.4-release.apk`). Release APKs are signed with the developer's official release key (`CN=Falke1-1`); the key itself is not distributed with the source. Because earlier versions used a development key, upgrading from them requires uninstalling the old version once.

## Documentation and brand assets

- `docs/mascot/` — Falke Bug mascot: default, smart (glasses), silly (`> <`) and coding-behind-a-laptop variants (transparent PNG + SVG), plus the F_ brand logo `falke_code_logo.png`.
- `docs/screenshots/` — Falke Code showcase collages (core UI / glass menus and live voice chat).
- `docs/release-notes/` — release notes and changelog material.
- `docs/SubQ_Code_Pitch_Deck.docx` / `.txt` — the 6-slide English pitch deck with Russian notes.

## Security and privacy

- API keys, GitHub tokens, MCP tokens and passwords are encrypted with **AES256-GCM** backed by the **Android Keystore**; they never enter prompts, logs or the repository.
- **SandboxGuard** canonicalizes every file path, blocks system partitions, and forces an approval card for destructive or privileged actions.
- `run_shell` and `run_termux` require explicit approval (one time, for the chat, or deny) unless the user has enabled full access.
- Destructive commands are additionally checked by `DestructiveCommandGuard`; subagents never execute destructive commands.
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
> *(It all started on December 7, when I discovered SubQ and their free trial. I took it as a challenge to build something genuinely useful for everyday people — taking myself as the first example. I realized I couldn't stay glued to a desktop computer all day because of studies and daily life, while a phone is always in my pocket. That sparked the idea to bring a desktop-grade coding agent workflow to Android, combining my own design with the power of SubQ Savant. I am deeply grateful to everyone using my app — please use it wisely and responsibly. I also ask that no one impersonate the creator of this project: the sole author and developer of Falke Code is **Arseniy Semenov (`FALKE1_1`)**.)*

</details>
