# TODO — ExitB3k hardware test fixes

Saved: 2026-12-20 (from real Proton Persona / EasyConnection tests)

## 2026-12-22 batch (v0.1.1, versionCode 2) — built & signed ✅

Satu batch sahaja, untuk edaran sekali; lepas ini update ikut GitHub release (self-update, tandatangan sama).

- **Accessibility service dibuang terus** (`HeadUnitServerAccessibilityService.kt`, manifest, config XML, onboarding, settings, `CarDisplay`/`UsbLinkForegroundService` calls). Punca amaran bank “app terganggu / restricted”.
- **Setup AA jadi manual sekali**: `Settings → Version ×10 → ⋮ → Start head unit server`. `HeadUnitServerLauncher` kini hanya buka AA Settings + toast/notification; tiada auto-tap, tiada auto-ON.
- **Sentuhan replay ke skrin telefon hilang** (memang guna Accessibility). Sentuhan head-unit/AA masih jalan melalui protokol AA / display maya.
- **Location + Bluetooth dikekalkan** (keputusan owner: audio ke head unit).
- **Crash `InterruptedException` dibaiki** di `AdbTransport.start()` (`Thread.sleep(300)` kini tangkap interrupt bila `stop()`).
- **SmartLink retry**: `AaSessionProbe.maxAttempts` 8→20, `ECONNREFUSED` tak trigger toggle, `CarSession` poll 12s untuk 5277.
- Build: `testDebugUnitTest` 39 passed / 0 failed; `assembleDebug` OK; `assembleRelease` OK.
- Signed APK: `/data/user/0/oc.app/files/tmp/opencode/ExitB3k-v0.1.1-release.apk`, SHA-256 `aae623266bf2101463a54ca26a4a0a9f851e320bae03c37e4d1325ecf06c902d`.
- Signer cert SHA-256 `beb2a683…28c174`, alias `autotqsm` — **sama** dengan release lama, jadi self-update ambil update tanpa uninstall.
- Untuk self-update jalan: publish stable release tag **`v0.1.1`** dengan APK ini sebagai asset `ExitB3k-v0.1.1.apk`. Update checker guna `/releases/latest` (bukan prerelease `dev`).

### Masih pending (tunggu token owner)
- Commit lokal `f987287` **belum push** (`git push` gagal: tiada credential GitHub di sandbox).
- Stable release `v0.1.1` **belum publish**.
- Bila token diberi, satu arahan je: `GITHUB_TOKEN=xxxx bash /data/user/0/oc.app/files/home/toolchain/exitb3k-publish.sh v0.1.1 /data/user/0/oc.app/files/tmp/opencode/ExitB3k-v0.1.1-release.apk`
  (script di luar repo, token dibaca dari env sahaja, tak ditulis/tak dipaparkan; push + create release + upload asset + verify).
- Nota ringkas untuk owner: `/data/user/0/oc.app/files/tmp/opencode/EXITB3K-v0.1.1-README.txt`.

## Confirmed working (real hardware)
- EasyConnection USB connect OK.
- AA/Waze/YouTube can open.
- Touch works (but delayed under load).
- SmartLink: connection OK but **dark screen when Android Auto selected** (not tested further).

## Issues to fix

### 1. AA audio too quiet (HIGH, clear cause)
- Evidence (`exitb3k-20261220-105331.log`, Android 12 phone, EasyConnection, PROTON-16C8):
  - `AA audio -> Bluetooth A2DP (PROTON-16C8)` (routing correct)
  - `STREAM_MUSIC volume = 7/15` (phone media volume only 50%)
- Symptom: need car volume max 40 (Persona) to hear YouTube/Waze.
- Planned fix: raise/request max media stream volume when AA session starts (or make configurable). Verify no clipping/regression.

### 2. Lag / blur / audio stutter / audio disappears under heavy load (HIGH)
- Symptom: 10–20s OK, then heavy scene (YouTube) causes lag, blurry video, audio stutter, sometimes audio disappears while blurry video remains.
- Likely load/bitrate/encode/decode pressure (needs log-confirmed detail per device).

### 3. Session drops / exits to car music (HIGH)
- Symptom: after ~30–40s heavy load, app exits to car music; phone continues playing. Less frequent on Android 16 but still happens.
- Evidence:
  - Car closes mirror data channel under load: `CLSE 'tcp:10920' ... data stream closed` (10:53:44, 10:56:24, 10:58:51).
  - AA watchdog: `no video frame in ~11-12s (threshold 10000ms) -- restarting session` then clean shutdown/reconnect.
  - Earlier: `AA watchdog: session ended on its own -- returning to car home`.
- Planned fix: improve recovery when car closes tcp:10920; review watchdog threshold/restart behavior; reduce load (bitrate/resolution/fps options).

