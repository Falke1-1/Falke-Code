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
  <b>An autonomous mobile AI coding agent for Android, built around a 4M-token context.</b><br/>
  From a task to a Git commit — straight from your pocket.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white"/>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white"/>
  <img alt="Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%C2%B7%20Material%203-4285F4"/>
  <img alt="Version" src="https://img.shields.io/badge/version-v4.0-4C8DFF"/>
</p>

---

Falke Code is a native Android application that turns a phone into a real coding agent, not a chat viewer. It runs a full agent loop on-device: it reads and edits project files, executes sandboxed shell commands, works with USB OTG and SD-card storage, commits and pushes through JGit, listens and speaks in a hands-free voice loop, and sends camera photos directly to the selected multimodal model, with fully on-device OCR as a fallback.

It is powered by the **SubQ API** and the **SubQ Savant 1.4** model with an **ultra-long 4M-token context window** — large enough to hold entire repositories, build logs and long multi-turn sessions without losing the thread.

**v4.0 is the Falke Code brand release:** the new F_ launcher icon and mini-mark, the Falke Bug mascot with its F_ laptop sticker, a floating iOS-style glass dock and Apple Liquid Glass menus (Haze 1.7.3 on the compact header and dock only), noble Serif typography, per-chat automatic billing from `usage.cost` and `/v1/models`, and a low-latency streaming voice chat with barge-in, live mascot animation and automatic Whisper-STT fallback for Chinese ROMs.

## How Falke Code uses Savant

> Pointed Savant at a whole Android project — sources, Gradle files, tool output and hours of dialogue — and let it edit, build and commit across the repo. **No chunking, no RAG, no embedding index.** One growing context, 228M+ tokens in a single session, 95.1% prefix cache hit rate.

