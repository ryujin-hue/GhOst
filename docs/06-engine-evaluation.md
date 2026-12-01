# 06 — Penilaian Virtualization Engine (2026)

> **Kekangan yang terpakai:** aplikasi dibina daripada sumber open-source; **dilarang** menggunakan
> atau melakukan reverse engineering terhadap mana-mana kod proprietari. Vendor/VirtualDisplay
> dan Input Injection dibina sendiri.

---

## 1. Kriteria Penilaian

| Kriteria | Mengapa penting untuk GhOst |
|---|---|
| **Lesen permissive** | Boleh dimasukkan ke repo (Apache-2.0/MIT). GPL-3.0 memaksa seluruh karya menjadi GPL |
| **Keserasian Android 14/15/16** | Sasaran: Android 10–16, fokus kestabilan 13+ |
| **16 KB page size** | Wajib untuk Android 15+ (`.so` 64-bit) |
| **Sokongan GMS / Play Integrity** | Kebanyakan aplikasi harian memerlukan GMS; Integrity STRONG mustahil tanpa hardware attestation |
| **Multi-instance & multi-user** | Teras produk |
| **Render permukaan dalam proses** | Live View bergantung pada permukaan enjin |
| **Keaktifan dan penjagaan** | Fork yang tidak dijaga akan mati dalam 6 bulan |
| **Saiz & kebergantungan** | APK hos tidak boleh membengkak |

---

## 2. Matriks Perbandingan

| Enjin | Lesen | Android tertinggi | 16 KB | GMS | Multi-instance | Live View | Keaktifan | Verdict |
|---|---|---|---|---|---|---|---|---|
| **BlackBox (NewBlackBox, ALEX5402)** | Apache-2.0 | 5.0–14+ | Perlu kerja sendiri | Perlu kerja (signature passthrough) | Ya | Perlu integrasi permukaan | Sederhana (292 fork) | **Basis pilihan** |
| **BlackBoxReborn (fdavids77)** | GPL-3.0 (README; semak fail LICENSE) | 14/15/16 (+17 diuji) | Lebih hampir | Ya (fix signature) | Ya | Perlu integrasi permukaan | Aktif | Sumber **ilham** fix, bukan sumber kod |
| **ZENINXOP BlackBox (ZCore)** | Apache-2.0 | 5–17 (edisi percuma ~14) | Perlu semak | Ya | Ya | Perlu integrasi permukaan | Aktif | Alternatif; lesen bercampur dengan vendor lain |
| **VirtualApp (ISEKHON fork)** | Apache-2.0 | 5.0–14 | Tidak | Tidak | Ya | Tidak mudah | Rendah ("highly unstable") | Sandbox rujukan, bukan asas produksi |
| **VirtualApp (ServenScorpion fork)** | Apache-2.0 | ~12 | Tidak | Tidak | Ya | Tidak mudah | Aktif (2026) | Desktop/serifikat sahaja; Phenotype |
| **Black00Z / Blacks-BlackBox** | Apache-2.0 | 14/15 | Perlu semak | Ya | Ya | Tidak | Sederhana | Fokus Work Profile;_**nice-to-have** |
| **SpaceCore (FSpaceCore)** | Tiada (komersial/tiada sumber penuh) | 12 | ? | Ya | Ya | ? | Aktif | **Ditolak** — sumber tidak lengkap |
| **VineOS (Hexadecinull)** | GPL-3.0 | Full Android VM | Bergantung QEMU | Bergantung ROM | Ya (VM) | Paparan VM penuh | Aktif | **Ditolak untuk MVP** — terlalu berat (VM penuh) |
| **josskixg / renjana** | ? | ? | ? | ? | Ya | ? | Rendah | Projek muda; belum matang |

---

## 3. Analisis Mendalam

### 3.1 BlackBox (asas pilihan)

- **Kelebihan**: lesen Apache-2.0 (boleh digunakan & diubah); seni bina dalam proses yang
  menyepadukan dengan Pendekatan "host app + client library" — sesuai untuk host APK;
  menyokong ARM64/ARMv7/x86; ~2.6k stars, ~292 forks.
- **Kekurangan**: versi rasmi hanya menyatakan sehingga Android 14; sokongan GMS memerlukan
  pembetulan *signature passthrough*; sokongan 16 KB memerlukan NDK r28+ & pembaikan
  pembungkusan; permukaan rendering memerlukan penyepaduan.
- **Kesimpulan**: asas yang **betul** — seni bina, lesen dan saiznya sesuai; tugas besar
  ialah "pembaikan keserasian", yang boleh diuruskan sebagai patch dalam repo sendiri.

### 3.2 BlackBoxReborn — sumber ilham, bukan kod

Fork ini mendokumentasikan empat pembaikan kritikal terhadap upstream:

