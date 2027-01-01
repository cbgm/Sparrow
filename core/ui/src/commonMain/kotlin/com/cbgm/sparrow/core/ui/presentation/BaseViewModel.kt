package com.cbgm.sparrow.core.ui.presentation

import androidx.lifecycle.ViewModel
import com.cbgm.sparrow.core.ui.navigation.AppNavigator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

abstract class BaseViewModel :
    ViewModel(),
    KoinComponent {
    protected val navigator: AppNavigator by inject()

    fun showHint(message: StringResource) = SparrowLog.hint { getString(message) }

    fun showConfirmation(message: StringResource) = SparrowLog.confirm { getString(message) }

    fun showError(message: StringResource) = SparrowLog.showError { getString(message) }
}
