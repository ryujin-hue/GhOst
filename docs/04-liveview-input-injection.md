# 04 — Aliran Live View & Input Injection

> Komponen ini **dirancang sendiri** (bukan kod proprietari). Ia menggunakan API awam Android
> (`DisplayManager`, `Surface`, `MotionEvent`) dan kontrak enjin dalam modul `:engine`.

---

## 1. Prinsip Asas

| Keputusan | Sebab |
|---|---|
| Preview datang daripada **permukaan enjin**, bukan rakaman skrin peranti | `MediaProjection` hanya merakam skrin fizikal; ia juga memerlukan persetujuan pengguna bagi setiap sesi (API 34+) |
| `VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY` digunakan | Flag `PUBLIC` memerlukan kebenaran `CAPTURE_VIDEO_OUTPUT`; `TRUSTED` tidak berada dalam SDK awam |
| `SurfaceView` (bukan `TextureView`) sebagai permukaan paparan | `SurfaceView` mempunyai permukaan berasingan → throughput lebih tinggi, kurang overhead GPU |
| Suntikan input melalui **dua laluan** | Injeksi Hidden API pada Android 15/16 ⇒ laluan enjin sebagai fallback |

### 1.1 Batasan penting (Android 14/15/16)

- `MediaProjection.createVirtualDisplay()`: satu token = satu sesi; panggilan kedua pada
  instance yang sama melontar `SecurityException` (API 34+).
- `DisplayManager.createVirtualDisplay()` dengan `FLAG_PUBLIC` memerlukan
  `CAPTURE_VIDEO_OUTPUT` → **tidak boleh** digunakan oleh aplikasi biasa.
- Melancarkan activity pada display maya bukan `TRUSTED` ditolak pada Android 15
  (`SecurityException`). Kerana itu, enjin virtualisasi sendiri yang melancarkan activity
  maya ke dalam ruang maya, dan preview yang kita paparkan ialah output enjin.

---

## 2. Arkitektur Aliran

    ┌────────────────────┐   surfaces/frames   ┌──────────────────────┐
    │  Enjin virtual     │ ──────────────────► │  Permukaan enjin      │
    │  (proses host)     │                     │  (Surface/SurfaceFlinger)│
    └─────────┬──────────┘                     └──────────┬───────────┘
              │                                          │ dilampirkan ke
              │                                          ▼
              │                                 ┌──────────────────────┐
              │                                 │ VirtualDisplay        │
              │                                 │ (OWN_CONTENT_ONLY)    │
              │                                 └──────────┬───────────┘
              │                                            │ Surface
              ▼                                            ▼
    ┌────────────────────┐                     ┌──────────────────────┐
    │ InputInjector      │ ── MotionEvent ───► │ SurfaceView dalam    │
    │ (hidden API / enjin)│                     │ Compose (AndroidView)│
    └────────────────────┘                     └──────────────────────┘

---

## 3. Penciptaan VirtualDisplay

Kod semasa (`liveview/LiveViewController.kt` — API 33+ guna `VirtualDisplayConfig`; API 29–32 guna reflection bagi tandatangan lama):

    fun createDisplay(
        name: String,
        surface: Surface,
        width: Int,
        height: Int,
        densityDpi: Int
    ): VirtualDisplay {
        release()
        val displayManager =
            context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

        val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION

        return displayManager.createVirtualDisplay(
            name, width, height, densityDpi, flags, surface, null, handler
        )
    }

Nota:

- `handlerThread` berasingan ("ghost-liveview") ⇒ callback display tidak	block UI thread.
- `release()` mesti dipanggil sebelum display baharu (`DisplayManager` membenarkan bilangan
  display maya terhad).
- Callback `null` ⇒ tiada notifikasi; jika enjin perlukan notifikasi `onStopped`, hantar satu.

---

## 4. Rendering Preview & Kawalan FPS

