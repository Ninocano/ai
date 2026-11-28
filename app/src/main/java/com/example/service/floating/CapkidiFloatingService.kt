package com.example.service.floating

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.core.di.CapkidiRuntimeGraph
import com.example.core.model.OrbState
import com.example.core.ui.CapkidiFloatingOrb
import com.example.core.voice.VoiceErrorType
import com.example.core.voice.VoiceState
import com.example.ui.theme.CapkidiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Floating Assistant Overlay UI State snapshot.
 */
data class FloatingAssistantOverlayUiState(
    val isActive: Boolean = false,
    val isExpanded: Boolean = false,
    val orbState: OrbState = OrbState.IDLE,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val xPx: Int = -1,
    val yPx: Int = -1,
    val statusText: String = "Floating Assistant Ready"
)

/**
 * Real Android System Overlay Service (`TYPE_APPLICATION_OVERLAY`) that renders
 * [CapkidiFloatingOrb] above other applications (YouTube, Chrome, Instagram, WhatsApp,
 * Home screen) independently of `MainActivity`'s lifecycle.
 */
class CapkidiFloatingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var overlayContainer: FrameLayout? = null
    private var overlayWindowParams: WindowManager.LayoutParams? = null
    private var overlayLifecycleOwner: OverlayWindowLifecycleOwner? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopOverlayAndService(disableInSettings = false)
                return START_NOT_STICKY
            }

            ACTION_STOP_AND_DISABLE -> {
                stopOverlayAndService(disableInSettings = true)
                return START_NOT_STICKY
            }

            ACTION_MINIMIZE -> {
                _overlayState.value = _overlayState.value.copy(isExpanded = false)
            }

            ACTION_EXPAND -> {
                _overlayState.value = _overlayState.value.copy(isExpanded = true)
            }

            else -> {
                if (!FloatingOverlayPermissionHelper.canDrawOverlays(this)) {
                    _isFloatingActive.value = false
                    _lastOverlayMessage.value =
                        "Overlay permission belum diberikan. Aktifkan 'Display over other apps' di Settings."
                    _overlayState.value = _overlayState.value.copy(
                        isActive = false,
                        statusText = _lastOverlayMessage.value
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundSafely()
                showOrUpdateFloatingOrbOverlay()
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafely() {
        createNotificationChannelIfNeeded()
        val notification = buildForegroundNotification()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val hasMicPermission = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                val fgsType = if (hasMicPermission) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            runCatching {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun showOrUpdateFloatingOrbOverlay() {
        val wm = windowManager ?: return
        if (overlayContainer != null) {
            _isFloatingActive.value = true
            return
        }

        val metrics = resources.displayMetrics
        val density = metrics.density
        val screenWidth = metrics.widthPixels.coerceAtLeast(360)
        val screenHeight = metrics.heightPixels.coerceAtLeast(640)

        val orbSizePx = (ORB_SIZE_DP * density).toInt()
        val rightMarginPx = (16f * density).toInt()
        val topSafeMarginPx = (36f * density).toInt()
        val bottomSafeMarginPx = (88f * density).toInt()

        val maxX = (screenWidth - orbSizePx).coerceAtLeast(0)
        val maxY = (screenHeight - orbSizePx - bottomSafeMarginPx).coerceAtLeast(topSafeMarginPx)

        // Default position: RIGHT SIDE (16dp from right edge) and ~30% of screen height
        val defaultX = (screenWidth - orbSizePx - rightMarginPx).coerceIn(0, maxX)
        val defaultY = (screenHeight * 0.30f).toInt().coerceIn(topSafeMarginPx, maxY)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = defaultX
            y = defaultY
        }
        overlayWindowParams = params

        val lifecycleOwner = OverlayWindowLifecycleOwner().apply {
            onCreate()
            onResume()
        }
        overlayLifecycleOwner = lifecycleOwner

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val container = object : FrameLayout(this) {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startParamX = 0
            private var startParamY = 0
            private var isDragging = false
            private var longPressFired = false

            private val longPressRunnable = Runnable {
                if (!isDragging) {
                    longPressFired = true
                    handleOrbLongPress()
                }
            }

            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                val lp = this@CapkidiFloatingService.overlayWindowParams
                    ?: return super.dispatchTouchEvent(event)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startParamX = lp.x
                        startParamY = lp.y
                        isDragging = false
                        longPressFired = false
                        mainHandler.removeCallbacks(longPressRunnable)
                        mainHandler.postDelayed(
                            longPressRunnable,
                            ViewConfiguration.getLongPressTimeout().toLong()
                        )
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        if (!isDragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                            isDragging = true
                            mainHandler.removeCallbacks(longPressRunnable)
                        }
                        if (isDragging) {
                            val liveMetrics = resources.displayMetrics
                            val liveMaxX = (liveMetrics.widthPixels - orbSizePx).coerceAtLeast(0)
                            val liveMaxY =
                                (liveMetrics.heightPixels - orbSizePx - bottomSafeMarginPx)
                                    .coerceAtLeast(topSafeMarginPx)

                            lp.x = (startParamX + dx.toInt()).coerceIn(0, liveMaxX)
                            lp.y = (startParamY + dy.toInt()).coerceIn(topSafeMarginPx, liveMaxY)

                            runCatching {
                                wm.updateViewLayout(this, lp)
                            }
                            updateCurrentCoordinates(lp.x, lp.y)
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        mainHandler.removeCallbacks(longPressRunnable)
                        if (isDragging) {
                            persistOrbPosition(lp.x, lp.y)
                        } else if (!longPressFired) {
                            handleOrbSingleTap()
                        }
                        isDragging = false
                        return true
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        mainHandler.removeCallbacks(longPressRunnable)
                        if (isDragging) {
                            persistOrbPosition(lp.x, lp.y)
                        }
                        isDragging = false
                        return true
                    }
                }
                return super.dispatchTouchEvent(event)
            }
        }

        container.setViewTreeLifecycleOwner(lifecycleOwner)
        container.setViewTreeViewModelStoreOwner(lifecycleOwner)
        container.setViewTreeSavedStateRegistryOwner(lifecycleOwner)

        val composeView = ComposeView(this).apply {
            setContent {
                CapkidiTheme {
                    val liveState by _floatingOrbState.collectAsState()
                    CapkidiFloatingOrb(
                        state = liveState,
                        size = ORB_SIZE_DP.dp,
                        onErrorAutoReset = {
                            updateFloatingOrbState(OrbState.IDLE)
                        }
                    )
                }
            }
        }

        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        runCatching {
            wm.addView(container, params)
            overlayContainer = container
            _isFloatingActive.value = true
            _lastOverlayMessage.value = "Floating Assistant aktif"
            updateCurrentCoordinates(params.x, params.y)
            _overlayState.value = _overlayState.value.copy(
                isActive = true,
                xPx = params.x,
                yPx = params.y,
                statusText = "Floating Assistant aktif"
            )
        }.onFailure { err ->
            _isFloatingActive.value = false
            _lastOverlayMessage.value = "Gagal menampilkan overlay: ${err.message ?: "WindowManager error"}"
            stopSelf()
            return
        }

        // Restore saved DataStore position asynchronously if available
        serviceScope.launch {
            val graph = CapkidiRuntimeGraph.getInstance(applicationContext)
            val savedSettings = graph.settingsRepository.settingsFlow.first()
            if (savedSettings.floatingOrbX >= 0 && savedSettings.floatingOrbY >= 0) {
                val restoredX = savedSettings.floatingOrbX.coerceIn(0, maxX)
                val restoredY = savedSettings.floatingOrbY.coerceIn(topSafeMarginPx, maxY)
                applyOrbPositionOnMainThread(restoredX, restoredY)
            }
        }
    }

    /**
     * Single tap on the Floating Orb:
     * Starts or toggles voice interaction (`VoiceController -> LISTENING -> STT -> MasterOrchestrator -> AI/Tool -> TTS -> SPEAKING -> IDLE`).
     */
    private fun handleOrbSingleTap() {
        val graph = CapkidiRuntimeGraph.getInstance(applicationContext)
        val voiceController = graph.voiceController

        when (voiceController.voiceState.value) {
            VoiceState.IDLE,
            VoiceState.ERROR -> {
                val err = voiceController.startListeningFromMicrophone()
                if (err != null) {
                    updateFloatingOrbState(OrbState.ERROR)
                    if (err.type == VoiceErrorType.MICROPHONE_PERMISSION_REQUIRED) {
                        // Open MainActivity so the user can grant RECORD_AUDIO permission
                        openMainActivityFromOverlay()
                    }
                }
            }

            VoiceState.LISTENING -> {
                serviceScope.launch {
                    voiceController.stopListeningAndTranscribe(
                        continueToOrchestratorAndTts = true
                    )
                }
            }

            VoiceState.PROCESSING_STT,
            VoiceState.THINKING,
            VoiceState.EXECUTING,
            VoiceState.SPEAKING -> {
                voiceController.cancelOrInterrupt()
                updateFloatingOrbState(OrbState.IDLE)
            }
        }
    }

    /**
     * Long press on the Floating Orb:
     * Opens [MainActivity] directly above the current screen.
     */
    private fun handleOrbLongPress() {
        openMainActivityFromOverlay()
    }

    private fun openMainActivityFromOverlay() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        runCatching {
            startActivity(launchIntent)
        }
    }

    private fun persistOrbPosition(x: Int, y: Int) {
        val graph = CapkidiRuntimeGraph.getInstance(applicationContext)
        graph.floatingAssistantController.savePosition(x, y)
    }

    internal fun applyOrbPositionOnMainThread(x: Int, y: Int) {
        mainHandler.post {
            val wm = windowManager ?: return@post
            val view = overlayContainer ?: return@post
            val lp = overlayWindowParams ?: return@post
            lp.x = x
            lp.y = y
            runCatching {
                wm.updateViewLayout(view, lp)
                updateCurrentCoordinates(x, y)
            }
        }
    }

    private fun stopOverlayAndService(disableInSettings: Boolean) {
        if (disableInSettings) {
            val graph = CapkidiRuntimeGraph.getInstance(applicationContext)
            graph.appScope.launch {
                graph.settingsRepository.setFloatingAssistantEnabled(false)
            }
        }
        removeOverlayView()
        _isFloatingActive.value = false
        _overlayState.value = _overlayState.value.copy(
            isActive = false,
            isExpanded = false,
            statusText = "Floating Assistant nonaktif"
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun removeOverlayView() {
        val wm = windowManager
        val view = overlayContainer
        if (wm != null && view != null) {
            runCatching {
                wm.removeViewImmediate(view)
            }.onFailure {
                runCatching { wm.removeView(view) }
            }
        }
        overlayContainer = null
        overlayWindowParams = null
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        removeOverlayView()
        _isFloatingActive.value = false
        _overlayState.value = _overlayState.value.copy(isActive = false, isExpanded = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Capkidi Floating Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga Floating Orb Capkidi tetap aktif di atas aplikasi lain"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CapkidiFloatingService::class.java).apply {
            action = ACTION_STOP_AND_DISABLE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Capkidi")
            .setContentText("Floating Assistant aktif")
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                0,
                "Stop Floating Assistant",
                stopPendingIntent
            )
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.service.floating.action.START"
        const val ACTION_STOP = "com.example.service.floating.action.STOP"
        const val ACTION_STOP_AND_DISABLE = "com.example.service.floating.action.STOP_AND_DISABLE"
        const val ACTION_MINIMIZE = "com.example.service.floating.action.MINIMIZE"
        const val ACTION_EXPAND = "com.example.service.floating.action.EXPAND"

        private const val NOTIFICATION_CHANNEL_ID = "capkidi_floating_assistant_channel"
        private const val NOTIFICATION_ID = 4107
        private const val ORB_SIZE_DP = 62f

        @Volatile
        private var activeInstance: CapkidiFloatingService? = null

        private val _isFloatingActive = MutableStateFlow(false)
        val isFloatingActive: StateFlow<Boolean> = _isFloatingActive.asStateFlow()

        private val _floatingOrbState = MutableStateFlow(OrbState.IDLE)
        val floatingOrbState: StateFlow<OrbState> = _floatingOrbState.asStateFlow()

        private val _lastOverlayMessage = MutableStateFlow("")
        val lastOverlayMessage: StateFlow<String> = _lastOverlayMessage.asStateFlow()

        private val _overlayState = MutableStateFlow(FloatingAssistantOverlayUiState())
        val overlayState: StateFlow<FloatingAssistantOverlayUiState> = _overlayState.asStateFlow()

        fun updateFloatingOrbState(state: OrbState) {
            _floatingOrbState.value = state
            _overlayState.value = _overlayState.value.copy(
                orbState = state,
                statusText = state.statusSubtitle
            )
        }

        fun updateCurrentCoordinates(x: Int, y: Int) {
            _overlayState.value = _overlayState.value.copy(
                xPx = x,
                yPx = y,
                offsetX = x.toFloat(),
                offsetY = y.toFloat()
            )
        }

        fun moveFloatingOrbTo(x: Int, y: Int) {
            updateCurrentCoordinates(x, y)
            activeInstance?.applyOrbPositionOnMainThread(x, y)
        }

        fun updateDragOffset(deltaX: Float, deltaY: Float) {
            val current = _overlayState.value
            val nextX = (current.offsetX + deltaX).coerceIn(-400f, 2000f)
            val nextY = (current.offsetY + deltaY).coerceIn(-600f, 3000f)
            _overlayState.value = current.copy(
                offsetX = nextX,
                offsetY = nextY,
                xPx = nextX.toInt(),
                yPx = nextY.toInt()
            )
            activeInstance?.applyOrbPositionOnMainThread(nextX.toInt(), nextY.toInt())
        }

        fun setExpanded(expanded: Boolean) {
            _overlayState.value = _overlayState.value.copy(isExpanded = expanded)
        }

        fun closeFloatingOverlay(context: Context? = null) {
            _isFloatingActive.value = false
            _overlayState.value = _overlayState.value.copy(isActive = false, isExpanded = false)
            context?.let { stopFloatingFoundation(it) }
        }

        fun startFloatingFoundation(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, CapkidiFloatingService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            }.onFailure {
                runCatching {
                    appCtx.startService(intent)
                }
            }
        }

        fun stopFloatingFoundation(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, CapkidiFloatingService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                appCtx.startService(intent)
            }
        }
    }
}

/**
 * Dedicated [LifecycleOwner], [ViewModelStoreOwner], and [SavedStateRegistryOwner]
 * for hosting a [ComposeView] inside an Android `WindowManager` system overlay service.
 */
private class OverlayWindowLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    fun onCreate() {
        savedStateRegistryController.performRestore(Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    fun onResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
