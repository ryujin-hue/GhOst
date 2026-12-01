## Ringkasan

<!-- Apa yang diubah dan mengapa. -->

## Jenis perubahan

- [ ] Bug fix
- [ ] Ciri baharu
- [ ] Refactor / arkitektur
- [ ] Dokumentasi
- [ ] Build / CI

## How To Test

<!-- Langkah untuk mengesahkan perubahan. -->

## Risiko & Keserasian

- [ ] Menyentuh `:engine` (virtualisasi)
- [ ] Menyentuh `:liveview` (VirtualDisplay / input injection)
- [ ] Menyentuh `:discord` (notifikasi)
- [ ] Mengubah suai pustaka native / NDK → semakan 16 KB diperlukan
- [ ] Tiada perubahan pada `applicationId` atau keystore release

## Checklist

- [ ] `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` lulus
- [ ] Tiada rahsia / keystore / webhook URL dalam kod atau log
- [ ] Kavadoc dikemas kini untuk API awam yang berubah
