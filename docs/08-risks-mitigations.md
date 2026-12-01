# 08 — Risiko Teknikal & Mitigasi

> Tumpuan: (1) signature mismatch semasa update APK, (2) Live View & Input Injection,
> (3) keserasian Android 15/16 (16 KB page size), (4) had bateri/background,
> (5) keselamatan keystore & webhook.

---

## 1. Peta Risiko (ringkas)

| # | Risiko | Kemungkinan | Kesan | Mitigasi utama |
|---|---|---|---|---|
| 8.1 | Signature mismatch ⇒ APK baharu tak boleh dipasang atas APK lama | Rendah | **Tinggi** | Satu keystore tetap + semakan automatik setiap release |
| 8.2 | Live View/input disekat OS | **Tinggi** | **Tinggi** | Laluan enjin + rantaian fallback |
| 8.3 | 16 KB page size tidak disokong | Sedang | Sederhana | AGP 8.5.1+, NDK r28+, semakan CI |
| 8.4 | OS bunuh proses / Had bateri | **Tinggi** | Sederhana | Foreground service + battery helper |
| 8.5 | Kebocoran rahsia (keystore/webhook) | Rendah | **Tinggi** | GitHub Secrets + Android Keystore |
| 8.6 | Ketidakstabilan enjin / aplikasi tidak berfungsi | **Tinggi** | Sederhana | Sokongan flagship sahaja + pelan patch |
| 8.7 | SECOND_ROUTINE_POLICY (Play) | Sederhana | Sederhana | Distribution luar Play (APK langsung) |
| 8.8 | Runtutan CI/dependency | Sedang | Sederhana | Pin versi + workflow manual |
| 8.9 | Kepercayaan pengguna (data instance) | Sederhana | **Tinggi** | Disulitkan + opt-in eksplisit |

---

## 2. `8.1 Signature mismatch` (risiko paling kritikal)

### 2.1 Gejala

    INSTALL_FAILED_UPDATE_INCOMPATIBLE:
    Package dev.ghost.app signatures do not match previously installed version

Pengguna **tidak boleh** memasang APK baharu di atas APK lama; satu-satunya jalan ialah
*uninstall* — dan itu **memadam data instance**.

### 2.2 Punca

1. Keystore release ditukar / hilang.
2. APK ditandatangani dengan keystore debug (atau keystore lain).
3. Build CI tidak menerima `ORG_GRADLE_PROJECT_GHOST_KEYSTORE_*` tetapi tetap menghasilkan APK.
4. APK direka semula oleh pembangun lain dengan keystore sendiri.

### 2.3 Mitigasi (sudah dilaksanakan)

| Kawalan | Di mana |
|---|---|
| Satu keystore, satu rahsia | `RELEASE_KEYSTORE_BASE64` di GitHub Secrets |
| `checkReleaseSigning` wajib lulus sebelum `assembleRelease` | `app/build.gradle.kts` |
| `check_update_compatibility.sh` membandingkan digest SHA-256 sijil APK baharu vs APK release sebelumnya | `.github/workflows/release-apk.yml` |
| `applicationId` dikunci `dev.ghost.app` | `app/build.gradle.kts` |
| `versionCode` menaik (tiada `VERSION_DOWNGRADE`) | `github.run_number` |

Contoh output semakan:

    Cert lama  : A1:B2:C3:...
    Cert baharu: A1:B2:C3:...
    OK: sijil signing sama -> update di atas APK lama dibenarkan.

### 2.4 Pelan pemulihan jika ia berlaku

1. **Jangan panik uninstall** — data instance masih ada dalam direktori aplikasi sehingga
   uninstall.
2. Jika keystore masih ada (vault/password manager) → tet semula secret, bina semula, dan release dengan `versionCode` lebih tinggi.
3. Jika keystore hilang → **tidak boleh** menandatangani APK yang serasi. Pilih:
   - Teruskan sebagai pakej **baharu** (mis. `dev.ghost.app2`) — pengguna perlu migrate data.
   - Sertakan **eksport data instance** (Fasa 2) supaya pengguna boleh memuat semula.
4. Audit: simpan salinan keystore dalam sekurang-kurangnya 2 lokasi (offline + vault).

### 2.5 Rotasi keystore (prosedur)

