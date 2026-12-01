# 05 — Aliran Notifikasi Discord

> Matlamat: notifikasi yang **boleh dipercayai** — tiada event hilang, tiada spam, tiada
> rahsia bocor, dan rate-limit Discord diurus dengan betul.

---

## 1. Gambaran Keseluruhan

    [Engine / LiveView / App]
            │  event domain (InstanceStatus, dll)
            ▼
    DiscordNotificationDispatcher.notify(type, instance, ...)
            │  1) semak webhook yang diaktifkan + event diizinkan
            │  2) bina payload Discord Embed (JSON)
            ▼
    Room: notification_events  (status = PENDING)     ← barian tahan lasak
            │  3) jadualkan DiscordDeliveryWorker (unique work, backoff)
            ▼
    DiscordDeliveryWorker
            │  4) decrypt URL (Android Keystore)
            │  5) rate limiter (30 / 60s setiap webhook)
            │  6) HTTP POST ke Discord
            ▼
    ┌───────────────┬────────────────┬──────────────┐
    │ 204/200 OK    │ 429 Too Many    │ 4xx / 5xx    │
    │ → SENT        │ → RETRY + backoff│ → FAILED    │
    └───────────────┴────────────────┴──────────────┘

---

## 2. Sumber Event

| Event | Ditarik daripada |
|---|---|
| `INSTANCE_STARTED` | `EngineManager` selepas `VirtualEngine.start()` berjaya |
| `INSTANCE_STOPPED` | `EngineManager` selepas `stop()` / `EngineEvent.Stopped` |
| `INSTANCE_CRASHED` | `EngineEvent.Crashed` |
| `APP_CLONED` | `InstanceDao` selepas instance baharu dicipta |
| `LIVE_VIEW_STARTED` / `LIVE_VIEW_STOPPED` | `LiveViewSessionManager` |
| `BACKUP_SUCCESS` / `BACKUP_FAILED` | Fasa 2 (Backup & Restore) |
| `UPDATE_AVAILABLE` | Fasa 2 (In-App Update Checker) |

---

## 3. Barian (Queue) & Ketahanan

Barian **dalam pangkalan data** (bukan sahaja dalam memori) supaya notifikasi tidak hilang
apabila aplikasi dibunuh atau peranti dimatikan.

    @Entity(
        tableName = "notification_events",
        indices = [Index(value = ["status"]), Index(value = ["nextAttemptAt"])]
    )
    data class NotificationEventEntity(
        @PrimaryKey(autoGenerate = true) val id: Long = 0L,
        val eventType: DiscordEventType,
        val instanceId: Long?,
        val webhookId: Long?,
        val appLabel: String,
        val title: String,
        val description: String,
        val color: Int,
        val payloadJson: String,
        val status: NotificationDeliveryStatus,
        val attempts: Int,
        val nextAttemptAt: Long,
        val createdAt: Long,
        val sentAt: Long?,
        val lastError: String?
    )

Tetapan:

| Parameter | Nilai | Sebab |
|---|---|---|
| `claimPending` | 20 rekod/run | Jangan pegang GPU/DB terlalu lama |
| Backoff | eksponen: 30 s × 2^attempts (maks 30 minit) | Elak hammered ketika Discord down |
| `purgeOlderThan` | 30 hari | Jaga saiz DB |
| Work | `ExistingWorkPolicy.APPEND_OR_REPLACE` | Tiada dua worker serentak |

---

## 4. Rate Limiter

Discord: **30 permintaan / 60 saat** bagi satu webhook.

    @Singleton
    class DiscordRateLimiter @Inject constructor(private val timeProvider: TimeProvider) {
        fun tryAcquire(webhookId: Long, limitPerMinute: Int): Boolean {
            val effectiveLimit = limitPerMinute.coerceIn(1, 30)
            val now = timeProvider.nowMillis()
            val window = windows.computeIfAbsent(webhookId) { Window(ArrayDeque()) }
            synchronized(window) {
                while (window.timestamps.isNotEmpty() && now - window.timestamps.first() >= 60_000L) {
                    window.timestamps.removeFirst()
                }
                if (window.timestamps.size >= effectiveLimit) return false
                window.timestamps.addLast(now)
                return true
            }
        }
    }

`millisUntilAvailable()` memberitahu worker berapa lama perlu menunggu sebelum cuba lagi,
supaya barisan tidak "membuang" event.

---

## 5. Payload Discord Embed (contoh lengkap)

    {
      "username": "GhOst",
      "embeds": [
        {
          "title": "Instance mula berjalan",
          "description": "Instance **Work · Instagram** telah dimulakan dan sedia digunakan.",
          "color": 3066993,
          "fields": [
            { "name": "Aplikasi", "value": "Work · Instagram", "inline": true },
            { "name": "Event", "value": "INSTANCE_STARTED", "inline": true },
            { "name": "Package", "value": "com.instagram.android", "inline": true },
            { "name": "Instance ID", "value": "12", "inline": true }
          ],
          "footer": { "text": "GhOst 1.0.15" },
          "timestamp": "2026-12-02T02:31:41Z"
        }
      ]
    }

