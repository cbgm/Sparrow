@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import kotlinx.cinterop.ObjCAction
import platform.Contacts.CNContact
import platform.Contacts.CNContactStore
import platform.Contacts.CNLabelPhoneNumberMobile
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNMutableContact
import platform.Contacts.CNPhoneNumber
import platform.ContactsUI.CNContactViewController
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIBarButtonSystemItem
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.UIKit.modalInPresentation
import platform.UIKit.navigationItem
import platform.darwin.NSObject

/**
 * Opens the phone book contact in iOS's contact card, ready to edit, like Android's contact editor. The number Sparrow
 * knows is shown on the card when the contact does not have it yet, so saving the edit adds it. Done closes the card
 * and the phone book is read again.
 */
@Composable
actual fun rememberDeviceContactEditLauncher(
    onContactEdited: () -> Unit
): (deviceContactId: String, phoneNumber: String) -> Unit {
    val viewController = LocalUIViewController.current
    val currentOnContactEdited = rememberUpdatedState(onContactEdited)
    val closer = remember { ContactCardCloser { currentOnContactEdited.value() } }
    return remember(viewController, closer) {
        { deviceContactId, phoneNumber ->
            safeCall(logFailure = false) {
                if (!hasContactsAccess()) return@safeCall
                val store = CNContactStore()
                val contact = store.unifiedContactWithIdentifier(
                    deviceContactId,
                    keysToFetch = listOf(CNContactViewController.descriptorForRequiredKeys()),
                    error = null
                ) ?: return@safeCall
                val card = CNContactViewController.viewControllerForContact(contact.withPhoneNumber(phoneNumber.trim()))
                card.contactStore = store
                card.allowsEditing = true
                card.navigationItem.leftBarButtonItem = UIBarButtonItem(
                    barButtonSystemItem = UIBarButtonSystemItem.UIBarButtonSystemItemDone,
                    target = closer,
                    action = NSSelectorFromString("close")
                )
                val navigation = UINavigationController(rootViewController = card)
                // Only Done closes the card, so the phone book is always read again afterwards.
                navigation.modalInPresentation = true
                closer.presented = navigation
                viewController.presentViewController(navigation, animated = true, completion = null)
            }.onFailure { error -> SparrowLog.error("DeviceContactEditLauncher", "The contact could not be opened", error) }
        }
    }
}

/** The contact with [phoneNumber] as a mobile number added, unless it has that number already. */
private fun CNContact.withPhoneNumber(phoneNumber: String): CNContact {
    val digits = phoneNumber.filter(Char::isDigit)
    if (digits.isEmpty()) return this
    val known = phoneNumbers.any { row ->
        ((row as? CNLabeledValue)?.value as? CNPhoneNumber)?.stringValue?.filter(Char::isDigit)?.endsWith(digits) == true
    }
    if (known) return this
    val mutable = mutableCopy() as CNMutableContact
    mutable.setPhoneNumbers(
        phoneNumbers + CNLabeledValue(label = CNLabelPhoneNumberMobile, value = CNPhoneNumber(stringValue = phoneNumber))
    )
    return mutable
}

private class ContactCardCloser(
    private val onClosed: () -> Unit
) : NSObject() {
    var presented: UIViewController? = null

    @ObjCAction
    fun close() {
        val card = presented ?: return
        presented = null
        card.dismissViewControllerAnimated(true) { onClosed() }
    }
}
