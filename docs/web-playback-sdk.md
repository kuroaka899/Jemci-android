# Spotify Web Playback di Jemci

Dokumen ini menjelaskan implementasi `SpotifyWebPlayback` yang ada di Jemci. Istilah *Web Playback* di sini merujuk pada jalur playback kompatibel web yang dijalankan secara native di Android. Ini **bukan** integrasi JavaScript Spotify Web Playback SDK di browser atau WebView.

## 1. Peran komponen

File implementasi utama:

```text
app/src/main/java/dev/jelan/jemci/backend/spotify/SpotifyWebPlayback.kt
```

Komponen ini menyediakan jalur playback alternatif untuk kondisi ketika engine utama tidak memperoleh audio key untuk akun tertentu. Implementasi menggunakan AndroidX Media3/ExoPlayer dan Widevine DRM.

Pemisahan tanggung jawab di Jemci:

- Spotify Web API memasok metadata katalog dan akun, seperti pencarian, library, playlist, artwork, dan informasi track.
- Engine playback native menangani pemutaran audio Spotify pada jalur utamanya.
- `SpotifyWebPlayback` adalah jalur alternatif untuk audio Spotify yang tersedia melalui jalur MP4/Widevine.

Jangan menyamakan metadata API dengan stream audio: Web API bukan sumber file audio.

## 2. Kapan jalur ini digunakan

`SpotifyWebPlayback.needed(context)` membaca preferensi internal `jemci_keys/account_refused`. Nilai tersebut menandai bahwa jalur engine utama pernah menerima penolakan key dari Spotify untuk akun tersebut.

Engine dapat melaporkan kondisi itu melalui:

```kotlin
SpotifyWebPlayback.reportAccountRefused()
```

Event disediakan melalui `accountRefused`, sebuah `SharedFlow<Unit>`. Integrasi pemilihan backend dan penyimpanan status berada pada kode aplikasi/engine; jangan menambahkan pemanggilan otomatis baru tanpa meninjau alur tersebut.

## 3. Siklus pembuatan player

Entry point publiknya:

```kotlin
SpotifyWebPlayback.create(
    context: Context,
    looper: Looper,
    renderers: RenderersFactory,
): Player
```

Secara garis besar, fungsi ini:

1. Membuat `DefaultDrmSessionManager` dengan UUID Widevine.
2. Menyediakan callback lisensi untuk endpoint Spotify `spclient`.
3. Membuat `ResolvingDataSource` untuk mengubah URI track Spotify menjadi URL media saat proses load.
4. Membuat ExoPlayer dengan audio focus, penanganan audio becoming noisy, dan audio processor Jemci.
5. Mengembalikan wrapper `StartThenSeek` yang menerapkan urutan mulai dari awal lalu seek ke posisi yang diminta.

Player dibuat pada looper yang diberikan pemanggil. Siklus hidup player tetap harus dikelola oleh service pemutar yang membuatnya: hentikan dan release saat player diganti atau service ditutup.

## 4. Resolusi media dan lisensi

`Resolver` menerima URI track dengan prefix `spotify:track:` dan menyelesaikan alamat media pada waktu load. URL media bersifat sementara/bertanda tangan; karena itu antrean menyimpan identitas track, bukan mengandalkan URL media yang sudah lama.

Callback `Licence` menggunakan token akses Spotify yang tersedia melalui `NativeBridge.accessToken()` untuk permintaan lisensi. Token tidak boleh ditulis ke log, dimasukkan ke source control, atau dibagikan. Kegagalan jaringan, token kedaluwarsa, penolakan lisensi, dan kegagalan DRM harus diperlakukan sebagai kondisi playback yang dapat gagal; jangan menganggap semua kegagalan berarti track tidak tersedia.

Dokumen ini hanya menjelaskan integrasi yang sudah ada. Jangan mengubah endpoint, header autentikasi, atau mekanisme DRM tanpa memahami kontrak layanan, persyaratan akun, dan ketentuan Spotify yang berlaku.

## 5. Start-then-seek

Implementasi `StartThenSeek` digunakan karena pengujian implementasi ini menemukan bahwa memulai media langsung pada posisi non-zero dapat menghasilkan audio senyap. Jalur ini memulai playback dari awal, kemudian memindahkan posisi ke target.

