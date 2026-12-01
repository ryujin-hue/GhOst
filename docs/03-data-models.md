# 03 — Data Models

> Semua model domain berada dalam modul `:core` (package `dev.ghost.core.model`);
> entiti Room berada dalam `:core:database` (`dev.ghost.core.database.entity`).
> Mapper Room berada dalam `:core:database/mapper/Mappers.kt`.

---

## 1. `Instance` — instance aplikasi maya

Model domain:

    data class Instance(
        val id: Long = 0,
        val packageName: String,
        val appLabel: String,
        val userHandle: Int,
        val cloneIndex: Int,
        val status: InstanceStatus = InstanceStatus.STOPPED,
        val groupId: Long? = null,
        val displayName: String,
        val dataDir: String,
        val createdAt: Long,
        val lastStartedAt: Long? = null,
        val lastStoppedAt: Long? = null,
        val crashCount: Int = 0,
        val autoRestart: Boolean = true,
        val maxAutoRestarts: Int = 3,
        val pinned: Boolean = false,
        val isLocked: Boolean = false
    )

| Field | Jenis | Maksud | Sumber |
|---|---|---|---|
| `id` | Long | Primary key tempatan | Room |
| `packageName` | String | Pakej aplikasi yang di-clone | PackageManager |
| `appLabel` | String | Nama paparan aplikasi | PackageManager |
| `userHandle` | Int | Pengguna maya dalam enjin (0 = asal) | Enjin |
| `cloneIndex` | Int | Nombor clone ke-n bagi pakej yang sama | Room |
| `status` | InstanceStatus | Status semasa | Room + enjin |
| `groupId` | Long? | Kumpulan/tag (Work, Social, Testing) | Room |
| `displayName` | String | Nama dipaparkan pada UI | Room |
| `dataDir` | String | Direktori data terasing instance | Enjin |
| `createdAt` | Long | Penciptaan (epoch ms) | Room |
| `lastStartedAt` | Long? | Mula berjalan terakhir | Room |
| `lastStoppedAt` | Long? | Berhenti terakhir | Room |
| `crashCount` | Int | Bilangan crash terkumpul | Room |
| `autoRestart` | Boolean | Auto-restart selepas crash | Tetapan instance |
| `maxAutoRestarts` | Int | Had cuba auto-restart | Tetapan instance |
| `pinned` | Boolean | Ketinggalan atas | UI |
| `isLocked` | Boolean | Instance dilindungi App Lock | UI |

Status:

    enum class InstanceStatus { STOPPED, STARTING, RUNNING, STOPPING, CRASHED, SUSPENDED }

`isActive` = `STARTING || RUNNING || STOPPING` — digunakan oleh UI untuk menentukan butang
"Start" atau "Stop".

Entiti Room:

    @Entity(
        tableName = "instances",
        indices = [
            Index(value = ["packageName"]),
            Index(value = ["status"]),
            Index(value = ["groupId"])
        ]
    )
    data class InstanceEntity(
        @PrimaryKey(autoGenerate = true) val id: Long = 0L,
        val packageName: String,
        val appLabel: String,
        val userHandle: Int,
        val cloneIndex: Int,
        val status: InstanceStatus,
        val groupId: Long?,
        val displayName: String,
        val dataDir: String,
        val createdAt: Long,
        val lastStartedAt: Long?,
        val lastStoppedAt: Long?,
        val crashCount: Int,
        val autoRestart: Boolean,
        val maxAutoRestarts: Int,
        val pinned: Boolean,
        val isLocked: Boolean
    )

---

## 2. `AppInfo` — metadata aplikasi

    data class AppInfo(
        val packageName: String,
        val label: String,
        val versionName: String? = null,
        val versionCode: Long = 0L,
        val minSdk: Int = 0,
        val targetSdk: Int = 0,
        val nativeAbis: List<String> = emptyList(),
        val isSystemApp: Boolean = false,
        val installedAt: Long = 0L,
        val iconPath: String? = null
    ) {
        val supports16KbPageSize: Boolean
            get() = nativeAbis.isEmpty() || nativeAbis.any { abi ->
                abi == "arm64-v8a" || abi == "x86_64" || abi == "riscv64"
            }
    }

| Field | Maksud |
|---|---|
| `nativeAbis` | ABI yang disokong oleh pustaka native aplikasi |
| `supports16KbPageSize` | Menentukan sama ada aplikasi boleh dijalankan pada peranti 16 KB |
| `isSystemApp` | Aplikasi sistem tidak boleh di-clone (kebanyakan peranti) |

