# Falke Code — Brand, Trademarks and Privacy

Copyright © 2026 Arseniy Semenov (`FALKE1_1`). All rights reserved.

## Protected brand assets

The following are the exclusive brand assets of the author of Falke Code and
are **not** covered by the source-code license:

- The name **Falke Code** and the word mark **Falke**, in any language or
  transliteration, used to identify this application or a derivative of it.
- The **F_** logo and mini-mark, including the electric-blue gradient version,
  the launcher icon, the monochrome layer and all icon variants in
  `app/src/main/res/mipmap-*` and `app/src/main/res/drawable*`.
- The **Falke Bug** mascot and all of its expressions, poses, palettes and
  pixel-art variants in `docs/mascot/`, `assets/team/` and the in-app
  `SubQBug` renderer.
- The visual design of the application interface: the electric-blue glass
  design language, the floating glass dock, the Liquid Glass menus, the
  typography pairing and the screen layouts.

## What you may and may not do

- Forks and derivative works **must not** use the Falke Code name, the F_
  icon or the Falke Bug mascot, and must not be presented in a way that
  suggests they are official Falke Code builds.
- You may refer to Falke Code descriptively (for example, "a fork of Falke
  Code") and may display the unmodified logo only when required for such
  attribution.
- Commercial use of the brand, or of the code in a competing service, needs
  the author's written permission: `falke1-1@subq.ai` /
  [github.com/Falke1-1](https://github.com/Falke1-1).

## Privacy and security guarantees

- **API keys stay on the device.** Provider keys, the Git token, the
  ElevenLabs key and MCP secrets are stored only in Android
  `EncryptedSharedPreferences` protected by an AES-256-GCM key from the
  Android Keystore. They are never written to Room, logs or prompts.
- **Chats and project files stay local.** Room databases, files and TTS cache
  live in the app's private storage. The app has no analytics or tracking
  backend; requests go only to the provider the user configured.
- **Explicit permissions.** Filesystem-wide access, microphone and USB OTG
  access are requested from the user and can be revoked in Android settings.
- **No telemetry upload.** The usage and cost panel is computed locally from
  the provider's own responses and never leaves the device.

The source code is licensed under the Business Source License 1.1 in
[LICENSE](LICENSE); it converts to Apache License 2.0 on 2030-12-20.