| Elemen | Nota |
|---|---|
| `title` | Ringkasan event (bahasa Melayu/Inggeris mengikut tetapan) |
| `description` | Maklumat utama, boleh guna **bold** |
| `color` | Integer RGB → warna bar sisi embed |
| `fields` | ≤25 field, ≤1024 aksara setiap satu |
| `footer` | Versi aplikasi |
| `timestamp` | ISO-8601 (`Instant.toString()`) |

Warna event (RGB → decimal):

| Event | Hex | Decimal |
|---|---|---|
| INSTANCE_STARTED | `0x2ECC71` | 3066993 |
| INSTANCE_STOPPED | `0x95A5A6` | 9807270 |
| INSTANCE_CRASHED | `0xE74C3C` | 15158332 |
| APP_CLONED | `0x9B59B6` | 10181046 |
| LIVE_VIEW_STARTED | `0x3498DB` | 3447003 |
| LIVE_VIEW_STOPPED | `0x34495E` | 3426654 |
| BACKUP_SUCCESS | `0x27AE60` | 2600544 |
| BACKUP_FAILED | `0xC0392B` | 12597547 |
| UPDATE_AVAILABLE | `0xF1C40F` | 15844367 |

---

## 6. Penghantaran HTTP

    val request = Request.Builder()
        .url(webhookUrl)
        .post(json.toRequestBody("application/json".toMediaType()))
        .build()

    client.newCall(request).execute().use { response ->
        when {
            response.code == 204 || response.code == 200 -> SendOutcome.Success
            response.code == 429 -> SendOutcome.RetryAfter(retryAfterSeconds(...))
            response.code == 404 -> SendOutcome.Failure(404, "...", permanent = true)
            response.code == 401 || response.code == 403 ->
                SendOutcome.Failure(response.code, "...", permanent = true)
            response.code >= 500 -> SendOutcome.Failure(response.code, "...", permanent = false)
            else -> SendOutcome.Failure(response.code, "...", permanent = false)
        }
    }

### 6.1 Handling HTTP 429

Discord menghantar `Retry-After` (saat, integer atau desimal) sama ada dalam header atau
badan JSON `{"retry_after": 2.5, "global": false}`. Kod membaca **header dahulu**, kemudian
badan JSON, kemudian default 5 saat.

> `global: true` bermakna *seluruh* webhook Discord dilimit — dalam kes ini, jeda lebih lama
> (contohnya 30 saat) untuk semua webhook yang sama.

### 6.2 Ralat kekal vs sementara

| Kod | Jenis | Tindakan |
|---|---|---|
| 204/200 | Berjaya | `SENT` |
| 429 | Sementara | `RETRY` dengan backoff + `retry_after` |
| 5xx | Sementara | `RETRY` dengan backoff eksponen |
| 404 | Kekal | `FAILED` — webhook dipadam; beri amaran kepada pengguna |
| 401/403 | Kekal | `FAILED` — token sah/whitelist salah |
| Network/timeout | Sementara | `RETRY` (maks `maxRetries` kali) |

---

## 7. Test Webhook

Butang **Test Webhook** (`NotificationsScreen`):

1. Ambil config webhook daripada Room.
2. Decrypt URL (Android Keystore).
3. Bina payload `INSTANCE_STARTED` dengan teks "Ujian webhook GhOst - <timestamp>".
4. Hantar terus (bypass barisan) supaya pengguna dapati keputusan serta-merta.
5. Simpan hasil ke `lastErrorAt` / `lastErrorMessage` untuk dipaparkan.

---

## 8. Multi-Webhook & Discord Bot (Fasa 2)

- **Multi-webhook**: barian sudah menyokong `webhookId` bagi setiap event ⇒ menambah
  webhook kedua hanya memerlukan pengguna tambah konfigurasi.
- **Discord Bot**: token bot disimpan dalam keystore yang sama; bot boleh menghantar melalui
  `/channels/`/id` (lebih banyak had, kadar lebih tinggi) dan boleh menerima arahan
  (Fasa 2: "mulakan instance X"). Untuk Fasa 2, letakkan token dalam
  `WebhookSecretStore` dan jangan pernah dalam `BuildConfig`.

---

## 9. Keselamatan

| Perkara | Tindakan |
|---|---|
| URL webhook | Disulitkan AES/GCM; hanya bentuk ciphertext disimpan |
| URL dalam log | **Tidak pernah** — mesej ralat tidak mengandungi URL |
| Payload | Tiada data peribadi; hanya label aplikasi, pakej, ID instance |
| HTTP | TLS (`https`) sahaja; URL tidak sah ditolak oleh `isValidWebhookUrl()` |
| Kegagalan kekal | Ditaparkan sebagai amaran dalam UI supaya pengguna boleh membetulkan |

---

## 10. Pemerhoundian

| Metrik | Di mana |
|---|---|
| Event terkirim / gagal | Room `notification_events` |
| Kadar 429 | `lastError` mengandungi "HTTP 429" |
| Latensi hantar | `createdAt` → `sentAt` |
| Kesi webhook | `lastSuccessAt` / `lastErrorAt` |
