package com.cbgm.sparrow.feature.contacts.device

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactResult
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactWriterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidDeviceContactWriterRepository(
    context: Context
) : DeviceContactWriterRepository {
    private val applicationContext = context.applicationContext

    private val contentResolver: ContentResolver = applicationContext.contentResolver

    override suspend fun addIfNotExists(
        request: AddDeviceContactRequest
    ): Result<AddDeviceContactResult> =
        safeSuspendCall {
            val phoneNumber = request.phoneNumber.trim()

            if (!isValidPhoneNumber(phoneNumber)) {
                return@safeSuspendCall AddDeviceContactResult.InvalidPhoneNumber
            }

            if (!hasContactsPermissions()) {
                return@safeSuspendCall AddDeviceContactResult.PermissionDenied
            }

            withContext(Dispatchers.IO) {
                runCatching {
                    if (phoneNumberExists(phoneNumber)) {
                        AddDeviceContactResult.AlreadyExists
                    } else {
                        insertContact(
                            request =
                                request.copy(
                                    displayName =
                                        request.displayName
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() },
                                    phoneNumber = phoneNumber,
                                    email =
                                        request.email
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() },
                                    company =
                                        request.company
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() }
                                )
                        )

                        AddDeviceContactResult.Added
                    }
                }.getOrElse { throwable ->
                    AddDeviceContactResult.Failure(
                        throwable = throwable
                    )
                }
            }
        }

    private fun phoneNumberExists(phoneNumber: String): Boolean {
        val lookupUri =
            Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )

        contentResolver
            .query(
                lookupUri,
                arrayOf(
                    ContactsContract.PhoneLookup._ID
                ),
                null,
                null,
                null
            )?.use { cursor ->
                return cursor.moveToFirst()
            }

        return false
    }

    private fun insertContact(request: AddDeviceContactRequest) {
        val operations = ArrayList<ContentProviderOperation>()

        val rawContactInsertIndex = operations.size

        operations +=
            ContentProviderOperation
                .newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build()

        request.displayName?.let { displayName ->
            operations +=
                ContentProviderOperation
                    .newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawContactInsertIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    ).withValue(
                        ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                        displayName
                    ).build()
        }

        operations +=
            ContentProviderOperation
                .newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawContactInsertIndex)
                .withValue(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                ).withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, request.phoneNumber)
                .withValue(
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                ).build()

        contentResolver.applyBatch(
            ContactsContract.AUTHORITY,
            operations
        )
    }

    override suspend fun replacePhoneNumber(
        deviceContactId: String,
        oldPhoneNumber: String?,
        newPhoneNumber: String
    ): Result<Boolean> =
        safeSuspendCall {
            if (!hasContactsPermissions()) return@safeSuspendCall false
            withContext(Dispatchers.IO) {
                val rows = phoneRows(deviceContactId)
                val old = oldPhoneNumber?.let(::digitsOf)
                val oldRow = rows.firstOrNull { row -> old != null && row.matches(old) }
                val hasNew = rows.any { row -> row.matches(digitsOf(newPhoneNumber)) }
                val operation =
                    when {
                        oldRow != null && hasNew ->
                            ContentProviderOperation
                                .newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID} = ?", arrayOf(oldRow.dataId.toString()))
                                .build()
                        oldRow != null ->
                            ContentProviderOperation
                                .newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID} = ?", arrayOf(oldRow.dataId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, newPhoneNumber)
                                .build()
                        !hasNew && rows.isNotEmpty() ->
                            ContentProviderOperation
                                .newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rows.first().rawContactId)
                                .withValue(
                                    ContactsContract.Data.MIMETYPE,
                                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                                ).withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, newPhoneNumber)
                                .withValue(
                                    ContactsContract.CommonDataKinds.Phone.TYPE,
                                    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                                ).build()
                        else -> null
                    }
                operation?.let { contentResolver.applyBatch(ContactsContract.AUTHORITY, arrayListOf(it)) }
                true
            }
        }

    private fun phoneRows(deviceContactId: String): List<PhoneRow> =
        contentResolver
            .query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone._ID,
                    ContactsContract.CommonDataKinds.Phone.RAW_CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(deviceContactId),
                null
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            PhoneRow(
                                dataId = cursor.getLong(0),
                                rawContactId = cursor.getLong(1),
                                number = cursor.getString(2).orEmpty(),
                                normalizedNumber = cursor.getString(3)
                            )
                        )
                    }
                }
            }.orEmpty()

    private class PhoneRow(
        val dataId: Long,
        val rawContactId: Long,
        val number: String,
        val normalizedNumber: String?
    ) {
        fun matches(digits: String): Boolean =
            digits.isNotEmpty() && (digitsOf(number) == digits || normalizedNumber?.let(::digitsOf) == digits)
    }

    private fun hasContactsPermissions(): Boolean {
        val readGranted =
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED

        val writeGranted =
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.WRITE_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED

        return readGranted && writeGranted
    }

    private fun isValidPhoneNumber(phoneNumber: String): Boolean = phoneNumber.count(Char::isDigit) >= 7
}

private fun digitsOf(phoneNumber: String): String = phoneNumber.filter(Char::isDigit)
