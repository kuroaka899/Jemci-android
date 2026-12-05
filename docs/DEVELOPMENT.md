# Development Guide

Panduan ini menjelaskan cara menyiapkan lingkungan pengembangan, membangun APK, dan memeriksa hasil build Jemci. Perintah dijalankan dari direktori root repository, yaitu direktori yang berisi `settings.gradle.kts`, `gradlew`, `app/`, `native/`, dan `native-dsp/`.

## 1. Gambaran proyek

Jemci adalah aplikasi Android native yang menggunakan Kotlin, Jetpack Compose, AndroidX Media3, dan komponen native Rust/C++. Proyek ini bukan aplikasi web yang dibungkus WebView.

Bagian utama repository:

| Path | Isi |
| --- | --- |
| `app/` | Aplikasi Android, antarmuka Compose, layanan playback, backend, dan resource |
| `native/` | Core playback Rust dan kode integrasi native |
| `native-dsp/` | Komponen DSP/Bungee yang dibangun untuk Android |
| `innertube/` | Modul extractor yang digunakan backend YouTube Music |
| `soloist/` | Catatan runtime Soloist dan komponen pendukungnya |
| `gradle/` | Version catalog dan konfigurasi Gradle |
| `.github/workflows/` | Workflow build, release, dan otomasi repository |

## 2. Persyaratan lingkungan

Versi yang dipakai workflow repository saat ini:

- JDK 21 (Temurin di GitHub Actions).
- Android SDK Platform 37.
- Android Build Tools 36.0.0.
- Android NDK `28.2.13676358`.
- CMake 3.22.1.
- Rust stable dengan target `aarch64-linux-android` dan `armv7-linux-androideabi`.
- `cargo-ndk` 4.1.2.
- Gradle Wrapper yang disertakan di repository.

Gradle dan konfigurasi Android berada di root proyek. Jangan menjalankan perintah Gradle dari dalam folder `app/`.

## 3. Menyiapkan checkout

```bash
git clone <URL-REPOSITORY>
cd <FOLDER-REPOSITORY>
chmod +x ./gradlew
```

Pastikan file berikut ada sebelum build:

```text
gradlew
settings.gradle.kts
build.gradle.kts
gradle/libs.versions.toml
app/build.gradle.kts
native/Cargo.toml
```

Jika baru mengunduh ZIP, ekstrak seluruh isi proyek terlebih dahulu. Jangan menjalankan `npm install`: proyek ini menggunakan Gradle, Android SDK, dan toolchain Rust, bukan Node.js.

## 4. Build lokal

### Build development untuk pengujian

```bash
./gradlew :app:assembleDev --stacktrace
```

Varian `dev` dibuat untuk pengujian dengan konfigurasi runtime yang mendekati release, tetapi tanpa R8 dan resource shrinking. Build lokal secara default menargetkan ABI `arm64-v8a`.

### Build debug

```bash
./gradlew :app:assembleDebug --stacktrace
```

### Build release

```bash
./gradlew :app:assembleRelease --stacktrace
```

Release yang akan dibagikan harus ditandatangani dengan release keystore resmi proyek. Jika `keystore.properties` tidak tersedia, konfigurasi Gradle dapat menggunakan debug signing sebagai fallback. APK dengan debug key bukan APK distribusi dan tidak dapat menggantikan instalasi yang ditandatangani dengan release key.

## 5. Build semua ABI

Workflow GitHub menggunakan properti `jemci.allAbis=true` agar menghasilkan APK untuk ARM 64-bit, ARM 32-bit, dan APK universal:

```bash
./gradlew :app:assembleDev -Pjemci.allAbis=true --stacktrace
./gradlew :app:assembleRelease -Pjemci.allAbis=true --stacktrace
```

Build lokal tanpa properti tersebut hanya membangun `arm64-v8a`. ABI yang dikonfigurasi pada `app/build.gradle.kts` adalah sumber kebenaran untuk daftar target.

## 6. Lokasi hasil APK

Contoh lokasi output:

```text
app/build/outputs/apk/dev/
app/build/outputs/apk/debug/
app/build/outputs/apk/release/
```

Nama APK dapat memuat ABI, misalnya `app-arm64-v8a-dev.apk` atau `app-universal-release.apk`. Periksa isi direktori output setelah build karena APK universal hanya dibuat saat semua ABI diaktifkan.

## 7. GitHub Actions

Workflow yang tersedia:

- `.github/workflows/build.yml`: berjalan pada push ke `master`/`main`, pull request, dan pemicu manual. Menghasilkan APK development sebagai artifact.
- `.github/workflows/release.yml`: berjalan saat tag `v*` didorong atau dipicu manual. Memeriksa versi, menandatangani APK, memverifikasi fingerprint sertifikat, lalu menyiapkan GitHub Release.
- `.github/actions/setup/action.yml`: memasang JDK, Android SDK, NDK, CMake, Rust, `cargo-ndk`, dan Gradle.

