# Menyumbang kepada GhOst

Terima kasih kerana membantu membina GhOst. Dokumen ini menetapkan aliran kerja yang digunakan
oleh CI *pipeline* supaya tiada masa terbuang.

## 1. Persediaan

    git clone git@github.com:ryujin-hue/GhOst.git
    cd GhOst
    cp local.properties.example local.properties
    ./gradlew :app:assembleDebug

Pastikan `JDK 17` dan Android SDK 36 terpasang.

## 2. Aliran Git

| Branch | Tujuan | Keterangan |
|---|---|---|
| `main` | Stabil / releasable | hanya bolehetan daripada `develop` |
| `develop` | Integrasi harian | sasaran *merge* tetap |
| `feature/<nama>` | Satu perubahan terfokus | dibuka daripada `develop` |
| `hotfix/<nama>` | Pembaikan kritikal | dibuka daripada `main`, *merge* ke `main` **dan** `develop` |
| `release/<versi>` | Stabilisasi pra-rilis | dibuka daripada `develop` |

Branch protection (Settings → Branches):

- `main`: wajib PR, ≥ 1 *approval*, *status check* CI hijau, tiada *force push*, tiada *delete*.
- `develop`: wajib PR, *status check* CI hijau, tiada *force push*.

## 3. Konvensyen Commit (Conventional Commits)

    feat(dashboard): tambah kad live preview untuk kumpulan Work
    fix(liveview): betulkan pemetaan koordinat pada preview 16:9
    perf(engine): kurangkan kependarman semasa instance start
    docs(engine): kemas kini matriks keserasian Android 16
    feat(engine)!: tukar kontrak EngineManager kepada suspend

Jenis yang diterima: `feat`, `fix`, `perf`, `refactor`, `docs`, `test`, `build`, `ci`, `chore`.
Corak `feat(...)` dikesan oleh `scripts/bump_version.py` untuk menentukan naik taraf versi.
Kesan versi: `feat` → minor, `feat!` / "BREAKING CHANGE" → major, jenis lain → patch.
Setiap push ke `main` mencetuskan `release-apk.yml` dan menghasilkan release baharu.

## 4. Kualiti kod (wajib sebelum PR)

    ./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest

- Tanda `TODO` baharu mesti disertakan tiket.
- Semua API awam modul `:engine`, `:liveview`, `:discord` perlu Kavadoc.
- Jika menukar NDK/flags, pastikan keselarasan 16 KB (`scripts/check_16kb_alignment.sh`).

## 5. Semakan

1. Buka PR daripada `feature/*` ke `develop`.
2. Isi templat PR: apa yang berubah, mengapa, cara diuji, risiko.
3. Tunggu CI hijau (build + test + semakan 16 KB).
4. Sekurang-kurangnya satu *review* sebelum *merge*.

## 6. Pelaporan isu

Gunakan templat `.github/ISSUE_TEMPLATE/bug_report.yml`. Sertakan model peranti, versi Android,
versi GhOst, langkah reproduce, dan log `adb logcat -s Ghost*`.

> **Privasi:** Jangan lampirkan Webhook URL, token, atau imej skrin yang mengandungi data peribadi.
> Direktori data instance tidak boleh dilampirkan.