Rotasi mestilah berlaku **sebelum** keystore asal tamat tempoh **dan** mestilah mengekalkan
keserasian:

    # 1. Jana keystore baharu dengan alias sama
    keytool -genkeypair ... -alias ghost

    # 2. Muat naik secret baharu (JANGAN build dahulu!)
    base64 -w 0 release-new.jks | gh secret set RELEASE_KEYSTORE_BASE64

    # 3. Build & semak sijil sama seperti biasa
    # Nota: certificate rollover — JKS tidak menyokong dua sijil.
    # Android 9+ menyokong "signing certificate rotation"_
    #_(key rotation)_ melalui `--next-signer` pada `apksigner`.

---

## 3. `8.2 Live View & Input Injection`

### 3.1 Sekatan OS

| Sekatan | Kesan | Mitigasi |
|---|---|---|
| `VIRTUAL_DISPLAY_FLAG_PUBLIC` memerlukan `CAPTURE_VIDEO_OUTPUT` | Tidak boleh gunakan | Guna `OWN_CONTENT_ONLY` |
| `FLAG_TRUSTED` tiada dalam SDK awam | Preview host-level mustahil | Preview datang daripada permukaan enjin |
| Melancarkan activity pada display maya ditolak (Android 15) | Preview kosong | Enjin melancarkan dalam ruang maya sendiri |
| Hidden API disekat (Android 14+) | `setDisplayId`/`injectInputEvent` gagal | Laluan enjin; elak kebergantungan pada hidden API |
| `MediaProjection` memerlukan persetujuan setiap sesi | UX buruk | Tidak digunakan untuk preview |

### 3.2 GPU / RAM

| Risiko | Kesan | Mitigasi |
|---|---|---|
| Preview pelbagai instance | GPU panas, FPS turun | Had preview serentak (2–3), throttle FPS, resolusi 720p |
| Salinan permukaan (Surface→Texture) | Memori naik mendadak | `SurfaceView` (permukaan berasingan), bukan `TextureView` |
| Surface tidak dilepaskan | Kebocoran display | `LiveViewController.release()` + try/finally |
| Preview pada skrin kecil | Overhead tidak berbaloi | Auto-turunkan kualiti / pause di latar |

Ambang cadangan:

| Metrik | Had |
|---|---|
| Preview serentak | ≤ 3 |
| FPS | 10–24 (ikut preset) |
| Resolusi | ≤ 1080p |
| Memori tambahan per preview | ≤ 12 MB |

### 3.3 Input routing

| Isu | Mitigasi |
|---|---|
| Koordinat tersalah (preview ≠ display) | `CoordinateMapper` + ujian unit; gunakan viewport sebenar enjin |
| Input hilang (surface belum siap) | Tunggu `surfaceCreated` sebelum menerima input; paparkan "menyiap…" |
| Input masuk ke aplikasi lain | Suntik dengan `displayId` yang betul; sahkan `displayId` selepas mencipta |
| Tapping salah jalan (skala Y) | Semak aspect ratio + padding; guna viewport, bukan display penuh |
| Suntikan berulang (double tap) | Nyatakan `ACTION_DOWN`/`ACTION_UP` dalam satu txn |

### 3.4 Rantaian fallback

    Preview + input enjin  →  Preview + input hidden API  →  Snapshot berkala  →  Kad status

Pengguna **tidak pernah** melihat skrin kosong tanpa penjelasan; kad sentiasa menunjukkan
keadaan sebenar ("Preview tidak tersedia — enjin belum tersedia").

---

## 4. `8.3 Android 15/16 & 16 KB page size`

### 4.1 Latar belakang

- Android 15 (API 35) menyokong peranti **16 KB page size**.
- Google Play memerlukan sokongan 16 KB untuk aplikasi yang menyasarkan API 35+ (dari
  1 November 2025; dasar diperketat mulai 1 Februari 2027).
- Pustaka native dalam APK mesti **sejajar 16 KB** (ELF `LOAD`) dan zip **tidak dimampatkan**.

### 4.2 Kewajiban teknikal

| Item | Nilai |
|---|---|
| AGP | ≥ 8.5.1 (kami: **8.10.1**) |
| NDK | r28+ (kami: `28.2.13676358`) |
| Pengepakan | `packaging { jniLibs { useLegacyPackaging = false } }` (default AGP 8) |
| Semakan | `scripts/check_16kb_alignment.sh` (zipalign `-P 16` + ELF LOAD) |

