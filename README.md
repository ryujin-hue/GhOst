# <p align="center">
  <img src="./assets/branding/ic_ghost_logo.svg" alt="Logo GhOst" width="140"/>
</p>

# GhOst

**Multi-instance app container untuk Android** — jalankan beberapa instance bagi aplikasi yang
sama, secara serentak, dengan data dan persekitaran yang terasing sepenuhnya.

[![CI](https://github.com/ryujin-hue/GhOst/actions/workflows/ci.yml/badge.svg)](https://github.com/ryujin-hue/GhOst/actions/workflows/ci.yml)
[![Release APK](https://github.com/ryujin-hue/GhOst/actions/workflows/release-apk.yml/badge.svg)](https://github.com/ryujin-hue/GhOst/actions/workflows/release-apk.yml)

> **Status:** Blueprint + pelan pelaksanaan; scaffold kod sedia untuk dibina.
> **Rujukan kod:** `docs/` — mulakan dengan [docs/README.md](docs/README.md).

---

## 1. Apa itu GhOst

GhOst ialah aplikasi hos (*host app*) yang membina **ruang virtual per-instance** untuk aplikasi
Android lain. Setiap instance menerima:

- Pengasingan **storage** (data, cache, prefs, databases) di direktori sendiri.
- Pengasingan **proses** dan identiti maya — satu proses hos, identiti maya berbeza bagi setiap instance.
- **Live View** real-time melalui permukaan render + kawalan input asas (tap / swipe / long-press).
- **Notifikasi Discord** yang boleh dipercayai untuk status instance (start / stop / crash / clone).

Aplikasi ini dibina sepenuhnya di atas **enjin virtualisasi open-source** (lihat
[Penilaian Enjin](docs/06-engine-evaluation.md)). Tiada kod proprietari digunakan atau di-reverse
engineering; tiada fungsi anti-detect / bypass anti-cheat.

## 1.1 Status Implementasi (2026-12-02)

| Komponen | Status |
|---|---|
| Repo private + CI/CD (auto-versioning, signing tetap, Release + changelog) | **Selesai & diverifikasi** — setiap release bermula `v1.1.0` berjaya dibina, ditandatangani, disahkan sijil & 16 KB, dan boleh dipasang terus di atas APK lama |
| Struktur multi-module (13 modul Gradle) | **Selesai** |
| Branch protection (`main` / `develop`) | **Belum diaktifkan** - repo private memerlukan GitHub Pro/Team; repo ini berjalan pada plan Free (lihat [Nota had pelan GitHub](docs/01-blueprint-repo-ci.md#branch-protection-rules-diserahkan-melalui-ui-atau-cli)) |
| Logo SVG rasmi + Android Adaptive Icon | **Selesai** (`assets/branding/ic_ghost_logo.svg`) |
| `:core`, `:core:database`, `:core:datastore`, `:core:network`, `:core:security` | **Selesai** |
| `:discord` (embed, barian Room, rate-limit 429, backoff, worker) | **Selesai** |
| `:liveview` (VirtualDisplay, pemetaan koordinat, input injection) | **Selesai** (adapter enjin belum) |
| `:engine` | **Kontrak + adapter placebo** - enjin BlackBox perlu di-vendor (Fasa 1, M1-1) |
| UI Compose (`:feature-*`) | **Selesai** (kerangka + ViewModel) |
| Enjin virtualisasi sebenar (install/clone/jalankan aplikasi) | **Belum** - lihat [Roadmap M1-1..M1-6](docs/07-roadmap.md) |

> APK yang dibina kini ialah *shell* aplikasi GhOst: UI, pangkalan data, sistem notifikasi
> Discord dan infrastruktur Live View sudah berfungsi; fungsi virtualisasi aplikasi memerlukan
> modul enjin. Rujukan integrasi: [Penilaian Enjin](docs/06-engine-evaluation.md).
## 2. Ciri (MVP)

| Domain | Ciri |
|---|---|
| Engine | Pasang & jalankan banyak instance serentak; sandbox penuh; Android 10–16; `arm64-v8a` + `armeabi-v7a`; 16 KB page size |
| Dashboard | Senarai instance + tag/kumpulan, status `RUNNING / STOPPED / CRASHED`, batch Start/Stop, home-screen shortcut, penunjuk RAM/CPU |
| Live View | Preview real-time (kad kecil), beberapa preview serentak, throttle FPS & resolusi, Pause/Resume rendering |
| Control Mode | Tap / swipe / long-press dengan pemetaan koordinat tepat antara preview dan resolusi VirtualDisplay |
| Session | Foreground service, force stop, auto-deteksi crash, auto-restart dengan had (crash-loop protection), helper Battery Optimization |
| Discord | Webhook URL dienkripsi, 9 event, Discord Embed, enable/disable per event, retry queue + HTTP 429 handling, Test Webhook |
| Privasi | App Lock (biometrik/PIN), Notification Privacy Mode, tema, clear cache per-instance |

Fasa 2 (In-App Update Checker, Advanced Control Mode, proxy per-instance, cloning/template,
backup-restore, import APK/XAPK, multi-webhook + Discord Bot, log viewer) ada di
[Roadmap](docs/07-roadmap.md).

## 3. Struktur Repo

    GhOst/
    |-- app/                    # Host app: DI, navigasi, MainActivity, foreground service
    |-- core/                   # Utiliti bersama, Outcome wrapper, dispatcher provider
    |-- core/database/          # Room: Instance, AppInfo, NotificationEvent, WebhookConfig, LiveViewSession
    |-- core/datastore/         # DataStore: tetapan app (tema, kualiti Live View)
    |-- core/network/           # OkHttp/Retrofit, interceptor, error mapping
    |-- core/security/          # Android Keystore (AES/GCM), App Lock, hash PIN
    |-- discord/                # Sistem notifikasi Discord (embed, queue, rate-limit)
    |-- engine/                 # Abstraksi enjin virtualisasi + adapter BlackBox
    |-- liveview/               # VirtualDisplay, Surface, FPS throttle, pemetaan koordinat, input injection
    |-- feature-dashboard/      # UI Compose: senarai instance + kad live preview
    |-- feature-instances/      # UI Compose: pengurusan instance / kumpulan
    |-- feature-settings/       # UI Compose: privasi, tema, App Lock, battery helper
    |-- feature-notifications/  # UI Compose: konfigurasi webhook & event Discord
    |-- assets/branding/        # Logo SVG rasmi + sumber adaptive icon
    |-- docs/                   # Blueprint, arkitektur, model data, aliran, risiko
    |-- scripts/                # Utiliti CI: set_version, bump_version, changelog, semakan 16 KB
    +-- .github/workflows/      # CI (PR) + Release (APK bertandatangan + GitHub Release)

## 4. Mula Pantas

    git clone https://github.com/ryujin-hue/GhOst.git
    cd GhOst
    cp local.properties.example local.properties   # SDK path
    ./gradlew :app:assembleDebug

Release yang ditandatangani (kunci dikebumi dalam GitHub Secrets):

    ./gradlew :app:assembleRelease \
      -PGHOST_KEYSTORE_PATH=/path/release.jks \
      -PGHOST_KEYSTORE_PASSWORD=... \
      -PGHOST_KEY_ALIAS=ghost \
      -PGHOST_KEY_PASSWORD=...

## 5. CI/CD

| Workflow | Trigger | Hasil |
|---|---|---|
| `ci.yml` | PR, push ke `develop` | Unit test, lint, bina debug APK, semakan keselarasan 16 KB |
| `release-apk.yml` | push ke `main`, tag `v*`, manual | APK release **bertandatangan**, GitHub Release + changelog automatik, notifikasi Discord (pilihan) |

**Auto-versioning:** `versionCode` = `github.run_number` (sentiasa menaik); `versionName`
mengikut Semantic Versioning dan ditulis terus ke dalam `app/build.gradle.kts` (blok bertanda
`BEGIN/END GENERATED VERSION`). Lihat [Blueprint CI/CD](docs/01-blueprint-repo-ci.md).

**Update di atas APK lama:** `applicationId` kekal `dev.ghost.app` dan semua APK release ditandatangani
dengan **keystore yang sama** daripada GitHub Secrets — jadi APK baharu boleh dipasang terus di atas
versi lama tanpa *uninstall* dan tanpa kehilangan data.

## 6. Dokumentasi

| # | Dokumen |
|---|---|
| 01 | [Blueprint Private Repo & CI/CD](docs/01-blueprint-repo-ci.md) |
| 02 | [Architecture Overview](docs/02-architecture.md) |
| 03 | [Data Models](docs/03-data-models.md) |
| 04 | [Aliran Live View & Input Injection](docs/04-liveview-input-injection.md) |
| 05 | [Aliran Notifikasi Discord](docs/05-discord-notifications.md) |
| 06 | [Penilaian Virtualization Engine](docs/06-engine-evaluation.md) |
| 07 | [Roadmap Pembangunan](docs/07-roadmap.md) |
| 08 | [Risiko Teknikal & Mitigasi](docs/08-risks-mitigations.md) |

## 7. Lesen

- Kod aplikasi: **Apache-2.0** (lihat `LICENSE`).
- Enjin virtualisasi ialah komponen **berasingan berlesen** — semak
  [Penilaian Enjin](docs/06-engine-evaluation.md) sebelum mengintegrasikan ke dalam distro awam.
- Logo `assets/branding/ic_ghost_logo.svg` ialah sumber rasmi untuk adaptive icon; jangan ubah
  nisbah tanpa kemas kini dokumen penjenamaan.

## 8. Sumbangan

Rujuk [CONTRIBUTING.md](CONTRIBUTING.md). Branch: `feature/*` → `develop` → `main`.
