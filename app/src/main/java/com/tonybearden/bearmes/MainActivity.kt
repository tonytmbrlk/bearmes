package com.tonybearden.bearmes

import android.Manifest
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.concurrent.Executors

class MainActivity : androidx.activity.ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("bearmes", MODE_PRIVATE) }
    private var webView: WebView? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: PermissionRequest? = null
    private val verifierExecutor = Executors.newSingleThreadExecutor()

    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = fileCallback ?: return@registerForActivityResult
        callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        fileCallback = null
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val request = pendingWebPermission ?: return@registerForActivityResult
        val grants = mutableListOf<String>()
        if (results[Manifest.permission.RECORD_AUDIO] == true) grants += PermissionRequest.RESOURCE_AUDIO_CAPTURE
        if (results[Manifest.permission.CAMERA] == true) grants += PermissionRequest.RESOURCE_VIDEO_CAPTURE
        if (grants.isNotEmpty()) request.grant(grants.toTypedArray()) else request.deny()
        pendingWebPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })
        val savedUrl = prefs.getString(KEY_SERVER_URL, null)
        if (savedUrl == null) showConfiguration() else showWeb(savedUrl)
    }

    private fun showConfiguration(currentValue: String = prefs.getString(KEY_SERVER_URL, "") ?: "") {
        destroyWebView()
        val dark = isDarkMode()
        val root = verticalLayout().apply {
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        val title = TextView(this).apply {
            text = "Connect Bearmes"
            textSize = 28f
            gravity = Gravity.CENTER
        }
        val help = TextView(this).apply {
            text = "Enter the complete Hermes server URL, including http:// or https:// and any custom port."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(20))
        }
        val input = EditText(this).apply {
            hint = "https://bearclaw.example.ts.net:9120"
            setText(currentValue)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        val connect = Button(this).apply {
            text = "Connect"
        }
        val verificationProgress = ProgressBar(this).apply { visibility = View.GONE }
        val verificationStatus = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 14f
        }
        connect.setOnClickListener {
            validateAndSave(input.text.toString(), connect, verificationProgress, verificationStatus)
        }
        root.addView(title, matchWrap())
        root.addView(help, matchWrap())
        root.addView(input, matchWrap())
        root.addView(connect, matchWrap(top = 16))
        root.addView(verificationProgress, matchWrap(top = 8))
        root.addView(verificationStatus, matchWrap(top = 8))
        root.setBackgroundColor(if (dark) Color.rgb(18, 18, 18) else Color.WHITE)
        applySafeInsets(root, dp(28), dp(28), dp(28), dp(28))
        setContentView(root)
        input.requestFocus()
    }

    private fun validateAndSave(raw: String, button: Button, progress: ProgressBar, status: TextView) {
        val normalized = raw.trim().trimEnd('/')
        val uri = try { URI(normalized) } catch (_: Exception) { null }
        if (uri == null || uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank() ||
            uri.userInfo != null || uri.query != null || uri.fragment != null
        ) {
            toast("Enter a complete HTTP or HTTPS server URL.")
            return
        }
        if (uri.scheme == "http") {
            AlertDialog.Builder(this)
                .setTitle("Trust this HTTP server?")
                .setMessage("HTTP traffic is not encrypted. Bearmes will allow cleartext only for ${uri.host} because you explicitly configured it. Microphone access normally requires HTTPS.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Trust and check") { _, _ -> verifyAndSave(normalized, button, progress, status) }
                .show()
        } else {
            verifyAndSave(normalized, button, progress, status)
        }
    }

    private fun verifyAndSave(url: String, button: Button, progress: ProgressBar, status: TextView) {
        button.isEnabled = false
        progress.visibility = View.VISIBLE
        status.text = "Checking for a Hermes server…"
        verifierExecutor.execute {
            val result = HermesServerVerifier.verify(url)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                button.isEnabled = true
                progress.visibility = View.GONE
                if (result.isHermes) {
                    status.text = "Hermes ${result.version ?: "server"} verified"
                    saveAndOpen(url)
                } else {
                    status.text = "Not a verified Hermes server: ${result.detail}"
                }
            }
        }
    }

    private fun saveAndOpen(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url).apply()
        showWeb(url)
    }

    private fun showWeb(url: String) {
        destroyWebView()
        val container = android.widget.FrameLayout(this)
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        val progressParams = android.widget.FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER)
        val view = WebView(this).also { webView = it }
        val appMenu = TextView(this).apply {
            text = "⋮"
            textSize = 24f
            gravity = Gravity.CENTER
            contentDescription = "Bearmes menu"
            elevation = dp(6).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(dp(14f), dp(14f), 0f, 0f, 0f, 0f, dp(14f), dp(14f))
                setColor(if (isDarkMode()) 0xCC292731.toInt() else 0xDDF2F0F7.toInt())
            }
            setOnClickListener { showAppMenu(this, url) }
        }
        configureWebView(view, url, progress)
        container.addView(view, android.widget.FrameLayout.LayoutParams(-1, -1))
        container.addView(progress, progressParams)
        container.addView(
            appMenu,
            android.widget.FrameLayout.LayoutParams(dp(34), dp(52), Gravity.END or Gravity.CENTER_VERTICAL)
        )
        applySafeInsets(container)
        setContentView(container)
        view.loadUrl(url)
    }

    private fun configureWebView(view: WebView, configuredUrl: String, progress: ProgressBar) {
        val trusted = URI(configuredUrl)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        view.setBackgroundColor(Color.TRANSPARENT)
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            useWideViewPort = true
            loadWithOverviewMode = false
            textZoom = 100
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            userAgentString = "$userAgentString Bearmes/1.0"
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                if (target.scheme !in setOf("http", "https")) {
                    return openExternal(target)
                }
                if (sameTrustedOrigin(target, trusted)) return false
                if (target.scheme == "http") {
                    toast("Blocked untrusted cleartext link")
                    return true
                }
                return openExternal(target)
            }

            override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse? {
                val target = request.url
                if (target.scheme == "http" && !sameTrustedHost(target, trusted)) {
                    return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun onPageFinished(v: WebView, loadedUrl: String) {
                progress.visibility = View.GONE
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) showConnectionFailure(configuredUrl, error.description.toString())
            }

            override fun onReceivedHttpError(v: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                if (request.isForMainFrame && response.statusCode >= 500) {
                    showConnectionFailure(configuredUrl, "Server returned ${response.statusCode}")
                }
            }

            override fun onReceivedSslError(v: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                showConnectionFailure(configuredUrl, "HTTPS certificate validation failed")
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    filePicker.launch(params.createIntent())
                    true
                } catch (_: Exception) {
                    fileCallback = null
                    toast("No file picker is available")
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread { handleWebPermission(request, trusted) }
            }
        }
        view.setDownloadListener(downloadListener(configuredUrl))
    }

    private fun handleWebPermission(request: PermissionRequest, trusted: URI) {
        if (!sameTrustedOrigin(request.origin, trusted)) {
            request.deny()
            return
        }
        val androidPermissions = mutableListOf<String>()
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) androidPermissions += Manifest.permission.RECORD_AUDIO
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        ) androidPermissions += Manifest.permission.CAMERA

        if (androidPermissions.isEmpty()) {
            request.grant(request.resources.filter {
                it == PermissionRequest.RESOURCE_AUDIO_CAPTURE || it == PermissionRequest.RESOURCE_VIDEO_CAPTURE
            }.toTypedArray())
        } else {
            pendingWebPermission?.deny()
            pendingWebPermission = request
            permissionLauncher.launch(androidPermissions.toTypedArray())
        }
    }

    private fun downloadListener(serverUrl: String) = DownloadListener { url, userAgent, disposition, mimeType, _ ->
        try {
            val configured = URI(serverUrl)
            val target = Uri.parse(url)
            if (target.scheme == "http" && !sameTrustedOrigin(target, configured)) {
                toast("Blocked untrusted cleartext download")
                return@DownloadListener
            }
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimeType)
                addRequestHeader("User-Agent", userAgent)
                addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                setTitle(URLUtil.guessFileName(url, disposition, mimeType))
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, disposition, mimeType))
            }
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            toast("Download started")
        } catch (_: Exception) {
            toast("Could not start download from $serverUrl")
        }
    }

    private fun showConnectionFailure(url: String, detail: String) {
        if (isFinishing || isDestroyed) return
        val root = verticalLayout().apply {
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "Can't reach Hermes"
            textSize = 26f
            gravity = Gravity.CENTER
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "$detail\n\n$url"
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(20))
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "Retry"
            setOnClickListener { showWeb(url) }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "Change Server"
            setOnClickListener { showConfiguration(url) }
        }, matchWrap(top = 8))
        applySafeInsets(root, dp(28), dp(28), dp(28), dp(28))
        setContentView(root)
    }

    private fun handleBack() {
        val view = webView
        if (view?.canGoBack() == true) {
            view.goBack()
            return
        }
        if (prefs.contains(KEY_SERVER_URL)) {
            AlertDialog.Builder(this)
                .setTitle("Bearmes")
                .setItems(arrayOf("Change server", "App settings", "Exit")) { dialog, which ->
                    when (which) {
                        0 -> showConfiguration()
                        1 -> startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                        2 -> finish()
                    }
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        } else finish()
    }

    private fun showAppMenu(anchor: View, url: String) {
        PopupMenu(this, anchor).apply {
            menu.add("Change server").setOnMenuItemClickListener {
                showConfiguration(url)
                true
            }
            menu.add("Reload Hermes").setOnMenuItemClickListener {
                webView?.reload()
                true
            }
            menu.add("App settings").setOnMenuItemClickListener {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                true
            }
            show()
        }
    }

    private fun sameTrustedOrigin(uri: Uri, trusted: URI): Boolean =
        uri.scheme.equals(trusted.scheme, true) && uri.host.equals(trusted.host, true) && effectivePort(uri) == effectivePort(trusted)

    private fun sameTrustedHost(uri: Uri, trusted: URI): Boolean = uri.host.equals(trusted.host, true)
    private fun effectivePort(uri: Uri) = if (uri.port != -1) uri.port else if (uri.scheme == "https") 443 else 80
    private fun effectivePort(uri: URI) = if (uri.port != -1) uri.port else if (uri.scheme == "https") 443 else 80

    private fun openExternal(uri: Uri): Boolean = try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        true
    } catch (_: Exception) {
        toast("No app can open this link")
        true
    }

    private fun destroyWebView() {
        webView?.apply {
            stopLoading()
            webChromeClient = null
            destroy()
        }
        webView = null
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        webView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onDestroy() {
        pendingWebPermission?.deny()
        fileCallback?.onReceiveValue(null)
        destroyWebView()
        verifierExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun verticalLayout() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun matchWrap(top: Int = 0) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun dp(value: Float) = value * resources.displayMetrics.density
    private fun applySafeInsets(
        view: View,
        baseLeft: Int = 0,
        baseTop: Int = 0,
        baseRight: Int = 0,
        baseBottom: Int = 0,
        padSystemBars: Boolean = true
    ) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
            val bars = if (padSystemBars) insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()) else null
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            target.setPadding(
                baseLeft + (bars?.left ?: 0),
                baseTop + (bars?.top ?: 0),
                baseRight + (bars?.right ?: 0),
                baseBottom + maxOf(bars?.bottom ?: 0, ime.bottom)
            )
            // The native container is the single owner of safe areas. Returning
            // the original insets would also expose them to Chromium's CSS
            // env(safe-area-inset-*), making viewport-fit=cover pages pad twice.
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(view)
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun isDarkMode() = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES

    companion object { private const val KEY_SERVER_URL = "server_url" }
}
