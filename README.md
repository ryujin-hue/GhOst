# <p align="center"><img src="./assets/branding/ic_ghost_logo.svg" alt="GhOst logo" width="140"/></p>

<h1 align="center">GhOst</h1>

<p align="center">
  <strong>Multi-instance app container for Android</strong><br/>
  Run several isolated copies of the same app side by side, with separate storage,
  a live preview and Discord notifications.
</p>

<p align="center">
  <a href="https://github.com/ryujin-hue/GhOst/actions/workflows/ci.yml"><img src="https://github.com/ryujin-hue/GhOst/actions/workflows/ci.yml/badge.svg" alt="CI"/></a>
  <a href="https://github.com/ryujin-hue/GhOst/actions/workflows/release-apk.yml"><img src="https://github.com/ryujin-hue/GhOst/actions/workflows/release-apk.yml/badge.svg" alt="Release APK"/></a>
  <img src="https://img.shields.io/badge/minSdk-29-blue" alt="minSdk 29"/>
  <img src="https://img.shields.io/badge/targetSdk-36-blue" alt="targetSdk 36"/>
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF" alt="Kotlin 2.0.21"/>
  <img src="https://img.shields.io/badge/License-Apache--2.0-green" alt="Apache-2.0"/>
</p>

---

## 1. What GhOst is

GhOst is a host app that creates a **per-instance virtual space** for other Android apps:

- **Storage isolation** — each instance gets its own data, cache and preferences directory.
- **Process isolation** — one host process, a separate virtual identity per instance.
- **Live View** — a `VirtualDisplay` rendered into a `SurfaceView`, with tap / swipe /
  long-press forwarded to the virtual display through coordinate mapping.
- **Discord notifications** — a durable outbox with per-event toggles, encrypted webhook
  storage, rate-limit handling and a real "Test webhook" action.

The virtualization engine itself is **not bundled**. GhOst is built as an engine-agnostic
host: the engine contract lives in `:engine` and the app keeps working (settings, Discord,
live-view plumbing, instance bookkeeping) without it, while cloning and launching apps
report a precise error until an engine adapter is provided.

> **No fake behaviour:** there are no stubbed success paths, no simulated delays and no
> placeholder returns in the app. Features that need an engine are gated on the engine's
> reported capabilities and fail loudly instead of pretending to work.

---

## 2. Feature status

| Area | Status | Notes |
|---|---|---|
| Multi-module Gradle project (13 modules) | **Implemented** | Kotlin 2.0.21, AGP 8.10.1, JDK 17 |
| Room persistence (instances, apps, webhooks, notification outbox, sessions) | **Implemented** | Schema exported, destructive fallback while pre-1.0 |
| Settings (DataStore) | **Implemented** | Theme, Live View resolution/FPS, auto-restart, privacy mode, background pause, max instances |
| Discord pipeline | **Implemented** | AES/GCM Keystore webhook, 9 event types, embed builder, WorkManager outbox, HTTP 429 + exponential backoff, Test webhook |
| App lock | **Implemented** | `BiometricPrompt` + salted SHA-256 PIN fallback, re-locks when backgrounded |
| Live View | **Implemented (needs engine content)** | Creates `VirtualDisplay` at the configured resolution, records sessions, maps gestures; displays an explicit message when no engine is present |
| Battery optimisation helper | **Implemented** | `isIgnoringBatteryOptimizations` + `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` |
| Storage usage / cache clearing | **Implemented** | Measures and clears the app cache directory |
| Virtualization engine (clone / start / stop apps) | **Not bundled** | Contract complete; adapter must be vendored — see [Engine evaluation](docs/06-engine-evaluation.md) |

---

## 3. Architecture

    GhOst/
    |-- app/                    # Host app: Hilt DI, navigation, lock gate, foreground service
    |-- core/                   # Shared models, utilities, dispatcher provider
    |-- core/database/          # Room: Instance, AppInfo, NotificationEvent, WebhookConfig, LiveViewSession
    |-- core/datastore/         # DataStore: persisted app settings
    |-- core/network/           # OkHttp client factory and network error mapping
    |-- core/security/          # Android Keystore AES/GCM cipher, App Lock (PIN hashing)
    |-- discord/                # Webhook sender, embeds, durable queue, rate limiter, dispatcher
    |-- engine/                 # Virtualization engine contract, lifecycle manager, crash-loop guard
    |-- liveview/               # VirtualDisplay controller, coordinate mapping, input injection
    |-- feature-dashboard/      # Compose UI: instance list, live preview card
    |-- feature-instances/      # Compose UI: installed apps and cloning
    |-- feature-settings/       # Compose UI: every setting, Discord config, About
    |-- feature-notifications/  # Compose UI: webhook overview
    |-- assets/branding/        # Official SVG logo + adaptive icon source
    |-- docs/                   # Architecture, data models, flows, risks, roadmap
    |-- scripts/                # CI helpers: versioning, changelog, 16 KB alignment check
    +-- .github/workflows/      # CI (PR) and signed Release workflow

### Data and event flow

1. A user action (start, stop, clone, open Live View) reaches `EngineManager` or
   `LiveViewController`.
