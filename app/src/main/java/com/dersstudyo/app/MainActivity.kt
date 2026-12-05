package com.dersstudyo.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var webView: WebView
    private lateinit var assetLoader: WebViewAssetLoader

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val pendingWebPermissionRequests = ArrayDeque<PermissionRequest>()
    private var permissionRequestInFlight = false

    @Volatile
    private var isFullscreen = false

    private data class ActiveSave(
        val uri: Uri?,
        val file: File?,
        val out: OutputStream,
        val displayName: String,
        val mimeType: String
    )

    private val activeSaves = ConcurrentHashMap<String, ActiveSave>()

    private val runtimePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permissionRequestInFlight = false
            flushPendingWebPermissions()
        }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback
            filePathCallback = null
            if (callback == null) return@registerForActivityResult

            if (result.resultCode != RESULT_OK || result.data == null) {
                callback.onReceiveValue(null)
                return@registerForActivityResult
            }

            val data = result.data!!
            val uris = mutableListOf<Uri>()
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            } else {
                data.data?.let { uris.add(it) }
            }

            callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#131615"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#131615"))
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootContainer.addView(webView)
        setContentView(rootContainer)

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { view, insets ->
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            if (isFullscreen) {
                view.setPadding(0, 0, 0, ime.bottom)
            } else {
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            }
            insets
        }

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        configureWebView()
        setupBackNavigation()
        requestStartupPermissionsIfNeeded()

        webView.loadUrl(START_URL)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url
                return !(url.host == ASSET_HOST && url.path?.startsWith("/assets/") == true)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    handleWebPermissionRequest(request)
                }
            }

            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback

                val acceptMimes = fileChooserParams.acceptTypes
                    .orEmpty()
                    .flatMap { it.split(",") }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .mapNotNull { entry ->
                        if (entry.startsWith(".")) {
                            MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(entry.removePrefix(".").lowercase())
                        } else {
                            entry
                        }
                    }
                    .distinct()

                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    if (acceptMimes.size > 1) {
                        type = "*/*"
                        putExtra(Intent.EXTRA_MIME_TYPES, acceptMimes.toTypedArray())
                    } else {
                        type = acceptMimes.firstOrNull() ?: "*/*"
                    }
                    if (fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                }

                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = null
                    Toast.makeText(
                        this@MainActivity,
                        "Dosya seçici açılamadı",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentUrl = webView.url.orEmpty()
                if (currentUrl.endsWith("/uzun.html") || currentUrl.endsWith("/shorts.html")) {
                    webView.evaluateJavascript(
                        "window.requestGoHome ? window.requestGoHome() : (location.href='./index.html');",
                        null
                    )
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun requestStartupPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (!hasPermission(Manifest.permission.CAMERA)) {
            needed.add(Manifest.permission.CAMERA)
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            !hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        ) {
            needed.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        if (needed.isNotEmpty() && !permissionRequestInFlight) {
            permissionRequestInFlight = true
            runtimePermissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun handleWebPermissionRequest(request: PermissionRequest) {
        val missingAndroidPerms = mutableListOf<String>()
        for (res in request.resources) {
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                    if (!hasPermission(Manifest.permission.CAMERA)) {
                        missingAndroidPerms.add(Manifest.permission.CAMERA)
                    }
                }
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                    if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
                        missingAndroidPerms.add(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }

        if (missingAndroidPerms.isEmpty()) {
            grantPermittedWebResources(request)
        } else {
            pendingWebPermissionRequests.addLast(request)
            if (!permissionRequestInFlight) {
                permissionRequestInFlight = true
                runtimePermissionLauncher.launch(missingAndroidPerms.distinct().toTypedArray())
            }
        }
    }

    private fun flushPendingWebPermissions() {
        var anyDenied = false
        while (pendingWebPermissionRequests.isNotEmpty()) {
            val req = pendingWebPermissionRequests.removeFirst()
            if (!grantPermittedWebResources(req)) {
                anyDenied = true
            }
        }
        if (anyDenied) {
            Toast.makeText(
                this,
                "Kamera veya mikrofon izni verilmedi. Tablet Ayarları > Uygulamalar > Ders Stüdyosu > İzinler bölümünden açabilirsiniz.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun grantPermittedWebResources(request: PermissionRequest): Boolean {
        val allowed = mutableListOf<String>()
        for (res in request.resources) {
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                    if (hasPermission(Manifest.permission.CAMERA)) allowed.add(res)
                }
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                    if (hasPermission(Manifest.permission.RECORD_AUDIO)) allowed.add(res)
                }
            }
        }
        return if (allowed.isNotEmpty()) {
            try {
                request.grant(allowed.toTypedArray())
            } catch (_: IllegalStateException) {
            }
            allowed.size == request.resources.size
        } else {
            try {
                request.deny()
            } catch (_: IllegalStateException) {
            }
            false
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun applyFullscreenUi(enable: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enable) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        ViewCompat.requestApplyInsets(rootContainer)
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
        return if (cleaned.isEmpty() || cleaned.startsWith(".")) "ders-kayit$cleaned" else cleaned
    }

    private inner class AndroidBridge {

        @JavascriptInterface
        fun beginSave(rawName: String, rawMime: String): String {
            val fileName = sanitizeFileName(rawName)
            val mimeType = rawMime.ifBlank { "application/octet-stream" }
            val token = UUID.randomUUID().toString()

            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = contentResolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: return ""
                    val rawOut = contentResolver.openOutputStream(uri) ?: run {
                        contentResolver.delete(uri, null, null)
                        return ""
                    }
                    activeSaves[token] = ActiveSave(
                        uri = uri,
                        file = null,
                        out = BufferedOutputStream(rawOut, 64 * 1024),
                        displayName = fileName,
                        mimeType = mimeType
                    )
                    token
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS
                    )
                    if (!downloadsDir.exists()) downloadsDir.mkdirs()

                    val dot = fileName.lastIndexOf('.')
                    val base = if (dot > 0) fileName.substring(0, dot) else fileName
                    val ext = if (dot > 0) fileName.substring(dot) else ""
                    var target = File(downloadsDir, fileName)
                    var index = 1
                    while (target.exists()) {
                        target = File(downloadsDir, "$base ($index)$ext")
                        index++
                    }
                    activeSaves[token] = ActiveSave(
                        uri = null,
                        file = target,
                        out = BufferedOutputStream(FileOutputStream(target), 64 * 1024),
                        displayName = target.name,
                        mimeType = mimeType
                    )
                    token
                }
            } catch (_: Exception) {
                ""
            }
        }

        @JavascriptInterface
        fun writeChunk(token: String, base64Data: String): Boolean {
            val save = activeSaves[token] ?: return false
            return try {
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                save.out.write(bytes)
                true
            } catch (_: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun finishSave(token: String): String {
            val save = activeSaves.remove(token) ?: return ""
            return try {
                save.out.flush()
                save.out.close()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && save.uri != null) {
                    val done = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    contentResolver.update(save.uri, done, null, null)

                    var finalName = save.displayName
                    contentResolver.query(
                        save.uri,
                        arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            finalName = cursor.getString(0) ?: finalName
                        }
                    }
                    finalName
                } else if (save.file != null) {
                    MediaScannerConnection.scanFile(
                        applicationContext,
                        arrayOf(save.file.absolutePath),
                        arrayOf(save.mimeType),
                        null
                    )
                    save.file.name
                } else {
                    save.displayName
                }
            } catch (_: Exception) {
                cleanupFailedSave(save)
                ""
            }
        }

        @JavascriptInterface
        fun abortSave(token: String) {
            val save = activeSaves.remove(token) ?: return
            cleanupFailedSave(save)
        }

        @JavascriptInterface
        fun setKeepScreenOn(on: Boolean) {
            runOnUiThread {
                if (on) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        @JavascriptInterface
        fun toggleFullscreen(): Boolean {
            val next = !isFullscreen
            isFullscreen = next
            runOnUiThread { applyFullscreenUi(next) }
            return next
        }
    }

    private fun cleanupFailedSave(save: ActiveSave) {
        try {
            save.out.close()
        } catch (_: Exception) {
        }
        try {
            if (save.uri != null) {
                contentResolver.delete(save.uri, null, null)
            } else {
                save.file?.delete()
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        for (key in activeSaves.keys.toList()) {
            activeSaves.remove(key)?.let { cleanupFailedSave(it) }
        }
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val ASSET_HOST = "appassets.androidplatform.net"
        private const val START_URL = "https://$ASSET_HOST/assets/index.html"
    }
}
