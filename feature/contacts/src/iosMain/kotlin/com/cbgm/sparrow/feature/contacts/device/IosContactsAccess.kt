package com.cbgm.sparrow.feature.contacts.device

import platform.Contacts.CNAuthorizationStatus
import platform.Contacts.CNContactStore
import platform.Contacts.CNEntityType

/** True when Sparrow may read and write the phone book: full access, or the contacts the user picked (iOS 18). */
internal fun hasContactsAccess(): Boolean =
    when (CNContactStore.authorizationStatusForEntityType(CNEntityType.CNEntityTypeContacts)) {
        CNAuthorizationStatus.CNAuthorizationStatusAuthorized,
        CNAuthorizationStatus.CNAuthorizationStatusLimited -> true
        else -> false
    }
