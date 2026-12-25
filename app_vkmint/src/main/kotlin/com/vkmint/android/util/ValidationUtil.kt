package com.vkmint.android.util

import android.annotation.SuppressLint
import androidx.core.util.PatternsCompat
import com.vkmint.common.trimmedIsNullOrEmpty

object ValidationUtil {

    @SuppressLint("RestrictedApi")
    fun isValidURL(url: String?): Boolean {
        return url != null && PatternsCompat.AUTOLINK_WEB_URL.matcher(url).find()
    }

    fun isValidIpAddress(ipv4: String?): Boolean {
        ipv4 ?: return false
        var ipv4T = ipv4
        if (ipv4.trimmedIsNullOrEmpty()) {
            return false
        }
        ipv4T = ipv4T.trim()
        val blocks = ipv4T.split(".").toTypedArray()
        if (blocks.size != 4) {
            return false
        }
        for (block in blocks) {
            try {
                val num = block.toInt()
                if (num !in 0..255) {
                    return false
                }
            } catch (_: Exception) {
                return false
            }
        }
        return true
    }
}