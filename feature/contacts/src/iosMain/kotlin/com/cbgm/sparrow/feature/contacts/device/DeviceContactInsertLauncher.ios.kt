package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.Contacts.CNLabelPhoneNumberMobile
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNMutableContact
import platform.Contacts.CNPhoneNumber
import platform.ContactsUI.CNContactViewController
import platform.ContactsUI.CNContactViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIBarButtonSystemItem
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.objc.sel_registerName

@Composable
actual fun rememberDeviceContactInsertLauncher(
    onContactInserted: (phoneNumber: String) -> Unit
): (phoneNumber: String) -> Unit {
    val currentOnContactInserted by rememberUpdatedState(onContactInserted)
    val pendingPhoneNumber = remember { mutableListOf<String>() }

    val delegate = remember {
        object : NSObject(), CNContactViewControllerDelegateProtocol {
            override fun contactViewController(
                viewController: CNContactViewController,
                didCompleteWithContact: platform.Contacts.CNContact?
            ) {
                viewController.dismissViewControllerAnimated(true) {
                    val number = pendingPhoneNumber.removeLastOrNull()
                    if (didCompleteWithContact != null && number != null) {
                        currentOnContactInserted(number)
                    }
                }
            }
        }
    }

    return remember(delegate) {
        { phoneNumber ->
            val rootController = topMostViewController() ?: return@remember
            val number = phoneNumber.trim()
            pendingPhoneNumber.clear()
            pendingPhoneNumber += number

            val contact = CNMutableContact().apply {
                if (number.isNotEmpty()) {
                    setPhoneNumbers(
                        listOf(
                            CNLabeledValue(
                                label = CNLabelPhoneNumberMobile,
                                value = CNPhoneNumber(stringValue = number)
                            )
                        )
                    )
                }
            }

            val contactController =
                CNContactViewController.viewControllerForNewContact(contact).apply {
                    this.delegate = delegate
                }

            val navController = UINavigationController(rootViewController = contactController)
            rootController.presentViewController(navController, animated = true, completion = null)
        }
    }
}

private fun topMostViewController(): UIViewController? {
    var topController = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (topController?.presentedViewController != null) {
        topController = topController.presentedViewController
    }
    return topController
}
