package com.cbgm.sparrow.core.crypto.di

import com.cbgm.sparrow.core.crypto.InitializeCryptoRuntime
import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.core.crypto.backup.SodiumBackupArchiveCipher
import com.cbgm.sparrow.core.crypto.blob.BlobCipher
import com.cbgm.sparrow.core.crypto.blob.SodiumBlobCipher
import com.cbgm.sparrow.core.crypto.circuit.CircuitCipher
import com.cbgm.sparrow.core.crypto.circuit.SodiumCircuitCipher
import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.hash.Sha256CryptoHash
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.crypto.random.SodiumSecureRandomGenerator
import com.cbgm.sparrow.core.crypto.sealing.SealedMessageCipher
import com.cbgm.sparrow.core.crypto.sealing.SodiumSealedMessageCipher
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.crypto.signature.SodiumDetachedSignatureCrypto
import com.cbgm.sparrow.core.crypto.transport.Base64TransportPayloadCodec
import com.cbgm.sparrow.core.crypto.transport.EncryptedIncomingTransportMessageDecoder
import com.cbgm.sparrow.core.crypto.transport.IncomingTransportMessageDecoder
import com.cbgm.sparrow.core.crypto.transport.SodiumTransportMessageCipher
import com.cbgm.sparrow.core.crypto.transport.TransportMessageCipher
import com.cbgm.sparrow.core.crypto.transport.TransportPayloadCodec
import org.koin.dsl.module

val cryptoModule =
    module {
        single {
            InitializeCryptoRuntime()
        }

        single<CryptoHash> {
            Sha256CryptoHash()
        }

        single<BackupArchiveCipher> {
            SodiumBackupArchiveCipher()
        }

        single<BlobCipher> {
            SodiumBlobCipher()
        }

        single<SealedMessageCipher> {
            SodiumSealedMessageCipher()
        }
        single<CircuitCipher> {
            SodiumCircuitCipher()
        }

        single<SecureRandomGenerator> {
            SodiumSecureRandomGenerator()
        }

        single<DetachedSignatureCrypto> {
            SodiumDetachedSignatureCrypto()
        }

        single<TransportMessageCipher> {
            SodiumTransportMessageCipher()
        }

        single<TransportPayloadCodec> {
            Base64TransportPayloadCodec()
        }

        single<IncomingTransportMessageDecoder> {
            EncryptedIncomingTransportMessageDecoder(
                payloadCodec = get(),
                transportCipher = get()
            )
        }
    }