> **Nota 16 KB:** Peranti berpage 16 KB memerlukan pustaka native 64-bit yang berselarasan
> 16 KB. Aplikasi 32-bit sahaja (`armeabi-v7a`) tidak boleh dijalankan pada peranti tersebut.
> Banner ini datang daripada Gemini/Android Developers.

---

## 3. `NotificationEvent` — barisan notifikasi Discord

    enum class DiscordEventType(
        val eventName: String,
        val color: Int,
        val defaultEnabled: Boolean
    ) {
        INSTANCE_STARTED("INSTANCE_STARTED", 0x2ECC71, true),
        INSTANCE_STOPPED("INSTANCE_STOPPED", 0x95A5A6, true),
        INSTANCE_CRASHED("INSTANCE_CRASHED", 0xE74C3C, true),
        APP_CLONED("APP_CLONED", 0x9B59B6, true),
        LIVE_VIEW_STARTED("LIVE_VIEW_STARTED", 0x3498DB, false),
        LIVE_VIEW_STOPPED("LIVE_VIEW_STOPPED", 0x34495E, false),
        BACKUP_SUCCESS("BACKUP_SUCCESS", 0x27AE60, false),
        BACKUP_FAILED("BACKUP_FAILED", 0xC0392B, false),
        UPDATE_AVAILABLE("UPDATE_AVAILABLE", 0xF1C40F, false);
    }

    enum class NotificationDeliveryStatus { PENDING, SENT, FAILED, SKIPPED }

    data class NotificationEvent(
        val id: Long = 0,
        val eventType: DiscordEventType,
        val instanceId: Long? = null,
        val webhookId: Long? = null,
        val appLabel: String,
        val title: String,
        val description: String,
        val color: Int,
        val payloadJson: String,
        val status: NotificationDeliveryStatus = NotificationDeliveryStatus.PENDING,
        val attempts: Int = 0,
        val nextAttemptAt: Long = 0L,
        val createdAt: Long,
        val sentAt: Long? = null,
        val lastError: String? = null
    )

| Field | Maksud |
|---|---|
| `eventType` | Jenis event (enum → disimpan sebagai teks oleh Room) |
| `webhookId` | Webhook sasaran (null = disiarkan ke semua yang diaktifkan) |
| `payloadJson` | JSON embed yang sudah dibina — dihantar terus tanpa dibina semula |
| `status` | PENDING / SENT / FAILED / SKIPPED |
| `attempts` | Bilangan percubaan hantar |
| `nextAttemptAt` | Masa hantar semula seterusnya (backoff eksponen) |
| `lastError` | Ralat terakhir untuk diagnosis |

---

## 4. `WebhookConfig` — konfigurasi webhook Discord

    data class WebhookConfig(
        val id: Long = 0,
        val label: String,
        val encryptedUrl: String,
        val urlHint: String? = null,
        val isEnabled: Boolean = true,
        val enabledEvents: Set<DiscordEventType> =
            DiscordEventType.entries.filter { it.defaultEnabled }.toSet(),
        val rateLimitPerMinute: Int = 30,
        val maxRetries: Int = 3,
        val lastSuccessAt: Long? = null,
        val lastErrorAt: Long? = null,
        val lastErrorMessage: String? = null
    ) {
        fun isEventEnabled(type: DiscordEventType): Boolean = isEnabled && type in enabledEvents
    }

| Field | Nota keselamatan |
|---|---|
| `encryptedUrl` | Ciphertext AES/GCM (base64). URL asal **tidak pernah** disimpan |
| `urlHint` | Petunjuk ringkas untuk UI: `https://discord.com/api/webhooks/.../ab12cd` |
| `enabledEvents` | Set enum → disimpan sebagai senarai nama dipisah koma (`Converters`) |
| `rateLimitPerMinute` | 1–30 (had Discord = 30 / 60s) |
| `lastErrorMessage` | Tidak boleh mengandungi URL penuh |

Kunci AES/GCM disimpan dalam **Android Keystore** (`core/security/src/main/java/dev/ghost/core/security/SecretCipher.kt`),
alias `ghost.secrets.v1`, AES-256, GCM, tag 128 bit, IV rawak 12 bait bagi setiap penyulitan.

---