Untuk mengunduh APK hasil build biasa, buka tab **Actions**, pilih workflow **Build**, buka run yang berhasil, lalu unduh artifact yang tersedia. Artifact build bukan GitHub Release publik.

## 8. Release dan versi aplikasi

Sebelum membuat release:

1. Perbarui `versionCode` dan `versionName` pada `app/build.gradle.kts`.
2. Pastikan `versionName` sama dengan tag release. Contoh: `versionName = "1.0.1"` menggunakan tag `v1.0.1`.
3. Pastikan release keystore dan password tersedia sebagai GitHub Actions Secrets.
4. Push tag versi setelah perubahan sudah masuk ke branch yang benar.
5. Periksa hasil workflow dan GitHub Release sebelum mengumumkan update.

Contoh membuat tag:

```bash
git tag v1.0.1
git push origin v1.0.1
```

Workflow release memerlukan secrets berikut:

| Secret | Isi |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | File keystore dalam Base64 satu baris |
| `SIGNING_STORE_PASSWORD` | Password keystore |
| `SIGNING_KEY_ALIAS` | Alias private key |
| `SIGNING_KEY_PASSWORD` | Password private key |

Jangan commit `keystore.properties`, file `.jks`, password, token, atau credential ke repository. Simpan backup keystore secara offline dan aman. Kehilangan signing key dapat menghalangi APK baru untuk memperbarui instalasi lama.

Workflow release memverifikasi SHA-256 sertifikat terhadap fingerprint yang ditetapkan di workflow. Jika fingerprint berbeda, build release sengaja dihentikan.

## 9. Menguji updater

Updater aplikasi membaca GitHub Releases dari repository yang dikonfigurasi di kode aplikasi. Pastikan repository tersebut sama dengan repository tempat APK release diterbitkan.

Untuk menguji update dari versi lama:

1. Instal APK release yang ditandatangani dengan key resmi.
2. Terbitkan release dengan `versionCode` lebih tinggi dan tag yang cocok dengan `versionName`.
3. Pastikan APK yang diunggah memiliki nama dan ABI yang dikenali updater.
4. Buka Jemci dan jalankan pemeriksaan update dari antarmuka aplikasi.
5. Ikuti konfirmasi pemasangan Android. Aplikasi tidak dapat melewati persetujuan sistem.

Push source code saja tidak menerbitkan APK update. APK harus berhasil dibangun dan dilampirkan ke GitHub Release yang dipublikasikan.

## 10. Android dan Termux

Termux dapat dipakai untuk mengelola Git dan menjalankan sebagian perintah, tetapi build Android ini membutuhkan JDK, Android SDK, NDK, CMake, Rust target Android, dan `cargo-ndk`. Menjalankan `npm install` bukan langkah setup untuk proyek ini.

Untuk menghindari masalah izin `EACCES` saat memakai Termux, simpan checkout dan `node_modules` (jika ada proyek web terpisah) di direktori privat Termux. Untuk proyek Jemci, gunakan direktori home Termux dan pastikan toolchain Android serta Rust benar-benar terpasang sebelum menjalankan Gradle.

## 11. Pemeriksaan dan troubleshooting

| Gejala | Pemeriksaan awal |
| --- | --- |
| `SDK location not found` | Pasang Android SDK dan atur `ANDROID_HOME` atau `local.properties` sesuai mesin lokal. Jangan commit `local.properties`. |
| NDK tidak ditemukan | Pastikan NDK `28.2.13676358` terpasang dan cocok dengan `app/build.gradle.kts`. |
| `cargo-ndk` tidak ditemukan | Pasang versi 4.1.2 dan pastikan direktori Cargo `bin` ada di `PATH`. |
| Rust target tidak tersedia | Pasang target Android yang diminta workflow dengan rustup. |
| Build native gagal | Baca error pertama dari task CMake/Cargo; pastikan NDK, Rust target, dan submodule/vendor tersedia. |
| APK update tidak bisa menimpa aplikasi | Periksa `applicationId`, `versionCode`, dan signing certificate. Jangan uninstall aplikasi untuk menyamarkan masalah signature karena data lokal dapat hilang. |
| Updater tidak menemukan versi baru | Pastikan GitHub Release sudah dipublikasikan, repo updater benar, tag dan `versionName` cocok, serta APK asset terlampir. |

Untuk log build yang lebih lengkap:

```bash
./gradlew :app:assembleDev --stacktrace --info
```

## 12. Catatan kontribusi

- Pertahankan perubahan tetap terfokus dan jelaskan area yang disentuh.
- Jangan memasukkan credential atau file signing ke commit.
- Uji minimal satu varian build setelah mengubah kode Kotlin, Gradle, Rust, atau C++.
- Perubahan pada workflow release perlu diperiksa bersama aturan versi, nama asset APK, dan fingerprint signing.
