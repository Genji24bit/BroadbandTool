package com.broadband.tool

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar

/**
 * 浏览器Activity - 完全代码构建UI，避免XML布局兼容问题
 * 捕获所有Throwable防止任何情况下的闪退
 */
class WebViewActivity : AppCompatActivity() {

    companion object {
        private const val ID_TOOLBAR = 10001
        private const val ID_TITLE = 10002
        private const val ID_PROGRESS = 10003
        private const val ID_WEBVIEW = 10004

        fun open(context: Context, url: String, title: String) {
            try {
                val intent = Intent(context, WebViewActivity::class.java).apply {
                    putExtra("url", url)
                    putExtra("title", title)
                }
                context.startActivity(intent)
            } catch (e: Throwable) {
                try {
                    Toast.makeText(context.applicationContext, "无法打开页面", Toast.LENGTH_SHORT).show()
                } catch (_: Throwable) {}
            }
        }
    }

    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var currentUrl: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            buildContent()
            initWebView()
            loadUrl()
        } catch (e: Throwable) {
            try { Toast.makeText(this, "浏览器启动失败", Toast.LENGTH_SHORT).show() } catch (_: Throwable) {}
            finish()
        }
    }

    private fun buildContent() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#F0F2F5"))
        }

        // Toolbar
        val toolbar = Toolbar(this).apply {
            id = ID_TOOLBAR
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                getToolbarHeight()
            )
            setBackgroundColor(Color.parseColor("#1565C0"))
            setNavigationOnClickListener { handleBack() }
        }

        val titleView = TextView(this).apply {
            id = ID_TITLE
            textSize = 18f
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            // 从Intent获取标题
            try { text = intent.getStringExtra("title") ?: "" } catch (_: Throwable) {}
        }
        toolbar.addView(titleView, Toolbar.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        root.addView(toolbar)

        // 进度条
        val progressFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(3)
            )
        }
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            id = ID_PROGRESS
            max = 100
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        progressFrame.addView(progress)
        root.addView(progressFrame)
        progressBar = progress

        // WebView
        val wv = WebView(this).apply {
            id = ID_WEBVIEW
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(wv)
        webView = wv

        // 从Intent获取URL
        try { currentUrl = intent.getStringExtra("url") ?: "" } catch (_: Throwable) {}

        setContentView(root)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun initWebView() {
        val wv = webView ?: return

        try {
            wv.settings.apply {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = false
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                domStorageEnabled = true
                databaseEnabled = true
                setSupportZoom(true)
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = userAgentString + " BroadbandTool/1.0"
                // Android O+ 安全浏览 - 关掉减少兼容问题
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = false
                }
            }
        } catch (_: Throwable) {}

        try {
            wv.webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    try { progressBar?.apply { visibility = View.VISIBLE; progress = 0 } } catch (_: Throwable) {}
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    try { progressBar?.apply { progress = 100; visibility = View.GONE } } catch (_: Throwable) {}
                    if (url != null) currentUrl = url
                }
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    try { progressBar?.visibility = View.GONE } catch (_: Throwable) {}
                }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = false
            }
        } catch (_: Throwable) {}

        try {
            wv.webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    try {
                        if (newProgress < 100) progressBar?.progress = newProgress
                        else progressBar?.visibility = View.GONE
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {}
    }

    private fun loadUrl() {
        val url = currentUrl
        if (url.isBlank()) return
        try {
            val finalUrl = when {
                url.startsWith("http://") || url.startsWith("https://") -> url
                else -> "http://$url"
            }
            webView?.loadUrl(finalUrl)
        } catch (e: Throwable) {
            try { Toast.makeText(this, "加载失败", Toast.LENGTH_SHORT).show() } catch (_: Throwable) {}
        }
    }

    private fun handleBack() {
        try {
            if (webView?.canGoBack() == true) webView?.goBack()
            else finish()
        } catch (_: Throwable) { finish() }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) { handleBack(); return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        try { webView?.onPause() } catch (_: Throwable) {}
    }

    override fun onResume() {
        super.onResume()
        try { webView?.onResume() } catch (_: Throwable) {}
    }

    override fun onDestroy() {
        try {
            webView?.stopLoading()
            webView?.removeAllViews()
            webView?.destroy()
        } catch (_: Throwable) {}
        webView = null
        super.onDestroy()
    }

    private fun getToolbarHeight(): Int {
        val attrs = intArrayOf(android.R.attr.actionBarSize)
        val ta = obtainStyledAttributes(attrs)
        val h = ta.getDimensionPixelSize(0, dpToPx(56))
        ta.recycle()
        return h
    }

    private fun dpToPx(dp: Int): Int = (resources.displayMetrics.density * dp).toInt()
}
