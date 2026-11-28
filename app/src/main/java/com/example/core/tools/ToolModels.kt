package com.example.core.tools

/**
 * Strongly-typed error categories for Android Tool execution (STEPS 3, 5, and 6).
 */
enum class ToolErrorType(val defaultMessage: String) {
    INVALID_TOOL("Tool tidak terdaftar atau tidak diizinkan oleh sistem keamanan CAPKIDI."),
    INVALID_ARGUMENT("Parameter perintah tidak valid atau belum lengkap."),
    PERMISSION_REQUIRED("Izin akses perangkat diperlukan untuk menjalankan fitur ini."),
    NOT_FOUND("Aplikasi atau sumber daya yang diminta tidak ditemukan."),
    NOT_SUPPORTED("Fitur atau perangkat keras ini tidak didukung atau belum tersedia."),
    EXECUTION_FAILED("Gagal menjalankan tindakan pada perangkat Android."),
    TIMEOUT("Eksekusi tool melebihi batas waktu (timeout)."),
    CANCELLED("Eksekusi tool dibatalkan."),

    // STEP 5 Error Types
    NOTIFICATION_ACCESS_REQUIRED("Notification access diperlukan agar Capkidi dapat membaca notification."),
    NOTIFICATION_NOT_FOUND("Tidak ada notifikasi yang ditemukan."),
    MEDIA_SESSION_NOT_FOUND("Tidak ada media player aktif."),
    MEDIA_COMMAND_UNSUPPORTED("Perintah media ini tidak didukung oleh player aktif."),
    CAMERA_PERMISSION_REQUIRED("Capkidi membutuhkan izin kamera untuk fitur Vision."),
    CAMERA_UNAVAILABLE("Kamera perangkat tidak tersedia."),
    IMAGE_CAPTURE_FAILED("Gagal mengambil gambar dari kamera."),
    VISION_UNSUPPORTED("Model Vision yang dipilih tidak mendukung image input."),
    VISION_ANALYSIS_FAILED("Gagal menganalisis gambar menggunakan Vision AI."),
    IMAGE_TOO_LARGE("Ukuran gambar terlalu besar untuk diunggah."),

    // STEP 6 Error Types (Real-Time Intelligence & Local Memory)
    SEARCH_FAILED("Pencarian web atau berita gagal dijalankan."),
    NO_SEARCH_RESULTS("Tidak ditemukan hasil pencarian yang relevan."),
    WEATHER_FAILED("Gagal mengambil data cuaca real-time."),
    LOCATION_UNAVAILABLE("Lokasi tidak tersedia. Sebutkan nama kota untuk mengecek cuaca."),
    RESEARCH_FAILED("Gagal menjalankan riset web dan rangkuman sumber."),
    MEMORY_DISABLED("Fitur Memory sedang OFF. Memory baru tidak disimpan."),
    MEMORY_NOT_FOUND("Tidak ada memory yang ditemukan."),
    DATABASE_ERROR("Terjadi kesalahan pada database Memory lokal."),
    NETWORK_ERROR("Capkidi membutuhkan koneksi internet untuk mendapatkan informasi terbaru."),
    API_LIMIT("Batas kuota API (Rate Limit) tercapai."),
    PROVIDER_ERROR("Terjadi kesalahan pada provider layanan eksternal."),

    UNKNOWN("Terjadi kesalahan yang tidak diketahui saat menjalankan tool.")
}

/**
 * Logical permissions inspected by [PermissionManager] before a [CapkidiTool] runs.
 */
enum class CapkidiPermission(
    val displayName: String,
    val requiredMessage: String
) {
    CAMERA(
        displayName = "Camera",
        requiredMessage = "Capkidi membutuhkan izin kamera."
    ),
    EXACT_ALARM(
        displayName = "Exact Alarm",
        requiredMessage = "Capkidi membutuhkan izin alarm presisi (Alarms & Reminders)."
    ),
    NOTIFICATION_LISTENER(
        displayName = "Notification Listener",
        requiredMessage = "Notification access diperlukan agar Capkidi dapat membaca notification."
    ),
    OVERLAY(
        displayName = "Display Over Other Apps",
        requiredMessage = "Capkidi membutuhkan izin tampil di atas aplikasi lain (Overlay)."
    ),
    MICROPHONE(
        displayName = "Microphone",
        requiredMessage = "Capkidi membutuhkan izin mikrofon."
    ),
    LOCATION(
        displayName = "Location (Optional)",
        requiredMessage = "Capkidi membutuhkan izin lokasi untuk mengetahui cuaca di sekitar Anda."
    )
}

/**
 * Specification for a single parameter accepted by a [CapkidiTool].
 */
data class ToolParameterSpec(
    val name: String,
    val type: String, // "integer", "string", "boolean"
    val required: Boolean,
    val description: String
)

/**
 * Structured request to invoke a registered [CapkidiTool].
 */
data class ToolCall(
    val id: String,
    val toolName: String,
    val arguments: Map<String, Any?> = emptyMap()
)

/**
 * Structured result returned by [ToolExecutor] after validating and executing a [ToolCall].
 */
data class ToolResult(
    val success: Boolean,
    val toolName: String,
    val data: Map<String, Any?> = emptyMap(),
    val userMessage: String,
    val error: ToolErrorType? = null,
    val missingPermission: CapkidiPermission? = null,
    val executionTimeMs: Long = 0L
)

/**
 * Abstraction for any Android action tool registered inside [ToolRegistry].
 *
 * Security rule: AI models NEVER touch Android APIs directly. They only emit a [ToolCall]
 * which is validated against [ToolRegistry], checked by [PermissionManager], and executed
 * by [ToolExecutor].
 */
interface CapkidiTool {
    val name: String
    val description: String
    val parameters: List<ToolParameterSpec>
    val requiredPermissions: Set<CapkidiPermission>
    val isFoundationOnly: Boolean
        get() = false

    /**
     * Validates [arguments] before execution.
     * Returns an error description in Indonesian if invalid, or `null` if valid.
     */
    fun validateArguments(arguments: Map<String, Any?>): String? = null

    /**
     * Executes the Android action and returns an honest [ToolResult].
     */
    suspend fun execute(arguments: Map<String, Any?>): ToolResult
}
