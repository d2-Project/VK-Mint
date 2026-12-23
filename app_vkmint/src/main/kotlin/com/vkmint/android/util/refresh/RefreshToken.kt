package com.vkmint.android.util.refresh

import android.util.Log
import com.vkmint.android.AccountType
import com.vkmint.android.Constants
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.settings.Settings
import com.vkmint.android.util.Utils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.singleOrNull

object RefreshToken {
    /*
    private fun upgradeTokenKate(account: Int, oldToken: String): Boolean {
        if (Utils.isHiddenAccount(account)) {
            return false
        }
        val ret = Single.create<Boolean> { s ->
            FirebaseInstallations.getInstance().getToken(true).addOnSuccessListener {
                val token =
                    networkInterfaces.vkDefault(account).account()
                        .refreshToken(it.token, null, null, null)
                        .blockingGet().token
                if (oldToken == token || token.isNullOrEmpty()) {
                    s.onSuccess(false)
                } else {
                    Settings.get().accounts().storeAccessToken(account, token)
                    s.onSuccess(true)
                }
            }.addOnFailureListener { s.onSuccess(false) }
        }.blockingGet()

        return ret
    }
     */

    private suspend fun upgradeTokenKate(account: Long, oldToken: String, force: Boolean): Boolean {
        if (Utils.isHiddenAccount(account) && !force) {
            return false
        }
        val gms = TokenModKate.requestToken() ?: return false
        val token =
            InteractorFactory.account.refreshToken(account, gms, null, null, null)
                .singleOrNull()?.token
        if (oldToken == token || token.isNullOrEmpty()) {
            return false
        }
        Settings.get().accounts().storeAccessToken(account, token)
        return true
    }

    private suspend fun upgradeTokenOfficial(
        account: Long,
        oldToken: String,
        force: Boolean
    ): Boolean {
        if (Utils.isHiddenAccount(account) && !force) {
            return false
        }
        val gms = TokenModOfficialVK.requestToken() ?: return false
        val timestamp = System.currentTimeMillis()
        val token = InteractorFactory.account.refreshToken(
            account,
            gms[0],
            gms[1],
            TokenModOfficialVK.getNonce(timestamp),
            timestamp
        )
            .singleOrNull()?.token
        if (oldToken == token || token.isNullOrEmpty()) {
            return false
        }
        Settings.get().accounts().storeAccessToken(account, token)
        return true
    }

    suspend fun upgradeToken(account: Long, oldToken: String, force: Boolean = false): Boolean {
        if (Constants.DEFAULT_ACCOUNT_TYPE == AccountType.KATE) {
            return upgradeTokenKate(account, oldToken, force)
        } else if (Constants.DEFAULT_ACCOUNT_TYPE == AccountType.VK_ANDROID) {
            return upgradeTokenOfficial(account, oldToken, force)
        }
        return false
    }

    fun upgradeTokenRxPref(account: Long, oldToken: String): Flow<Boolean> {
        return flow {
            emit(upgradeToken(account, oldToken, true))
        }
    }
}