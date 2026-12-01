# 02 — Architecture Overview

> **Corak:** MVVM + Clean Architecture (multi-module), aliran data satu arah,
> Room sebagai sumber kebenaran, DI=Hilt, konkurensi=Coroutines + Flow.

---

## 1. Rajah Modul

    ┌───────────────────────────────────────────────────────────────────┐
    │                          :app (host)                              │
    │  GhostApplication · MainActivity · GhostForegroundService · DI    │
    └───┬──────────┬──────────┬──────────┬──────────┬──────────┬──────┘
        │          │          │          │          │          │
        ▼          ▼          ▼          ▼          ▼          ▼
   :feature-  :feature-  :feature-  :feature-   :discord   :liveview
   dashboard  instances  settings   notifications
        │          │          │          │          │          │
        └──────────┴──────┬───┴──────────┘          │          │
                          ▼                          ▼          ▼
                      :engine ─────────────────────► :core ◄────┘
                          │                          │
                          ▼                          ▼
                   (adapter enjin)        :core:database (Room)
                                              :core:datastore
                                              :core:network
                                              :core:security

    Legenda:  modul ":feature-*" hanya bergantung ke ":core" + ":core:database"
              (data), TIDAK bergantung langsung antara satu sama lain.

---

## 2. Rajah Aliran Layer (data flow)

    ┌──────────────────────────────────────────────────────────────┐
    │ COMPOSE UI  (feature-*)                                     │
    │  DashboardScreen · InstancesScreen · SettingsScreen · …      │
    │  hanya state yang boleh null + callback(onClick)                   │
    └───────────────┬──────────────────────────▲───────────────────┘
                    │ intent                  │ StateFlow<UiState>
                    ▼                         │
    ┌──────────────────────────────────────────────────────────────┐
    │ VIEWMODEL  (@HiltViewModel)                                  │
    │  DashboardViewModel · InstancesViewModel · NotificationsViewModel    │
    │  - expose StateFlow<UiState>                                │
    │  - orchestration (start/stop/clone)                          │
    └───────────────┬──────────────────────────▲───────────────────┘
                    │ suspend + Flow            │
                    ▼                           │
    ┌──────────────────────────────────────────────────────────────┐
    │ DOMAIN / ENGINE  (:engine, :core)                            │
    │  EngineManager · VirtualEngine (kontrak) · LiveViewController │
    │  InputInjector · CoordinateMapper · DiscordNotificationDispatcher │
    └───────────────┬──────────────────────────┬───────────────────┘
                    │                          │
                    ▼                          ▼
    ┌──────────────────────────┐   ┌──────────────────────────────┐
    │ DATA (Room / DataStore)  │   │ NETWORK (OkHttp)             │
    │  InstanceDao · WebhookConfigDao│   │  DiscordSender · retry 429   │
    │  NotificationEventDao    │   │  WorkManager queue           │
    └──────────────────────────┘   └──────────────────────────────┘

---

## 3. Arah Pergerakan Data (contoh: mula instance)

    1. User tekan "Play" pada kad instance
       → DashboardScreen  →  viewModel.start(instance)
    2. DashboardViewModel → EngineManager.start(instance)
    3. EngineManager:
       a. InstanceDao.updateStatus(STARTING)
       b. VirtualEngine.start(instance)          ← adapter enjin sebenar
       c. InstanceDao.updateStatus(RUNNING)
    4. VirtualEngine memancarkan EngineEvent.Started → EngineManager emit
    5. EngineManager/Dispatcher → DiscordNotificationDispatcher.notify(
          INSTANCE_STARTED, instance)
       a. semak webhook yang diaktifkan untuk event
       b. simpan barisan ke Room (notification_events, status=PENDING)
       c. jadualkan DiscordDeliveryWorker (unique work + backoff)
    6. Worker: decrypt URL (Android Keystore) → rate limiter → HTTP POST
       → status SENT / FAILED / RETRY
    7. UI observe Room Flow → kad bertukar kepada "RUNNING"

Semua langkah di atas **suspend** dan berjalan pada dispatcher yang betul;
tiada operasi jaringan atau disk pada main thread.

---

## 4. Kontrak antara Modul

