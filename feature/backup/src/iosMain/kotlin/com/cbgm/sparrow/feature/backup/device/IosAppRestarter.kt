package com.cbgm.sparrow.feature.backup.device

/**
 * iOS can't start an app again by itself, so Sparrow reloads inside the running app instead: [reload] closes the
 * database and the app's services, then builds them and the screens anew, which opens the restored database
 * (IosEncryptedDatabaseDriver puts it in place first). The app stays open.
 */
internal class IosAppRestarter(
    private val reload: () -> Unit
) : AppRestarter {
    override fun restart() = reload()
}
