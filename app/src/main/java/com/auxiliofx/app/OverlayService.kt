package com.auxiliofx.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var panel: View? = null
    private var body: LinearLayout? = null
    private var recordButton: Button? = null
    private var collapsed = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        runCatching {
            startService(Intent(applicationContext, OverlayService::class.java))
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        panel?.let { view -> runCatching { windowManager.removeView(view) } }
        panel = null
        super.onDestroy()
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                7,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(7, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(7, notification)
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "fx_overlay",
                "Painel FX flutuante",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "fx_overlay")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Auxílio FX")
            .setContentText("Painel flutuante ativo sobre o jogo")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    private fun rounded(color: String, stroke: String? = null): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.cornerRadius = 30f
        drawable.setColor(Color.parseColor(color))
        if (stroke != null) drawable.setStroke(3, Color.parseColor(stroke))
        return drawable
    }

    private fun showPanel() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 24
        params.y = 140

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = rounded("#F2071022", "#2F9BFF")
        root.setPadding(22, 14, 22, 18)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val title = TextView(this)
        title.text = "AUXÍLIO FX"
        title.setTextColor(Color.parseColor("#2F9BFF"))
        title.textSize = 12f
        title.setPadding(0, 6, 0, 6)

        val minimize = TextView(this)
        minimize.text = "  –  "
        minimize.setTextColor(Color.parseColor("#9FB4D0"))
        minimize.textSize = 14f
        minimize.setPadding(10, 4, 10, 4)

        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(minimize)
        root.addView(header)

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL

        content.addView(actionButton("SENSI 100%") { ShizukuBridge.run(FxCommands.boostSensi()) })
        content.addView(actionButton("TIRA LAG") { ShizukuBridge.run(FxCommands.performance()) })

        content.addView(actionButton("ABRIR FF") { FxCommands.openGame(this); "Abrindo FF" })

        recordButton = record
        content.addView(record)

        content.addView(actionButton("ABRIR FF") { FxCommands.openGame(this) })
        content.addView(actionButton("FECHAR") { stopSelf(); "Painel fechado" })

        body = content
        root.addView(content)

        header.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (event.rawX - touchX).toInt()
                        params.y = startY + (event.rawY - touchY).toInt()
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                }
                return true
            }
        })

        minimize.setOnClickListener {
            collapsed = !collapsed
            body?.visibility = if (collapsed) View.GONE else View.VISIBLE
            minimize.text = if (collapsed) "  +  " else "  –  "
        }

        panel = root
        windowManager.addView(root, params)
    }

    private fun toggleRecording() {
        if (ScreenRecorder.isRecording()) {
            val message = ScreenRecorder.stop()
            recordButton?.text = "GRAVAR"
            toast(message)
            return
        }
        toast("Abra o Auxílio FX e toque em Gravar tela para autorizar")
    }

    private fun actionButton(label: String, action: () -> String): Button {
        val button = Button(this)
        button.text = label
        button.textSize = 11f
        button.isAllCaps = false
        button.setTextColor(Color.WHITE)
        button.background = rounded("#132A4A")
        button.setOnClickListener {
            val result = runCatching { action() }.getOrDefault("ERRO")
            toast(result.take(90))
        }
        return button
    }

    private fun toast(message: String) {
        runCatching { Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
    }
}