| Teknik | Butiran |
|---|---|
| `SurfaceView` dalam `AndroidView` | `SurfaceView` berasingan mempunyai permukaan sendiri; Compose tidak perlu copy piksel |
| Throttle FPS | Pemasa mengawal kadar frame yang diminta daripada enjin (atau kadar skrin dalaman enjin) |
| Resize langsung | `VirtualDisplay.resize()` menukar saiz tanpa recreate display |
| Pause when background | `ProcessLifecycleOwner` + tetapan `pauseLiveViewInBackground` → `display.surface = null` untuk hentikan komposisi frame |

Corak throttle (implementasi dalam `:liveview` untuk Fasa MVP `M3-4`):

    // pseudocode (belum wujud) class FpsLimiter(private val targetFps: Int) {
        private val frameInterval = 1_000L / targetFps
        private var lastFrame = 0L
        fun shouldRender(now: Long): Boolean {
            if (now - lastFrame < frameInterval) return false
            lastFrame = now
            return true
        }
    }

Nota penting: throttle hanya berguna jika **enjin** yang mengawal kadar render. Preview
hanya mencerminkan output enjin; secara praktikal, enjin biasanya sudah tidak melebihi kadar
skrin device. Throttle lebih berkesan pada **preview skrin kecil**: dengan menetapkan
resolusi lebih rendah (`720p`/`480p`).

---

## 5. Kawalan Kualiti Dinamik

| Preset | Resolusi | FPS | Digesti |
|---|---|---|---|
| LOW | 480 × 854 | 10 | device/2 |
| MEDIUM | 720 × 1280 | 15 | device/2 |
| HIGH | 1080 × 1920 | 24 | device/2 |
| NATIVE | ikut peranti | 30 | device |

`LiveViewQuality.resolve(deviceWidth, deviceHeight, deviceDensity)` mengembalikan
`ResolvedQuality(width, height, densityDpi, fps)` yang digunakan oleh `LiveViewController`
dan disimpan dalam `LiveViewSessionEntity`.

---

## 6. Pemetaan Koordinat (Coordinate Mapping)

Preview dipaparkan pada kad kecil (contohnya 180 dp × 320 dp) manakala VirtualDisplay
mempunyai resolusi penuh (contohnya 720 × 1280). **Setiap** input pengguna mesti dipetakan.

Formula (linear, seragam):

    scaleX = displayWidth  / previewWidth
    scaleY = displayHeight / previewHeight

    deviceX = clamp(previewX * scaleX, 0, displayWidth  - 1)
    deviceY = clamp(previewY * scaleY, 0, displayHeight - 1)

Kod (`liveview/CoordinateMapper.kt`):

    fun map(x, y, previewWidth, previewHeight, displayWidth, displayHeight): DevicePoint {
        if (previewWidth <= 0 || previewHeight <= 0 || displayWidth <= 0 || displayHeight <= 0) {
            return DevicePoint(0f, 0f)
        }
        val scaleX = displayWidth.toFloat() / previewWidth.toFloat()
        val scaleY = displayHeight.toFloat() / previewHeight.toFloat()
        return DevicePoint(
            (x * scaleX).coerceIn(0f, (displayWidth - 1).toFloat()),
            (y * scaleY).coerceIn(0f, (displayHeight - 1).toFloat())
        )
    }

### Contoh pengiraan

    preview  = 360 × 640 px   (kad pada skrin)
    display = 720 × 1280 px  (VirtualDisplay)
    skala    = 2.0 × 2.0

    user's tap at preview (120, 300)
    → device (240, 600)

### Perkara yang mesti disahkan

1. **Nisbah aspect**: preview mesti menggunakan `ContentScale.Fill` (atau FILL) supaya
  penjajaran pemetaan kekal linear. Jika preview menggunakan `ContentScale.Fit`, terdapat ruang kosong atas/bawah, jadi
   ada padding atas/bawah ⇒ **tambah** offset:

       deviceX = (previewX - offsetX) * scaleX

2. **DPI**: input dalam piksel device; VirtualDisplay menerima koordinat piksel dalam
   ruang display maya. Density hanya penting untuk saiz viewport.
