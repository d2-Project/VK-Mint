package com.vkmint.android.activity.captcha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VKCaptchaTest {
    @Test
    fun resultSetter_clearsListenersAfterSuccessErrorAndCancel() {
        var successCalls = 0
        var errorCalls = 0
        var cancelCalls = 0

        VKCaptcha.captchaListener = object : VKCaptchaResultListener {
            override fun onResult(result: VKCaptchaResult) {
                if (result.token != null) successCalls++ else errorCalls++
            }

            override fun onUserCancel() {
                cancelCalls++
            }
        }
        VKCaptcha.challengeListener = object : com.vkmint.android.activity.captcha.challenge.VKChallengeResultListener {
            override fun onResult(result: VKCaptchaResult) {}
            override fun onUserCancel() {}
        }

        result = VKCaptchaState.Success(VKCaptchaResult(token = "tok", error = null, domain = null))
        assertEquals(1, successCalls)
        assertNull(VKCaptcha.captchaListener)
        assertNull(VKCaptcha.challengeListener)

        VKCaptcha.captchaListener = object : VKCaptchaResultListener {
            override fun onResult(result: VKCaptchaResult) {
                errorCalls++
            }

            override fun onUserCancel() {}
        }
        result = VKCaptchaState.Error(VKCaptchaError.NetworkError("offline"))
        assertEquals(1, errorCalls)
        assertNull(VKCaptcha.captchaListener)

        VKCaptcha.captchaListener = object : VKCaptchaResultListener {
            override fun onResult(result: VKCaptchaResult) {}
            override fun onUserCancel() {
                cancelCalls++
            }
        }
        result = VKCaptchaState.CancelledByClient
        assertEquals(1, cancelCalls)
        assertNull(VKCaptcha.captchaListener)
    }
}