| Fix | Isu |
|---|---|
| `PackageParserFix` | `PackageParser` removed pada API 34 |
| `ArtMethodFix` | Struktur `ArtMethod` ART berubah pada Android 15/16 |
| GMS signature passthrough | GMS menerima sijil APK sebenar, bukan sijil BlackBox |
| `NativeCore.getCallingUid()` | Spoofing UID aras userspace |
| `HiddenApiBypassFix` | `setHiddenApiExemptions` berpindah pada API 37 |

**Perkara lesen**: README menyatakan GPL-3.0 "sama dengan upstream BlackBox", sedangkan
LICENSE upstream BlackBox ialah Apache-2.0. Selain itu, GPL-3.0 tidak boleh digabungkan
dengan kod Apache-2.0 dalam satu karya yang diedarkan. Kesimpulan: **gunakan fail LICENSE
dari fork tersebut untuk mengesahkan**, dan **implementasikan semula** fix yang diperlukan
sendiri berdasarkan tingkah laku AOSP — bukan menyalin kod.

### 3.3 VirtualApp

- Repositori awam asal (asLody) **berhenti** pada ~2017; cabangan komersial terus
  berkembang (itulah asas Parallel Space). Fork ISEKHON menyokong Android 14 tetapi
  menandakannya sendiri "highly unstable" dengan breaking changes.
- Struktur berbeza (core + plugin + Xposed), lebih sukar disepadukan dengan UI Compose
  moden dan dengan Live View.
- **Kesimpulan**: gunakan sebagai **rujukan seni bina** (bagaimana `BActivityThread`,
  `BActivityManager`, `BServiceManager` berfungsi), bukan sebagai asas kod.

### 3.4 VineOS / VM penuh

VM penuh (QEMU user-mode) dengan ROM Android berasingan:

- **Kelebihan**: pengasingan paling kukuh, sokongan 32-bit pada peranti arm64, multi-VM.
- **Kekurangan**: penggunaan memori & bateri yang sangat besar, masa boot panjang,
  lesen GPL-3.0, integrasi UI (Live View) perlu window manager sendiri.
- **Kesimpulan**: **Ditolak untuk MVP**. relevan sebagai "Phase 3: pengasingan lebih kukuh" jika
  spesifikasi berubah.

---

## 4. Batasan Platform Yang Mempengaruhi Reka Bentuk Live View

Dokumentasi Android dan pengujian praktikal menunjukkan (Android 15, API 35):

| Cubaan | Hasil |
|---|---|
| `createVirtualDisplay` dengan `FLAG_PUBLIC` | `SecurityException` — perlu `CAPTURE_VIDEO_OUTPUT` |
| `createVirtualDisplay` dengan `FLAG_OWN_CONTENT_ONLY` | **Berhasil** — boleh memaparkan kandungan sendiri (Presentation) |
| Melancarkan activity pada display maya bukan `TRUSTED` | `SecurityException` (Android 15) |
| `VIRTUAL_DISPLAY_FLAG_TRUSTED` | Tidak dalam SDK awam (memerlukan `ADD_TRUSTED_DISPLAY`) |

**Kesimpulan seni bina**: Live View GhOst **tidak boleh** bergantung pada
`DisplayManager` host sahaja. Kandungan yang dipaparkan mesti datang daripada enjin
(permukaan dalam proses maya), dan display maya digunakan sebagai "wadah" output enjin.
Modul `:liveview` secara sengaja mengekalkan **kontrak** yang memisahkan enjin daripada host.

---

## 5. Cadangan Utama

> **Asas: BlackBox (NewBlackBox, Apache-2.0), di-vendor sebagai modul `:engine:blackbox` (akan ditambah — Fasa 1, M1-1),
> dengan patch keserasian Android 15/16 yang ditulis sendiri.**

Sebab:

1. **Lesen**: Apache-2.0 — boleh digabungkan dengan kod Apache-2.0 GhOst.
2. **Saiz & seni bina**: "host app + client library" sesuai untuk satu APK.
3. **Jejak**: ~2.6k stars, berasingan daripada fork — community menyedar.
4. **Kawalan**: semua pembaikan berada dalam repo sendiri; tiada kebergantungan pada
   pembekal luar.
5. **Realisme**: julat kerja sebenar ialah *keserasian OS* (Binder, ART, PackageManager),
   bukan seni bina baharu — ini boleh diuruskan secara berperingkat.


| Alternatif | Bila digunakan |
|---|---|
| Fork Apache-2.0 lain (cth. ZENINXOP/BlackBox) | Jika upstream BlackBox terlalu sukar dipatch; audit lesen fail dahulu |
| BlackBoxReborn (GPL-3.0) | **Hanya** sebagai rujukan fix; salin kod **dilarang** |
| VirtualApp | Sandbox rujukan seni bina; bukan asas kod |
| VineOS | Jika spesifikasi berubah kepada pengasingan VM penuh |

---

## 6. Pelan Integrasi (modul & titik sambungan)

    :engine                 ← kontrak + adapter host (kita)
    :engine:blackbox        ← modul vendor (BlackBox + patch kita)
        ├── Bcore           ← client library BlackBox
        └── (patches)      ← Android 15/16, 16 KB, GMS signature

