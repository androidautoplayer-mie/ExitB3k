# NOTICE — ●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ● (ExitB3k)

This project is a derivative work of **CarAALink**
(https://github.com/JObersi10/CarAALink), licensed under the **GNU General
Public License, version 3** (see `LICENSE`).

Original copyright and attribution remain with the upstream author(s).
The following changes were made in this fork:

- Package/namespace renamed `dev.caraalink` → `by.bmk`; directories and all
  source/test/manifest/resource references updated.
- Display identity renamed to `●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ●`; code identifiers, theme, colour
  resources, AA-reported device names, vehicle id, wake-lock tag, virtual
  display name and log filename renamed to the `ExitB3k` / `exitb3k` form.
- `CarAALinkApplication` renamed to `ExitB3kApplication`.
- `UpdateChecker` now targets `androidautoplayer-mie/ExitB3k`; root project,
  CI workflow and artifact names changed; version reset to 1 / 0.1.0.
- Release signing added, reading `EXITB3K_STORE_FILE`,
  `EXITB3K_STORE_PASSWORD`, `EXITB3K_KEY_ALIAS` and `EXITB3K_KEY_PASSWORD`
  from environment/Gradle properties so no secret is committed.
- README rewritten; this NOTICE added. Upstream research notes in `claude/`
  and `docs/` are preserved verbatim except for package/path updates.

No protocol constants, wire formats, USB accessory filter, or Android Auto
certificate material were altered.

Additional attribution retained from upstream:
- `app/src/main/assets/aa/PROVENANCE.md` — Android Auto head-unit
  certificate/key derived from `opencardev/aasdk` and the PhoneAuto reference
  APK.
- `claude/` notes cite `opencardev/aasdk`, `opencardev/openauto`,
  `mrmees/open-android-auto`, `f-io/LIVI`, `ingvaror/BLECarbitlink` and
  `net.easyconn` decompilation as sources of protocol findings.

Modifications copyright (c) 2026 bmk.

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free Software
Foundation, version 3. It is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See `LICENSE` for details.
