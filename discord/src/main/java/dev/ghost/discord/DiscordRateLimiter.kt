package dev.ghost.discord

import dev.ghost.core.util.TimeProvider
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Penghad kadar ringkas (sliding window) bagi setiap webhook.
 *
 * Discord mengodkan 30 permintaan / 60 saat bagi satu webhook. Had ini
 * boleh ditetapkan lebih rendah tetapi tidak melebihi had Discord.
 */
@Singleton
class DiscordRateLimiter @Inject constructor(
    private val timeProvider: TimeProvider
) {

    private class Window(val timestamps: ArrayDeque<Long>)

    private val windows = ConcurrentHashMap<Long, Window>()

    /**
     * Cuba ambil token. Returns true jika permintaan boleh dihantar sekarang.
     */
    fun tryAcquire(webhookId: Long, limitPerMinute: Int): Boolean {
        val effectiveLimit = limitPerMinute.coerceIn(1, 30)
        val now = timeProvider.nowMillis()
        val window = windows.computeIfAbsent(webhookId) { Window(ArrayDeque()) }

        synchronized(window) {
            while (window.timestamps.isNotEmpty() && now - window.timestamps.first() >= 60_000L) {
                window.timestamps.removeFirst()
            }
            if (window.timestamps.size >= effectiveLimit) {
                return false
            }
            window.timestamps.addLast(now)
            return true
        }
    }

    /**
     * Milisaat sehingga token seterusnya tersedia (0 = tersedia sekarang).
     */
    fun millisUntilAvailable(webhookId: Long, limitPerMinute: Int): Long {
        val effectiveLimit = limitPerMinute.coerceIn(1, 30)
        val window = windows[webhookId] ?: return 0L
        synchronized(window) {
            if (window.timestamps.size < effectiveLimit) return 0L
            val oldest = window.timestamps.first()
            return (60_000L - (timeProvider.nowMillis() - oldest)).coerceAtLeast(0L)
        }
    }
}
