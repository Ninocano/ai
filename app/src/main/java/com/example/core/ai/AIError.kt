package com.example.core.ai

/**
 * Strongly-typed, user-comprehendible AI error hierarchy for CAPKIDI Step 2.
 *
 * UI always receives a clear [userMessage] (e.g. "API key tidak valid.") rather than
 * raw stacktraces or exception class names.
 */
sealed class AIError(
    open val typeName: String,
    open val userMessage: String
) {
    data class NetworkError(
        override val userMessage: String = "Koneksi jaringan gagal. Periksa koneksi internet atau Base URL Anda.",
        val technicalDetail: String? = null
    ) : AIError("NetworkError", userMessage)

    data class TimeoutError(
        override val userMessage: String = "Permintaan AI melebihi batas waktu (timeout). Silakan coba lagi.",
        val timeoutMs: Long = 0L
    ) : AIError("TimeoutError", userMessage)

    data class AuthenticationError(
        override val userMessage: String = "API key tidak valid atau belum diatur.",
        val providerName: String = ""
    ) : AIError("AuthenticationError", userMessage)

    data class RateLimitError(
        override val userMessage: String = "Batas kuota atau rate limit provider tercapai. Coba lagi beberapa saat.",
        val retryAfterSeconds: Int? = null
    ) : AIError("RateLimitError", userMessage)

    data class InvalidRequestError(
        override val userMessage: String = "Format permintaan atau Model ID tidak valid.",
        val statusCode: Int? = null
    ) : AIError("InvalidRequestError", userMessage)

    data class UnsupportedCapabilityError(
        override val userMessage: String = "Model yang dipilih tidak mendukung capability yang dibutuhkan kategori ini.",
        val missingCapabilities: Set<ModelCapability> = emptySet()
    ) : AIError("UnsupportedCapabilityError", userMessage)

    data class ProviderError(
        override val userMessage: String = "Server AI provider sedang mengalami gangguan.",
        val statusCode: Int? = null
    ) : AIError("ProviderError", userMessage)

    data class ParseError(
        override val userMessage: String = "Gagal membaca format respons dari AI provider."
    ) : AIError("ParseError", userMessage)

    data class UnknownError(
        override val userMessage: String = "Terjadi kesalahan yang tidak terduga saat memproses permintaan AI."
    ) : AIError("UnknownError", userMessage)
}
