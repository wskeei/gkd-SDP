package io.github.wskeei.swipegap.shizuku

import android.content.Context
import android.os.IUserManager
import io.github.wskeei.swipegap.data.UserInfo

class SafeUserManager(private val value: IUserManager) {
    companion object {

        fun newBinder() = getShizukuService(Context.USER_SERVICE)?.let {
            SafeUserManager(IUserManager.Stub.asInterface(it))
        }
    }

    fun getUsers(
        excludePartial: Boolean = true,
        excludeDying: Boolean = true,
        excludePreCreated: Boolean = true
    ): List<UserInfo> = safeInvokeShizuku {
        when (HiddenApiType.getUsers) {
            1 -> value.getUsers(excludeDying)
            2 -> value.getUsers(excludePartial, excludeDying, excludePreCreated)
            else -> value.getUsers(excludeDying)
        }.map { user ->
            // Some profiles have no display name. Keep their apps identifiable by user ID.
            UserInfo(id = user.id, name = user.name?.trim().orEmpty().ifEmpty { user.id.toString() })
        }
    } ?: emptyList()
}
