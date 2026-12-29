package com.cbgm.sparrow.feature.contacts.di

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.feature.contacts.crypto.SafetyNumberGenerator
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactBlocklistDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactByRoutingIdDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactLocalDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactMaintenanceDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactRoutingDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactRoutingIdDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactRoutingReconciliationDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.MailboxContactDataSource
import com.cbgm.sparrow.feature.contacts.data.repository.ContactBlocklistRepositoryImpl
import com.cbgm.sparrow.feature.contacts.data.repository.ContactMergeRepositoryImpl
import com.cbgm.sparrow.feature.contacts.data.repository.ContactRepositoryImpl
import com.cbgm.sparrow.feature.contacts.data.repository.ContactTransportRepositoryImpl
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactTransportRepository
import com.cbgm.sparrow.feature.contacts.domain.usecase.AddDeviceContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.BlockContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.CanReadDeviceContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ChangeContactPhoneNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.CheckIncomingInvitationAllowedUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ClearContactBlocklistUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.DeleteContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.FindMemberDisplayNameUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.FindOrCreateContactByPhoneNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetBlockedContactIdsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetContactDisplayNameUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetContactSafetyNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetMailboxContactStatesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetMailboxRouteSigningPublicKeyUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ImportDeviceContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.InspectContactPeerUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.IsContactBlockedUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.LinkAddedPhoneBookContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.LinkPhoneContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.MergeDuplicateContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveBlockedContactIdsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveBlockedContactsContextUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactBlocklistUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactDetailsContextUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ReconcileContactTransportRoutingUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.RepairPhoneNumberDisplayNamesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ReplacePhoneBookNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.RequireMemberPhoneNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactBootstrapRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactIdByRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactInvitationRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactTransportRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveIncomingPeerContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveSenderDisplayNameUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.SetBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.StoreSenderPhoneNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.UnblockContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.UpdateIncomingContactPhoneNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.UpsertImportedContactUseCase
import com.cbgm.sparrow.feature.contacts.presentation.blocklist.BlockedContactsViewModel
import com.cbgm.sparrow.feature.contacts.presentation.details.ContactDetailsViewModel
import com.cbgm.sparrow.feature.contacts.presentation.overview.ContactsViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val contactsModule =
    module {
        single { SafetyNumberGenerator(cryptoHash = get()) }

        singleOf(::ContactLocalDataSource)
        singleOf(::ContactRoutingIdDataSource)
        singleOf(::ContactMaintenanceDataSource)
        singleOf(::ContactBlocklistDataSource)
        singleOf(::ContactBlocklistRepositoryImpl) { bind<ContactBlocklistRepository>() }
        single {
            ContactRoutingDataSource(
                contactDao = get(),
                contactRoutingIdDao = get(),
                routingIdGenerator = get()
            )
        }
        single {
            ContactByRoutingIdDataSource(
                contactDao = get(),
                contactRoutingIdDao = get(),
                routingIdGenerator = get()
            )
        }
        single {
            ContactRoutingReconciliationDataSource(
                contactDao = get(),
                contactRoutingIdDao = get(),
                routingIdGenerator = get()
            )
        }
        single { MailboxContactDataSource(contactDao = get(), contactRoutingIdDao = get()) }
        single<ContactTransportRepository> {
            ContactTransportRepositoryImpl(
                contactRouting = get(),
                contactByRoutingId = get(),
                reconciliation = get(),
                mailboxContacts = get()
            )
        }
        factory { ResolveContactTransportRoutingIdUseCase(repository = get()) }
        factory { ResolveContactBootstrapRoutingIdUseCase(repository = get()) }
        factory { ResolveContactInvitationRoutingIdUseCase(repository = get()) }
        factory { ResolveContactIdByRoutingIdUseCase(repository = get()) }
        factory { ReconcileContactTransportRoutingUseCase(repository = get()) }
        factory { GetMailboxContactStatesUseCase(repository = get(), getIdentityPeerState = get()) }
        factory {
            GetMailboxRouteSigningPublicKeyUseCase(
                repository = get(),
                getIdentityPeerState = get()
            )
        }

        singleOf(::ContactMergeRepositoryImpl) { bind<ContactMergeRepository>() }
        factory { GetContactDisplayNameUseCase(repository = get()) }
        factory { InspectContactPeerUseCase(repository = get()) }
        factory { MergeDuplicateContactsUseCase(repository = get()) }
        factory { LinkPhoneContactUseCase(repository = get(), blocklistRepository = get()) }
        factory {
            LinkAddedPhoneBookContactUseCase(
                importDeviceContacts = get(),
                inspectContactPeer = get(),
                linkPhoneContact = get()
            )
        }
        factory { UpdateIncomingContactPhoneNumberUseCase(repository = get()) }
        factory { StoreSenderPhoneNumberUseCase(repository = get()) }
        factory { ChangeContactPhoneNumberUseCase(repository = get()) }
        factory { ReplacePhoneBookNumberUseCase(contactRepository = get(), deviceContactWriterRepository = get()) }

        single<ContactRepository> {
            ContactRepositoryImpl(
                contactDataSource = get(),
                phoneNumberNormalizer = get<PhoneNumberNormalizer>()
            )
        }

        factory {
            AddDeviceContactUseCase(repository = get())
        }

        factory {
            GetContactUseCase(repository = get(), getRemoteIdentity = get())
        }

        factory {
            GetContactSafetyNumberUseCase(
                getLocalPublicIdentity = get(),
                contactRepository = get(),
                getRemoteIdentity = get(),
                safetyNumberGenerator = get()
            )
        }

        factory {
            ObserveContactUseCase(observeContacts = get())
        }

        factory {
            ObserveContactsUseCase(repository = get(), observeRemoteIdentities = get())
        }

        factory {
            ImportDeviceContactsUseCase(
                deviceContactsRepository = get(),
                repository = get()
            )
        }

        factory {
            ObserveContactBlocklistUseCase(
                observeContacts = get(),
                repository = get()
            )
        }

        factory {
            BlockContactUseCase(
                blocklistRepository = get(),
                contactRepository = get(),
                contactMergeRepository = get(),
                revokeContactMailboxes = get()
            )
        }

        factory { ResolveIncomingPeerContactsUseCase(get(), get(), get()) }

        factory {
            UnblockContactUseCase(repository = get())
        }

        factory { RepairPhoneNumberDisplayNamesUseCase(repository = get()) }
        factory { IsContactBlockedUseCase(repository = get()) }
        factory { GetBlockedContactIdsUseCase(repository = get()) }
        factory { ObserveBlockedContactIdsUseCase(repository = get()) }
        factory { GetBlockUnknownContactInvitesUseCase(repository = get()) }
        factory { ObserveBlockUnknownContactInvitesUseCase(repository = get()) }
        factory { SetBlockUnknownContactInvitesUseCase(repository = get()) }
        factory { ClearContactBlocklistUseCase(repository = get()) }
        factory { UpsertImportedContactUseCase(repository = get()) }
        factory { FindOrCreateContactByPhoneNumberUseCase(repository = get()) }
        factory { CanReadDeviceContactsUseCase(repository = get()) }

        factory {
            ObserveContactDetailsContextUseCase(
                observeContact = get(),
                getContactSafetyNumber = get()
            )
        }
        factory {
            ObserveBlockedContactsContextUseCase(
                observeContactBlocklist = get()
            )
        }

        factory { DeleteContactUseCase(repository = get()) }

        viewModel {
            BlockedContactsViewModel(
                savedStateHandle = get(),
                observeBlockedContactsContext = get(),
                blockContact = get(),
                unblockContact = get()
            )
        }

        viewModel {
            ContactsViewModel(
                savedStateHandle = get(),
                observeContacts = get(),
                importDeviceContacts = get(),
                linkAddedPhoneBookContact = get(),
                deleteContact = get()
            )
        }

        viewModel {
            ContactDetailsViewModel(
                savedStateHandle = get(),
                observeContactDetailsContext = get(),
                verifyContact = get(),
                linkAddedPhoneBookContact = get()
            )
        }

        singleOf(::ResolveSenderDisplayNameUseCase)
        singleOf(::CheckIncomingInvitationAllowedUseCase)
        singleOf(::FindMemberDisplayNameUseCase)
        singleOf(::RequireMemberPhoneNumberUseCase)
    }
