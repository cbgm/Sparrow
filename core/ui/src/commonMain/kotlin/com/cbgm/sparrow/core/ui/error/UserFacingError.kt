package com.cbgm.sparrow.core.ui.error

import com.cbgm.sparrow.core.util.logging.SparrowLog
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * The plain, translated sentence the user reads for [failure]. The technical failure goes only to Logcat and the
 * developer error log (Settings → Developer); an exception message never reaches the screen.
 */
suspend fun userFacingError(
    tag: String,
    failure: Throwable,
    text: StringResource
): String {
    SparrowLog.error(tag, failure.message ?: failure::class.simpleName.orEmpty(), failure)
    return getString(text)
}