### 4. SmartLink dark screen on Android Auto (MEDIUM, evidence captured)
- Symptom: SmartLink connects, but screen goes dark when Android Auto selected. Sometimes works briefly.
- Evidence:
  - `exitb3k-20261220-123814.log` (SmartLink): `127.0.0.1:5277` ECONNREFUSED x8, AA never connected; then USB EIO.
  - `exitb3k-20261221-112131 (1).txt` (SmartLink): same ECONNREFUSED loop, then USB EIO.
  - `exitb3k-20261221-111522.txt` (SmartLink): same ECONNREFUSED loop.
  - `exitb3k-20261221-103516.txt` (SmartLink): first attempt ECONNREFUSED, later attempt **connected** (`tcp connected ... -> 127.0.0.1:5277`) and AA video channel negotiated; session later dropped with `read failed: EIO (I/O error)` (clean AA shutdown).
- Likely cause: AA head-unit-server (port 5277) intermittent/not ready in SmartLink flow (timing/start trigger). When it does come up, AA can connect; stability still limited by USB/data drops.
  - `exitb3k-20261221-123926-1.txt` (Perodua Aruz, SmartLink, same family as Alza H): AA connected to 5277 multiple times, but sessions dropped quickly (`read failed: EIO (I/O error)`, "session ended on its own").
- Next: compare with EasyConnection flow; confirm AA developer/headunit server state on phone during SmartLink test; investigate start timing/retry and USB EIO/drop recovery.

## 2026-12-21 SmartLink retest (after retry/poll patch, uncommitted)

Logs: `exitb3k-20261221-183615.txt` (+ `-1`, `-2`, same session split), `exitb3k-20261221-221345.txt`.

### What changed for the better
- `22:13:45` session: SmartLink **connected to `127.0.0.1:5277` 3 times** (first at `22:14:45`, ~4s after mirror data opened) and negotiated a real AA session:
  - `TX SERVICE_DISCOVERY_RESPONSE ... name='ExitB3k', audio=aa-media`
  - video frames sent (up to `#39600`+), touch input mapped (`DOWN rawX ... -> mappedX`), AAC audio decoded, `PING_RESPONSE` received.
  - Two later sessions ran ~2 minutes and ended with a **clean `SHUTDOWN_RESPONSE`** (phone closed AA normally), not a crash.
- This confirms the longer bounded retry + no-toggle-on-ECONNREFUSED patch removed the old "never connects" behaviour *when the phone-side AA server actually comes up*.

### What still fails
- `18:36` session: server never listened on 5277. `ECONNREFUSED` x513 across repeated `20/20` probe cycles (each ~40s, `gave up after 20 attempt(s)`), no `tcp connected` at all. The patch avoids the harmful server-toggle thrash but cannot start a server that never binds. Need owner to confirm phone AA developer/head-unit-server state for that run.
- `22:15:20`: first good session dropped with `Transport stopped: read failed: EIO (I/O error)` on `tcp:10920` after ~35s (`data stream closed; requests=2965 sent=2963 encoded=1881`).
  - `22:15:22` reconnect: `openAccessory threw -- java.lang.IllegalArgumentException: no accessory attached`.
  - `22:15:24`: fresh `USB_ACCESSORY_ATTACHED` intent arrived — i.e. the accessory **physically re-enumerated**, so the EIO is likely a real USB link flap, not a pure app bug.
  - Internal reconnect budget (4 attempts: 2/4/8/16s) was consumed during the re-enumeration gap and gave up at `22:15:50`; the fresh attach intent restarted the session at `22:15:56`, which then connected fine at `22:16:01`.
- Under load the frame loop still outruns the encoder (`requests=2965 ... encoded=1881`, buffer pool 803/812 then evictor) — consistent with the known lag/blur/drop item.