Jika mengubah urutan prepare/start/seek, uji setidaknya:

- Mulai track dari awal.
- Seek ke posisi tengah setelah playback mulai.
- Seek berulang dengan cepat.
- Pause lalu resume.
- Skip ke track berikutnya.
- Ganti backend atau tutup service saat media sedang dimuat.

Jaga agar event posisi, durasi, dan status playing tetap konsisten dengan player yang aktif.

## 6. Audio processing

Player memasang audio processor Jemci, termasuk `EqualizerAudioProcessor`. Dengan demikian, jalur alternatif ini tetap melewati pemrosesan audio yang digunakan aplikasi.

Ketika mengubah renderer atau audio sink, pastikan audio processor tidak terpasang dua kali dan uji output pada perangkat fisik. Log diagnostik yang ada pada implementasi dapat membantu memeriksa status DRM, decoder, dan error player; jangan menambahkan log yang berisi token atau data akun sensitif.

## 7. Batasan yang diketahui

Komentar implementasi menyebut batasan berikut:

- Spotify Connect tidak tersedia selama jalur alternatif ini sedang memainkan audio; ponsel bukan perangkat Connect pada jalur ini.
- Fitur download engine utama tidak tersedia melalui jalur ini.
- Kualitas maksimum jalur web yang disebut implementasi adalah 256 kbps, bukan 320 kbps.

Ketersediaan playback juga bergantung pada akun, token, hak akses, jaringan, dukungan Widevine perangkat, dan respons layanan Spotify. Jangan menjanjikan bahwa jalur ini akan berfungsi untuk setiap akun atau setiap perangkat.

## 8. Diagnostik

Tag log yang digunakan komponen:

```text
JemciWebPlayback
```

Untuk memeriksa log pada perangkat yang terhubung dengan ADB:

```bash
adb logcat -s JemciWebPlayback
```

Log dapat menunjukkan antara lain:

- Tingkat keamanan Widevine yang dilaporkan perangkat.
- Permintaan dan jawaban lisensi (ukuran payload, bukan isi token).
- Status sesi DRM dan keberhasilan pemuatan key.
- Inisialisasi decoder dan error codec.
- Error ExoPlayer.

Saat melaporkan bug, sertakan model perangkat, versi Android, versi Jemci, langkah reproduksi, dan potongan log yang sudah diperiksa agar tidak memuat token atau informasi akun pribadi.

## 9. Checklist pengujian

- [ ] Akun yang dapat diputar melalui engine utama tetap memakai jalur normal.
- [ ] Kondisi penolakan key mengaktifkan jalur alternatif sesuai integrasi aplikasi.
- [ ] Track mulai dan menghasilkan audio.
- [ ] Seek setelah playback mulai menghasilkan audio dan posisi yang benar.
- [ ] Pause/resume dan skip bekerja.
- [ ] Lisensi gagal atau jaringan terputus ditangani tanpa crash.
- [ ] Player di-release ketika service mengganti atau menghentikan player.
- [ ] Token dan credential tidak muncul dalam log atau commit.

## 10. Referensi kode terkait

| File | Tanggung jawab |
| --- | --- |
| `backend/spotify/SpotifyWebPlayback.kt` | Player ExoPlayer, resolver media, Widevine callback, dan start-then-seek |
| `data/SpotifyApi.kt` | Interface subset Spotify Web API untuk metadata dan data akun |
| `nativecore/NativeBridge.kt` | Jembatan ke native engine, termasuk akses token untuk integrasi internal |
| `backend/SpotifyBackend.kt` | Backend Spotify dan integrasi player |
| `playback/` | Komponen service dan pemrosesan playback aplikasi |

Periksa implementasi aktual sebelum mengubah kontrak antar-komponen; dokumentasi ini tidak menggantikan source code.

## 11. Kepatuhan dan penggunaan layanan

Jemci berinteraksi dengan layanan pihak ketiga. Pengguna dan pengembang bertanggung jawab memastikan penggunaan akun, API, stream, DRM, dan distribusi aplikasi mematuhi ketentuan layanan serta hak yang berlaku. Jangan mencoba menghapus atau melewati perlindungan DRM, membagikan token, atau mendistribusikan konten audio yang tidak memiliki izin.