### 4.3 Risiko khusus

| Risiko | Kesan | Mitigasi |
|---|---|---|
| Pustaka vendor (BlackBox) belum 16 KB | APK crash pada peranti 16 KB | Bina semula pustaka dengan NDK r28+; semak setiap dependensi |
| APK bersaiz lebih besar (uncompressed) | +5–15% saiz | Terima (kekangan); atau gunakan AAB dengan Play |
| Emulator 16 KB tidak tersedia | Ujian awal | CI: `zipalign -c -P 16` + analisis ELF `llvm-readelf` |
| OEM masih 4 KB | Tiada kesan langsung | |

### 4.4 Ujian

    bash scripts/check_16kb_alignment.sh app/build/outputs/apk/release/app-release.apk

Output yang dikehendaki:

    OK: semua pustaka native sejajar 16 KB

---

## 5. `8.4 Bateri & Had Lataran`

### 5.1 Perilaku OS

| Perilaku OS | Kesan | Mitigasi |
|---|---|---|
| Doze mode | Instance yang guna CPU secara intensif dibunuh | Foreground service + helper pengecualian |
| App hibernation (Android 12+) | Proses di latar dibekukan | Foreground service dengan jenis `specialUse` |
| Pelekat tersuai / kill tersuai (OEM) | Instance mati tiba-tiba | Auto-restart + crash notification |
| `Background execution limits` | WorkManager tertangguh | Queue kekal dalam Room (bukan dalam memori) |

### 5.2 Reka Bentuk

1. **Foreground service** jenis `specialUse` dengan notifikasi yang jelas
   (reason: "memastikan instance maya terus hidup").
2. **Pause rendering** apabila aplikasi di latar → penjimatan GPU yang ketara.
3. **Batas concurrency**: had `maxConcurrentInstances` (default 4).
4. **Auto-restart dengan had**: maksimum 3 dalam 5 minit.
5. **Helper bateri**: butang pintasan ke `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` +
  Panduan bertulis untuk OEM One UI / MIUI.

### 5.3 Sasaran Metrik

| Metrik | Sasaran |
|---|---|
| Bateri (4 instance idle) | < 3% sejam |
| Bateri (4 instance + 1 preview) | < 8% sejam |
| Tidur (doze) sebelum bunuh | > 2 jam |

---

## 6. `8.5 Keselamatan Keystore & Webhook`

### 6.1 Ancaman & kawalan

| Ancaman | Kawalan |
|---|---|
| Keystore bocor dalam repo | `.gitignore` + audit `git log` + CI check |
| Rahsia bocor dalam log | Tiada URL dalam mesej ralat; `HttpLoggingInterceptor` pada `BASIC` sahaja |
| Webhook URL dicuri daripada DB | AES/GCM + Android Keystore |
| Pesanan Discord diubah | TLS; tiada auth tambahan untuk webhook (Discord sendiri)'
| Kunci hilang | Salinan luar GitHub (password manager) + prosedur pemulihan 8.1 |

### 6.2 Kekuatan Cipher

    Alias      : ghost.secrets.v1
    Algoritma  : AES-256-GCM (Android Keystore, setRandomizedEncryptionRequired = true)
    IV         : 12 bait rawak bagi setiap proses menyulitkan
    Tag        : 128 bit
    Penyimpanan: hanya ciphertext base64 dalam Room

> **Batasan**: kunci dilindungi oleh TEE/StrongBox jika tersedia; pada peranti tanpa
> keystoran perkeras, kunci dilindungi oleh keystore perisian sahaja.
> Nota: jangan anggap ini penyelesaian anti-forensik.

### 6.3 Audit berjadual

    # Tiada fail keystore dalam sejarah git
    git log --all --name-only | grep -Ei '\.(jks|keystore|p12|pfx)$' | sort -u

    # Tiada URL webhook dalam repo
    git grep -n -i "discord.com/api/webhooks"

    # Tiada rahsia dalam log CI
    gh run list --workflow release-apk.yml --limit 20

---

## 7. `8.6 Ketidakstabilan Enjin & Keserasian Aplikasi`

