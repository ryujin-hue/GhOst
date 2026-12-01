# 01 — Blueprint Private Repository & CI/CD

> **Objektif:** satu repositori **private** di GitHub yang membina APK bertandatangan secara
> automatik, dengan **versi yang menaik secara monoton** dan **kemungkinan install terus di atas
> APK lama** tanpa kehilangan data.

---

## 1. Gambaran Keseluruhan

    GitHub (private)
      |-- push ke main / tag v*      -> release-apk.yml -> APK signed + GitHub Release
      |-- PR / push ke develop       -> ci.yml         -> test + lint + semakan 16 KB
      -- Secret (release keystore)  -> decrypt -> sign -> publish

Prinsip reka bentuk:

1. **Satu sumber kebenaran untuk versi.** `version.txt` (semantik) + `github.run_number` (monoton).
2. **Satu kunci tandatangan untuk sepanjang hayat projek.** Release keystore hanya hidup di GitHub Secrets.
3. **`applicationId` kekal stabil.** `dev.ghost.app` — ini syarat asas "update di atas APK lama".
4. **Tiada rahsia dalam repo.** Hanya ciphertext (AES/GCM) dan metadata disimpan di dalam pangkalan data.

---

## 2. Struktur Direktori Penuh

    GhOst/
    |-- .github/
    |   |-- workflows/
    |   |   |-- ci.yml                  # PR: build + unit test + lint + semakan 16 KB
    |   |   -- release-apk.yml         # main/tag: auto-version + sign + Release + Discord
    |   |-- ISSUE_TEMPLATE/
    |   |   |-- bug_report.yml
    |   |   -- feature_request.yml
    |   |-- PULL_REQUEST_TEMPLATE.md
    |   -- dependabot.yml
    |-- assets/
    |   -- branding/
    |       |-- ic_ghost_logo.svg       # sumber rasmi logo (rujukan adaptive icon)
    |       -- ic_ghost_foreground.svg # varian tanpa latar
    |-- docs/                           # 8 dokumen rujukan (lihat docs/README.md)
    |-- scripts/
    |   |-- set_version.py              # tulis versionCode/versionName ke build.gradle.kts
    |   |-- bump_version.py             # naik taraf semantik automatik
    |   |-- generate_changelog.sh       # changelog automatik untuk Release
    |   |-- check_update_compatibility.sh  # sahkan sijil sama dgn APK sebelumnya
    |   -- check_16kb_alignment.sh     # semak keselarasan 16 KB
    |-- app/                            # host app: DI, navigasi, MainActivity, foreground service
    |-- core/                           # model domain + utiliti bersama
    |-- core/database/                  # Room (entities, DAO, converter)
    |-- core/datastore/                 # tetapan app (DataStore)
    |-- core/network/                   # OkHttp/Retrofit
    |-- core/security/                  # Android Keystore (AES/GCM) + App Lock
    |-- discord/                        # sistem notifikasi Discord
    |-- engine/                         # abstraksi enjin virtualisasi + adapter
    |-- liveview/                       # VirtualDisplay, koordinat, input injection
    |-- feature-dashboard/              # Compose: senarai instance + kad preview
    |-- feature-instances/              # Compose: senarai aplikasi & clone
    |-- feature-settings/               # Compose: privasi, tema, battery helper
    -- feature-notifications/          # Compose: konfigurasi webhook Discord
    |-- build.gradle.kts
    |-- settings.gradle.kts
    |-- gradle/libs.versions.toml
    |-- gradle.properties
    |-- gradle/wrapper/                 # wrapper + properties
    |-- gradlew / gradlew.bat
    |-- version.txt                     # versi semantik semasa (sumber kebenaran)
    |-- LICENSE                         # Apache-2.0
    |-- README.md
    -- CONTRIBUTING.md

### Tanggungjawab modul

