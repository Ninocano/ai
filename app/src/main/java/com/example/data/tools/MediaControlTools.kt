package com.example.data.tools

import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import com.example.core.tools.CapkidiPermission
import com.example.core.tools.CapkidiTool
import com.example.core.tools.ToolErrorType
import com.example.core.tools.ToolParameterSpec
import com.example.core.tools.ToolResult
import com.example.service.notification.CapkidiNotificationListenerService
import kotlin.math.roundToInt

/**
 * Snapshot of active Android MediaSession metadata (STEP 5).
 */
data class ActiveMediaSessionInfo(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val playbackState: String,
    val isPlaying: Boolean
)

/**
 * Android Media Control helper using [MediaSessionManager], [MediaController], and [AudioManager]
 * without logging into any third-party account (YouTube, Spotify, TikTok, Apple Music, etc.).
 *
 * Rules enforced (STEP 5):
 * - No continuous polling: inspects active sessions on-demand when invoked.
 * - Works on lock screen if Android/media player permits, without bypassing lock-screen security.
 * - Never fabricates metadata: if no active media session exists, returns `success = false`,
 *   `userMessage = "Tidak ada media player aktif."`, `error = ToolErrorType.MEDIA_SESSION_NOT_FOUND`.
 * - If a session exists but metadata is hidden/empty, returns
 *   `"Capkidi tidak bisa mendapatkan informasi lagu dari player ini."`.
 */
object AndroidMediaControllerHelper {

    @Volatile
    var mediaControlEnabled: Boolean = true

