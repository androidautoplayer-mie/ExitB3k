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

### Status edaran v0.1.1 ✅
- Commit `41f1554` **dah push** ke `main`, stable release tag **`v0.1.1`** **dah publish** dengan APK bertandatangan yang sama (`beb2a683…28c174`, alias `autotqsm`).
- Owner dah pasang v0.1.1 pada telefon. Checker guna `/releases/latest`, jadi `v0.1.2` nanti perlu stable release juga supaya badge `UPDATE` keluar.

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

## 2026-12-23 / 24 batch (v0.1.2, versionCode 3) — 9 log + UI main screen

### Analisis 9 log (semua dari build `76836bc790` / v0.1.1)
Fail dinormalisasi di `/data/user/0/oc.app/files/tmp/opencode/all9/` (`.doc` UTF-16LE diekstrak ke `02-225328-doc.txt`).

| Log | `tcp connected ...5277` | `rung 3 reached` / `TLS ESTABLISHED` | `ECONNREFUSED` | `EIO` |
|---|---:|---:|---:|---:|
| 01-163208 | 5 | 5 / 5 | 0 | 9 |
| 02-225328-doc | 9 | 9 / 9 | 0 | 30 |
| 03-144622 | 1 | 1 / 1 | 0 | 0 |
| 04-142916 | 8 | 8 / 8 | 210 | 36 |
| 05-123936 | 7 | 6 / 6 | 12 | 3 |
| 06-123936-1 | 8 | 7 / 7 | 27 | 3 |
| 07-074813 | 22 | 4 / 4 | 60 | 15 |
| 08-130008 | 12 | 11 / 11 | 0 | 12 |
| 09-094718 | 0 | 0 / 0 | 213 | 21 |

- **Tiada `FATAL EXCEPTION`, `ANR`, mahupun `Previous run crashed`** dalam kesemua 9 log → tiada crash baharu selepas patch `InterruptedException` v0.1.1.
- **8/9 log berjaya sampai `rung 3` & `TLS ESTABLISHED`** → protokol AA / TLS jalan bila server head-unit 5277 bind.
- `ECONNREFUSED` pada `127.0.0.1:5277` (teruk di `04`, `09`) = **server AA manual belum di-start/bind** pada telefon, selari dengan keputusan aliran manual (tiada Accessibility / auto-ON). Panduan owner: selepas *Start head unit server* dalam AA, pengguna kena return ke ExitB3k.
- `EIO` = **USB re-enumeration fizikal** (`data stream closed` diikuti `USB_ACCESSORY_ATTACHED` baru), bukan bug protokol.
- Baris `Notification` dalam log ialah AA protocol (`AUDIO_FOCUS_NOTIFICATION`, `MEDIA_VIDEO_FOCUS_NOTIFICATION`) & `AudioTrack` — **tiada bukti lag notifikasi** dalam 9 log ini.
- **Kesimpulan:** tiada patch logik/protokol diperlukan daripada 9 log; batch ini fokus pada skrin utama + status update.

### Skrin utama v0.1.2 (telefon/parser sahaja; head-unit & protokol tak diubah)
- Tema merah gelap / hijau mengikut mockup owner; `MainActivity.render()` ditulis semula keseluruhan.
- Watermark: `R.drawable.brand_logo_b` (logo rasmi sedia ada), alpha `0.15f`, kanan atas, bukan interaktif.
- Badge `UPDATE` **hanya bila UpdateChecker sahkan ada release baru** (`exitb3k_update_state` / `update_available` + listener); check gagal/offline tak mengubah badge.
- Credit footer hijau `𝙱𝚢-𝙱𝚖𝙺 (𝙱𝚛𝚊𝚍𝚎𝚛𝙼𝚒𝚎𝙺𝚞𝚛𝚊)` warna `#40D060`.
- Kad **Developer Tools** hijau = maklumat sahaja (tak clickable); hanya butang `Save Log To Download` & `Export Log` berfungsi.
- `Export Log` = Pilihan A: terus WhatsApp dengan log terbaru dilampirkan (`com.whatsapp`, fallback `com.whatsapp.w4b`, kemudian chooser); tiada nombor telefon hardcode.
- Subtitle kad Settings dieja penuh: `App preferences & server configuration`.
- Semua key SharedPreferences & tindakan lama dikekalkan → pengguna v0.1.1 **update in-place tanpa reset setting**.

