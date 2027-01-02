package com.cbgm.sparrow.feature.contacts.device

import android.content.ContentUris
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.cbgm.sparrow.core.util.result.safeCall

@Composable
actual fun rememberDeviceContactEditLauncher(
    onContactEdited: () -> Unit
): (deviceContactId: String, phoneNumber: String) -> Unit {
    val currentOnContactEdited by rememberUpdatedState(onContactEdited)

    // Not every contacts app reports a save as RESULT_OK, so the phone book is read again either way.
    val launcher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) {
            currentOnContactEdited()
        }

    return remember(launcher) {
        { deviceContactId, phoneNumber ->
            val contactId = deviceContactId.toLongOrNull()
            if (contactId != null) {
                val intent =
                    Intent(Intent.ACTION_EDIT).apply {
                        setDataAndType(
                            ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId),
                            ContactsContract.Contacts.CONTENT_ITEM_TYPE
                        )
                        putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber.trim())
                        putExtra(
                            ContactsContract.Intents.Insert.PHONE_TYPE,
                            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                        )
                        // Back to Sparrow after saving instead of the contact's page.
                        putExtra(FINISH_ON_SAVE, true)
                    }
                safeCall(logFailure = false) { launcher.launch(intent) }
            }
        }
    }
}

private const val FINISH_ON_SAVE = "finishActivityOnSaveCompleted"
