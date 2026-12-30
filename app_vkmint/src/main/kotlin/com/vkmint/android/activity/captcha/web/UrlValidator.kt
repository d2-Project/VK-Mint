package com.vkmint.android.activity.captcha.web

import android.net.Uri
import android.view.View
import androidx.core.net.toUri

internal class UrlValidator(private val isHitmanChallenge: Boolean, private val startUrl: String) {

    /**
     * @return `true` to cancel the current load, otherwise return `false`.
     * @see android.webkit.WebViewClient.shouldOverrideUrlLoading
     */
    fun shouldOverrideUrlLoading(view: View?, url: Uri?): Boolean {
        if (url == null) {
            return true
        }
        val target = url.toString()
        val startHost = startUrl.toUri().host
        // Внутри капчи (включая hitman-редиректы) остаёмся на её домене
        if (target.startsWith(startUrl) || (startHost != null && url.host == startHost)) {
            return false
        }
        // Не уводим капчу в стороннее приложение или браузер, иначе она пропадает с экрана
        return true
    }
}
