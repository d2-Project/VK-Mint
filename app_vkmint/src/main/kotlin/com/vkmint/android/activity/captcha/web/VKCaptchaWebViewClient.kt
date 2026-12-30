package com.vkmint.android.activity.captcha.web

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebViewClientCompat

@SuppressLint("MissingOnRenderProcessGone")
internal class VKCaptchaWebViewClient(
    private val onPageLoaded: () -> Unit,
    private val onRendererCrashed: () -> Unit,
    private val isHitmanChallenge: Boolean = false,
    private val startUrl: String,
) : WebViewClientCompat() {

    private val urlValidator by lazy(LazyThreadSafetyMode.NONE) {
        UrlValidator(isHitmanChallenge, startUrl)
    }

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?
    ): Boolean {
        Log.w(VKCaptchaJSInterface.VK_CAPTCHA_WEB_VIEW, "WebView renderer crashed, recreating")
        onRendererCrashed.invoke()
        return true
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        onPageLoaded.invoke()
        super.onPageStarted(view, url, favicon)
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceErrorCompat
    ) {
        // Ошибки загрузки отдельных ресурсов не должны закрывать капчу
        Log.w(
            VKCaptchaJSInterface.VK_CAPTCHA_WEB_VIEW,
            "Resource load error (ignored): ${request.url}"
        )
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse
    ) {
        // HTTP-ошибки не закрывают окно капчи, пока пользователь её не пройдёт
        Log.w(
            VKCaptchaJSInterface.VK_CAPTCHA_WEB_VIEW,
            "HTTP error (ignored): ${errorResponse.statusCode} ${request.url}"
        )
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
        urlValidator.shouldOverrideUrlLoading(view, request.url)
}
