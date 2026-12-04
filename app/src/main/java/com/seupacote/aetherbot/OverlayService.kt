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
    private var passoAtual: Int = 0

    private val loopBot = object : Runnable {
        override fun run() {
            if (!BotConfig.botAtivo) {
                passoAtual = 0
                mainHandler.postDelayed(this, 400L)
                return
            }

            if (TouchAccessibilityService.instance == null) {
                Log.w("AetherBot", "TouchAccessibilityService inativo. Ative em Configurações -> Acessibilidade.")
            }

            if (BotConfig.curaAtiva) {
                Log.d("AetherBot", "Cura ativa -> limite HP: ${BotConfig.hpPorcentagem}%")
            }
            if (BotConfig.loteAtivo) {
                Log.d("AetherBot", "Coleta ativa -> raridades: ${BotConfig.raridadesSelecionadas}")
            }

            var proximoDelay = BotConfig.delayMs.coerceIn(250, 5000).toLong()

            if (BotConfig.autoHuntAtivo) {
                when (passoAtual) {
                    0 -> {
                        // Passo 1: clica no botao CACAR (ajuste X e Y conforme sua tela)
                        val ok = TouchAccessibilityService.clicar(540f, 1950f)
                        Log.d("AetherBot", "Passo 0 (CACAR) -> enviado=$ok")
                        passoAtual = 1
                        proximoDelay = 900L
                    }
                    1 -> {
                        // Passo 2: clica no mapa escolhido (ex.: Esgotos de Karthul)
                        val (mx, my) = coordenadaDoMapa(BotConfig.mapaSelecionado)
                        val ok = TouchAccessibilityService.clicar(mx, my)
                        Log.d("AetherBot", "Passo 1 (Mapa=${BotConfig.mapaSelecionado}) -> ($mx, $my) enviado=$ok")
                        passoAtual = 2
                        proximoDelay = 900L
                    }
                    else -> {
                        // Passo 3: clica no botao de confirmar / iniciar cacada
                        val ok = TouchAccessibilityService.clicar(540f, 1500f)
                        Log.d("AetherBot", "Passo 2 (Iniciar cacada) -> enviado=$ok")
                        passoAtual = 0
                        proximoDelay = 3000L
                    }
                }
            } else {
                passoAtual = 0
            }

            mainHandler.postDelayed(this, proximoDelay)
        }
    }

    private fun coordenadaDoMapa(mapa: String): Pair<Float, Float> {
        return when (mapa) {
            "Esgotos de Karthul" -> Pair(540f, 1100f)
            "Ruinas Antigas" -> Pair(540f, 1250f)
            "Caverna Sombria" -> Pair(540f, 1400f)
            else -> Pair(540f, 1100f)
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
                        mainHandler.post {
                            if (!ativo) {
                                passoAtual = 0
                            }
                        }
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
        passoAtual = 0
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