Kontrak yang perlu dipenuhi oleh adapter:

    interface VirtualEngine {
        val name: String
        val capabilities: EngineCapabilities
        val events: Flow<EngineEvent>
        suspend fun install(app: AppInfo): Result<Unit>
        suspend fun clone(instance: Instance, app: AppInfo): Result<Instance>
        suspend fun start(instance: Instance): Result<Unit>
        suspend fun stop(instance: Instance, force: Boolean): Result<Unit>
        suspend fun isRunning(instanceId: Long): Boolean
        suspend fun clearCache(instance: Instance): Result<Unit>
    }

Adapter BlackBoxMapping:

| Kontrak GhOst | API BlackBox | Nota |
|---|---|---|
| `install` | `BlackBoxCore.installPackage()` | Fail APK perlu "dibuang" ke ruang maya |
| `clone` | `BlackBoxCore.cloneUser()` | Pengguna maya baharu + salinan data |
| `start` | `BActivityManager` + `startActivity` | Hidup |
| `stop` | `forceStopPackage` / `killProcess` | Force stop |
| `events` | `ActivityLifecycleCallback` + monitor proses | Crash dideteksi melalui `onProcessGone` |
| `clearCache` | Pemadanan `dataDir` | Berhati-hati: simpan data |

### 6.1 Permukaan untuk Live View

BlackBox rendering dalam proses host melalui `SurfaceView`/`SurfaceControl` dalam
`BActivityThread`. Adapter perlu mendedahkan:

    interface EngineSurfaceProvider   // kontrak dirancang (Fasa 3, M3-1) {
        fun surfaceFor(instanceId: Long): Surface?
        fun viewportFor(instanceId: Long): Rect
    }

`LiveViewController` kemudian:
1. Mengambil `Surface` daripada enjin.
2. Mencipta `VirtualDisplay` (`OWN_CONTENT_ONLY`).
3. Memaut `Surface` enjin ke `VirtualDisplay` (atau sebaliknya, bergantung reka bentuk enjin).
4. Merekod `viewport` untuk pemetaan koordinat yang tepat (bukan seluruh display).

---

## 7. Strategi Lesen & Vendor

1. Setiap komponen vendor mengekalkan `LICENSE` asalnya + `NOTICE`.
2. Tambah fail `THIRD_PARTY_NOTICES.md` yang menyenaraikan: nama, lesen, URL, tarikh checkout.
3. `SPDX` pada setiap fail yang diubah (`// SPDX-License-Identifier: Apache-2.0`).
4. **Jangan** menampal kod daripada fork GPL-3.0. Implementasikan semula.
5. Simpan `patches/` sebagai diff supaya audit mudah.

---

## 8. Matriks Ujian Keserasian (sasaran)

| Peranti | Android | Keutamaan |
|---|---|---|
| Pixel 6/7/8 | 14, 15, 16 | Rujukan |
| Samsung S23/S24 | 14, 15 | OEM skin (Samsung One UI) |
| Xiaomi Redmi | 13, 14 | OEM skin yang agresif (MIUI) |
| OnePlus | 14, 15 | Battery optimiser agresif |
| Emulator 16 KB | 15/16 | Semakan 16 KB automatik |

Ujian minimum bagi setiap enjin yang di-vendor:

1. Pasang + jalankan aplikasi GMS (contoh Chrome) — `GMS signature passthrough`.
2. Jalankan dua instance serentak — pengasingan data.
3. Preview Live View + tap pada satu butang yang diketahui.
4. Force stop + mulakan semula — status kembali ke `STOPPED`.
5. Crash satu instance — auto-restart & notifikasi Discord.

---

## 9. Pelan Contingensi

| Jika | Tindakan |
|---|---|
| BlackBox upstream terlalu sukar dipatch pada Android 16 | Pindah ke fork Apache-2.0 yang paling terkini; adapter kekal sama |
| GMS mustahil | Nyatakan had ini secara terbuka; fokus pada aplikasi tanpa GMS |
| Live View tidak dapat dicapai | Turun ke rantaian fallback (snapshot berkala) seperti dalam [04](04-liveview-input-injection.md) |
| Kuasa enjin terlalu besar | Nyahvendor modul yang tidak perlu (Xposed, fake GPS) untuk mengecilkan APK |

---

## 10. Rujukan

- BlackBox (ALEX5402/NewBlackbox) — <https://github.com/ALEX5402/NewBlackbox>
- BlackBoxReborn (fdavids77) — <https://github.com/fdavids77/BlackBoxReborn>
- ZENINXOP/BlackBox (ZCore) — <https://github.com/ZENINXOP/BlackBox>
- ISEKHON/VirtualApp — <https://github.com/ISEKHON/VirtualApp>
- VineOS — <https://github.com/Hexadecinull/VineOS>
- Android 16 KB page size — <https://developer.android.com/guide/practices/page-sizes>
- MediaProjection / VirtualDisplay — <https://developer.android.com/reference/android/hardware/display/VirtualDisplay>
