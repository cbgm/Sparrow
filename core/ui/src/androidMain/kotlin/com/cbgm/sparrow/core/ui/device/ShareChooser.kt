package com.cbgm.sparrow.core.ui.device

import android.content.Context
import android.content.Intent

/** A share chooser that does not offer Sparrow itself: sharing out of Sparrow never lands back in it. */
fun Context.shareChooser(
    sendIntent: Intent,
    title: CharSequence?
): Intent =
    Intent.createChooser(sendIntent, title).apply {
        packageManager.getLaunchIntentForPackage(packageName)?.component?.let { sparrow ->
            putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(sparrow))
        }
    }