### Possible next patches (not applied yet)
- Extend the first-connection bounded window (currently 20 x 2s = 40s) and/or throttle repeated `ECONNREFUSED` logging, for slower SmartLink server startup.
- Treat `no accessory attached` during an internal transport retry as a *short re-enumeration gap* (don't burn the whole 4-attempt budget before the next attach intent).
- Address encoder/request pacing (bitrate/fps/resolution option) for the lag/drop item.

## 2026-12-22 log `exitb3k-20261222-081055 (1).txt` (3.1M, 21k lines)

### Crash notification — punca dah jumpa ✅
- Baris 1-8: `Previous run crashed -- carried forward from the crash marker`
- Stack: `java.lang.InterruptedException` → `java.lang.Thread.sleep` → `by.bmk.link.AdbTransport.start$lambda$0(AdbTransport.kt:118)`.
- Punca: `AdbTransport.start()` ada `Thread.sleep(300)` dalam read-thread; `stop()` panggil `readThread?.interrupt()`. Bila interrupt masa sleep, exception tak ditangkap → default handler menamatkan proses. Ini amaran “•ExiT•BmK• app crashed” yang abg nampak.
- Patch kecil & selamat: `try { Thread.sleep(300) } catch (_: InterruptedException) { return@Thread }` — jangan panggil `stop()` semula (elak double-close).

### SmartLink / USB
- 6x `tcp connected ... -> 127.0.0.1:5277`, 6x `SERVICE_DISCOVERY_RESPONSE` berjaya. Tiada `ECONNREFUSED`, tiada watchdog/no-video-frame dalam log ni.
- 6x `Transport stopped: read failed: EIO`, setiap satu diikuti `USB_ACCESSORY_ATTACHED` baru ~1-2s kemudian → **USB re-enumeration fizikal**, bukan kegagalan AA protocol.
- 2x `scheduleTransportReconnect: giving up after 4 attempts` — cubaan 1/3 gugur masa `openAccessory threw: no accessory attached` (gap re-enum); attach baru yang recover.
- Cadangan: jangan burn 4-attempt budget masa `no accessory attached` dalam gap pendek; atau reset budget bila attach intent tiba (sudah berlaku, tapi selepas give-up).

### Update path
- Log: `update check (STABLE): up to date` — default channel `stable`, bukan `dev`. Untuk self-update tanpa edar manual, perlu publish stable release dengan `tag_name = versionName` yang lebih baru, atau tukar default channel ke `dev`.

## Rangka batch keselamatan + update (draft, 2026-12-22)

Abg mahu: **rangka dulu, ubah sekali**, dan hasilnya boleh **di-update kemudian tanpa edar APK manual lagi**. Log masih dikumpul — jadi ini **rangka**, bukan keputusan final.

### Fakta sekarang
- Update checker `by.bmk.update.UpdateChecker` dah ada: tanya GitHub `androidautoplayer-mie/ExitB3k`, tag `dev`, ambil asset `.apk`, download + serah ke system installer.
- Itu guna permission `REQUEST_INSTALL_PACKAGES` — perlu dikekalkan kalau mahu self-update.
- Manifest ada permission yang **tak pernah diminta/diguna dalam kod**: `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `BLUETOOTH_CONNECT` (tiada `checkSelfPermission`/`requestPermissions` langsung). Boleh dibuang untuk kurangkan permukaan amaran.
- Accessibility dipakai untuk auto-start Head Unit Server + replay sentuhan ke telefon. Boleh **auto-OFF** (`disableSelf()`) bila keluar/Stop, tapi **tak boleh auto-ON**.
- `MediaListenerService` (Notification access) masih dipakai oleh `NowPlayingInfo` — auto-OFF tak wujud untukni; cuma boleh buang kalau abg sanggup hilang info now-playing.

### Yang boleh / tak boleh
- ✅ Boleh: butang **Exit/Stop** di notification → tutup session + `disableSelf()` Accessibility + status balik normal.
- ✅ Boleh: buang permission yang tak guna.
- ✅ Boleh: satu signed release, lepas tu update ikut `dev` asset — tak perlu edar lagi.
- ❌ Tak boleh: auto-ON Accessibility / Restricted setting / Notification access secara senyap.
- ❌ Tak patut: bypass keselamatan Android/bank.

### Calon satu batch (selepas log lengkap)
1. SmartLink: simpan patch retry/poll sedia ada; tambah kecil hanya kalau log sahkan (window 20→30 cubaan, jangan burn retry masa "no accessory attached", throttle log ECONNREFUSED).
2. Safety: `Safe Exit` dari notification + auto-disable Accessibility bila sesi tamat/detach lama; status jelas “Safe / Restricted”.
3. Permission: buang `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `BLUETOOTH_CONNECT` (tunggu confirm abg).
4. Update: naikkan versi, bina **satu signed release**, publish ke asset `dev`. Update akan datang melalui app — tak perlu edar manual.
5. Uji: pasang, tekan Exit, semak Accessibility balik OFF, semak update checker jumpa versi baru.

### Yang saya perlukan sebelum “Ya, jalan”
- Log yang abg kumpul (SmartLink + amaran keselamatan).
- Keputusan: kekalkan Notification access (now-playing) atau buang?
- Keputusan: self-update dikekalkan (Ya → `REQUEST_INSTALL_PACKAGES` kekal) atau buang?
- Keystore + password **sekali** untuk sign release itu; saya tak simpan/commit.
- PDF `DOC-20261222-WA0021.pdf` tak boleh saya baca (model tak sokong PDF) — tolong taip ayat amaran jika perlu.

## Data to collect next tests
- Phone Android version, ExitB3k version (`76836bc790`), path (EasyConnection/SmartLink).
- Exported log from Developer Tools after reproducing issue.
- Note: did it recover, or exit to car music?
- Confirm phone media volume at test time.
- For SmartLink dark screen: confirm Android Auto "head unit server" / developer mode state, and whether AA wireless works normally on that phone.
