# Nota penyambung ExitB3k

Dikemas kini: 1 Januari 2027. Untuk pemilik projek dan sesiapa (orang atau AI) yang sambung bantu.

## App ni apa

Penerima Android Auto pada telefon, pengganti dongle CarbitLink. Sambung USB ke HeadUnit (EasyConnection / SmartLink).
Bunyi Android Auto pergi ikut **Bluetooth**, bukan USB.

## Keadaan sekarang: v0.1.9 (Latest)

Diubah dalam v0.1.9. Lulus ujian automatik, **belum disahkan di kereta**:

1. Bunyi dipaksa ke Bluetooth A2DP semula, macam v0.1.5.
2. App tidak lagi putuskan Android Auto selagi telefon masih menjawab, walaupun gambar tak berubah.
3. Log ada baris `AA audio stats` setiap 5 saat semasa bunyi diterima.

Dalam v0.1.8: cubaan sambung USB yang lapuk tidak lagi matikan sesi yang sedang berjalan.

## Belum selesai

- Sentuhan lambat / lag, terutama masa YouTube.
- Bunyi tersekat masa beban berat (pernah nampak dalam log 20 Disember).
- Skrin gelap SmartLink (belum disahkan).
- Gangguan warna hijau pada gambar (dilaporkan, belum dikesan).
- Mic belum diuji.
- Mesej "Connect Bluetooth to enable Smart Link audio" datang dari HeadUnit. Punca kekal belum diketahui.

Idea untuk kemudian, hanya jika log tunjuk perlu: kawalan aliran video (`FramePacingPolicy`), pemulihan trek bunyi yang mati.

## Bila baca log

| Baris dalam log | Maksud |
|---|---|
| `ECONNREFUSED ... 5277` | Head unit server Android Auto belum dihidupkan di telefon |
| `AA audio -> Bluetooth A2DP (...), pinned` | Bunyi dihalakan ke Bluetooth kereta |
| `AA audio -> built-in speaker` | Bluetooth media tak dikesan, atau setting bukan Bluetooth |
| `AA audio stats: in=... writtenKB=...` | Data lagu sampai dan diterima untuk dimainkan |
| `dead IAudioTrack` berulang | Trek bunyi asyik dibina semula, bunyi mungkin tersekat |
| `AA watchdog: ... restarting session` | App mula semula Android Auto |

Jika bunyi tiada, pengguna boleh cuba **Settings -> Mic / speaker for Android Auto -> Phone plays music and prompts itself**.

## Cara kerja pemilik

- Guna telefon sahaja, tiada komputer. Beri **satu langkah pada satu masa**, bahasa mudah.
- Release terus kepada semua pengguna; pengguna hantar log sendiri bila ada masalah.
- Baiki ikut log pengguna, kumpul lebih kurang 3 hari sekali (kecuali kerosakan teruk).
- Utamakan fungsi; kosmetik diabaikan.
- Jangan pulangkan Accessibility. Jangan buang izin Bluetooth dan lokasi.

## Cara release

1. Naikkan `versionCode` dan `versionName` dalam `app/build.gradle.kts`.
2. Push ke `main`, tunggu **ExitB3k CI** hijau.
3. Jalankan workflow **Release APK** dengan tag yang sama, contohnya `v0.2.0`.
4. Release keluar sebagai pre-release. Pemilik buka di GitHub, tekan Edit, pilih **Latest**, simpan.

Kunci tandatangan ada dalam GitHub Secrets dan simpanan pemilik. **Jangan sesekali tulis atau commit kata laluan, token atau keystore.**

## Pengajaran

Pernah dua kali fail diupload ke folder salah, jadi APK keluar tanpa pembaikan walaupun build hijau.
Sentiasa semak lokasi fail dan **sahkan perubahan ada dalam APK** sebelum beritahu ia sudah siap.
