package com.vkmint.android.activity.captcha.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.vkmint.android.R
import com.vkmint.android.activity.captcha.VKCaptcha
import com.vkmint.android.activity.captcha.VK_CAPTCHA_CHALLENGE_DOMAIN_URL_KEY
import com.vkmint.android.activity.captcha.VK_CAPTCHA_URL_KEY
import com.vkmint.android.activity.captcha.di.DI.Companion.di
import com.vkmint.android.activity.captcha.sensors.HandlerThreadProvider
import com.vkmint.android.activity.captcha.sensors.model.SensorsData
import com.vkmint.android.activity.captcha.sensors.model.toJson
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CancelableJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.delayTaskFlow
import com.vkmint.common.util.coroutines.CoroutinesUtils.toMain
import com.vkmint.common.view.natives.animation.ThorVGLottieView
import org.json.JSONObject
import kotlin.math.max

internal val webViewProvider by lazy {
    HandlerThreadProvider("vk-webview-thread")
}

internal class VKCaptchaWebViewActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var mLoadingProgressBar: ThorVGLottieView

    private var mLoadingProgressBarDispose = CancelableJob()
    private var mLoadingProgressBarLoaded = false

    private val urlDecorator by lazy { UrlDecorator(resources.configuration) }
    private val webViewHandler = Handler(webViewProvider.provide().looper)

    private val domain by lazy { intent.getStringExtra(VK_CAPTCHA_CHALLENGE_DOMAIN_URL_KEY) }
    private val isHitmanChallenge by lazy { domain != null }
    private var currentUrl: String? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Utils.updateActivityContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra(VK_CAPTCHA_URL_KEY)
        if (url.isNullOrEmpty()) {
            finish()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            setTranslucent(true)
        }
        window.setBackgroundDrawableResource(R.color.transparent)
        setContentView(R.layout.activity_vkcaptcha)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                VKCaptcha.closeCaptcha()
                finishActivity()
            }
        })

        actionBar?.hide()

        webView = findViewById(R.id.webview)
        mLoadingProgressBar = findViewById(R.id.loading_progress_bar)
        currentUrl = url
        setupWebView(url)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.item_root)) { v, windowInsets ->
            val insets =
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val imeFixedBottom =
                if (windowInsets.isVisible(WindowInsetsCompat.Type.ime())) max(
                    windowInsets.getInsets(
                        WindowInsetsCompat.Type.ime()
                    ).bottom, insets.bottom
                ) else insets.bottom
            v.setPadding(
                insets.left, insets.top,
                insets.right,
                imeFixedBottom
            )
            WindowInsetsCompat.CONSUMED
        }

        Utils.applyEdgeToEdgeActivity(this)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val url = intent.getStringExtra(VK_CAPTCHA_URL_KEY)
        if (url.isNullOrEmpty()) return
        currentUrl = url
        setupWebView(url)
    }

    fun displayLoading(loading: Boolean) {
        mLoadingProgressBarDispose.cancel()
        if (loading) {
            mLoadingProgressBarDispose += delayTaskFlow(300).toMain {
                mLoadingProgressBarLoaded = true
                mLoadingProgressBar.visibility = View.VISIBLE
                mLoadingProgressBar.fromRes(
                    com.vkmint.common.R.raw.loading,
                    intArrayOf(
                        0x000000,
                        Color.WHITE,
                        0x777777,
                        Color.WHITE
                    )
                )
                mLoadingProgressBar.startAnimation()
            }
        } else if (mLoadingProgressBarLoaded) {
            mLoadingProgressBarLoaded = false
            mLoadingProgressBar.visibility = View.GONE
            mLoadingProgressBar.releaseAnimation()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(url: String) {
        webView.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            addJavascriptInterface(
                VKCaptchaJSInterface(
                    handler = webViewHandler,
                    onClose = { finishActivity() },
                    onDataUpdate = ::sendVKCaptchaListenSensorsChangedEvent,
                    sensorsDataRepository = di.sensorsDataRepository,
                    domain = domain
                ),
                VKCaptchaJSInterface.VK_CAPTCHA_JS_INTERFACE
            )
            setBackgroundColor(Color.TRANSPARENT)
            webViewClient = VKCaptchaWebViewClient(
                onPageLoaded = {
                    displayLoading(false)
                    webView.visibility = View.VISIBLE
                },
                onRendererCrashed = { recreateWebView() },
                isHitmanChallenge = isHitmanChallenge,
                startUrl = url
            )
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        displayLoading(true)
        val newUrl = prepareUrl(url)
        webView.loadUrl(newUrl)
    }

    private fun recreateWebView() {
        val url = currentUrl ?: return
        val root = findViewById<ViewGroup>(R.id.item_root) ?: return
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val old = webView
            old.stopLoading()
            old.removeJavascriptInterface(VKCaptchaJSInterface.VK_CAPTCHA_JS_INTERFACE)
            root.removeView(old)
            old.removeAllViews()
            old.destroy()
            webView = WebView(this).apply {
                id = R.id.webview
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(webView, 0)
            setupWebView(url)
        }
    }

    private fun sendVKCaptchaListenSensorsChangedEvent(data: SensorsData) {
        if (isFinishing || isDestroyed || !::webView.isInitialized) {
            return
        }
        val result = JSONObject().apply {
            put("detail", data.toJson())
        }
        webView.loadUrl("javascript:window.dispatchEvent(new CustomEvent('VKCaptchaListenSensorsChanged', ${result}))")
    }

    private fun prepareUrl(url: String): String {
        return urlDecorator.addScheme(url)
    }

    internal fun finishActivity() {
        this.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                R.anim.fragment_enter,
                R.anim.fragment_exit
            )
        } else {
            @Suppress("deprecation")
            overridePendingTransition(R.anim.fragment_enter, R.anim.fragment_exit)
        }
    }

    override fun onDestroy() {
        webViewHandler.removeCallbacksAndMessages(null)
        di.sensorsDataRepository.stopListening()
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.removeJavascriptInterface(VKCaptchaJSInterface.VK_CAPTCHA_JS_INTERFACE)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeAllViews()
            webView.destroy()
        }
        mLoadingProgressBarDispose.cancel()
        webViewProvider.release()
        super.onDestroy()
    }
}