Savant is the only reasoning engine in the agent loop. Every turn sends the entire conversation back to Savant: system prompt, tool schemas, the full file contents it has read, every shell result and every previous answer. That is what makes repository-scale work on a phone possible — the model never has to re-discover a file through retrieval, because it is still in the request. See [Context engineering in depth](#context-engineering-in-depth) for the mechanics (dynamic `/models` limits, live token meter, summarization at 80%, prefix caching).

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

- [Show Android App](#show-android-app)
- [How Falke Code uses Savant](#how-falke-code-uses-savant)
- [Why long context matters](#why-long-context-matters)
- [Feature highlights](#feature-highlights)
- [Architecture](#architecture)
- [Context engineering in depth](#context-engineering-in-depth)
- [Real-device validation](#real-device-validation)
- [Built for The Contextmaxxing Competition](#built-for-the-contextmaxxing-competition)
- [Build from source](#build-from-source)
- [Download](#download)
- [Documentation and brand assets](#documentation-and-brand-assets)
- [Security and privacy](#security-and-privacy)
- [License and brand protection](#license-and-brand-protection)
- [История создания / Origin Story](#история-создания--origin-story)
- [Team & QA Beta Testers](#team--qa-beta-testers)
- [Copyright](#copyright)

## Why long context matters

Most mobile coding assistants retrieve a few snippets with RAG and hope the answer is in there. Falke Code is designed around the opposite idea: **the model should see the whole project, not a guess about the project.**

- **Whole repositories, one conversation.** Source files, directory trees, tool output, build errors and the user's corrections live in a single growing context. There is no chunking pipeline, no embedding index and no "lost in the middle" retrieval bet.
- **A real file graph.** The agent explores the project the way a developer does: `list_files`, `search_text`, `read_file`, then jumps between callers and definitions while the full picture stays in context.
- **Long-running autonomy.** Multi-hour sessions, thousands of tool calls and 200M+ tokens can pass through one dialogue because the context window is measured in millions, not thousands.
- **Reasoning stays on.** `reasoning_content` is streamed and kept in a dedicated, collapsible thinking block, so the model's plan is visible without polluting the final answer.

## Feature highlights

| Area | What it does |
| --- | --- |
| **Voice loop** | Streaming speech-to-text → SubQ Savant 1.4 → sentence-by-sentence ElevenLabs HD / Edge / Google TTS with prefetch, barge-in via AEC VAD, and automatic AudioRecord + Whisper fallback on HyperOS / MIUI / ColorOS / HarmonyOS. |
| **Liquid Glass UI** | Floating iOS-style glass dock (Chat / Voice / Project / Usage) and Haze-backed header, lightweight gradient glass menus, electric-blue spring highlight and 60 FPS draw-phase mascot animations. |
| **Per-chat billing** | Exact `usage.cost` from the provider, cached `/v1/models` pricing (prompt, completion, cache read/write), local Falke/SubQ fallbacks and a custom tariff with USD/RUB conversion; a live cost badge and per-chat breakdown in the usage panel. |
| **Unified project** | One default `Falke Code` project with a lossless migration of old default folders (`subq-code`, `SubQ Code`, `Falke_Code`): chats, files and API keys are preserved. |
| **Transparent reasoning** | Live SSE streaming of `reasoning_content` into a collapsible "Reasoning" block, separate from the answer. |
| **20+ local tools** | File I/O (`read_file`, `write_file`, `edit_file`, `list_files`, `delete_file`), storage discovery, sandboxed `run_shell`, web search, URL fetch, app launch, NetBeans project generator. |
| **Full Git via JGit** | `clone`, `init`, `status`, `diff`, `commit`, `log`, `push`, `pull`, `restore` — the agent reads saved Git settings instead of asking for the URL or token in chat. |
| **Direct vision + OCR** | A photo is prepared in the background (EXIF rotation, 1568 px, JPEG 85%) and sent straight to the selected multimodal model; offline ML Kit (Latin) + Tesseract (rus+eng) OCR is a silent fallback only when the model answers 400 that images are unsupported. |
| **Auto / Fast / Deep thinking** | One-tap text switch by the model picker: Fast keeps only the web tools (`web_search`, `fetch_url`) and asks for low reasoning effort while the system prefix stays unchanged for cache hits; Deep sends every tool with high effort; Auto classifies in under 1 ms. Raw `<web_search>` XML printed by non-standard models is turned into a real tool call and never shown in the bubble. |
| **Faster first token** | The API connection is warmed up once in the background on entering a chat or switching provider (3 s timeout, errors ignored), and incoming SSE tokens are batched in a 32 ms window before `StateFlow` updates (~30 UI updates per second instead of hundreds). |
| **Live artifacts** | Generated HTML/SVG opens in a full-screen WebView preview ("Смотреть ▶"). |
| **USB OTG / SAF** | Read tasks and write results to external drives and SD cards through the Storage Access Framework. |
| **Defense mode** | For educational Java/NetBeans work, answers include a compact "🎓 На защиту (кратко)" cheat-sheet of 2–3 sentences per task. |
| **Hardware-backed security** | API keys, GitHub PATs and remote MCP tokens are encrypted with AES256-GCM through the Android Keystore; risky actions require explicit approval cards. |
| **Remote MCP servers** | Streamable HTTP / SSE over HTTPS with Room-persisted server list, namespaced tools (`mcp__server__tool`), a fixed deterministically sorted tool list per session, a hard 30 s timeout and Deep-mode-only schemas to protect the prefix cache. |
| **Usage & speed panel** | Per-request telemetry persisted in Room (30-day retention): cache read/write, uncached input and output tokens, TTFT, output tok/s, nearest-rank P50/P95, API vs tool time, per-model stats, per-chat spend with cache savings and context-layer distribution, and a cached Canvas trend graph with 5 min / 15 min / 1 hour / All periods. |
| **Clarify and stay in control** | In Deep mode the agent can ask structured questions with `ask_user` (single/multi choice plus a free-form comment), and a loop guard pauses the turn after 3 identical tool calls or 3 identical errors with Continue / Hint / Stop. |

## Architecture

Falke Code is a single-module, fully native Android app. There is no WebView-based UI layer and no cross-platform runtime.

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 |
| State | MVVM + `StateFlow` (`AndroidViewModel`) |
| Persistence | Room (chats, messages, model cache), `EncryptedSharedPreferences` |
| Networking | OkHttp with SSE streaming (`reasoning_content`, `tool_calls`, usage, cost), coalesced into 32 ms UI updates |
| Glass effects | Haze 1.7.3 on the compact header and floating dock; lightweight gradient glass for large menus to keep Helio G99 at 60 FPS |
| Git | JGit 6.10 |
| Vision / OCR | Native direct multimodal image pipeline (EXIF/1568px JPEG) + offline fallback ML Kit 16.0.1 & Tesseract4Android 4.8 (rus+eng) |
| Thinking modes | On-device classifier: Auto / Fast / Deep, per-turn tool filtering (Fast keeps the web tools), a mode note appended after the stable prefix, `reasoning_effort` with a 400-driven per-model fallback, and a parser that converts raw `<web_search>` XML into real tool calls |
| Build | Gradle Kotlin DSL, Android Gradle Plugin 9, JDK 25 toolchain |

All image work is native and on-device: photos are decoded, EXIF-rotated, scaled to 1568 px and JPEG-compressed locally before sending, and the OCR fallback (ML Kit for Latin, Tesseract for Cyrillic) runs entirely offline on the phone. No third-party vision service is called and the selected model is never substituted.

```text
app/src/main/java/com/example/subq_code/
├── data/      # Room, settings, Git, voice, vision/OCR, model catalog
├── network/   # LLM client (SSE), request gate
├── tools/     # ToolExecutor (20+ tools), SandboxGuard
└── ui/        # Compose screens, chat view model, mascot, theme
```

The UI is drawn around the **Falke Bug** mascot, a voxel pixel-art character rendered entirely on a Compose `Canvas` with animations read in the draw phase, so frames update without recomposition.

## Context engineering in depth

The 4M-token window is treated as a first-class engineering resource, not a marketing number.

1. **One continuous conversation.** System prompt, tool schemas, every tool call and every tool result stay in the same message list. The model can re-read a file it saw 500 calls ago without a retrieval round-trip.
2. **Dynamic limits from `/models`.** Context size is read per model from the provider's model list, with sane fallbacks, so a new SubQ model with a larger window is picked up without an app update.
3. **Live token meter.** The composer shows context usage in real time (exact API usage tokens when available, a local estimate otherwise), including the base64/image overhead. Tapping the chip opens a detailed usage popover.
4. **Automatic summarization at 80%.** When the dialogue approaches the window limit, Falke Code compresses older turns into a structured summary while preserving the task, decisions, file paths and open questions, then continues seamlessly.
5. **Prefix caching.** The stable system prompt and tool schema prefix are reused across turns, which measured a **95.1% prefix cache hit rate** during the stress test — long context without paying full price for it on every call.
6. **Streaming tool loop.** Reasoning, answer text and tool calls arrive over one SSE connection and are appended back into the same context, so the agent never restarts from scratch. Text deltas are coalesced in a 32 ms window before the UI state updates, while tool calls, usage and completion chunks pass through immediately.
7. **Fast turns without losing the cache.** The Auto / Fast / Deep switch shapes each turn on the device: Fast keeps only the web tools and asks for low reasoning effort, Deep sends every tool with high effort, and Auto classifies the message in under 1 ms. The system prompt prefix is never rewritten (the mode note is appended at its end), so every mode still hits the prefix cache. If a model prints a tool call as raw `<web_search>` XML, the client extracts the query, runs the real tool and strips the tags.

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

## Built for The Contextmaxxing Competition

| Criterion | How Falke Code addresses it |
| --- | --- |
| **Use of long context** | Whole-repo work without RAG or chunking, dynamic `/models` limits, live token accounting, 80% auto-summarization and 95.1% prefix caching on a 4M-token window. |
| **Technical execution** | Native Kotlin 2.2 / Compose app with Room, SSE streaming batched into 32 ms UI updates, JGit, a direct multimodal photo pipeline with on-device ML Kit + Tesseract OCR fallback, a sub-millisecond thinking-mode classifier, Keystore encryption, SandboxGuard, a 20+ tool executor and a custom Canvas mascot; validated over 10 hours and 3,000+ tool calls on a real device. |
| **Usefulness** | A developer can clone, edit, build, commit and push a project entirely from a phone, including voice-only operation and camera parsing of math and diagrams. |
| **Originality** | A mobile-first autonomous agent built around an ultra-long context instead of retrieval, with direct multimodal photo input, a sub-millisecond mode classifier and a hardware-backed security model. |

## Build from source

**Requirements:** Android SDK (compile SDK 36), JDK 25 (a 17+ toolchain also works via Gradle toolchains), and an Android device or emulator.

```bash
git clone https://github.com/Falke1-1/Falke-Code.git
cd Falke-Code
# point Gradle at your SDK (this file is intentionally not committed)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew assembleDebug     # installable debug APK
./gradlew assembleRelease   # minified release APK (unsigned without a signing config)
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

API keys and Git credentials are entered in the app settings at runtime and stored encrypted on the device; nothing secret is required at build time.

## Download

The latest APK is published in [GitHub Releases](https://github.com/Falke1-1/Falke-Code/releases/latest) (**v4.0**). Release APKs are signed with the developer's official release key (`CN=Falke1-1`); the key itself is not distributed with the source. Because v3.8.3 and earlier used a development key, upgrading from them requires uninstalling the old version once.

## Documentation and brand assets

- `docs/mascot/` — Falke Bug mascot: default, smart (glasses), silly (`> <`) and coding-behind-a-laptop variants (transparent PNG + SVG), plus the F_ brand logo `falke_code_logo.png`.
- `docs/screenshots/` — Falke Code v4.0 showcase collages (core UI / glass menus and live voice chat).
- `docs/SubQ_Code_Pitch_Deck.docx` / `.txt` — the 6-slide English pitch deck with Russian notes.

## Security and privacy

- API keys, GitHub tokens and passwords are encrypted with **AES256-GCM** backed by the **Android Keystore**; they never enter prompts, logs or the repository.
- **SandboxGuard** canonicalizes every file path, blocks system partitions, and forces an approval card for destructive or privileged actions.
- The agent uses Git credentials already saved in settings instead of asking for them in chat.
- No API keys, tokens or private paths are committed to this repository.

## License and brand protection

- **Code:** [Business Source License 1.1](LICENSE) (BSL 1.1). Everyone may download, study, modify and use Falke Code for free for personal, educational and internal non-commercial purposes. Commercial cloning, competing services or commercial redistribution require a written license from the author. Each released version converts to the **Apache License 2.0** on **2030-12-20** (four years after release).
- **Brand:** the **Falke Code** name, the **F_** logo and launcher icon, the interface design and the **Falke Bug** mascot are exclusive trademarks of the author. Forks may not use them. See [TRADEMARKS.md](TRADEMARKS.md) for the full policy and the privacy guarantees (API keys encrypted locally with the Android Keystore; no telemetry upload).

## История создания / Origin Story

<p align="center">
  <img src="docs/mascot/silly_bug_perch.png" width="100%" alt="Falke Bug perched on a neon wire"/>
</p>

> Всё началось 7 декабря, когда я узнал о существовании SubQ и их бесплатном тестовом периоде. Я принял это как вызов — сделать что-то по-настоящему полезное для обычного пользователя, взяв за пример самого себя.
>
> Я понял, что не могу вечно сидеть за компьютером и работать с агентом только на ПК — есть учёба и повседневные дела, а вот телефон всегда под рукой. Тогда и родилась идея перенести этот опыт на смартфон: несмотря на ограничения архитектуры Android, сделать мобильного агента, который сможет спокойно писать код и решать задачи почти так же, как на ПК. В тот же момент я гонял модель Savant 1.4 от SubQ — она мне очень понравилась, и я решил объединить свою идею, свой дизайн и мощь SubQ в одном приложении.
>
> Всем, кто пользуется моим приложением, я искренне благодарен — прошу использовать его с умом и не злоупотреблять им. Также прошу никого не выдавать себя за создателя этого проекта: единственным автором и разработчиком Falke Code являюсь я — **Арсений Семёнов (`FALKE1_1`)**.
>
> *(It all started on December 7, when I discovered SubQ and their free trial. I took it as a challenge to build something genuinely useful for everyday users — taking myself as the first example. I realized I couldn't stay glued to a desktop computer all day because of studies and daily life, while a phone is always in my pocket. That sparked the idea to bring a desktop-grade coding agent workflow to Android, combining my own design with the power of SubQ Savant 1.4. I am deeply grateful to everyone using my app — please use it wisely and responsibly. I also ask that no one impersonate the creator of this project: the sole author and developer of Falke Code is **Arseniy Semenov (`FALKE1_1`)**.)*

## Team & QA Beta Testers

- **Arseniy Semenov (`@FALKE1_1`)** <img src="assets/team/Falke_Bug_Coding.png" width="46" height="46" align="absmiddle" /> — CEO & Lead Developer (Android 14 / HyperOS 1)
- **Vladimir Anokhin (`@Voloda339`)** <img src="assets/team/voloda339_bug_static.png" width="46" height="46" align="absmiddle" /> — QA & Beta Tester (Android 16 / OriginOS 6)
- **Ilya Volodkin (`@Vetnametc`)** <img src="assets/team/vetnametc_bug_static.png" width="46" height="46" align="absmiddle" /> — AQA Engineer & Beta Tester (Android 10 / EMUI 11)

## Copyright

© 2026 Arseniy Semenov (`FALKE1_1`). All rights reserved.

Falke Code source is licensed under the [Business Source License 1.1](LICENSE); the Falke Code name, the F_ logo and the Falke Bug mascot are protected trademarks described in [TRADEMARKS.md](TRADEMARKS.md).