| Modul | Tanggungjawab | Tidak bertanggungjawab atas |
|---|---|---|
| `:app` | DI root, navigasi, `Activity`, foreground service, tema | Logik domain |
| `:core` | Model domain, `Outcome`, dispatcher provider | Android UI/IO khusus |
| `:core:database` | Persistence Room | Logik enjin |
| `:core:datastore` | Tetapan aplikasi | Data instance |
| `:core:network` | HTTP stack, ralat dinormalkan | Pembentukan payload Discord |
| `:core:security` | Enkripsi rahsia, App Lock | Pengurusan tetapan UI |
| `:discord` | Embed, barisan, rate limit, penghantaran | Penjanaan event enjin |
| `:engine` | Kontrak enjin, lifecycle, auto-restart | Rendering preview |
| `:liveview` | VirtualDisplay, koordinat, suntikan input | UI Compose kad |
| `:feature-*` | UI + ViewModel (MVVM) | Akses enjin langsung |

---

## 3. Branching Strategy

    main        (tag v* ──> Release)
      ^
      |  hotfix/*
      -- develop
             ^
             |  feature/*
             -- feature/xyz  -> PR -> develop

| Branch | Keterangan | Naming |
|---|---|---|
| `main` | Stabil, releasable; hanya menerima hotfix & release tag | — |
| `develop` | Integrasi harian; sasaran *merge* tetap | — |
| `feature/*` | Satu perubahan terfokus | `feature/liveview-fps-throttle` |
| `hotfix/*` | Pembaikan kritikal daripada `main` | `hotfix/keystore-rotation` |
| `release/*` | Stabilisasi pra-rilis | `release/1.0.0` |

### Branch protection rules (diserahkan melalui UI atau CLI)

```bash
#:main - wajib PR + 1 approval + CI hijau + tiada force push
gh api -X PUT repos/ryujin-hue/GhOst/branches/main/protection \
  -F required_pull_request_reviews='{"required_approving_review_count":1,"dismiss_stale_reviews":true}' \
  -F required_status_checks='{"strict":true,"contexts":["Build + test + lint"]}' \
  -F enforce_admins=true \
  -F restrictions='{"users":[],"teams":[]}' \
  -F allow_force_pushes=false \
  -F allow_deletions=false

#:develop - wajib PR + CI hijau
gh api -X PUT repos/ryujin-hue/GhOst/branches/develop/protection \
  -F required_pull_request_reviews='{"required_approving_review_count":0}' \
  -F required_status_checks='{"strict":true,"contexts":["Build + test + lint"]}' \
  -F enforce_admins=false \
  -F allow_force_pushes=false \
  -F allow_deletions=false
```

Tetapan UI: *Settings → Branches → Add rule*. Pastikan juga:

- **Require status checks**: aktifkan `Build + test + lint` (nama job dari `ci.yml`).
- **Require signed commits** (pilihan tetapi disyorkan untuk `main`).
- **Restrict deletions / force pushes**: ON.
- **Do not allow bypassing the above settings** (termasuk admin) untuk `main`.

> **Nota had pelan GitHub (penting):** branch protection untuk repo **private** hanya tersedia pada
> GitHub **Pro / Team / Enterprise**. Pada akaun **Free**, API `branches/main/protection` memulangkan
> `403 — Upgrade to GitHub Pro to use this feature`, jadi rules di atas **belum** diaktifkan untuk repo
> ini. Laluan penyelesaian:
>
> - **Paling cepat:** naik taraf ke GitHub Pro/Team — blok `gh api` di atas terus berfungsi tanpa ubah suai.
> - **Alternatif moden:** GitHub **Rulesets** (Settings → Rules → Rulesets) — tetap memerlukan plan berbayar.
> - **Plan Free buat masa ini:** `main` dilindungi secara *konvensyen* — semua kerja harian berlaku pada
>   `develop`, dan sebarang perubahan ke `main` dibuat melalui PR yang wajib sah, dengan job
>   `Build + test + lint` hijau sebelum *merge*.
>
> Kesan terhad kepada tadbir repo sahaja; tiada apa-apa pada laluan CI/CD — *release* tetap
> dijalankan oleh `release-apk.yml` apabila `main` menerima push.

---

## 4. `.gitignore` & Larangan Commit

Fail sebenar: `.gitignore` di root repo (lihat fail). Ringkasan kategori yang **wajib** dikecualikan:

| Kategori | Corak | Sebab |
|---|---|---|
| Signing material | `*.jks`, `*.keystore`, `*.p12`, `keystore.properties` | Kunci bocor ⇒ keseluruhan history perlu dibuang |
| Rahsia | `.env*`, `secrets.properties`, `*.webhook` | URL webhook = rahsia |
| Firebase | `google-services.json` | Kunci API |
| Build | `build/`, `.gradle/`, `.cxx/` | Beban repo |
| IDE | `.idea/`, `*.iml`, `.kotlin/` | Kebersihan |
| OS | `.DS_Store`, `Thumbs.db` | Kebersihan |

> **Peraturan tanpa pengecualian:** `.jks`, `.p12` dan URL webhook **tidak pernah** masuk git,
> termasuk dalam branch yang akan dipadam, termasuk dalam lampiran issue, dan termasuk dalam
> artifact Release.

---

## 5. Pengurusan Rahsia (GitHub Secrets)

### 5.1 Nama rahsia yang digunakan

| Nama | Kandungan | Guna |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | Fail keystore release, base64 (single line) | Didecode dalam runner |
| `KEYSTORE_PASSWORD` | Password keystore (store) | `apksigner` |
| `KEY_ALIAS` | Alias kunci dalam keystore (cth. `ghost`) | `apksigner` |
| `KEY_PASSWORD` | Password kunci | `apksigner` |
| `DISCORD_WEBHOOK_URL` | Webhook untuk notifikasi release CI *(pilihan)* | `curl` |
| `GITHUB_TOKEN` | Dibekalkan automatik GitHub | Pembuatan release + push tag |

### 5.2 Menjana keystore (sekali sahaja, di mesin pembangun)

    keytool -genkeypair -v       -keystore release.jks       -alias ghost       -keyalg RSA -keysize 4096       -validity 10000       -storetype JKS       -keystorepass "$KEYSTORE_PASSWORD"       -keypass "$KEY_PASSWORD"       -dname "CN=GhOst, OU=Release, O=GhOst, L=, S=, C=MY"

Simpan `release.jks` di tempat selamat (password manager / secret vault) **bukan** dalam repo.

### 5.3 Memuat naik ke GitHub Secrets

    # 5.3.1 Base64 (single line, tanpa newline)
    base64 -w 0 release.jks | gh secret set RELEASE_KEYSTORE_BASE64 --repo ryujin-hue/GhOst

    # 5.3.2 Secret lain
    gh secret set KEYSTORE_PASSWORD --repo ryujin-hue/GhOst
    gh secret set KEY_ALIAS        --repo ryujin-hue/GhOst
    gh secret set KEY_PASSWORD     --repo ryujin-hue/GhOst
    gh secret set DISCORD_WEBHOOK_URL --repo ryujin-hue/GhOst   # pilihan

    # 5.3.3 Semak
    gh secret list --repo ryujin-hue/GhOst

### 5.4 Putaran dasar rahsia

    gh secret set KEYSTORE_PASSWORD --repo ryujin-hue/GhOst
    gh secret set KEY_PASSWORD     --repo ryujin-hue/GhOst

> **Penting:** kunci yang sama mesti digunakan untuk **semua** release. Jika kunci ditukar,
> semua pengguna perlu *uninstall* sebelum memasang APK baharu (lihat
> [Risiko 8.1](08-risks-mitigations.md#81-signature-mismatch)).

---

## 6. Auto-Versioning

### 6.1 Mekanisme

| Input | Nilai |
|---|---|
| `versionCode` | `github.run_number` — menaik secara monoton bagi setiap run `release-apk.yml` |
| `versionName` | Semantik: `MAJOR.MINOR.PATCH` daripada `version.txt`, atau nama tag |
| `applicationId` | `dev.ghost.app` — **tidak pernah berubah** |

`version.txt` (sumber kebenaran semantik):

    1.0.0

`scripts/bump_version.py` membaca commit Conventional Commits sejak tag terakhir:

| Commit | Kesan versi |
|---|---|
| `feat: ...` | naik taraf **minor** |
| `feat!:` atau "BREAKING CHANGE" | naik taraf **major** |
| `fix:` / `perf:` / `chore:` / `docs:` / `ci:` / `build:` / `test:` | naik taraf **patch** |

> **Kontrak CI:** setiap push ke `main` mencetuskan `release-apk.yml` dan menghasilkan
> **release baharu** dengan `versionName` menaik secara monoton — itulah sebabnya `versionCode`
> diambil daripada `github.run_number` dan bukan daripada `versionName`. Commit berlabel
> `[skip ci]` (contohnya auto-bump `version.txt`) dilangkau dan tidak menghasilkan release,
> jadi tiada gelung tak terhingga antara bump dan release.

### 6.2 Penulisan terus ke `build.gradle.kts`

Blok yang dikawal dalam `app/build.gradle.kts`:

    defaultConfig {
        applicationId = "dev.ghost.app"
        minSdk = 29
        targetSdk = 36

        // BEGIN GENERATED VERSION
        versionCode = 1
        versionName = "1.0.0"
        // END GENERATED VERSION
    }

CI memanggil:

    python3 scripts/set_version.py 42 1.0.42

…menghasilkan:

    // BEGIN GENERATED VERSION
            versionCode = 42
            versionName = "1.0.42"
            // END GENERATED VERSION

(Indentasi dalam output ialah 8 ruang; Kotlin DSL tidak bergantung pada indentasi, tetapi
fail tetap diformat semula oleh `ktlint` sebelum commit.)

### 6.3 Nota penting tentang `versionCode`

- `github.run_number` menaik **per workflow**. Jika satu hari anda menambah workflow kedua yang
  turut menaikkan versi, **wajib** guna sumber monoton yang sama (atau satu fail `versionCode`
  di repo) supaya `versionCode` tidak pernah turun.
- `versionCode` yang turun ⇒ Android refuses installation (`INSTALL_FAILED_VERSION_DOWNGRADE`).
  Workflow mengesahkan `versionCode` baharu > `versionCode` APK sebelumnya melalui
  `scripts/check_update_compatibility.sh`.

---

## 7. Seamless Update — "Install terus di atas APK lama"

Syarat teknikal (Android memerlukan ketiga-tiga ini):

| Syarat | Bagaimana dipenuhi | Risiko |
|---|---|---|
| `applicationId` sama | `dev.ghost.app` dikunci dalam `build.gradle.kts` | rendah |
| Sertifikat tandatangan sama | Satu keystore tetap dalam `RELEASE_KEYSTORE_BASE64` | **tinggi** (lihat 8.1) |
| `versionCode` lebih tinggi | `github.run_number` | rendah |

Verifikasi automatik selepas setiap build (dalam workflow):

    bash scripts/check_update_compatibility.sh app/build/outputs/apk/release/app-release.apk /tmp/prev-apk/prev.apk

Skrip membandingkan digest SHA-256 sijil "#1 certificate SHA-256 digest" bagi kedua-dua APK dan
**menggagalkan release** jika berbeza.

---

## 8. Workflow `release-apk.yml` (langkah demi langkah)

1. **Checkout** penuh dengan tag (`fetch-depth: 0`) — perlu untuk changelog & auto-bump.
2. **Setup JDK 17** + cache Gradle.
3. **Terima lesen Android SDK** + pasang `platforms;android-36`.
4. **Tentukan versi** — `version_code` = `run_number`; `version_name` dari tag / input manual /
   `scripts/bump_version.py`; `prev_tag` dikira untuk changelog.
5. **Tulis versi** ke `app/build.gradle.kts`.
6. **Decode keystore** daripada `RELEASE_KEYSTORE_BASE64` → `$RUNNER_TEMP/ghost/release.jks`,
   disahkan dengan `keytool -list`.
7. **Bina APK release** — `ORG_GRADLE_PROJECT_GHOST_KEYSTORE_PATH, ORG_GRADLE_PROJECT_GHOST_KEYSTORE_PASSWORD, ORG_GRADLE_PROJECT_GHOST_KEY_ALIAS dan ORG_GRADLE_PROJECT_GHOST_KEY_PASSWORD dihantar sebagai *environment*
   (bukan argumen command line, jadi tidak bocor dalam senarai proses).
8. **Semak** — `aapt dump badging` (versi), `apksigner verify --print-certs` (sijil),
   `scripts/check_16kb_alignment.sh` (keselarasan 16 KB).
9. **Semak keserasian update** dengan APK release sebelumnya.
10. **Muat naik artifact** (retention 30 hari).
11. **Jana changelog** daripada `git log`.
12. **Cipta tag + GitHub Release** (menggunakan `gh release create`, tiada aksi pihak ketiga).
13. **Kemas kini `version.txt`** melalui GitHub Contents API (dengan `[skip ci]` supaya tidak
    mencetuskan larian semula).
14. **Notifikasi Discord** (pilihan) dengan embed ringkas.
15. **Ringkasan** ditulis ke `$GITHUB_STEP_SUMMARY`.

Ringkasan penuh fail: `.github/workflows/release-apk.yml`.

---

## 9. Workflow `ci.yml` (pada PR)

- Build `:app:assembleDebug` + `:app:testDebugUnitTest` + `:app:lintDebug`.
- Semakan keselarasan 16 KB pada APK debug.
- Muat naik laporan test/lint sebagai artifact (retention 14 hari).
- `concurrency.cancel-in-progress` = true (kaki dupa dilumpuhkan secara automatik).

---

## 10. Auto-Release & Artifact

- Artifact: `ghost-apk-<versionName>` dalam Actions Artifacts.
- Release: tag `v<versionName>` + `app-release.apk` + changelog automatik.
- Asset Release boleh dimuat turun terus oleh pengguna (OEM) atau oleh In-App Update Checker (Fasa 2).

---

## 11. Notifikasi Discord untuk Release CI

Payload dihantar oleh `curl` selepas release berjaya:

    {
      "username": "GhOst CI",
      "embeds": [{
        "title": "APK Release Dibina",
        "description": "**[ryujin-hue/GhOst](https://github.com/ryujin-hue/GhOst/releases/tag/v1.0.15)** telah membina APK baharu.",
        "color": 3066993,
        "fields": [
          { "name": "Versi", "value": "1.0.15", "inline": true },
          { "name": "versionCode", "value": "42", "inline": true },
          { "name": "Tag", "value": "v1.0.15", "inline": true }
        ],
        "timestamp": "2026-12-02T02:31:41Z"
      }]
    }

---

## 12. SOP Harian

### Release pertama

1. Pastikan `version.txt` = `1.0.0`, `applicationId` = `dev.ghost.app`.
2. Tambah semua `RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. `git push origin main` → workflow berjalan → tag `v1.0.0` + Release automatik.
4. Muat turun APK daripada Release dan **uji**: pasang, jalankan, mulakan semula aplikasi
   (data mesti kekal), kemudian pasang semula APK yang sama (mesti gagal dengan
   `INSTALL_FAILED_VERSION_DOWNGRADE` — bukti `versionCode` berfungsi).

### Hotfix

1. `git checkout -b hotfix/deskripsi main`
2. Baiki + `git commit -am "fix(scope): ..."`
3. PR ke `main` (CI mesti hijau) → merge.
4. Workflow `release-apk.yml` berjalan automatik (push ke `main`) dan mencipta tag baharu.

### Release bermajor

    git tag -a v2.0.0 -m "GhOst 2.0.0"
    git push origin v2.0.0

Workflow membaca nama tag, menggunakan `versionName = 2.0.0`.

### Rollback

Release yang rosak tidak boleh "dibatalkan" (APK yang sudah dipasang tidak boleh diturunkan).
Pelan pemulihan ialah menerbitkan release baharu dengan `versionCode` lebih tinggi yang mengandungi pembetulan;
documentasikan dalam `release-notes.md`.

---

## 13. Checklist Kebersihan (audit berkala)

- [ ] `gh secret list` — semua rahsia masih wujud dan tiada rahsia baharu dalam repo.
- [ ] `git log --all --name-only | grep -E '\.(jks|p12|keystore)$'` → kosong.
- [ ] `git grep -n "discord.com/api/webhooks"` → kosong.
- [ ] Semua branch protection aktif.
- [ ] `actions/settings/secrets` tiada secret usang.