3. **Penyesuaian viewport**: kalau enjin menggunakan viewport berbeza daripada saiz display
   (contohnya 16:9 dalam 9:19.5), perlu viewport rect daripada enjin dan bukannya
   display penuh.

---

## 7. Input Injection

### 7.1 Laluan A — Hidden API InputManager

    private val injectMethod: Method? by lazy {
        runCatching {
            val iInputManager = inputManager?.javaClass
                ?.getMethod("getIInputManager")
                ?.invoke(inputManager)
            iInputManager?.javaClass?.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
        }.getOrNull()
    }

    private val setDisplayIdMethod: Method? by lazy {
        runCatching {
            InputEvent::class.java.getDeclaredMethod("setDisplayId", Int::class.javaPrimitiveType)
        }.getOrNull()
    }

Kaedah membina event:

    MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
    setDisplayIdMethod.invoke(event, displayId)
    injectMethod.invoke(inputManager, event, INJECT_INPUT_EVENT_MODE_ASYNC)

Gesture yang disokong:

| Gesture | Teknik |
|---|---|
| Tap | ACTION_DOWN → ACTION_UP |
| Long press | ACTION_DOWN → (jeda) → ACTION_UP (≥400 ms) |
| Swipe | ACTION_DOWN → ACTION_MOVE → ACTION_UP dengan tempoh=duration |

### 7.2 Laluan B — Saluran input enjin

`InputTransport` ialah kontrak; `EngineInputTransport` menyerahkan event kepada enjin
(yang sudah tahu cara menyasar display maya dalam prosesnya). Kestabilan ini lebih tinggi
pada Android 15/16 kerana tidak bergantung pada hidden API.

`InputInjector` mencuba laluan A dahulu, kemudian B:

    fun tap(displayId: Int, x: Int, y: Int): Boolean =
        systemTransport.injectTap(displayId, x, y) ||
            engineTransport.injectTap(displayId, x, y)

### 7.3 Status (hidden API)

- Android 9–13: `setDisplayId` berfungsi secara amnya.
- Android 14+: senarai sekatan (hidden API) mengetatkan; sesetengah OEM memblok.
- Android 15/16: beberapa API VR sudah tidak dapat dicapai; oleh itu kebergantungan pada
  enjin adalah **wajib** untuk sokongan penuh.
- Mitigasi: enjin open-source moden (contohnya BlackBox) sudah menyediakan bypass hidden API
  sendiri; gunakan mekanisme sedia ada enjin dan bukannya membina semula.

---

## 8. Lifecycle, Bateri & Rendering

| Keadaan | Tindakan |
|---|---|
| Dashboard di hadapan | Preview aktif |
| Dashboard di latar | `display.surface = null` (rendering dihentikan) atau `pause` flag |
| Skrin mati | Sama seperti latar |
| Instance dihentikan | Tutup sesi, `display.release()`, catat `endedAt` |
| Preview ditutup pengguna | Tutup sesi, emit `LIVE_VIEW_STOPPED` |

---

## 9. Ujian & Metrik

| Ujian | Kaedah |
|---|---|
| Pemetaan koordinat | Unit test: 3 titik (atas kiri, tengah, bawah kanan) × 3 preset |
| Suntikan input | Manual: buka aplikasi dalam instance, tekan butang known, sahkan reacts |
| Prestasi | FPS preview, masa frames, penggunaan GPU |
| Terma | Tutup preview 20× dan pastikan tiada display bocor (`DisplayManager` had) |

Metrik yang hendaklah direkodkan: FPS preview purata, latensi input (ms), bilangan display
aktif, peak RSS proses host.

---

## 10. Rantaian Fallback (penting)

    1. Preview penuh: permukaan enjin + suntikan input enjin      ← sasaran
    2. Preview penuh: permukaan enjin + suntikan input hidden API
    3. Preview penuh: snapshot berkala (satu jpeg setiap N saat)    ← tanpa kawalan
    4. Preview minimum: kad status + butang "Buka instance"        ← uptime

Rantaian ini memastikan aplikasi tetap berguna walaupun kawalan input tidak berfungsi
pada peranti tertentu.
