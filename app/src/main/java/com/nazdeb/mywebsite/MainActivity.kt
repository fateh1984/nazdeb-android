package com.nazdeb.mywebsite

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var progress: ProgressBar
    private lateinit var offlineBox: LinearLayout
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var cameraUri: Uri? = null
    private val startUrl = "https://nazdeb.com/"
    private val mainHost: String? = try { Uri.parse(startUrl).host?.lowercase() } catch (e: Exception) { null }
    private val openExternal = false

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    private val fileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        var results: Array<Uri>? = null
        if (res.resultCode == RESULT_OK) {
            val data = res.data
            if (data?.clipData != null) {
                val n = data.clipData!!.itemCount
                results = Array(n) { i -> data.clipData!!.getItemAt(i).uri }
            } else if (data?.data != null) { results = arrayOf(data.data!!)
            } else if (cameraUri != null) { results = arrayOf(cameraUri!!) }
        }
        fileCallback?.onReceiveValue(results)
        fileCallback = null; cameraUri = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        // keep-screen-on disabled
        supportActionBar?.title = "Nazdeb"
        supportActionBar?.show()
        webView = findViewById(R.id.webView)
        swipe = findViewById(R.id.swipe)
        progress = findViewById(R.id.progress)
        offlineBox = findViewById(R.id.offlineBox)
        findViewById<View>(R.id.retryBtn).setOnClickListener { offlineBox.visibility = View.GONE; webView.reload() }
        val bottom: BottomNavigationView = findViewById(R.id.bottomNav)
        bottom.visibility = View.GONE
        // no ads
        val ws: WebSettings = webView.settings
        ws.javaScriptEnabled = true
        ws.domStorageEnabled = true
        ws.databaseEnabled = true
        ws.mediaPlaybackRequiresUserGesture = false
        ws.allowFileAccess = true
        ws.allowContentAccess = true
        ws.setSupportZoom(false)
        ws.loadWithOverviewMode = true
        ws.useWideViewPort = true
        ws.cacheMode = WebSettings.LOAD_DEFAULT
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        // default user-agent
        CookieManager.getInstance().setAcceptCookie(true)
        if (Build.VERSION.SDK_INT >= 21) CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        WebView.setWebContentsDebuggingEnabled(false)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val url = req.url.toString()
                val scheme = req.url.scheme?.lowercase()
                if (scheme == "tel" || scheme == "mailto" || scheme == "sms" || scheme == "intent") {
                    try { startActivity(Intent(Intent.ACTION_VIEW, req.url)) } catch (e: ActivityNotFoundException) {}
                    return true
                }
                if (openExternal) {
                    val h = req.url.host?.lowercase()
                    if (h != null && h != mainHost && !h.endsWith("." + (mainHost ?: ""))) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) {}
                        return true
                    }
                }
                return false
            }
            override fun onPageStarted(view: WebView, url: String, fav: Bitmap?) {
                progress.visibility = View.VISIBLE
                offlineBox.visibility = View.GONE
            }
            override fun onPageFinished(view: WebView, url: String) { progress.visibility = View.GONE; swipe.isRefreshing = false }
            override fun onReceivedError(view: WebView, req: WebResourceRequest, err: WebResourceError) {
                if (req.isForMainFrame) { swipe.isRefreshing = false; progress.visibility = View.GONE; offlineBox.visibility = View.VISIBLE }
            }
            override fun onReceivedSslError(view: WebView, h: SslErrorHandler, e: SslError) { h.cancel() }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) { if (true) { progress.visibility = if (p >= 100) View.GONE else View.VISIBLE; progress.progress = p } }
            override fun onShowFileChooser(w: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                
                fileCallback?.onReceiveValue(null); fileCallback = cb
                try {
                    val cam = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    if (cam.resolveActivity(packageManager) != null) {
                        val f = File(cacheDir, "IMG_" + SimpleDateFormat("yyyyMMdd_HHmmss").format(Date()) + ".jpg")
                        cameraUri = FileProvider.getUriForFile(this@MainActivity, "com.nazdeb.mywebsite.fileprovider", f)
                        cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri)
                        cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    } else cameraUri = null
                    val content = Intent(Intent.ACTION_GET_CONTENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true) }
                    val chooser = Intent(Intent.ACTION_CHOOSER).apply { putExtra(Intent.EXTRA_INTENT, content); if (cameraUri != null) putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(cam)) }
                    fileLauncher.launch(chooser)
                } catch (e: Exception) { fileCallback = null; return false }
                return true
            }
            override fun onGeolocationPermissionsShowPrompt(origin: String, cb: GeolocationPermissions.Callback) {
                cb.invoke(origin, true, false)
            }
        }
        webView.setDownloadListener(DownloadListener { url, ua, cd, mime, len ->
            try {
                val req = DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mime)
                req.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url))
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, android.webkit.URLUtil.guessFileName(url, cd, mime))
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                Toast.makeText(this, "Downloading…", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show() }
        })
        swipe.setOnRefreshListener { webView.reload() }
        requestNeededPermissions()
        val deep: Uri? = intent?.data
        webView.loadUrl(if (deep != null && deep.scheme == "https") deep.toString() else startUrl)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (webView.canGoBack()) webView.goBack() else finish() }
        })
    }
    private fun requestNeededPermissions() {
        val need = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT < 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) ActivityCompat.requestPermissions(this, need.toArray(arrayOf()), 1001)
    }
    private fun tabIcon(i: Int): Int = when (i % 5) {
        0 -> android.R.drawable.ic_menu_view
        1 -> android.R.drawable.ic_menu_search
        2 -> android.R.drawable.ic_menu_share
        3 -> android.R.drawable.ic_menu_info_details
        else -> android.R.drawable.ic_menu_send
    }
    override fun onPause() { super.onPause(); try { webView.onPause() } catch (e: Exception) {} }
    override fun onResume() { super.onResume(); try { webView.onResume() } catch (e: Exception) {} }
}
