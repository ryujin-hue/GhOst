package dev.ghost.core.network

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Pembuat OkHttpClient dikongsi.
 *
 * NOTA: badan respons tidak pernah dilog pada aras INFO untuk mengelakkan
 * kebocoran URL webhook atau payload yang mengandungi data instance.
 */
class HttpClientFactory(
    private val enableLogging: Boolean = false
) {

    fun create(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .apply {
            if (enableLogging) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    }
                )
            }
        }
        .build()
}

/**
 * Ralat jaringan yang dinormalkan untuk lapisan atas.
 */
sealed class NetworkError : IOException() {
    object Timeout : NetworkError() {
        override val message: String get() = "Permintaan tamat masa"
    }

    object Unauthorized : NetworkError() {
        override val message: String get() = "Webhook ditolak (401/403)"
    }

    object NotFound : NetworkError() {
        override val message: String get() = "Webhook tidak dijumpai (404)"
    }

    object RateLimited : NetworkError() {
        override val message: String get() = "Had kadar Discord dicapai (429)"
    }

    object ServerError : NetworkError() {
        override val message: String get() = "Ralat pelayan Discord"
    }

    object Unknown : NetworkError() {
        override val message: String get() = "Ralat jaringan tidak diketahui"
    }
}
