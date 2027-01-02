package com.cbgm.sparrow.feature.membership.data.repository
import com.cbgm.sparrow.core.crypto.hash.Sha256CryptoHash
import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.data.database.dao.GroupSecurityDao
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupEpochSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.PendingGroupPacketLocalDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_ADMIN_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_MEMBER_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupCiphertextDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupWelcomeRecipientDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupCrypto
import com.cbgm.sparrow.feature.membership.data.engine.GroupWelcomeSecurity
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.domain.model.EncryptedGroupMessage
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.messaging.domain.model.IncomingMessageRejectedException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GroupSecurityRepositoryImplTest {
    private val payloadMapper = GroupMembershipPayloadMapper()
    private val dao = InMemoryGroupSecurityDao()
    private val keyStorage = InMemoryGroupKeyStore()
    private val crypto = DeterministicGroupCrypto()
    private val groupWelcomeSecurity =
        GroupWelcomeSecurity(
            groupCrypto = crypto,
            groupMembershipPayloadMapper = payloadMapper,
            groupSecurityStore = GroupSecurityStoreDataSource(dao),
            groupKeyLocalDataSource = keyStorage
        )
    private val transactions = RecordingTransactions()
    private val pendingGroupPacketDao = RecordingPendingGroupPacketDao(transactions)
    private val epochSecurity = GroupEpochSecurityDataSource(
        groupCrypto = crypto,
        cryptoHash = Sha256CryptoHash(),
        groupMembershipPayloadMapper = payloadMapper,
        securityStore = GroupSecurityStoreDataSource(dao),
        groupKeyLocalDataSource = keyStorage,
        pendingGroupPacketLocalDataSource = PendingGroupPacketLocalDataSource(pendingGroupPacketDao),
        transactions = transactions
    )
    private val ownerSecurity =
        GroupOwnerSecurityDataSource(
            groupCrypto = crypto,
            groupMembershipPayloadMapper = payloadMapper,
            securityStore = GroupSecurityStoreDataSource(dao),
            groupKeyLocalDataSource = keyStorage
        )
    private val manager =
        GroupSecurityRepositoryImpl(
            groupCrypto = crypto,
            cryptoHash = Sha256CryptoHash(),
            groupMembershipPayloadMapper = payloadMapper,
            groupSecurityStore = GroupSecurityStoreDataSource(dao),
            groupKeyLocalDataSource = keyStorage,
            groupWelcomeSecurity = groupWelcomeSecurity,
            ownerSecurity = ownerSecurity
        )

    @Test
    fun ownerOnlyEpochIsInitializedBeforeAnyMemberAcceptsAndReusedForFirstWelcome() =
        runTest {
            val signing = LocalSigningKeyPair(
                publicKey = LOCAL_SIGNING_KEY,
                privateKey = LOCAL_SIGNING_KEY
            )
            manager.initializeOwnedGroup(GROUP_ID, 100L, signing).getOrThrow()
            manager.initializeOwnedGroup(GROUP_ID, 100L, signing).getOrThrow()

            assertEquals(1, dao.findState(GROUP_ID)?.currentEpoch)
            assertEquals(0, dao.findMemberKeys(GROUP_ID, EPOCH).size)
            assertEquals(1, crypto.generatedGroupKeyCount)
            val originalKey = requireNotNull(keyStorage.load(GROUP_ID, EPOCH)).copyOf()

            val firstMember = GroupMemberKeyEntity(
                groupId = GROUP_ID,
                epoch = EPOCH,
                contactId = REMOTE_CONTACT_ID,
                encryptionPublicKey = byteArrayOf(5),
                signingPublicKey = REMOTE_SIGNING_KEY,
                role = GROUP_MEMBER_ROLE
            )
            val welcome = ownerSecurity.createOwnedGroup(
                groupId = GROUP_ID,
                title = "Edited before acceptance",
                createdAtEpochMilliseconds = 100L,
                groupMembers = listOf(
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(8),
                        signingPublicKey = LOCAL_SIGNING_KEY,
                        role = "OWNER",
                        phoneNumber = "+491"
                    ),
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(5),
                        signingPublicKey = REMOTE_SIGNING_KEY,
                        role = GROUP_MEMBER_ROLE,
                        phoneNumber = "+492"
                    )
                ),
                memberKeys = listOf(firstMember),
                recipients = listOf(
                    GroupWelcomeRecipientDto(
                        contactId = REMOTE_CONTACT_ID,
                        invitationId = INVITATION_ID,
                        encryptionPublicKey = byteArrayOf(5)
                    )
                ),
                localSigningKeyPair = signing
            ).getOrThrow()

            assertEquals(1, dao.findState(GROUP_ID)?.currentEpoch)
            assertEquals(1, crypto.generatedGroupKeyCount)
            assertContentEquals(originalKey, requireNotNull(keyStorage.load(GROUP_ID, EPOCH)))
            assertTrue(REMOTE_CONTACT_ID in welcome.welcomesByContactId)
        }

    @Test
    fun ownerActivationIsRetrySafe() =
        runTest {
            val memberKey =
                GroupMemberKeyEntity(
                    groupId = GROUP_ID,
                    epoch = EPOCH,
                    contactId = REMOTE_CONTACT_ID,
                    encryptionPublicKey = byteArrayOf(5),
                    signingPublicKey = REMOTE_SIGNING_KEY,
                    role = "MEMBER"
                )
            val groupMembers =
                listOf(
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(8),
                        signingPublicKey = LOCAL_SIGNING_KEY,
                        role = "OWNER",
                        phoneNumber = "+491"
                    ),
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(5),
                        signingPublicKey = REMOTE_SIGNING_KEY,
                        role = "MEMBER",
                        phoneNumber = "+492"
                    )
                )
            val signingKeyPair =
                LocalSigningKeyPair(
                    publicKey = LOCAL_SIGNING_KEY,
                    privateKey = LOCAL_SIGNING_KEY
                )

            val first =
                ownerSecurity
                    .createOwnedGroup(
                        groupId = GROUP_ID,
                        title = "Group",
                        createdAtEpochMilliseconds = 100L,
                        groupMembers = groupMembers,
                        memberKeys = listOf(memberKey),
                        recipients =
                            listOf(
                                GroupWelcomeRecipientDto(
                                    contactId = REMOTE_CONTACT_ID,
                                    invitationId = INVITATION_ID,
                                    encryptionPublicKey = byteArrayOf(5)
                                )
                            ),
                        localSigningKeyPair = signingKeyPair
                    ).getOrThrow()
            val second =
                ownerSecurity
                    .createOwnedGroup(
                        groupId = GROUP_ID,
                        title = "Group",
                        createdAtEpochMilliseconds = 100L,
                        groupMembers = groupMembers,
                        memberKeys = listOf(memberKey),
                        recipients =
                            listOf(
                                GroupWelcomeRecipientDto(
                                    contactId = REMOTE_CONTACT_ID,
                                    invitationId = INVITATION_ID,
                                    encryptionPublicKey = byteArrayOf(5)
                                )
                            ),
                        localSigningKeyPair = signingKeyPair
                    ).getOrThrow()

            assertEquals(1, crypto.generatedGroupKeyCount)
            assertEquals(
                first.welcomesByContactId.getValue(REMOTE_CONTACT_ID).packetId,
                second.welcomesByContactId.getValue(REMOTE_CONTACT_ID).packetId
            )
        }

    @Test
    fun membershipRotationAdvancesEpochAndRewrapsTheGroupKey() =
        runTest {
            val signingKeyPair =
                LocalSigningKeyPair(
                    publicKey = LOCAL_SIGNING_KEY,
                    privateKey = LOCAL_SIGNING_KEY
                )
            val groupMembers =
                listOf(
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(8),
                        signingPublicKey = LOCAL_SIGNING_KEY,
                        role = "OWNER",
                        phoneNumber = "+491"
                    ),
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(5),
                        signingPublicKey = REMOTE_SIGNING_KEY,
                        role = "MEMBER",
                        phoneNumber = "+492"
                    )
                )
            val recipient =
                GroupWelcomeRecipientDto(
                    contactId = REMOTE_CONTACT_ID,
                    invitationId = INVITATION_ID,
                    encryptionPublicKey = byteArrayOf(5)
                )

            ownerSecurity
                .createOwnedGroup(
                    groupId = GROUP_ID,
                    title = "Group",
                    createdAtEpochMilliseconds = 100L,
                    groupMembers = groupMembers,
                    memberKeys = listOf(memberKey(epoch = EPOCH)),
                    recipients = listOf(recipient),
                    localSigningKeyPair = signingKeyPair
                ).getOrThrow()
            val rotated =
                epochSecurity
                    .rotateOwnedGroup(
                        groupId = GROUP_ID,
                        title = "Group",
                        createdAtEpochMilliseconds = 100L,
                        updatedAtEpochMilliseconds = 200L,
                        groupMembers = groupMembers,
                        memberKeys = listOf(memberKey(epoch = EPOCH + 1)),
                        recipients = listOf(recipient),
                        localSigningKeyPair = signingKeyPair,
                        membershipChange =
                            GroupMembershipChange(
                                reason = GroupMemberRemoval.REASON_MEMBER_LEFT,
                                memberSigningPublicKey = REMOTE_SIGNING_KEY
                            )
                    ).getOrThrow()

            assertEquals(EPOCH + 1, dao.findState(GROUP_ID)?.currentEpoch)
            assertEquals(
                EPOCH + 1,
                rotated.welcomesByContactId.getValue(REMOTE_CONTACT_ID).epoch
            )
            assertEquals(
                GroupMemberRemoval.REASON_MEMBER_LEFT,
                rotated.welcomesByContactId
                    .getValue(REMOTE_CONTACT_ID)
                    .membershipChange
                    ?.reason
            )
            assertEquals(2, crypto.generatedGroupKeyCount)
        }

    @Test
    fun rejoiningMemberCanOpenCurrentEpochWithoutPreviousLocalState() =
        runTest {
            val localEncryptionKey = byteArrayOf(8)
            val unsignedWelcome =
                GroupWelcome(
                    packetId = "group-welcome-$GROUP_ID-$INVITATION_ID-3",
                    groupId = GROUP_ID,
                    title = "Group",
                    createdAtEpochMilliseconds = 100L,
                    epoch = 3,
                    members =
                        listOf(
                            GroupMember(
                                displayName = null,
                                encryptionPublicKey = byteArrayOf(5),
                                signingPublicKey = REMOTE_SIGNING_KEY,
                                role = "OWNER",
                                phoneNumber = "+491"
                            ),
                            GroupMember(
                                displayName = null,
                                encryptionPublicKey = localEncryptionKey,
                                signingPublicKey = LOCAL_SIGNING_KEY,
                                role = "MEMBER",
                                phoneNumber = "+492"
                            )
                        ),
                    wrappedGroupKey = GROUP_KEY + localEncryptionKey,
                    ownerSignature = byteArrayOf(0)
                )
            val welcome =
                unsignedWelcome.copy(
                    ownerSignature =
                        payloadMapper.encodeWelcome(unsignedWelcome) + REMOTE_SIGNING_KEY
                )

            val opened =
                manager
                    .openWelcome(
                        welcome = welcome,
                        senderContactId = REMOTE_CONTACT_ID,
                        expectedOwnerEncryptionPublicKey = byteArrayOf(5),
                        expectedOwnerSigningPublicKey = REMOTE_SIGNING_KEY,
                        localEncryptionKeyPair =
                            LocalEncryptionKeyPair(
                                publicKey = localEncryptionKey,
                                privateKey = localEncryptionKey
                            ),
                        localSigningPublicKey = LOCAL_SIGNING_KEY
                    ).getOrThrow()

            assertEquals(3, opened.welcome.epoch)
            assertContentEquals(GROUP_KEY, opened.groupKey)
        }

    @Test
    fun anotherAdminsVersionOfTheEpochWithTheLowerKeyReplacesTheInstalledOne() =
        runTest {
            seedContestedEpoch(installedSigner = byteArrayOf(9))
            val localEncryptionKey = byteArrayOf(8)

            val opened = manager.openWelcome(
                welcome = contestingWelcome(localEncryptionKey),
                senderContactId = REMOTE_CONTACT_ID,
                expectedOwnerEncryptionPublicKey = byteArrayOf(5),
                expectedOwnerSigningPublicKey = REMOTE_SIGNING_KEY,
                localEncryptionKeyPair = LocalEncryptionKeyPair(localEncryptionKey, localEncryptionKey),
                localSigningPublicKey = LOCAL_SIGNING_KEY
            ).getOrThrow()

            assertTrue(opened.replacesContestedEpoch)
            assertFalse(opened.dropsLocalChange)
            assertContentEquals(GROUP_KEY, opened.groupKey)
        }

    @Test
    fun anotherAdminsVersionOfTheEpochWithTheHigherKeyIsRefused() =
        runTest {
            seedContestedEpoch(installedSigner = byteArrayOf(5))
            val localEncryptionKey = byteArrayOf(8)

            val result = manager.openWelcome(
                welcome = contestingWelcome(localEncryptionKey),
                senderContactId = REMOTE_CONTACT_ID,
                expectedOwnerEncryptionPublicKey = byteArrayOf(5),
                expectedOwnerSigningPublicKey = REMOTE_SIGNING_KEY,
                localEncryptionKeyPair = LocalEncryptionKeyPair(localEncryptionKey, localEncryptionKey),
                localSigningPublicKey = LOCAL_SIGNING_KEY
            )

            assertIs<IncomingMessageRejectedException>(result.exceptionOrNull())
        }

    /** Epoch 2 is installed, signed by [installedSigner]; the remote admin was an admin of epoch 1. */
    private suspend fun seedContestedEpoch(installedSigner: ByteArray) {
        dao.upsertState(
            GroupSecurityStateEntity(
                groupId = GROUP_ID,
                currentEpoch = 2,
                welcomePacketId = null,
                ownerContactId = REMOTE_CONTACT_ID,
                ownerSigningPublicKey = REMOTE_SIGNING_KEY,
                localSigningPublicKey = LOCAL_SIGNING_KEY,
                localRole = GROUP_ADMIN_ROLE,
                updatedAtEpochMilliseconds = 100L,
                epochSignerSigningPublicKey = installedSigner
            )
        )
        dao.upsertMemberKeys(listOf(memberKey(epoch = 1).copy(role = GROUP_ADMIN_ROLE)))
        keyStorage.save(GROUP_ID, 2, byteArrayOf(42))
    }

    private fun contestingWelcome(localEncryptionKey: ByteArray): GroupWelcome {
        val unsigned =
            GroupWelcome(
                packetId = "group-welcome-$GROUP_ID-$INVITATION_ID-2",
                groupId = GROUP_ID,
                title = "Group",
                createdAtEpochMilliseconds = 100L,
                epoch = 2,
                members =
                    listOf(
                        GroupMember(null, byteArrayOf(5), REMOTE_SIGNING_KEY, GROUP_ADMIN_ROLE, "+491"),
                        GroupMember(null, localEncryptionKey, LOCAL_SIGNING_KEY, GROUP_ADMIN_ROLE, "+492")
                    ),
                wrappedGroupKey = GROUP_KEY + localEncryptionKey,
                ownerSignature = byteArrayOf(0)
            )
        return unsigned.copy(ownerSignature = payloadMapper.encodeWelcome(unsigned) + REMOTE_SIGNING_KEY)
    }

    @Test
    fun encryptsAndSignsWithCurrentEpochAndDecryptsForStoredMember() =
        runTest {
            seedSecurityState()

            val secured =
                manager
                    .encryptMessage(
                        groupId = GROUP_ID,
                        messageId = "local-message",
                        sentAtEpochMilliseconds = 123L,
                        plaintext = "local hello",
                        localSigningKeyPair =
                            LocalSigningKeyPair(
                                publicKey = LOCAL_SIGNING_KEY,
                                privateKey = LOCAL_SIGNING_KEY
                            )
                    ).getOrThrow()

            assertEquals(EPOCH, secured.epoch)
            assertContentEquals("local hello".encodeToByteArray().reversedArray(), secured.ciphertext)

            val incoming = createRemoteMessage(text = "remote hello")
            assertEquals(
                "remote hello",
                manager.decryptMessage(incoming, REMOTE_CONTACT_ID).getOrThrow()
            )
        }

    @Test
    fun rejectsTamperedSenderSignature() =
        runTest {
            seedSecurityState()
            val message = createRemoteMessage(text = "authenticated").copy(senderSignature = byteArrayOf(99))

            assertTrue(manager.decryptMessage(message, REMOTE_CONTACT_ID).isFailure)
        }

    @Test
    fun keyConfirmationProvesPossessionOfTheCurrentEpochKey() =
        runTest {
            seedSecurityState()
            val confirmation =
                manager.createKeyConfirmation(
                    groupId = GROUP_ID,
                    epoch = EPOCH,
                    groupKey = GROUP_KEY
                ).getOrThrow()

            epochSecurity.verifyKeyConfirmation(
                groupId = GROUP_ID,
                epoch = EPOCH,
                confirmation = confirmation
            )
            assertTrue(
                runCatching {
                    epochSecurity.verifyKeyConfirmation(
                        groupId = GROUP_ID,
                        epoch = EPOCH,
                        confirmation = confirmation.copyOf().also { it[0] = (it[0] + 1).toByte() }
                    )
                }.isFailure
            )
        }

    @Test
    fun promotedAdminCanRotateGroupEpoch() =
        runTest {
            dao.upsertState(
                GroupSecurityStateEntity(
                    groupId = GROUP_ID,
                    currentEpoch = EPOCH,
                    welcomePacketId = "welcome-1",
                    ownerContactId = REMOTE_CONTACT_ID,
                    ownerSigningPublicKey = REMOTE_SIGNING_KEY,
                    localSigningPublicKey = LOCAL_SIGNING_KEY,
                    localRole = GROUP_ADMIN_ROLE,
                    updatedAtEpochMilliseconds = 100L
                )
            )
            dao.upsertMemberKeys(listOf(memberKey(epoch = EPOCH)))
            keyStorage.save(GROUP_ID, EPOCH, GROUP_KEY)

            val nextEpoch = EPOCH + 1
            epochSecurity
                .rotateOwnedGroup(
                    groupId = GROUP_ID,
                    title = "Group",
                    createdAtEpochMilliseconds = 100L,
                    updatedAtEpochMilliseconds = 200L,
                    groupMembers =
                        listOf(
                            GroupMember(
                                displayName = null,
                                encryptionPublicKey = byteArrayOf(8),
                                signingPublicKey = LOCAL_SIGNING_KEY,
                                role = GROUP_ADMIN_ROLE,
                                phoneNumber = "+491"
                            ),
                            GroupMember(
                                displayName = null,
                                encryptionPublicKey = byteArrayOf(5),
                                signingPublicKey = REMOTE_SIGNING_KEY,
                                role = GROUP_MEMBER_ROLE,
                                phoneNumber = "+492"
                            )
                        ),
                    memberKeys = listOf(memberKey(epoch = nextEpoch)),
                    recipients =
                        listOf(
                            GroupWelcomeRecipientDto(
                                contactId = REMOTE_CONTACT_ID,
                                invitationId = INVITATION_ID,
                                encryptionPublicKey = byteArrayOf(5)
                            )
                        ),
                    localSigningKeyPair =
                        LocalSigningKeyPair(
                            publicKey = LOCAL_SIGNING_KEY,
                            privateKey = LOCAL_SIGNING_KEY
                        ),
                    membershipChange = null
                ).getOrThrow()

            assertEquals(nextEpoch, dao.findState(GROUP_ID)?.currentEpoch)
        }

    @Test
    fun rotationQueuesWelcomesWithTheNewEpochAndKeepsThePreviousKey() =
        runTest {
            dao.upsertState(
                GroupSecurityStateEntity(
                    groupId = GROUP_ID,
                    currentEpoch = EPOCH,
                    welcomePacketId = "welcome-1",
                    ownerContactId = REMOTE_CONTACT_ID,
                    ownerSigningPublicKey = REMOTE_SIGNING_KEY,
                    localSigningPublicKey = LOCAL_SIGNING_KEY,
                    localRole = GROUP_ADMIN_ROLE,
                    updatedAtEpochMilliseconds = 100L
                )
            )
            keyStorage.save(GROUP_ID, EPOCH, GROUP_KEY)

            epochSecurity
                .rotateOwnedGroup(
                    groupId = GROUP_ID,
                    title = "Group",
                    createdAtEpochMilliseconds = 100L,
                    updatedAtEpochMilliseconds = 200L,
                    groupMembers =
                        listOf(
                            GroupMember(null, byteArrayOf(8), LOCAL_SIGNING_KEY, GROUP_ADMIN_ROLE, "+491"),
                            GroupMember(null, byteArrayOf(5), REMOTE_SIGNING_KEY, GROUP_MEMBER_ROLE, "+492")
                        ),
                    memberKeys = listOf(memberKey(epoch = EPOCH + 1)),
                    recipients = listOf(GroupWelcomeRecipientDto(REMOTE_CONTACT_ID, INVITATION_ID, byteArrayOf(5))),
                    localSigningKeyPair = LocalSigningKeyPair(LOCAL_SIGNING_KEY, LOCAL_SIGNING_KEY)
                ).getOrThrow()

            assertEquals(listOf(REMOTE_CONTACT_ID to true), pendingGroupPacketDao.saved)
            assertEquals(EPOCH + 1, dao.findState(GROUP_ID)?.currentEpoch)
            assertContentEquals(GROUP_KEY, keyStorage.load(GROUP_ID, EPOCH))
        }

    @Test
    fun aMessageOfThePreviousEpochIsReadOnlyFromAStillCurrentMember() =
        runTest {
            seedSecurityState()
            dao.upsertState(dao.findState(GROUP_ID)!!.copy(currentEpoch = EPOCH + 1))
            val message = createRemoteMessage(text = "sent just before the change")

            assertTrue(manager.decryptMessage(message, REMOTE_CONTACT_ID).isFailure)

            dao.upsertMemberKeys(listOf(memberKey(epoch = EPOCH + 1)))
            assertEquals("sent just before the change", manager.decryptMessage(message, REMOTE_CONTACT_ID).getOrThrow())
        }

    @Test
    fun normalMemberCannotRotateGroupEpoch() =
        runTest {
            seedSecurityState()

            val result =
                epochSecurity.rotateOwnedGroup(
                    groupId = GROUP_ID,
                    title = "Group",
                    createdAtEpochMilliseconds = 100L,
                    updatedAtEpochMilliseconds = 200L,
                    groupMembers = listOf(
                        GroupMember(
                            displayName = null,
                            encryptionPublicKey = byteArrayOf(8),
                            signingPublicKey = LOCAL_SIGNING_KEY,
                            role = "OWNER",
                            phoneNumber = "+491"
                        ),
                        GroupMember(
                            displayName = null,
                            encryptionPublicKey = byteArrayOf(5),
                            signingPublicKey = REMOTE_SIGNING_KEY,
                            role = "MEMBER",
                            phoneNumber = "+492"
                        )
                    ),
                    memberKeys = emptyList(),
                    recipients = emptyList(),
                    localSigningKeyPair =
                        LocalSigningKeyPair(
                            publicKey = LOCAL_SIGNING_KEY,
                            privateKey = LOCAL_SIGNING_KEY
                        ),
                    membershipChange = null
                )

            assertTrue(result.isFailure)
            assertEquals(EPOCH, dao.findState(GROUP_ID)?.currentEpoch)
        }

    private suspend fun seedSecurityState() {
        dao.upsertState(
            GroupSecurityStateEntity(
                groupId = GROUP_ID,
                currentEpoch = EPOCH,
                welcomePacketId = "welcome-1",
                ownerContactId = REMOTE_CONTACT_ID,
                ownerSigningPublicKey = REMOTE_SIGNING_KEY,
                localSigningPublicKey = LOCAL_SIGNING_KEY,
                localRole = "MEMBER",
                updatedAtEpochMilliseconds = 100L
            )
        )
        dao.upsertMemberKeys(
            listOf(
                GroupMemberKeyEntity(
                    groupId = GROUP_ID,
                    epoch = EPOCH,
                    contactId = REMOTE_CONTACT_ID,
                    encryptionPublicKey = byteArrayOf(5),
                    signingPublicKey = REMOTE_SIGNING_KEY,
                    role = "OWNER"
                )
            )
        )
        keyStorage.save(GROUP_ID, EPOCH, GROUP_KEY)
    }

    private fun memberKey(epoch: Int): GroupMemberKeyEntity =
        GroupMemberKeyEntity(
            groupId = GROUP_ID,
            epoch = epoch,
            contactId = REMOTE_CONTACT_ID,
            encryptionPublicKey = byteArrayOf(5),
            signingPublicKey = REMOTE_SIGNING_KEY,
            role = "MEMBER"
        )

    private fun createRemoteMessage(text: String): EncryptedGroupMessage {
        val associatedData =
            payloadMapper.encodeMessageAssociatedData(
                version = 1,
                groupId = GROUP_ID,
                epoch = EPOCH,
                messageId = "remote-message",
                sentAtEpochMilliseconds = 456L
            )
        val ciphertext = text.encodeToByteArray().reversedArray()
        val signaturePayload =
            payloadMapper.encodeMessageSignature(
                associatedData = associatedData,
                nonce = NONCE,
                ciphertext = ciphertext
            )

        return EncryptedGroupMessage(
            version = 1,
            groupId = GROUP_ID,
            epoch = EPOCH,
            messageId = "remote-message",
            sentAtEpochMilliseconds = 456L,
            profilePicture = ProfilePictureMetadata(),
            nonce = NONCE,
            ciphertext = ciphertext,
            senderSignature = signaturePayload + REMOTE_SIGNING_KEY
        )
    }

    private class DeterministicGroupCrypto : GroupCrypto {
        var generatedGroupKeyCount = 0

        override suspend fun generateGroupKey(): Result<ByteArray> {
            generatedGroupKeyCount += 1
            return Result.success(GROUP_KEY)
        }

        override suspend fun generateInvitationChallenge(): Result<ByteArray> = Result.success(ByteArray(32) { index -> index.toByte() })

        override suspend fun wrapGroupKey(
            groupKey: ByteArray,
            recipientEncryptionPublicKey: ByteArray
        ): Result<ByteArray> = Result.success(groupKey + recipientEncryptionPublicKey)

        override suspend fun unwrapGroupKey(
            wrappedGroupKey: ByteArray,
            localEncryptionPublicKey: ByteArray,
            localEncryptionPrivateKey: ByteArray
        ): Result<ByteArray> = Result.success(wrappedGroupKey.copyOf(GROUP_KEY.size))

        override suspend fun encryptMessage(
            plaintext: ByteArray,
            associatedData: ByteArray,
            groupKey: ByteArray
        ): Result<GroupCiphertextDto> =
            Result.success(
                GroupCiphertextDto(
                    nonce = NONCE,
                    ciphertext = plaintext.reversedArray()
                )
            )

        override suspend fun decryptMessage(
            ciphertext: GroupCiphertextDto,
            associatedData: ByteArray,
            groupKey: ByteArray
        ): Result<ByteArray> = Result.success(ciphertext.ciphertext.reversedArray())

        override suspend fun sign(
            payload: ByteArray,
            signingPrivateKey: ByteArray
        ): Result<ByteArray> = Result.success(payload + signingPrivateKey)

        override suspend fun verify(
            payload: ByteArray,
            signature: ByteArray,
            signingPublicKey: ByteArray
        ): Result<Unit> =
            runCatching {
                check(signature.contentEquals(payload + signingPublicKey)) {
                    "Invalid deterministic signature"
                }
            }
    }

    private class InMemoryGroupKeyStore : GroupKeyLocalDataSource {
        private val values = mutableMapOf<Pair<String, Int>, ByteArray>()

        override suspend fun save(
            groupId: String,
            epoch: Int,
            groupKey: ByteArray
        ) {
            values[groupId to epoch] = groupKey.copyOf()
        }

        override suspend fun load(
            groupId: String,
            epoch: Int
        ): ByteArray? = values[groupId to epoch]?.copyOf()

        override suspend fun deleteBefore(
            groupId: String,
            epoch: Int
        ) {
            values.keys
                .filter { (storedGroupId, storedEpoch) ->
                    storedGroupId == groupId && storedEpoch < epoch
                }.forEach { key -> values.remove(key) }
        }

        override suspend fun deleteGroup(groupId: String) {
            values.keys
                .filter { (storedGroupId, _) -> storedGroupId == groupId }
                .forEach { key -> values.remove(key) }
        }

        override suspend fun all(): List<GroupKeyMaterial> =
            values.map { (reference, key) -> GroupKeyMaterial(reference.first, reference.second, key.copyOf()) }
    }

    private class InMemoryGroupSecurityDao : GroupSecurityDao {
        private val state = MutableStateFlow<GroupSecurityStateEntity?>(null)
        private val memberKeys = mutableListOf<GroupMemberKeyEntity>()

        override suspend fun upsertState(state: GroupSecurityStateEntity) {
            this.state.value = state
        }

        override suspend fun upsertMemberKeys(memberKeys: List<GroupMemberKeyEntity>) {
            memberKeys.forEach { incoming ->
                this.memberKeys.removeAll { existing ->
                    existing.groupId == incoming.groupId &&
                        existing.epoch == incoming.epoch &&
                        existing.contactId == incoming.contactId
                }
                this.memberKeys += incoming
            }
        }

        override suspend fun findState(groupId: String): GroupSecurityStateEntity? = state.value?.takeIf { storedState -> storedState.groupId == groupId }

        override fun observeState(groupId: String): Flow<GroupSecurityStateEntity?> =
            state.map { storedState ->
                storedState?.takeIf { it.groupId == groupId }
            }

        override suspend fun deleteState(groupId: String) {
            if (state.value?.groupId == groupId) {
                state.value = null
            }
        }

        override suspend fun deleteMemberKeys(groupId: String) {
            memberKeys.removeAll { member -> member.groupId == groupId }
        }

        override suspend fun deleteMemberKeysOfEpoch(groupId: String, epoch: Int) {
            memberKeys.removeAll { member -> member.groupId == groupId && member.epoch == epoch }
        }

        override suspend fun findMemberKey(
            groupId: String,
            epoch: Int,
            contactId: String
        ): GroupMemberKeyEntity? =
            memberKeys.firstOrNull { member ->
                member.groupId == groupId &&
                    member.epoch == epoch &&
                    member.contactId == contactId
            }

        override suspend fun findLatestMemberKey(
            groupId: String,
            contactId: String
        ): GroupMemberKeyEntity? =
            memberKeys
                .filter { member -> member.groupId == groupId && member.contactId == contactId }
                .maxByOrNull(GroupMemberKeyEntity::epoch)

        override suspend fun findMemberKeys(
            groupId: String,
            epoch: Int
        ): List<GroupMemberKeyEntity> =
            memberKeys.filter { member -> member.groupId == groupId && member.epoch == epoch }

        override fun observeCurrentMemberKeys(groupId: String): Flow<List<GroupMemberKeyEntity>> =
            state.map { currentState ->
                val epoch = currentState?.takeIf { it.groupId == groupId }?.currentEpoch
                if (epoch == null) {
                    emptyList()
                } else {
                    memberKeys.filter { member -> member.groupId == groupId && member.epoch == epoch }
                }
            }

        override suspend fun findAllCurrentMemberKeys(): List<GroupMemberKeyEntity> {
            val currentState = state.value ?: return emptyList()
            return memberKeys.filter { member ->
                member.groupId == currentState.groupId &&
                    member.epoch == currentState.currentEpoch
            }
        }

        override suspend fun updateLocalRole(
            groupId: String,
            role: String,
            updatedAtEpochMilliseconds: Long
        ): Int {
            val current = state.value ?: return 0
            if (current.groupId != groupId) return 0
            state.value = current.copy(localRole = role, updatedAtEpochMilliseconds = updatedAtEpochMilliseconds)
            return 1
        }
    }

    private companion object {
        const val GROUP_ID = "group-1"
        const val INVITATION_ID = "invitation-1"
        const val EPOCH = 1
        const val REMOTE_CONTACT_ID = "contact-remote"
        val GROUP_KEY = ByteArray(32) { index -> index.toByte() }
        val NONCE = byteArrayOf(1, 2, 3)
        val LOCAL_SIGNING_KEY = byteArrayOf(4)
        val REMOTE_SIGNING_KEY = byteArrayOf(6)
    }
}