| Pengikatan | Jenis | Tujuan |
|---|---|---|
| `:engine` → `:core` | model domain | Elak kebocoran domain yang dikongsi |
| `:liveview` → `:engine` | `InputTransport` | Suntikan input boleh diarahkan ke enjin |
| `:discord` → `:core:database` | DAO | Barisan notifikasi tahan lasak |
| `:discord` → `:core:security` | `SecretCipher` | URL webhook dienkripsi |
| `:feature-*` → `:core:database` | DAO (read) | Pemuatan state UI |
| `:feature-*` → `:engine` | `EngineManager` | Tindakan pengguna |
| `:app` → semua | Hilt graph | composition root |

**Peraturan**: modul `:core*` tidak boleh bergantung pada modul `:feature-*` atau `:app`
(dependency inversion). Ini mengekalkan kebergantungan satu hala.

---

## 5. Corak yang digunakan

| Corak | Guna di | Nota |
|---|---|---|
| MVVM | Semua `:feature-*` | ViewModel tidak memegang rujukan View |
| Unidirectional data flow | Semua | UI → intent → ViewModel → State → UI |
| StateFlow | ViewModel | State sentiasa ada nilai (mempunyai default) |
| SharedFlow | `:engine` events | Bilangan subscriber tidak penting |
| Repository-as-DAO | `:core:database` | DAO tanpa logik perniagaan untuk MVP |
| Singleton | Hilt `@Singleton` | DB, OkHttp, cipher, sender |
| WorkManager | `:discord` | Penghantaran semula yang tahan mati mengecas |
| Strategy | `InputTransport` | Suntikan input: sistem dahulu, enjin sebagai fallback |

---

## 6. Threading & Konkurensi

| Operation | Dispatcher | Catatan |
|---|---|---|
| Room (read/write) | Room internally (IO) | DAO suspend/Flow |
| HTTP Discord | `Dispatchers.IO` (dalam worker) | Timeout 15s/20s |
| Enkripsi/dekripsi | `Dispatchers.Default` (ringan) | Boleh main tetapi elak |
| Engine start/stop | `Dispatchers.Default` | Bridging _selector_ ke enjin |
| UI state | Main | `StateFlow` + `collectAsStateWithLifecycle` |

**Batas konkurensi instance**: tetapan `maxConcurrentInstances` (default 4) mengehadkan
bilangan instance yang aktif serentak. `EngineManager` hendaklah memeriksa had ini sebelum
memulakan instance; ini dilaksanakan dalam Fasa MVP `M1-6`.

**Crash-loop protection**: `EngineManager` (kaedah private `canAutoRestart()`) —
maksimum 3 auto-restart dalam tempoh 5 minit bagi satu instance.

---

## 7. Corak Clean Architecture yang digunakan

    domain  (model, use-case ringkas)  →  data (Room, DataStore, HTTP)  →  ui (Compose)

Untuk MVP, lapisan "domain" digabungkan dalam modul `:core` + `:engine` (model + kontrak),
manakala `:feature-*` menjadi presentation layer. Struktur ini membolehkan modul domain
dipecah kemudian tanpa mengubah UI.

---

## 8. Strategi Ujian

| Jenis | Apa diuji | Contoh fail |
|---|---|---|
| Unit | CoordinateMapper, bump_version, rate limiter, retry backoff | `CoordinateMapperTest` |
| Unit + fakes | EngineManager (crash-loop), DiscordRateLimiter | `EngineManagerTest` (akan ditambah) |
| Integration | Room DAO + converter enum | `InstanceDaoTest` (akan ditambah) |
| Instrumentation | Live View attach surface, shortcut skrin utama | androidTest (akan ditambah) |

**Fasa MVP** menambah 3 suite unit: mapper, rate limiter, engine lifecycle. Selepas itu,
sambungkan CI dengan `:app:testDebugUnitTest` (sudah ada dalam `ci.yml`).

---

## 9. Nota Reka Bentuk Penting

1. **Tiada enjin = tiada app.** Modul `:engine` membekalkan kontrak + adapter placebo.
   Aplikasi tetap boleh dibina, diuji dan released; hanya fungsi virtualisasi yang perlu
   adapter sebenar (lihat [06](06-engine-evaluation.md)).
2. **Live View bukan MediaProjection.** Preview datang daripada permukaan enjin, bukan
   rakaman skrin peranti (lihat [04](04-liveview-input-injection.md)).
3. **Discord ialah satu arah.** Event enjin → Discord. Discord tidak pernah mengawal enjin
   pada MVP; kawalan melalui Bot Discord hanya Fasa 2.
4. **Privacy by default.** URL webhook, PIN dan data instance tidak pernah keluar dalam bentuk
   plaintext; tetapan `notificationPrivacyMode` menyekat kandungan notifikasi pada lock screen.
