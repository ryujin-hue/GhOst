# Dokumentasi GhOst

Rujukan teknikal untuk pembangunan, operasi CI/CD dan pelan roadmap.

| # | Dokumen | Kandungan |
|---|---|---|
| 01 | [Blueprint Private Repo & CI/CD](01-blueprint-repo-ci.md) | Struktur repo, branching, rahsia, auto-versioning, update di atas APK lama, release automatik |
| 02 | [Architecture Overview](02-architecture.md) | Pemisahan modul, rajah aliran layer, kebergantungan, corak Clean Architecture yang digunakan |
| 03 | [Data Models](03-data-models.md) | Skema penuh `Instance`, `AppInfo`, `NotificationEvent`, `WebhookConfig`, `LiveViewSession` + Entity Room |
| 04 | [Live View & Input Injection](04-liveview-input-injection.md) | VirtualDisplay, rendering preview, throttle FPS, pemetaan koordinat, suntikan input |
| 05 | [Notifikasi Discord](05-discord-notifications.md) | Event, barisan, rate limit 429, payload Embed, penghantaran HTTP |
| 06 | [Penilaian Virtualization Engine](06-engine-evaluation.md) | Perbandingan enjin open-source 2026, matriks keserasian, cadangan utama |
| 07 | [Roadmap](07-roadmap.md) | Tugasan mengikut keutamaan: setup & CI/CD -> MVP -> Phase 2 |
| 08 | [Risiko & Mitigasi](08-risks-mitigations.md) | Signature mismatch, Live View/input, Android 15/16 & 16 KB, bateri, keselamatan |

## Konvensi

- Bahasa dokumen: Bahasa Melayu; istilah teknikal kekal dalam Bahasa Inggeris.
- Rujukan kod: `path/ke/file.kt` dan `nama_simbol()`.
- Semua keputusan seni bina yang tidak ketara dalam nota gaya ADR pada dokumen berkenaan.
