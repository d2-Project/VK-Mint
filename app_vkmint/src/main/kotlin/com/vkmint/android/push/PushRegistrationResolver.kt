package com.vkmint.android.push

import android.content.Context
import android.os.Build
import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.api.exceptions.ApiException
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.service.ApiErrorCodes
import com.vkmint.android.settings.ISettings
import com.vkmint.android.settings.Settings
import com.vkmint.android.settings.VKPushRegistration
import com.vkmint.common.util.Logger.d
import com.vkmint.android.util.Utils
import com.vkmint.android.util.Utils.deviceName
import com.vkmint.android.util.Utils.getCauseIfRuntime
import com.vkmint.android.util.coroutines.CoroutinesUtils.andThen
import com.vkmint.android.util.coroutines.CoroutinesUtils.emptyTaskFlow
import com.vkmint.android.util.coroutines.CoroutinesUtils.ignoreElement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class PushRegistrationResolver(
    private val settings: ISettings,
    private val networker: INetworker
) : IPushRegistrationResolver {
    override fun canReceivePushNotification(accountId: Long): Boolean {
        if (accountId == ISettings.IAccountsSettings.INVALID_ID) {
            return false
        }
        val available = settings.pushSettings().registered
        val can = available != null && available.userId == accountId
        d(
            TAG, "canReceivePushNotification, reason: " + can.toString()
                .uppercase(Utils.appLocale)
        )
        return can
    }

    override fun resolvePushRegistration(
        fcmToken: String,
        context: Context
    ): Flow<Boolean> {
        val accountId = Settings.get().accounts().current
        val available = settings.pushSettings().registered

        var completable = emptyTaskFlow()

        if (accountId != ISettings.IAccountsSettings.INVALID_ID && accountId > 0 && settings.accounts()
                .getType(accountId) == Constants.DEFAULT_ACCOUNT_TYPE
        ) {
            val deviceId = Utils.getDeviceId(Settings.get().accounts().getType(accountId), context)
            if (available != null && (available.needRefresh || available.userId != accountId || available.deviceId != deviceId || available.fcmToken != fcmToken)) {
                completable = completable.andThen(unregister(available))
            }
            val reg =
                VKPushRegistration().set(
                    accountId,
                    deviceId,
                    fcmToken
                )
            completable = completable.andThen(register(reg))
                .map {
                    settings.pushSettings().registered = reg
                    d(TAG, "Register success")
                    true
                }
                .catch { d(TAG, "Register error, t: $it") }
        }
        return completable
    }

    private fun register(registration: VKPushRegistration): Flow<Boolean> {
        val deviceModel = deviceName
        return if (Constants.DEFAULT_ACCOUNT_TYPE == AccountType.KATE) {
            networker.vkDefault(registration.userId)
                .account()
                .registerDevice(
                    Constants.API_ID,
                    Constants.API_ID,
                    registration.fcmToken,
                    null,
                    null,
                    "fcm",
                    null,
                    null,
                    deviceModel,
                    registration.deviceId,
                    Build.VERSION.RELEASE,
                    "{\"msg\":\"on\",\"chat\":\"on\",\"friend\":\"on\",\"reply\":\"on\",\"comment\":\"on\",\"mention\":\"on\",\"like\":\"off\"}"
                )
                .ignoreElement()
        } else {
            networker.vkDefault(registration.userId)
                .account()
                .registerDevice(
                    Constants.API_ID,
                    Constants.API_ID,
                    registration.fcmToken,
                    1,
                    Constants.VK_ANDROID_APP_VERSION_CODE,
                    "fcm",
                    "vk_client",
                    4,
                    deviceModel,
                    registration.deviceId,
                    Build.VERSION.RELEASE,
                    null
                )
                .ignoreElement()
        }
    }

    override fun unregister(registration: VKPushRegistration): Flow<Boolean> {
        return networker.vkDefault(registration.userId)
            .account()
            .unregisterDevice(registration.deviceId)
            .ignoreElement()
            .catch {
                val cause = getCauseIfRuntime(it)
                if (cause is ApiException && cause.error.errorCode == ApiErrorCodes.USER_AUTHORIZATION_FAILED) {
                    return@catch emit(false)
                }
                throw it
            }
    }

    companion object {
        private val TAG = PushRegistrationResolver::class.simpleName.orEmpty()
    }
}