2. Status changes are persisted in Room and lifecycle events are published on
   `EngineManager.events` / `LiveViewEventBus.events`.
3. `InstanceEventNotifier` maps those events to `DiscordEventType` and calls
   `DiscordNotificationDispatcher`.
4. The dispatcher applies per-event toggles and Notification Privacy Mode, writes rows to
   the notification outbox and schedules `DiscordDeliveryWorker`.
5. The worker decrypts the webhook URL, applies the rate limiter and posts the embed,
   retrying with backoff on transient failures.

---

## 4. Build requirements

| Requirement | Version |
|---|---|
| JDK | 17 |
| Android SDK Platform | 36 (`compileSdk` / `targetSdk`) |
| Android SDK Build-Tools | 36.0.0 |
| NDK | 28.2.13676358 (only needed when an engine with native libraries is added) |
| Gradle | 8.11.1 (wrapper included) |

```bash
git clone https://github.com/ryujin-hue/GhOst.git
cd GhOst
cp local.properties.example local.properties   # point sdk.dir at your Android SDK
./gradlew :app:assembleDebug
```

Run the checks:

```bash
./gradlew test lint assembleDebug
```

### Signed release build

Release signing is required — `assembleRelease` fails fast if the keystore properties are
missing, which keeps unsigned APKs out of the release channel:

```bash
./gradlew :app:assembleRelease \
  -PGHOST_KEYSTORE_PATH=/path/release.jks \
  -PGHOST_KEYSTORE_PASSWORD=... \
  -PGHOST_KEY_ALIAS=ghost \
  -PGHOST_KEY_PASSWORD=...
```

---

## 5. CI/CD and seamless updates

| Workflow | Trigger | What it does |
|---|---|---|
| `ci.yml` | Pull requests, pushes to `develop` | Unit tests, lint, debug APK build, 16 KB page-size alignment check |
| `release-apk.yml` | Pushes to `main`, `v*` tags, manual | Signed release APK, GitHub Release, generated changelog, optional Discord notification |

- **Versioning:** `versionCode` comes from `github.run_number` (always increasing) and
  `versionName` follows Semantic Versioning, written into the generated block in
  `app/build.gradle.kts`.
- **Updates over an existing install:** `applicationId` stays `dev.ghost.app` and every
  release APK is signed with the **same keystore from GitHub Secrets**, so a new APK can be
  installed over the previous one without uninstalling or losing data.
- **16 KB page size:** native libraries are packaged uncompressed
  (`useLegacyPackaging = false`) and `scripts/check_16kb_alignment.sh` verifies ELF segment
  alignment in CI.

---

## 6. Compatibility and limitations

- **Android 10 (API 29) through Android 16 (API 36).** Tested build targets: `arm64-v8a`
  and `armeabi-v7a`.
- **No engine bundled:** cloning, launching and force-stopping apps are unavailable until a
  virtualization engine adapter is added. The UI reports this explicitly; it never fakes
  success. Requirements are documented in [docs/06-engine-evaluation.md](docs/06-engine-evaluation.md).
- **Input injection:** the primary path uses the hidden `InputManager` API, which Android
  may block. When blocked, injection returns `false` and the UI shows an error. An engine
  adapter can register a stable in-process transport via `InputInjector.setEngineTransport`.
- **Virtual display flags:** `VIRTUAL_DISPLAY_FLAG_PUBLIC` requires `CAPTURE_VIDEO_OUTPUT`
  and `VIRTUAL_DISPLAY_FLAG_TRUSTED` is not public API, so Live View only renders content
  supplied by the engine (see [docs/04-liveview-input-injection.md](docs/04-liveview-input-injection.md)).
- **Battery optimisation:** Android may still stop background work; use the in-app request
  to be exempted from Doze.

---

## 7. Documentation

| # | Document |
|---|---|
| 01 | [Private repo & CI/CD blueprint](docs/01-blueprint-repo-ci.md) |
| 02 | [Architecture overview](docs/02-architecture.md) |
| 03 | [Data models](docs/03-data-models.md) |
| 04 | [Live View & input injection flow](docs/04-liveview-input-injection.md) |
| 05 | [Discord notification flow](docs/05-discord-notifications.md) |
| 06 | [Virtualization engine evaluation](docs/06-engine-evaluation.md) |
| 07 | [Development roadmap](docs/07-roadmap.md) |
| 08 | [Technical risks & mitigations](docs/08-risks-mitigations.md) |

---

## 8. License and legal

- Application code: **Apache-2.0** — see [`LICENSE`](LICENSE).
- A virtualization engine is a **separately licensed component**. Review
  [Engine evaluation](docs/06-engine-evaluation.md) before distributing a build that
  includes one.
- GhOst contains no proprietary, reverse-engineered, anti-detection or anti-cheat bypass
  code. Use it only with apps you are allowed to run in a virtualized environment.
- `assets/branding/ic_ghost_logo.svg` is the official logo source for the adaptive icon;
  keep its aspect ratio when updating branding.

---

## 9. Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Branch flow: `feature/*` → `develop` → `main`.