    /**
     * Queries [MediaSessionManager.getActiveSessions] when Notification Listener access is active,
     * returning the primary active [MediaController] if available.
     */
    fun findPrimaryMediaController(context: Context): MediaController? {
        return try {
            val sessionManager =
                context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                    ?: return null
            val listenerComponent = CapkidiNotificationListenerService.componentName(context)
            val controllers = sessionManager.getActiveSessions(listenerComponent)
            if (controllers.isEmpty()) return null

            // Prefer a controller that is currently playing or buffering
            controllers.firstOrNull { ctrl ->
                val state = ctrl.playbackState?.state
                state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            } ?: controllers.firstOrNull()
        } catch (_: SecurityException) {
            // NotificationListener access not yet granted for MediaSessionManager inspection
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extracts real metadata (`title`, `artist`, `album`, `packageName`, `playbackState`)
     * from a [MediaController] without fabricating any fields.
     */
    fun extractSessionInfo(controller: MediaController): ActiveMediaSessionInfo {
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim()?.takeIf { it.isNotEmpty() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.trim()?.takeIf { it.isNotEmpty() }
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()?.takeIf { it.isNotEmpty() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim()?.takeIf { it.isNotEmpty() }
        val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim()?.takeIf { it.isNotEmpty() }

        val stateCode = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        val stateLabel = when (stateCode) {
            PlaybackState.STATE_PLAYING -> "PLAYING"
            PlaybackState.STATE_PAUSED -> "PAUSED"
            PlaybackState.STATE_STOPPED -> "STOPPED"
            PlaybackState.STATE_BUFFERING -> "BUFFERING"
            else -> "UNKNOWN"
        }

        return ActiveMediaSessionInfo(
            packageName = controller.packageName.orEmpty(),
            title = title,
            artist = artist,
            album = album,
            playbackState = stateLabel,
            isPlaying = stateCode == PlaybackState.STATE_PLAYING
        )
    }

    fun dispatchTransportKey(
        context: Context,
        toolName: String,
        keyCode: Int,
        actionLabel: String,
        requireActivePlayback: Boolean
    ): ToolResult {
        if (!mediaControlEnabled) {
            return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Fitur Media Control sedang dinonaktifkan di Settings.",
                error = ToolErrorType.MEDIA_COMMAND_UNSUPPORTED
            )
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Layanan AudioManager tidak tersedia di perangkat ini.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        val activeController = findPrimaryMediaController(context)
        val wasMusicActive = audioManager.isMusicActive || activeController != null

        // If no active media session or music stream is running, return honest failure:
        // "Tidak ada media player aktif."
        if (!wasMusicActive) {
            return ToolResult(
                success = false,
                toolName = toolName,
                data = mapOf("isMusicActive" to false),
                userMessage = "Tidak ada media player aktif.",
                error = ToolErrorType.MEDIA_SESSION_NOT_FOUND
            )
        }

        return try {
            // 1. Try MediaController.TransportControls first if an active MediaSession is available
            if (activeController != null) {
                val controls = activeController.transportControls
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY -> controls.play()
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> controls.pause()
                    KeyEvent.KEYCODE_MEDIA_NEXT -> controls.skipToNext()
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> controls.skipToPrevious()
                    else -> dispatchKeyEventsViaAudioManager(audioManager, keyCode)
                }
                val info = extractSessionInfo(activeController)
                return ToolResult(
                    success = true,
                    toolName = toolName,
                    data = mapOf(
                        "packageName" to info.packageName,
                        "title" to (info.title ?: ""),
                        "artist" to (info.artist ?: ""),
                        "playbackState" to info.playbackState
                    ),
                    userMessage = "Berhasil menjalankan perintah media: $actionLabel."
                )
            }

            // 2. Fallback to AudioManager key event dispatch when active stream is playing
            dispatchKeyEventsViaAudioManager(audioManager, keyCode)

            ToolResult(
                success = true,
                toolName = toolName,
                data = mapOf(
                    "keyCode" to keyCode,
                    "wasMusicActive" to true
                ),
                userMessage = "Berhasil menjalankan perintah media: $actionLabel."
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Gagal mengirim perintah media ($actionLabel): ${e.message ?: "tidak didukung"}",
                error = ToolErrorType.MEDIA_COMMAND_UNSUPPORTED
            )
        }
    }

    private fun dispatchKeyEventsViaAudioManager(audioManager: AudioManager, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(
            eventTime,
            eventTime,
            KeyEvent.ACTION_DOWN,
            keyCode,
            0
        )
        val upEvent = KeyEvent(
            eventTime,
            eventTime,
            KeyEvent.ACTION_UP,
            keyCode,
            0
        )
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    fun adjustMusicVolume(
        context: Context,
        toolName: String,
        direction: Int,
        directionLabel: String
    ): ToolResult {
        if (!mediaControlEnabled) {
            return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Fitur Media Control sedang dinonaktifkan di Settings.",
                error = ToolErrorType.MEDIA_COMMAND_UNSUPPORTED
            )
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Layanan AudioManager tidak tersedia.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        return try {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val percent = ((currentVolume.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()
            ToolResult(
                success = true,
                toolName = toolName,
                data = mapOf(
                    "currentVolume" to currentVolume,
                    "maxVolume" to maxVolume,
                    "volumePercent" to percent
                ),
                userMessage = "Volume media berhasil $directionLabel ke $percent% (Level: $currentVolume / $maxVolume)."
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Gagal mengubah volume media: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }

    fun setMusicVolumePercent(
        context: Context,
        toolName: String,
        volumePercent: Int
    ): ToolResult {
        if (!mediaControlEnabled) {
            return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Fitur Media Control sedang dinonaktifkan di Settings.",
                error = ToolErrorType.MEDIA_COMMAND_UNSUPPORTED
            )
        }

        val clampedPercent = volumePercent.coerceIn(0, 100)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Layanan AudioManager tidak tersedia.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        return try {
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetIndex = ((clampedPercent / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
            audioManager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                targetIndex,
                AudioManager.FLAG_SHOW_UI
            )
            ToolResult(
                success = true,
                toolName = toolName,
                data = mapOf(
                    "volumePercent" to clampedPercent,
                    "currentVolume" to targetIndex,
                    "maxVolume" to maxVolume
                ),
                userMessage = "Siap, volume media sudah diatur ke $clampedPercent% (Level: $targetIndex / $maxVolume)."
            )
        } catch (e: Exception) {
            ToolResult(
                success = false,
                toolName = toolName,
                userMessage = "Gagal mengatur volume ke $clampedPercent%: ${e.message ?: "kesalahan sistem"}",
                error = ToolErrorType.EXECUTION_FAILED
            )
        }
    }
}

class MediaPlayTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_PLAY"
    override val description: String = "Melanjutkan atau memutar pemutaran media aktif di Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.dispatchTransportKey(
            context = context,
            toolName = name,
            keyCode = KeyEvent.KEYCODE_MEDIA_PLAY,
            actionLabel = "memutar media (Play)",
            requireActivePlayback = true
        )
    }
}

class MediaPauseTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_PAUSE"
    override val description: String = "Menjeda (pause) pemutaran musik atau media yang sedang berjalan."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.dispatchTransportKey(
            context = context,
            toolName = name,
            keyCode = KeyEvent.KEYCODE_MEDIA_PAUSE,
            actionLabel = "menjeda media (Pause)",
            requireActivePlayback = true
        )
    }
}

class MediaNextTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_NEXT"
    override val description: String = "Berpindah ke lagu atau trek media berikutnya (Next)."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.dispatchTransportKey(
            context = context,
            toolName = name,
            keyCode = KeyEvent.KEYCODE_MEDIA_NEXT,
            actionLabel = "melewati ke trek berikutnya (Next)",
            requireActivePlayback = true
        )
    }
}

class MediaPreviousTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_PREVIOUS"
    override val description: String = "Kembali ke lagu atau trek media sebelumnya (Previous)."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.dispatchTransportKey(
            context = context,
            toolName = name,
            keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            actionLabel = "kembali ke trek sebelumnya (Previous)",
            requireActivePlayback = true
        )
    }
}

class MediaVolumeUpTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_VOLUME_UP"
    override val description: String = "Menaikkan volume media perangkat Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.adjustMusicVolume(
            context = context,
            toolName = name,
            direction = AudioManager.ADJUST_RAISE,
            directionLabel = "dinaikkan"
        )
    }
}

class MediaVolumeDownTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_VOLUME_DOWN"
    override val description: String = "Menurunkan volume media perangkat Android."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        return AndroidMediaControllerHelper.adjustMusicVolume(
            context = context,
            toolName = name,
            direction = AudioManager.ADJUST_LOWER,
            directionLabel = "diturunkan"
        )
    }
}

/**
 * STEP 5 `MEDIA_SET_VOLUME` tool accepting `volumePercent` (0..100).
 * Example: "Volume jadi 50 persen" -> `MEDIA_SET_VOLUME(volumePercent = 50)`.
 */
class MediaSetVolumeTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "MEDIA_SET_VOLUME"
    override val description: String = "Mengatur volume media perangkat Android ke persentase tertentu (0-100)."
    override val parameters: List<ToolParameterSpec> = listOf(
        ToolParameterSpec(
            name = "volumePercent",
            type = "integer",
            required = true,
            description = "Persentase volume target antara 0 hingga 100"
        )
    )
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override fun validateArguments(arguments: Map<String, Any?>): String? {
        val raw = arguments["volumePercent"] ?: return "Parameter 'volumePercent' wajib diisi (0-100)."
        val pct = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().replace("%", "").toIntOrNull()
            else -> null
        } ?: return "Parameter 'volumePercent' harus berupa angka 0-100."

        if (pct !in 0..100) {
            return "Persentase volume harus berada di antara 0 hingga 100."
        }
        return null
    }

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val pct = when (val raw = arguments["volumePercent"]) {
            is Number -> raw.toInt()
            is String -> raw.trim().replace("%", "").toIntOrNull() ?: 50
            else -> 50
        }
        return AndroidMediaControllerHelper.setMusicVolumePercent(
            context = context,
            toolName = name,
            volumePercent = pct
        )
    }
}

/**
 * STEP 5 `GET_CURRENT_MEDIA` tool.
 *
 * Attempts to read `title`, `artist`, `album`, `packageName`, and `playbackState` from the
 * active [MediaController].
 * - If no active media session or playback exists -> returns `success = false`,
 *   `"Tidak ada media player aktif."`, `ToolErrorType.MEDIA_SESSION_NOT_FOUND`.
 * - If a media player is active but metadata is unavailable -> returns
 *   `"Capkidi tidak bisa mendapatkan informasi lagu dari player ini."` without fabricating metadata.
 */
class GetCurrentMediaTool(
    private val context: Context
) : CapkidiTool {
    override val name: String = "GET_CURRENT_MEDIA"
    override val description: String =
        "Mendapatkan informasi lagu/media yang sedang diputar (title, artist, album, packageName, playbackState)."
    override val parameters: List<ToolParameterSpec> = emptyList()
    override val requiredPermissions: Set<CapkidiPermission> = emptySet()

    override suspend fun execute(arguments: Map<String, Any?>): ToolResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolResult(
                success = false,
                toolName = name,
                userMessage = "Layanan AudioManager tidak tersedia.",
                error = ToolErrorType.NOT_SUPPORTED
            )

        val controller = AndroidMediaControllerHelper.findPrimaryMediaController(context)
        val isAudioStreamPlaying = audioManager.isMusicActive

        if (controller == null && !isAudioStreamPlaying) {
            return ToolResult(
                success = false,
                toolName = name,
                data = mapOf("isPlaying" to false),
                userMessage = "Tidak ada media player aktif.",
                error = ToolErrorType.MEDIA_SESSION_NOT_FOUND
            )
        }

        if (controller != null) {
            val info = AndroidMediaControllerHelper.extractSessionInfo(controller)
            val dataMap = mapOf(
                "title" to (info.title ?: ""),
                "artist" to (info.artist ?: ""),
                "album" to (info.album ?: ""),
                "packageName" to info.packageName,
                "playbackState" to info.playbackState,
                "isPlaying" to info.isPlaying
            )

            return if (!info.title.isNullOrBlank()) {
                val artistPart = if (!info.artist.isNullOrBlank()) " oleh ${info.artist}" else ""
                val albumPart = if (!info.album.isNullOrBlank()) " (Album: ${info.album})" else ""
                ToolResult(
                    success = true,
                    toolName = name,
                    data = dataMap,
                    userMessage = "Yang sedang diputar adalah '${info.title}'$artistPart$albumPart [${info.playbackState}]."
                )
            } else {
                ToolResult(
                    success = true,
                    toolName = name,
                    data = dataMap,
                    userMessage = "Capkidi tidak bisa mendapatkan informasi lagu dari player ini."
                )
            }
        }

        // Audio stream is active, but MediaSession metadata could not be read
        return ToolResult(
            success = true,
            toolName = name,
            data = mapOf(
                "title" to "",
                "artist" to "",
                "album" to "",
                "packageName" to "unknown",
                "playbackState" to "PLAYING",
                "isPlaying" to true
            ),
            userMessage = "Capkidi tidak bisa mendapatkan informasi lagu dari player ini."
        )
    }
}
