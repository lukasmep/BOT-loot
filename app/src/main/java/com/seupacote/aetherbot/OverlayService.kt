package com.seupacote.aetherbot

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var hudView: View? = null
    private var webView: WebView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val loopBot = object : Runnable {
        override fun run() {
            if (BotConfig.botAtivo) {
                if (BotConfig.curaAtiva) {
                    Log.d("AetherBot", "Cura ativa -> limite HP: ${BotConfig.hpPorcentagem}%")
                }
                if (BotConfig.loteAtivo) {
                    Log.d("AetherBot", "Coleta ativa -> raridades: ${BotConfig.raridadesSelecionadas}")
                }
                if (BotConfig.autoHuntAtivo) {
                    Log.d("AetherBot", "Auto Hunt ativo -> mapa: ${BotConfig.mapaSelecionado}")
                }
            }
            val intervalo = BotConfig.delayMs.coerceIn(100, 5000).toLong()
            mainHandler.postDelayed(this, intervalo)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        iniciarForeground()
        criarOverlay()
        mainHandler.post(loopBot)
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun criarOverlay() {
        val wv = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            setBackgroundColor(0x00000000)
            webViewClient = WebViewClient()

            addJavascriptInterface(
                BotJsBridge(
                    onFecharHud = {
                        mainHandler.post { stopSelf() }
                    },
                    onStatusMudou = { ativo ->
                        Log.d("AetherBot", "Estado do bot alterado para: $ativo")
                    }
                ),
                "AndroidBridge"
            )

            loadUrl("file:///android_asset/hud.html")
        }

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 140
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        wv.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(wv, params)
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        webView = wv
        hudView = wv
        windowManager.addView(wv, params)
    }

    private fun iniciarForeground() {
        val channelId = "aetherbot_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                channelId,
                "AetherBot Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(canal)
        }

        val notificacao: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AetherBot ativo")
            .setContentText("HUD flutuante em execução")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()

        startForeground(1001, notificacao)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(loopBot)
        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        webView?.destroy()
        hudView = null
        webView = null
        super.onDestroy()
    }
}
