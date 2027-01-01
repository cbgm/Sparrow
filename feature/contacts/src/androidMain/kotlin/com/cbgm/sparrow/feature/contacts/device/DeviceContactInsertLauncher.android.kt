
package com.cbgm.sparrow.feature.contacts.device

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.cbgm.sparrow.core.util.result.safeCall

@Composable
actual fun rememberDeviceContactInsertLauncher(
    onContactInserted: (phoneNumber: String) -> Unit
): (phoneNumber: String) -> Unit {
    val currentOnContactInserted by rememberUpdatedState(onContactInserted)
    var pendingPhoneNumber by rememberSaveable { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        // Not every contacts app reports a save as RESULT_OK, so the phone book is checked either way.
        val number = pendingPhoneNumber
        pendingPhoneNumber = null
        if (number != null) currentOnContactInserted(number)
    }

    return remember(launcher) {
        { phoneNumber ->
            val number = phoneNumber.trim()
            pendingPhoneNumber = number
            val intent = Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                if (number.isNotEmpty()) {
                    putExtra(ContactsContract.Intents.Insert.PHONE, number)
                    putExtra(
                        ContactsContract.Intents.Insert.PHONE_TYPE,
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    )
                }
            }

            safeCall(logFailure = false) { launcher.launch(intent) }
        }
    }
}
