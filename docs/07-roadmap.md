# 07 — Roadmap Pembangunan

> Susunan tugasan mengikut keutamaan: **Setup Repo & CI/CD → MVP → Phase 2**.
> Setiap fasa mempunyai "definition of done" yang boleh diuji.

---

## Fasa 0 — Setup Repo & CI/CD  *(lengkap sebagai blueprint ini)*

| # | Tugasan | Hasil | Status |
|---|---|---|---|
| 0.1 | Struktur direktori + multi-module | 13 modul Gradle | ✅ |
| 0.2 | Logo SVG rasmi + adaptive icon | `assets/branding/ic_ghost_logo.svg` + `res/mipmap-anydpi-v26` | ✅ |
| 0.3 | `.gitignore`, `LICENSE`, `CONTRIBUTING.md` | Fail repo | ✅ |
| 0.4 | Branching + branch protection | `main`/`develop`/`feature/*`/`hotfix/*` | ✅ |
| 0.5 | Rahsia: keystore + 4 secret | `RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | ✅ |
| 0.6 | `ci.yml` (PR) | build + test + lint + semakan 16 KB | ✅ |
| 0.7 | `release-apk.yml` | auto-version, sign, release, changelog, Discord | ✅ |
| 0.8 | Auto-versioning + seamless update | `versionCode`/`versionName` dinamik, sijil tetap | ✅ |

**Definition of done:** push ke `main` menghasilkan Release dengan APK bertandatangan yang
boleh dipasang di atas APK sebelumnya.

---

## Fasa 1 — MVP Engine

| # | Tugasan | Modul | Kebergantungan |
|---|---|---|---|
| M1-1 | Vendor enjin BlackBox (Apache-2.0) + build Ashmem | `:engine:blackbox` | — |
| M1-2 | Patch `PackageParserFix` (API 34+) | `:engine:blackbox` | M1-1 |
| M1-3 | Patch `ArtMethodFix` (Android 15/16) | `:engine:blackbox` | M1-1 |
| M1-4 | Patch GMS signature passthrough | `:engine:blackbox` | M1-3 |
| M1-5 | NDK r28+ & pembungkusan 16 KB | `:engine:blackbox` | M1-1 |
| M1-6 | Adapter: `BlackBoxVirtualEngine` | `:engine` | M1-1..M1-5 |
| M1-7 | Sandbox data per instance (pengguna maya + direktori) | `:engine` | M1-6 |
| M1-8 | Install APK ke ruang maya (import APK/XAPK ringkas) | `:engine` | M1-6 |
| M1-9 | Auto-restart + crash-loop protection | `:engine` | M1-6 |
| M1-10 | Pemantauan RSS/CPU per instance | `:engine` | M1-6 |

**Definition of done:** dua instance aplikasi sama berjalan serentak, data terasing,
crash dikesan & instance pulih automatik.

---

## Fasa 2 — MVP Dashboard & Session

| # | Tugasan | Modul |
|---|---|---|
| M2-1 | Senarai aplikasi + clone | `:feature-instances` |
| M2-2 | Kad instance + status real-time | `:feature-dashboard` |
| M2-3 | Kumpulan/tag + batch Start/Stop | `:feature-dashboard` |
| M2-4 | Foreground service + status bar | `:app` |
| M2-5 | Home-screen shortcut ke instance | `:app` |
| M2-6 | Battery optimization helper | `:feature-settings` |
| M2-7 | Force stop individu & serentak | `:engine` |

**Definition of done:** pengguna boleh clone, jalankan, kawal dan hentikan instance dari
dashboard, dengan status yang dikemas kini secara langsung.

---

## Fasa 3 — MVP Live View & Control

| # | Tugasan | Modul |
|---|---|---|
| M3-1 | Adapter permukaan enjin → `EngineSurfaceProvider` | `:engine` |
| M3-2 | `VirtualDisplay` + `SurfaceView` dalam Compose | `:liveview` |
| M3-3 | Preview kad + beberapa preview serentak | `:feature-dashboard` |
| M3-4 | Throttle FPS & resize langsung | `:liveview` |
| M3-5 | `CoordinateMapper` + ujian unit | `:liveview` |
| M3-6 | `InputInjector` (hidden API + laluan enjin) | `:liveview` |
| M3-7 | Pause/Resume rendering di latar belakang | `:liveview` |
| M3-8 | Visualizer input (kawasan overlay) | `:liveview` |

**Definition of done:** pengguna melihat preview langsung dan boleh mengetuk UI aplikasi
dalam instance melalui preview.

---

## Fasa 4 — MVP Discord & Privasi

| # | Tugasan | Modul |
|---|---|---|
| M4-1 | Kedai webhook terenkripsi (Android Keystore) | `:core:security` |
| M4-2 | Embed builder + warna event | `:discord` |
| M4-3 | Barisan Room + worker + backoff | `:discord` |
| M4-4 | Rate limiter + handling 429 | `:discord` |
| M4-5 | UI konfigurasi webhook + toggle per event | `:feature-notifications` |
| M4-6 | Test Webhook | `:feature-notifications` |
| M4-7 | Hook enjin → notifikasi (start/stop/crash/clone) | `:engine` + `:discord` |
| M4-8 | App Lock (biometrik + PIN) | `:core:security` |
| M4-9 | Notification Privacy Mode | `:app` |

**Definition of done:** semua event tiba di Discord tanpa hilang, termasuk ketika rangkaian
tidak tersedia (barisan tahan lasak).

---

## Fasa 5 — Penilaian & Kualiti (sebelum v1.0)

| # | Tugasan |
|---|---|
| Q1 | Peperiksaan enjin dengan aplikasi GMS sebenar |
| Q2 | Ujian pada 5 peranti (OEM berbeza) |
| Q3 | Ujian kemas kini: pasang APK lama → pasang APK baharu → data kekal |
| Q4 | Prestasi: penggunaan memori & bateri dengan 4 instance |
| Q5 | Unit test: mapper, rate limiter, engine lifecycle, version scripts |
| Q6 | Audit keselamatan: tiada rahsia dalam repo/log |
| Q7 | Dokumentasi pengguna (Bahasa Melayu) |

**Definition of done:** release v1.0.0 stabil untuk kegunaan harian.

---

## Fasa 6 — Phase 2 (nilai tambah tinggi)

| # | Tugasan | Kesan |
|---|---|---|
| P2-1 | In-App Update Checker (semak GitHub Releases) | Mesra pengguna |
| P2-2 | Advanced Control Mode: pinch-zoom, multi-touch, custom keyboard | Preview jadi interaktif sepenuhnya |
| P2-3 | Proxy per instance (HTTP/SOCKS5) | Pengasingan rangkaian |
| P2-4 | Cloning/template instance (salin tetapan) | Pantas |
| P2-5 | Backup & Restore (eksport/import arkib terenkripsi) | Elak kehilangan data |
| P2-6 | Import APK/XAPK terus ke ruang maya | Kemudahan |
| P2-7 | Multi-webhook + Discord Bot (kawal instance) | Automasi |
| P2-8 | Log Viewer + export laporan crash | Diagnostik |

---

## 7. Backlog Teknikal Berterusan

| Topik | Nota |
|---|---|
| `16 KB page size` | CI sudah menyemak; perlu dikekalkan apabila NDK berubah |
| `Android 16 / API 36` | Ujian aktif setiap kali SDK stable |
| `Play Integrity` | Aplikasi STRONG tidak akan berfungsi tanpa hardware attestation — nyatakan had |
| `Companion-device linking` | Noise handshake gagal pada BlackBox (kata ganti UID kernel) — elak janji |
| `Multi-window / foldable` | `resizableActivity` untuk kad |

---

## 8. Urutan Pergantungan (ringkas)

    0.x  ──►  M1-1 ──►  M1-2..M1-5 ──►  M1-6 ──►  M2-1..M2-7
                       └─────────────►  M3-1 ──►  M3-2..M3-8
                       └─────────────►  M4-1..M4-9  (boleh selari dengan M3)
    M2 + M3 + M4 ──►  Q1..Q7 ──►  v1.0 ──►  P2-1..P2-8

---

## 9. Definisi "Selesai" (DoD) yang digunakan untuk setiap tugasan

1. Kod dikompilasi tanpa ralat; lint baharu dibersihkan.
2. Unit test ditambah untuk logik kritikal.
3. UI: berfungsi pada skrin kecil & besar, mode gelap & cerah.
4. Tiada rahsia dalam kod, log, atau artifact.
5. Dokumentasi dikemas kini (termasuk `docs/` jika reka bentuk berubah).
6. PR melalui `develop` dengan CI hijau.