### Status bina / edaran
- `versionCode = 3`, `versionName = "0.1.2"`; `UpdateChecker` betulkan `when` agar resolved check (update atau up-to-date) mengemas kini state badge.
- Bina **lulus**: `testDebugUnitTest` 39 passed / 0 failed, `assembleDebug` OK, `assembleRelease` OK; `output-metadata.json` sahkan `versionCode 3` / `versionName 0.1.2`.
- Signed release: `/data/user/0/oc.app/files/tmp/opencode/ExitB3k-v0.1.2-release.apk`, SHA-256 `3005bedfe878a0c39623ddccbc96828662e85548beb8e705434b1438cc45f0d9`.
- `apksigner verify`: v2 scheme, 1 signer, cert SHA-256 `beb2a683…28c174` (sama tepat dengan v0.1.1), alias `autotqsm`; temp keystore dipadam selepas sign.
- **Dah publish ✅**: commit `459c348` di `main`, stable release tag `v0.1.2`, asset `ExitB3k-v0.1.2.apk` (10,882,828 bytes; SHA-256 muat turun sama).
  https://github.com/androidautoplayer-mie/ExitB3k/releases/tag/v0.1.2
- Pengguna v0.1.1 cuma perlu **Update** melalui app (tandatangan sama → tak reset setting). Badge `UPDATE` keluar sebab `/releases/latest` kini `v0.1.2`.

## 2026-12-24 cadangan visual (v0.1.3) — DITAHAN ⏸

Owner sahkan v0.1.2 berjaya update/install & paparan mengikut sasaran pada telefonnya. Cadangan penyesuaian **tidak diterbitkan** (kod & `versionCode 3 / 0.1.2` di-revert semula; `/releases/latest` kekal `v0.1.2`).

**Dibuka semula 2026-12-25:** owner minta laksanakan semula draf ini sebagai PR berasingan selepas v0.1.4. Perubahan UI belum di-merge atau diterbitkan; tunggu semakan dan ujian pada telefon owner sebelum release.

**Sebab ditahan (keputusan owner):**
- Pada telefon owner, tulisan nampak kecil → mahu besarkan.
- Pada **satu** pengguna lain, paparan v0.1.2 terpotong garisan telefon (screenshot 720×1604 ≈ 360×802dp; anggaran kandungan ~777dp vs ruang ~758dp selepas bar sistem) — kalau tulisan dibesarkan, makin teruk.
- Pengguna lain pula melaporkan paparan **okay**.
- Jadi perlu **survey / log terkumpul** dulu sebelum ubah saiz secara global. Tak perlu → kekalkan v0.1.2.

**Rujukan jika dibuka semula nanti** (cadangan yang pernah disediakan, belum ship):
- Buang jalur merah tambah 12dp atas; watermark `0.15 → 0.17`.
- Saiz: brand 23→25sp, Start Head Unit Server 17→20sp, tajuk 4 kad 13→15sp; lain-lain status/subtitle/butang +~1sp.
- 2 butang Developer Tools ditengah (`CENTER_HORIZONTAL`); 4 kad kekal 2×2.
- Ikon emoji dalam bulatan merah: `📶` / `📝` / `📊` / `⚙️` / `📲` / `📬`.
- Perlindungan universal yang dicadangkan: insets sistem (status/nav/cutout) + skala sp mengikut lebar skrin (<360dp) + `ScrollView`.
