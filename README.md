<p align="center">
  <img src="docs/readme/banner.svg" alt="●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ●" width="100%" />
</p>

# ●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ● (ExitB3k)

A native Android replacement for a CarbitLink USB dongle, forked from
[JObersi10/CarAALink](https://github.com/JObersi10/CarAALink).

The phone plugs straight into the car's factory head unit — which only speaks
CarbitLink's own protocol — and this app does the rest. Two independent
features live here:

- **Phone-screen mirroring to the car** via `MediaProjection`, encoded to
  H.264 and sent over the CarbitLink wire protocol, with touch replayed back
  onto the phone.
- **An Android Auto receiver** — the app becomes the head unit against the
  phone's own head-unit-server developer mode: version exchange, encapsulated
  TLS, service discovery, media channels, live H.264/AAC decode and touch.

## Fork identity

| Item | Value |
|---|---|
| Display name | `●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ●` |
| Package / applicationId | `by.bmk` |
| Protocol / class prefix | `ExitB3k` |
| Upstream | `JObersi10/CarAALink` |
| License | GPL-3.0 — see [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) |

`by-bmk` was requested as the package id, but Android/Kotlin package names
cannot contain `-` and need at least two segments, so it is normalised to
`by.bmk`. The Unicode name is used for UI only; protocol strings use the
ASCII `ExitB3k` form.

## What changed from upstream

- Package moved from `dev.caraalink` to `by.bmk` (all sources, tests,
  manifest, resources, build files and adb examples).
- Display strings, launcher banner, notification title and onboarding text
  now use the new brand; class `CarAALinkApplication` → `ExitB3kApplication`,
  theme `Theme.CarAALink` → `Theme.ExitB3k`, colours `caraalink_*` →
  `exitb3k_*`.
- AA-reported names (`displayName`, `head_unit_make/model`), vehicle id,
  mirror virtual-display name, wake-lock tag and log filename renamed.
- `UpdateChecker` now points at `androidautoplayer-mie/ExitB3k`. That repo does
  not exist yet — create it and publish at least one release (or the rolling
  `dev` pre-release) before relying on in-app update checks. Until then the
  check simply finds nothing.
- `rootProject.name`, CI workflow name and artifact name renamed; app version
  reset to `1` / `0.1.0`.
- `LICENSE` (GPL-3.0) is unchanged. Upstream notes in `claude/` and
  `docs/CarbitLink-Protocol.md` are deliberately kept verbatim as historical
  reverse-engineering records; paths in them were updated to `by.bmk`.

Deliberately **not** changed because they are functional, not branding:
`accessory_filter.xml` (`Carbit` / `CarbitDriverOversea`), ADB stream ports
`10920/10921/10922`, AA framing constants/media setup values, and the
`assets/aa/headunit.crt` + `headunit.key` identity (from `opencardev/aasdk`,
see `assets/aa/PROVENANCE.md`).

## Building

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Debug builds use the committed `app/debug.keystore`. Release signing is
wired up but only activates when all four values below are supplied, from
either environment variables or `~/.gradle/gradle.properties` (outside the
repo — nothing secret is committed):

```properties
EXITB3K_STORE_FILE=/path/to/your-release.jks
EXITB3K_STORE_PASSWORD=...
EXITB3K_KEY_ALIAS=...
EXITB3K_KEY_PASSWORD=...
```

Then:

```bash
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

The keystore itself is ignored by `.gitignore` (`*.jks`, `*.keystore`, with
an exception only for the debug key). If a value is missing, `release` falls
back to unsigned rather than failing; debug and CI builds are unaffected.

## Running / debugging

```bash
adb shell am start -n by.bmk/.MainActivity --es aa_probe session   # full AA probe
adb shell am start -n by.bmk/.MainActivity --es aa_probe stop
adb shell am start -n by.bmk/.MainActivity --es aa_tls start       # legacy raw TLS probe
adb shell "cat /storage/emulated/0/Android/data/by.bmk/files/logs/aa-session-*.log"
```

Pick **●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ●** in Android's USB-accessory chooser when plugging into the
car; the attach intent then auto-starts the CarbitLink session.

## Status inherited from upstream

- CarbitLink mirroring: working end to end on real hardware.
- Android Auto receiver: working through live H.264 video; decoded AA frames
  are not yet piped into the CarbitLink video path, and the input/touch
  channel back to the car is not yet wired (on-phone preview available).

## License

GPL-3.0. This is a derivative of `JObersi10/CarAALink`; see [NOTICE.md](NOTICE.md)
for attribution and modification notice. The GPL requires that derivative
works remain under GPL-3.0 with source available and original notices kept.
