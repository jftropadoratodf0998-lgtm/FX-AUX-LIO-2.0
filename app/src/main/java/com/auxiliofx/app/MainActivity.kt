package com.auxiliofx.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView

    private val projectionRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                toast(ScreenRecorder.start(this, result.resultCode, data))
            } else {
                toast("Gravação não autorizada")
            }
        }

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgentString + " AuxilioFXApp/2.0"
        }

        web.webChromeClient = WebChromeClient()
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "AndroidFx")
        web.loadUrl("https://auxilio-fx-pro.base44.app")

        ShizukuBridge.init(this)
        askPermissions()
    }

    // Pede de uma vez as permissões que o app usa (notificação, microfone e sobreposição).
    private fun askPermissions() {
        val wanted = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            wanted.add(Manifest.permission.RECORD_AUDIO)
        }
        if (wanted.isNotEmpty()) permissionRequest.launch(wanted.toTypedArray())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            toast("Autorize sobrepor outros apps para o painel flutuante aparecer no jogo")
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + packageName)
                    )
                )
            }
        }
    }

    private fun toast(message: String) = runOnUiThread {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun startOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) return
        runCatching {
            ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java))
        }
    }

    @Deprecated("Compatibilidade com versões antigas do Android")
    override fun onBackPressed() {
        if (this::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    inner class Bridge {

        @JavascriptInterface
        fun platform(): String = "android"

        @JavascriptInterface
        fun overlay(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                runOnUiThread {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + packageName)
                        )
                    )
                }
                return false
            }
            startOverlay()
            return true
        }

        @JavascriptInterface
        fun stopOverlay() {
            runCatching { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }

        @JavascriptInterface
        fun shizukuStatus(): String = ShizukuBridge.status()

        @JavascriptInterface
        fun requestShizuku(): Boolean = ShizukuBridge.request(this@MainActivity)

        @JavascriptInterface
        fun runCommand(command: String): String = ShizukuBridge.run(command)

        @JavascriptInterface
        fun boostSensi(): String = ShizukuBridge.run(FxCommands.boostSensi())

        @JavascriptInterface
        fun optimize(): String = ShizukuBridge.run(FxCommands.performance())

        // Gravação de tela: o Android exige autorização do usuário a cada partida.
        @JavascriptInterface
        fun recordStart(): String {
            if (ScreenRecorder.isRecording()) return "recording"
            startOverlay()
            runOnUiThread {
                val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                runCatching { projectionRequest.launch(manager.createScreenCaptureIntent()) }
            }
            return "requesting"
        }

        @JavascriptInterface
        fun recordStop(): String = ScreenRecorder.stop()

        @JavascriptInterface
        fun recordStatus(): String = if (ScreenRecorder.isRecording()) "recording" else "idle"

        @JavascriptInterface
        fun keepAwake(on: Boolean) {
            runOnUiThread {
                if (on) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        @JavascriptInterface
        fun openGame(): Boolean {
            val launcher = packageManager.getLaunchIntentForPackage(FxCommands.PACKAGE_FF)
                ?: packageManager.getLaunchIntentForPackage(FxCommands.PACKAGE_FF_MAX)
                ?: return false
            launcher.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launcher)
            return true
        }
    }
}