## 5. `LiveViewSession` — sesi preview

    data class LiveViewSession(
        val id: Long = 0,
        val instanceId: Long,
        val displayId: Int,
        val width: Int,
        val height: Int,
        val densityDpi: Int,
        val fps: Int,
        val startedAt: Long,
        val endedAt: Long? = null,
        val isPaused: Boolean = false,
        val inputEvents: Int = 0
    ) {
        val isActive: Boolean get() = endedAt == null
    }

Preset kualiti:

    enum class LiveViewQuality(val label: String, val width: Int, val height: Int, val fps: Int) {
        LOW("Rendah (480p @ 10fps)", 480, 854, 10),
        MEDIUM("Sederhana (720p @ 15fps)", 720, 1280, 15),
        HIGH("Tinggi (1080p @ 24fps)", 1080, 1920, 24),
        NATIVE("Asal (ikut peranti)", 0, 0, 30);
    }

| Field | Maksud |
|---|---|
| `displayId` | ID display maya daripada `DisplayManager` |
| `width`/`height`/`densityDpi` | Resolusi effective sesi (boleh diubah secara langsung) |
| `fps` | Had atas FPS preview |
| `isPaused` | Rendering direndam (battery saver) |
| `inputEvents` | Bilangan input yang disuntik ( diagnostik) |

---

## 6. Petaan model ↔ entity ↔ DAO

| Domain | Entity | DAO | Kaedah penting |
|---|---|---|---|
| `Instance` | `InstanceEntity` | `InstanceDao` | `observeAll()`, `upsert`, `updateStatus`, `registerCrash`, `maxCloneIndex`, `countByPackage` |
| `AppInfo` | `AppInfoEntity` | `AppInfoDao` | `observeAll()`, `upsertAll`, `getByPackage` |
| `NotificationEvent` | `NotificationEventEntity` | `NotificationEventDao` | `insert`, `claimPending`, `markSent`, `markRetry`, `markFailed`, `purgeOlderThan` |
| `WebhookConfig` | `WebhookConfigEntity` | `WebhookConfigDao` | `observeAll()`, `getEnabled`, `markSuccess`, `markError` |
| `LiveViewSession` | `LiveViewSessionEntity` | `LiveViewSessionDao` | `insert`, `observeActive`, `close`, `setPaused`, `incrementInputEvents` |

Converter (`Converters.kt`):

    @TypeConverter fun fromEventSet(values: Set<DiscordEventType>): String
    @TypeConverter fun toEventSet(value: String): Set<DiscordEventType>
    @TypeConverter fun fromStringList(values: List<String>): String
    @TypeConverter fun toStringList(value: String): List<String>

Enum biasa (`InstanceStatus`, `DiscordEventType`, `NotificationDeliveryStatus`) tidak perlu
converter — Room menyimpannya sebagai teks secara automatik.

---

## 7. Skema pangkalan data (ringkas)

    instances            PK id, IX packageName, IX status, IX groupId
    app_infos            PK packageName, IX packageName (unique)
    notification_events  PK id, IX status, IX nextAttemptAt, IX createdAt
    webhook_configs      PK id
    live_view_sessions   PK id, IX instanceId, IX startedAt

Hubungan: tiada foreign key fizikal pada MVP (instance boleh dipadam tanpa membuang sejarah
notifikasi). Jika `:core:database` berkembang, gunakan `ForeignKey` dengan
`onDelete = SET_NULL` pada `instanceId` dan `webhookId`.

---

## 8. Daur data & migrasi

- Versi pangkalan data: **1**.
- `fallbackToDestructiveMigration()` diaktifkan untuk MVP — **bukan** untuk data pengguna
  produksi. Sebelum v1.0 stabil, tukar kepada migrasi eksplisit:

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE instances ADD COLUMN note TEXT")
        }
    }

- Contoh skema eksport: `exportSchema = true` + `room.schemaLocation` (kini
  `exportSchema = false`).

---

## 9. Apa yang disulitkan

| Data | Nullable | Cara |
|---|---|---|
| URL webhook Discord | Tidak | AES/GCM + Android Keystore |
| PIN App Lock | Tidak | SHA-256 + salt rawak (hash sahaja disimpan) |
| Data instance | Ya | Fail data maya enjin, dalam `dataDir` aplikasi hos |
| Payload notifikasi | Tidak | JSON biasa dalam Room (tiada rahsia) |
| Token Discord Bot | Tidak | Phase 2 — guna stash yang sama |
