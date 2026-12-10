package com.cbgm.sparrow.feature.backup.device

/** Restoring backups is not available on iOS yet. */
internal class IosAppRestarter : AppRestarter {
    override fun restart() = throw UnsupportedOperationException("Restoring backups is not available on iOS yet")
}
