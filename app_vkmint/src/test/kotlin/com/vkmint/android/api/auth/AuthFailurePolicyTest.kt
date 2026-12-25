package com.vkmint.android.api.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFailurePolicyTest {
    @Test
    fun classify_prioritizesMissingSessionAndNetworkAndThrottle() {
        assertEquals(
            AuthFailurePolicy.Kind.MISSING_SESSION,
            AuthFailurePolicy.classify(
                apiCode = 14,
                oauthCode = "need_captcha",
                description = "flood control",
                missingSession = true,
                networkFailure = true
            )
        )
        assertEquals(
            AuthFailurePolicy.Kind.NETWORK,
            AuthFailurePolicy.classify(
                apiCode = 6,
                oauthCode = "too_many_requests",
                description = null,
                networkFailure = true
            )
        )
        assertEquals(
            AuthFailurePolicy.Kind.THROTTLED,
            AuthFailurePolicy.classify(apiCode = 6, oauthCode = null, description = null)
        )
        assertEquals(
            AuthFailurePolicy.Kind.THROTTLED,
            AuthFailurePolicy.classify(apiCode = null, oauthCode = null, description = null, httpCode = 429)
        )
        assertEquals(
            AuthFailurePolicy.Kind.THROTTLED,
            AuthFailurePolicy.classify(
                apiCode = null,
                oauthCode = null,
                description = "Too many auth attempts, try again later"
            )
        )
    }

    @Test
    fun classify_handlesCaptchaSidInvalidAndAuthCodes() {
        assertEquals(
            AuthFailurePolicy.Kind.CAPTCHA,
            AuthFailurePolicy.classify(apiCode = 14, oauthCode = null, description = null)
        )
        assertEquals(
            AuthFailurePolicy.Kind.SID_INVALID,
            AuthFailurePolicy.classify(
                apiCode = null,
                oauthCode = null,
                description = "validation_sid is already expired"
            )
        )
        assertEquals(
            AuthFailurePolicy.Kind.INVALID_RESPONSE,
            AuthFailurePolicy.classify(
                apiCode = null,
                oauthCode = "invalid_response",
                description = null
            )
        )
        assertEquals(
            AuthFailurePolicy.Kind.HTTP,
            AuthFailurePolicy.classify(apiCode = null, oauthCode = null, description = null, httpCode = 500)
        )
        assertEquals(
            AuthFailurePolicy.Kind.AUTHENTICATION,
            AuthFailurePolicy.classify(apiCode = 5, oauthCode = null, description = null)
        )
        assertEquals(
            AuthFailurePolicy.Kind.API,
            AuthFailurePolicy.classify(apiCode = 100, oauthCode = null, description = null)
        )
        assertEquals(
            AuthFailurePolicy.Kind.OTHER,
            AuthFailurePolicy.classify(apiCode = null, oauthCode = null, description = null)
        )
    }

    @Test
    fun recovery_mapsKindsAndPhases() {
        assertEquals(
            AuthFailurePolicy.Recovery.BLOCK,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.THROTTLED, VkIdSession.Phase.OTP)
        )
        assertEquals(
            AuthFailurePolicy.Recovery.RESTART_SESSION,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.SID_INVALID, VkIdSession.Phase.CONFIRMED)
        )
        assertEquals(
            AuthFailurePolicy.Recovery.RESTART_SESSION,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.MISSING_SESSION, VkIdSession.Phase.ACCOUNT)
        )
        assertEquals(
            AuthFailurePolicy.Recovery.CAPTCHA,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.CAPTCHA, VkIdSession.Phase.OTP)
        )
        assertEquals(
            AuthFailurePolicy.Recovery.RESTART_REQUEST,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.NETWORK, VkIdSession.Phase.EMPTY)
        )
        assertEquals(
            AuthFailurePolicy.Recovery.RETRY_MANUALLY,
            AuthFailurePolicy.recovery(AuthFailurePolicy.Kind.NETWORK, VkIdSession.Phase.OTP)
        )
    }

    @Test
    fun safeCodes_redactsUnknownOAuthCode() {
        assertEquals(
            "api_code=5 oauth=invalid_grant http=401",
            AuthFailurePolicy.safeCodes(5, "INVALID_GRANT", 401)
        )
        assertEquals(
            "api_code=none oauth=other http=none",
            AuthFailurePolicy.safeCodes(null, "secret_server_token", null)
        )
    }

    @Test
    fun suppressBodyLogging_masksAuthAndEcosystemPathsOnly() {
        assertTrue(AuthFailurePolicy.suppressBodyLogging("/method/auth.validateAccount"))
        assertTrue(AuthFailurePolicy.suppressBodyLogging("/method/ECOSYSTEM.sendOtp"))
        assertTrue(AuthFailurePolicy.suppressBodyLogging("/oauth/token"))
        assertTrue(AuthFailurePolicy.suppressBodyLogging("/method/get_anonym_token"))
        assertTrue(AuthFailurePolicy.suppressBodyLogging("/captcha.php"))
        assertFalse(AuthFailurePolicy.suppressBodyLogging("/method/messages.getHistory"))
        assertFalse(AuthFailurePolicy.suppressBodyLogging("/method/wall.get"))
    }
}
