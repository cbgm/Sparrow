package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneNumberBindingRepository
import com.cbgm.sparrow.protocol.phone.PhoneNumberBinding
import com.cbgm.sparrow.protocol.phone.PhoneNumberBindingSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PhoneNumberBindingRepositoryImpl(
    private val bindingSource: PhoneNumberBindingSource
) : PhoneNumberBindingRepository {
    override fun observe(): Flow<PhoneNumberBindingStatus> =
        bindingSource.binding.map { binding ->
            when (binding) {
                PhoneNumberBinding.UNKNOWN -> PhoneNumberBindingStatus.UNKNOWN
                PhoneNumberBinding.BOUND -> PhoneNumberBindingStatus.BOUND
                PhoneNumberBinding.NEEDS_VERIFICATION -> PhoneNumberBindingStatus.NEEDS_VERIFICATION
            }
        }

    override fun requestClaim() = bindingSource.requestClaim()
}