| Risiko | Kesan | Mitigasi |
|---|---|---|
| Binder/ART berubah setiap Android | Crash semasa launch | Patch serasi (M1-2/M1-3) + ujian peranti |
| Aplikasi GMS tidak berfungsi | Kekangan pengguna | Signature passthrough + senarai aplikasi bersokong |
| Play Integrity STRONG gagal | Apps bank/e-wallet tidak boleh digunakan | **Nyatakan had dengan jujur**; jangan janji |
| Camera HAL tidak di-intercept | Kamera dalam instance hitam | Nyatakan dalam senarai had |
| Companion linking gagal | Feature pairing tidak berfungsi | Elakkan dalam marketing |
| Memory leak enjin | Instance lama memakan RAM | Auto-restart + clear cache + had concurrency |

---

## 8. `8.7 Dasar Platform & Distribution`

| Item | Status | Tindakan |
|---|---|---|
| `QUERY_ALL_PACKAGES` | Perlu justifikasi | Tetap didaftar untuk kegunaan "app cloning" |
| Play Store policies | Tidak terpakai | Distribution APK langsung (GitHub Releases); nyatakan lesen & sumber |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Perlu justifikasi |teks sebab dalam manifest |
| `USE_BIOMETRIC` | OK | Biometrik/PIN |
| Akses data aplikasi lain | Kuat | Native open-source sahaja; tanpa reverse engineering |

> **Posisi produk**: GhOst ialah **utiliti sandbox** untuk kegunaan peribadi/profesional
> (pemisahan kerja & sosial, ujian aplikasi). Ia **bukan** alatan bypass anti-cheat dan
> tidak menyokongnya.

---

## 9. `8.8 Risiko CI/CD`

| Risiko | Mitigasi |
|---|---|
| Imej runner berubah | Pin actions pada tag/`@v4`; elak `@main` |
| Versi dependensi/autogen | `libs.versions.toml` dikunci + Dependabot |
| Runner tiada SDK 36 | Langkah sdkmanager eksplisit + lesen |
| Keystore tiada dalam fork | `if: secret != ''` guard + error jelas |
| Release tag sudah wujud | `git rev-parse TAG` semakan sebelum push |
| Version code menurun | Semakan `versionCode` > APK sebelumnya |

---

## 10. `8.9 Privasi & Kepercayaan Pengguna`

| Tindakan | Mitigasi |
|---|---|
| Enjin membaca data aplikasi | Opt-in eksplisit per aplikasi; senarai aplikasi yang disokong |
| Data instance bocor dalam log | Redaksi nama pakej dalam log produksi |
| Notifikasi mendedahkan kandungan | Notification Privacy Mode |
| Webhook mengirim data terlalu banyak | Embed hanya metadata (label, pakej, ID) |
| Aplikasi pihak manufacturer yang terhad | Documentation yang jelas tentang keupayaan dan had |

---

## 11. Register Risiko (ringkas)

| ID | Risiko | Owner | Trigger | Tindakan |
|---|---|---|---|---|
| R-01 | Sijil signing berubah | Maintainer | Semakan CI gagal | Hentikan release; semak secret; batalkan tag |
| R-02 | Preview mati pada peranti tertentu | Dev LiveView | Ujian peranti gagal | Turun ke rantaian fallback; dokumentasikan |
| R-03 | APK tidak 16 KB | Dev Build | CI 16 KB gagal | Naik taraf NDK/AGP; bina semula pustaka vendor |
| R-04 | Instance dibunuh oleh OEM | Dev Engine | Crash berulang | Auto-restart; nota battery; helper Doze |
| R-05 | Webhook bocor | Security | Audit dedah URL | Rotate webhook; rotate keystore rahsia |
| R-06 | Enjin crash pada aplikasi tertentu | Dev Engine | Laporan pengguna | Senarai sokongan; patch; regresi |
| R-07 | Release gagal tengah jalan | Maintainer | Workflow merah | Rerun; semak secret; tag manual |

---

## 12. Checklist Pra-Release (ringkas)

- [ ] `versionCode` > APK sebelumnya
- [ ] Sijil signing sama (`check_update_compatibility.sh`)
- [ ] APK sejajar 16 KB (`check_16kb_alignment.sh`)
- [ ] Tiada rahsia dalam repo (`git grep`)
- [ ] Changelog auto dijana
- [ ] Ujian kemas kini pada peranti sebenar
- [ ] Catatan runtime & batasan
