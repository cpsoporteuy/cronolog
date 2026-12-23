package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import com.example.CronoLogApp
import com.example.MainActivity
import com.example.R
import com.example.data.model.CronoFormat
import com.example.data.model.CronoLogPrefs
import com.example.data.model.DigitFontOption
import com.example.data.model.TimerRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager

    private val app: CronoLogApp get() = application as CronoLogApp
    private val engine get() = app.engine

    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isForegroundActive = false

    // Cached overlay subviews for smooth zero-allocation updates
    private var cardContainer: LinearLayout? = null
    private var statusDotView: View? = null
    private var statusTextView: TextView? = null
    private var openAppIcon: ImageView? = null
    private var closeIcon: ImageView? = null
    private var digitsTextView: TextView? = null
    private var recButtonFrame: FrameLayout? = null
    private var recInnerShape: View? = null
    private var playPauseFrame: FrameLayout? = null
    private var playPauseIcon: ImageView? = null
    private var resetFrame: FrameLayout? = null
    private var resetIcon: ImageView? = null

    private var lastAppliedFontKey: String? = null
    private var lastAppliedWeight: Int = -1
    private var lastAppliedBgSignature: String = ""
    private var isDotAnimating = false
    private var lastNotifStateSignature: String = ""
    private var isOverlayAttached = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        notificationManager = getSystemService(NotificationManager::class.java)

        serviceScope.launch {
            combine(engine.state, engine.prefs) { st, pr -> st to pr }
                .collect { (state, prefs) ->
                    handleStateUpdate(state, prefs)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_OVERLAY -> {
                if (Settings.canDrawOverlays(this)) {
                    showOverlayView()
                }
                if (engine.state.value.isRecording && engine.hasMicPermission()) {
                    promoteToMicrophoneForeground(engine.state.value)
                }
            }
            ACTION_HIDE_OVERLAY -> {
                removeOverlayView()
                stopSelfIfIdle()
            }
            ACTION_START_RECORDING_FGS -> {
                if (engine.hasMicPermission()) {
                    // Promote IMMEDIATELY (within 5s Android 14+ requirement) before starting recording
                    promoteToMicrophoneForeground(engine.state.value.copy(isRecording = true, isRecPaused = false))
                    if (!engine.state.value.isRecording) {
                        engine.startRecording()
                    }
                    updateNotification(engine.state.value, force = true)
                } else {
                    stopSelfIfIdle()
                }
            }
            ACTION_TOGGLE_TIMER -> {
                engine.toggleTimer()
                updateNotification(engine.state.value, force = true)
            }
            ACTION_TOGGLE_RECORD -> {
                if (engine.state.value.isRecording) {
                    engine.stopAndSaveRecording()
                    demoteForegroundAndMaybeStop()
                } else if (engine.hasMicPermission()) {
                    promoteToMicrophoneForeground(engine.state.value.copy(isRecording = true))
                    engine.startRecording()
                    updateNotification(engine.state.value, force = true)
                }
            }
            ACTION_TOGGLE_REC_PAUSE -> {
                engine.toggleRecordingPause()
                updateNotification(engine.state.value, force = true)
            }
            ACTION_ADD_LAP -> {
                engine.addLapMarker()
                updateNotification(engine.state.value, force = true)
            }
            ACTION_STOP_RECORDING -> {
                engine.stopAndSaveRecording()
                demoteForegroundAndMaybeStop()
            }
            ACTION_RESET -> {
                engine.reset()
                demoteForegroundAndMaybeStop()
            }
        }
        return START_NOT_STICKY
    }

    private fun handleStateUpdate(state: TimerRuntimeState, prefs: CronoLogPrefs) {
        if (isOverlayAttached) {
            renderOverlayState(state, prefs)
        }
        if (isForegroundActive) {
            updateNotification(state, force = false)
            if (!state.isRecording) {
                demoteForegroundAndMaybeStop()
            }
        }
    }

    private fun promoteToMicrophoneForeground(state: TimerRuntimeState) {
        if (!engine.hasMicPermission()) return
        val notif = buildNotification(state)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isForegroundActive = true
        } catch (_: SecurityException) {
            // Safely avoid crash if OS revokes mic access mid-transition
            isForegroundActive = false
        }
    }

    private fun demoteForegroundAndMaybeStop() {
        if (isForegroundActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
            lastNotifStateSignature = ""
        }
        stopSelfIfIdle()
    }

    private fun stopSelfIfIdle() {
        if (!isOverlayAttached && !engine.state.value.isRecording) {
            stopSelf()
        }
    }

    private fun updateNotification(state: TimerRuntimeState, force: Boolean) {
        if (!isForegroundActive) return
        val sig = "${state.isRunning}|${state.isRecording}|${state.isRecPaused}|${state.laps.size}|${state.elapsedMs / 1000L}"
        if (!force && sig == lastNotifStateSignature) return
        lastNotifStateSignature = sig
        notificationManager.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: TimerRuntimeState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            state.isRecording && state.isRecPaused -> getString(R.string.notif_title_rec_paused)
            state.isRecording -> getString(R.string.notif_title_recording)
            state.isRunning -> getString(R.string.notif_title_running)
            else -> getString(R.string.notif_title_overlay)
        }

        val mmss = CronoFormat.formatMmSs(state.elapsedMs)
        val contentText = if (state.laps.isNotEmpty()) {
            "$mmss · ${state.laps.size} ${if (state.laps.size == 1) "marca" else "marcas"}"
        } else {
            getString(R.string.notif_content_saved_local, mmss)
        }

        val builder = NotificationCompat.Builder(this, CronoLogApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_cronolog)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setColor(0xFFDC2626.toInt())

        if (state.isRunning && !state.isRecPaused) {
            builder.setUsesChronometer(true)
            builder.setWhen(System.currentTimeMillis() - state.elapsedMs)
        } else {
            builder.setUsesChronometer(false)
        }

        // Lock-screen interactive controls
        val pauseResumeActionIntent = servicePendingIntent(
            ACTION_TOGGLE_TIMER,
            requestCode = 201
        )
        builder.addAction(
            if (state.isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (state.isRunning) getString(R.string.action_pause) else getString(R.string.action_resume),
            pauseResumeActionIntent
        )

        builder.addAction(
            android.R.drawable.ic_menu_myplaces,
            getString(R.string.action_lap),
            servicePendingIntent(ACTION_ADD_LAP, requestCode = 202)
        )

        if (state.isRecording) {
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_stop),
                servicePendingIntent(ACTION_STOP_RECORDING, requestCode = 203)
            )
        }

        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, FloatingOverlayService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlayView() {
        if (isOverlayAttached) {
            renderOverlayState(engine.state.value, engine.prefs.value)
            return
        }

        val prefs = engine.prefs.value
        val displayMetrics = resources.displayMetrics
        val density = displayMetrics.density
        val overlayWidthPx = (224 * density).roundToInt()

        val root = buildOverlayViewTree(density)
        val lp = WindowManager.LayoutParams(
            overlayWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.overlayPosX.coerceIn(0, (displayMetrics.widthPixels - overlayWidthPx).coerceAtLeast(0))
            y = prefs.overlayPosY.coerceIn(0, (displayMetrics.heightPixels - (140 * density).roundToInt()).coerceAtLeast(0))
        }

        // Smooth drag-and-drop across the entire screen saving last position on release
        val touchSlop = (6 * density).roundToInt()
        root.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var startRawX = 0f
            private var startRawY = 0f
            private var dragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x
                        startY = lp.y
                        startRawX = event.rawX
                        startRawY = event.rawY
                        dragging = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - startRawX).roundToInt()
                        val dy = (event.rawY - startRawY).roundToInt()
                        if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                            dragging = true
                        }
                        if (dragging) {
                            val dm = resources.displayMetrics
                            val viewW = v.width.takeIf { it > 0 } ?: overlayWidthPx
                            val viewH = v.height.takeIf { it > 0 } ?: (128 * density).roundToInt()
                            lp.x = (startX + dx).coerceIn(0, (dm.widthPixels - viewW).coerceAtLeast(0))
                            lp.y = (startY + dy).coerceIn(0, (dm.heightPixels - viewH).coerceAtLeast(0))
                            runCatching { windowManager.updateViewLayout(v, lp) }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (dragging) {
                            engine.saveOverlayPosition(lp.x, lp.y)
                        }
                        return true
                    }
                }
                return false
            }
        })

        try {
            windowManager.addView(root, lp)
            overlayView = root
            layoutParams = lp
            isOverlayAttached = true
            engine.setOverlayVisible(true)
            renderOverlayState(engine.state.value, prefs)
        } catch (_: Exception) {
            overlayView = null
            layoutParams = null
            isOverlayAttached = false
            engine.setOverlayVisible(false)
        }
    }

    private fun buildOverlayViewTree(density: Float): View {
        fun dp(value: Float): Int = (value * density).roundToInt()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12f), dp(8f), dp(12f), dp(10f))
            elevation = dp(8f).toFloat()
        }
        cardContainer = card

        // 1. Top slim row: status dot + status label + open app + close X
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply {
                marginEnd = dp(5f)
            }
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFEF4444.toInt())
            }
        }
        statusDotView = dot

        val statusTv = TextView(this).apply {
            text = "CronoLog"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            fontFeatureSettings = "tnum 1, zero 0"
        }
        statusTextView = statusTv

        val openBtnWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30f), dp(30f))
            contentDescription = getString(R.string.action_open_app)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val intent = Intent(this@FloatingOverlayService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(intent)
            }
        }
        val openIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_overlay_open)
            layoutParams = FrameLayout.LayoutParams(dp(15f), dp(15f), Gravity.CENTER)
        }
        openBtnWrap.addView(openIv)
        openAppIcon = openIv

        val closeBtnWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30f), dp(30f))
            contentDescription = getString(R.string.action_close_overlay)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                removeOverlayView()
                stopSelfIfIdle()
            }
        }
        val closeIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_overlay_close)
            layoutParams = FrameLayout.LayoutParams(dp(15f), dp(15f), Gravity.CENTER)
        }
        closeBtnWrap.addView(closeIv)
        closeIcon = closeIv

        topRow.addView(dot)
        topRow.addView(statusTv)
        topRow.addView(openBtnWrap)
        topRow.addView(closeBtnWrap)
        card.addView(topRow)

        // 2. Center crisp MM:SS digits
        val digitsTv = TextView(this).apply {
            text = "00:00"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            gravity = Gravity.CENTER
            includeFontPadding = false
            fontFeatureSettings = "tnum 1, zero 0"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2f)
                bottomMargin = dp(6f)
            }
        }
        digitsTextView = digitsTv
        card.addView(digitsTv)

        // 3. Bottom iconic control row: Record (32dp) | Play/Pause (32dp) | Reset (26dp, conditional)
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Record / Stop round button (42dp touch box, 32dp visual circle)
        val recTouch = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(40f)).apply {
                marginEnd = dp(6f)
            }
            contentDescription = getString(R.string.action_record)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (engine.state.value.isRecording) {
                    engine.stopAndSaveRecording()
                    demoteForegroundAndMaybeStop()
                } else if (engine.hasMicPermission()) {
                    promoteToMicrophoneForeground(engine.state.value.copy(isRecording = true))
                    engine.startRecording()
                    updateNotification(engine.state.value, force = true)
                } else {
                    // Launch MainActivity so user can grant mic permission cleanly
                    val intent = Intent(this@FloatingOverlayService, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(EXTRA_REQUEST_MIC, true)
                    }
                    startActivity(intent)
                }
            }
        }
        val recCircle = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(32f), dp(32f), Gravity.CENTER)
        }
        val recInner = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(12f), dp(12f), Gravity.CENTER)
        }
        recCircle.addView(recInner)
        recTouch.addView(recCircle)
        recButtonFrame = recCircle
        recInnerShape = recInner

        // Play / Pause circular button (42dp touch box, 32dp visual circle)
        val playTouch = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42f), dp(40f))
            contentDescription = getString(R.string.action_start)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                engine.toggleTimer()
                if (isForegroundActive) {
                    updateNotification(engine.state.value, force = true)
                }
            }
        }
        val playCircle = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(32f), dp(32f), Gravity.CENTER)
        }
        val playIv = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(18f), dp(18f), Gravity.CENTER)
        }
        playCircle.addView(playIv)
        playTouch.addView(playCircle)
        playPauseFrame = playCircle
        playPauseIcon = playIv

        // Reset small button (36dp touch box, 26dp visual circle; visible when elapsedMs > 0 || active)
        val resetTouch = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36f), dp(40f)).apply {
                marginStart = dp(4f)
            }
            contentDescription = getString(R.string.action_reset)
            isClickable = true
            isFocusable = true
            visibility = View.GONE
            setOnClickListener {
                engine.reset()
                demoteForegroundAndMaybeStop()
            }
        }
        val resetCircle = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(26f), dp(26f), Gravity.CENTER)
        }
        val resetIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_overlay_reset)
            layoutParams = FrameLayout.LayoutParams(dp(15f), dp(15f), Gravity.CENTER)
        }
        resetCircle.addView(resetIv)
        resetTouch.addView(resetCircle)
        resetFrame = resetTouch
        resetIcon = resetIv

        bottomRow.addView(recTouch)
        bottomRow.addView(playTouch)
        bottomRow.addView(resetTouch)
        card.addView(bottomRow)

        return card
    }

    private fun renderOverlayState(state: TimerRuntimeState, prefs: CronoLogPrefs) {
        val density = resources.displayMetrics.density
        val surfaceBase = CronoFormat.resolveSurfaceColorInt(prefs.surfaceColor, prefs.isDarkTheme)
        val alphaInt = ((prefs.opacity.coerceIn(5, 100) / 100f) * 255f).roundToInt()
        val isSurfaceLight = CronoFormat.isLightColor(surfaceBase)
        val bgColorWithAlpha = ColorUtils.setAlphaComponent(surfaceBase, alphaInt)

        // Subtle glass border + specular sheen when blurEnabled (frosted glass effect)
        val borderAlpha = if (isSurfaceLight) 42 else 46
        val borderColor = if (isSurfaceLight) {
            Color.argb(borderAlpha, 15, 23, 42)
        } else {
            Color.argb(borderAlpha, 255, 255, 255)
        }

        val bgSignature = "${prefs.surfaceColor}|${prefs.opacity}|${prefs.blurEnabled}|${prefs.isDarkTheme}"
        if (bgSignature != lastAppliedBgSignature) {
            lastAppliedBgSignature = bgSignature
            val radiusPx = 18f * density
            val baseDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(bgColorWithAlpha)
                setStroke((1f * density).roundToInt().coerceAtLeast(1), borderColor)
            }

            if (prefs.blurEnabled) {
                val sheenAlpha = if (isSurfaceLight) 38 else 26
                val sheenColor = Color.argb(sheenAlpha, 255, 255, 255)
                val sheenDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(sheenColor, Color.TRANSPARENT)
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx
                }
                cardContainer?.background = LayerDrawable(arrayOf(baseDrawable, sheenDrawable))
            } else {
                cardContainer?.background = baseDrawable
            }
        }

        val digitColor = CronoFormat.resolveDigitColorInt(prefs.digitColor, prefs.isDarkTheme)
        val isDigitLight = CronoFormat.isLightColor(digitColor)
        val chromeColor = if (isSurfaceLight) 0xFF334155.toInt() else 0xFFD1D5DB.toInt()
        val subtleChromeColor = if (isSurfaceLight) 0xCC0F172A.toInt() else 0xCCF1F5F9.toInt()

        // Status text & active pulsing dot (strictly red ONLY when actually recording)
        val statusLabel = when {
            state.isRecording && state.isRecPaused -> "PAUSA ${CronoFormat.formatMmSs(state.recDurationMs)}"
            state.isRecording -> "REC ${CronoFormat.formatMmSs(state.recDurationMs)}"
            state.isRunning -> "En curso"
            state.elapsedMs > 0L -> "En pausa"
            else -> "CronoLog"
        }
        statusTextView?.text = statusLabel
        statusTextView?.setTextColor(
            when {
                state.isRecording && state.isRecPaused -> 0xFFF59E0B.toInt()
                state.isRecording -> 0xFFEF4444.toInt()
                else -> subtleChromeColor
            }
        )
        statusTextView?.setShadowLayer(
            if (prefs.opacity < 45) 4f else 1.5f,
            0f,
            1f,
            if (isSurfaceLight) 0x88FFFFFF.toInt() else 0xAA000000.toInt()
        )

        val shouldPulseDot = state.isRecording && !state.isRecPaused
        if (shouldPulseDot) {
            statusDotView?.visibility = View.VISIBLE
            if (!isDotAnimating) {
                val pulse = AlphaAnimation(1f, 0.25f).apply {
                    duration = 700L
                    repeatCount = Animation.INFINITE
                    repeatMode = Animation.REVERSE
                }
                statusDotView?.startAnimation(pulse)
                isDotAnimating = true
            }
        } else {
            if (isDotAnimating) {
                statusDotView?.clearAnimation()
                isDotAnimating = false
            }
            statusDotView?.visibility = View.GONE
        }

        // Tint top action icons
        tintIcon(openAppIcon, chromeColor)
        tintIcon(closeIcon, chromeColor)

        // Update digits font + weight only when changed
        if (lastAppliedFontKey != prefs.digitFont || lastAppliedWeight != prefs.digitWeight) {
            lastAppliedFontKey = prefs.digitFont
            lastAppliedWeight = prefs.digitWeight
            val fontRes = fontResFor(DigitFontOption.fromKey(prefs.digitFont))
            val baseTypeface = runCatching { ResourcesCompat.getFont(this, fontRes) }.getOrNull()
                ?: Typeface.DEFAULT
            val styled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(baseTypeface, prefs.digitWeight, false)
            } else {
                val style = if (prefs.digitWeight >= 600) Typeface.BOLD else Typeface.NORMAL
                Typeface.create(baseTypeface, style)
            }
            digitsTextView?.typeface = styled
        }

        digitsTextView?.text = CronoFormat.formatMmSs(state.elapsedMs)
        digitsTextView?.setTextColor(digitColor)
        // High-contrast legibility shadow even at 5% opacity
        val shadowColor = if (isDigitLight) 0xCC000000.toInt() else 0xCCFFFFFF.toInt()
        val shadowRadius = if (prefs.opacity < 45) 10f * density * 0.45f else 4f
        digitsTextView?.setShadowLayer(shadowRadius, 0f, 1.5f, shadowColor)

        // Record circle styling
        val recBgColor = if (state.isRecording) 0xFFDC2626.toInt() else 0xFFEF4444.toInt()
        recButtonFrame?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(recBgColor)
            setStroke((1.5f * density).roundToInt(), Color.argb(60, 255, 255, 255))
        }
        val inner = recInnerShape
        if (inner != null) {
            if (state.isRecording) {
                // Solid white square (■) while recording
                inner.layoutParams = FrameLayout.LayoutParams(
                    (11 * density).roundToInt(),
                    (11 * density).roundToInt(),
                    Gravity.CENTER
                )
                inner.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 2.5f * density
                    setColor(Color.WHITE)
                }
            } else {
                // Clean inner solid red dot
                inner.layoutParams = FrameLayout.LayoutParams(
                    (12 * density).roundToInt(),
                    (12 * density).roundToInt(),
                    Gravity.CENTER
                )
                inner.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFFDC2626.toInt())
                }
            }
        }

        (recButtonFrame?.parent as? View)?.contentDescription = getString(
            if (state.isRecording) R.string.action_stop else R.string.action_record
        )

        // Play / Pause high-contrast circular button
        val playBg = if (isSurfaceLight) 0xFF0F172A.toInt() else 0xFFFFFFFF.toInt()
        val playFg = if (isSurfaceLight) 0xFFFFFFFF.toInt() else 0xFF0F172A.toInt()
        playPauseFrame?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(playBg)
        }
        playPauseIcon?.setImageResource(
            if (state.isRunning) R.drawable.ic_overlay_pause else R.drawable.ic_overlay_play
        )
        tintIcon(playPauseIcon, playFg)
        (playPauseFrame?.parent as? View)?.contentDescription = getString(
            when {
                state.isRunning -> R.string.action_pause
                state.elapsedMs > 0L -> R.string.action_resume
                else -> R.string.action_start
            }
        )

        // Reset button visibility strictly when elapsedMs > 0 || isRunning || isRecording
        resetFrame?.visibility = if (state.hasActivity) View.VISIBLE else View.GONE
        val resetCircle = resetFrame?.getChildAt(0)
        resetCircle?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (isSurfaceLight) 0x220F172A else 0x2AFFFFFF)
            setStroke((1f * density).roundToInt(), borderColor)
        }
        tintIcon(resetIcon, chromeColor)
    }

    private fun tintIcon(iv: ImageView?, color: Int) {
        val drawable = iv?.drawable?.mutate() ?: return
        DrawableCompat.setTint(drawable, color)
        iv.setImageDrawable(drawable)
    }

    private fun fontResFor(option: DigitFontOption): Int = when (option) {
        DigitFontOption.OUTFIT -> R.font.outfit
        DigitFontOption.OSWALD -> R.font.oswald
        DigitFontOption.SORA -> R.font.sora
        DigitFontOption.DM_SANS -> R.font.dm_sans
        DigitFontOption.IBM_PLEX_MONO -> R.font.ibm_plex_mono
    }

    private fun removeOverlayView() {
        statusDotView?.clearAnimation()
        isDotAnimating = false
        lastAppliedBgSignature = ""
        lastAppliedFontKey = null
        lastAppliedWeight = -1
        overlayView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        overlayView = null
        layoutParams = null
        isOverlayAttached = false
        engine.setOverlayVisible(false)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val v = overlayView ?: return
        val lp = layoutParams ?: return
        val dm = resources.displayMetrics
        val viewW = v.width.takeIf { it > 0 } ?: (224 * dm.density).roundToInt()
        val viewH = v.height.takeIf { it > 0 } ?: (128 * dm.density).roundToInt()
        lp.x = lp.x.coerceIn(0, (dm.widthPixels - viewW).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(0, (dm.heightPixels - viewH).coerceAtLeast(0))
        runCatching { windowManager.updateViewLayout(v, lp) }
    }

    override fun onDestroy() {
        removeOverlayView()
        if (isForegroundActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 4102

        const val ACTION_SHOW_OVERLAY = "com.example.cronolog.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.example.cronolog.HIDE_OVERLAY"
        const val ACTION_START_RECORDING_FGS = "com.example.cronolog.START_RECORDING_FGS"
        const val ACTION_TOGGLE_TIMER = "com.example.cronolog.TOGGLE_TIMER"
        const val ACTION_TOGGLE_RECORD = "com.example.cronolog.TOGGLE_RECORD"
        const val ACTION_TOGGLE_REC_PAUSE = "com.example.cronolog.TOGGLE_REC_PAUSE"
        const val ACTION_ADD_LAP = "com.example.cronolog.ADD_LAP"
        const val ACTION_STOP_RECORDING = "com.example.cronolog.STOP_RECORDING"
        const val ACTION_RESET = "com.example.cronolog.RESET"

        const val EXTRA_REQUEST_MIC = "extra_request_mic"

        fun showOverlay(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_SHOW_OVERLAY
            }
            context.startService(intent)
        }

        fun hideOverlay(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_HIDE_OVERLAY
            }
            context.startService(intent)
        }

        fun startRecordingForeground(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                action = ACTION_START_RECORDING_FGS
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
