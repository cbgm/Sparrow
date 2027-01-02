package com.cbgm.sparrow.feature.chats.data.repository

import com.cbgm.sparrow.core.packet.message.GroupMessageContentCodec
import com.cbgm.sparrow.feature.chats.data.datasource.GroupPinDataSource
import com.cbgm.sparrow.feature.chats.data.mapper.toDomain
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupPin
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupPinReadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class GroupPinReadRepositoryImpl(
    private val dataSource: GroupPinDataSource,
    private val groupMessageContentCodec: GroupMessageContentCodec
) : GroupPinReadRepository {
    override fun observe(groupId: String): Flow<GroupPin?> =
        dataSource
            .observe(groupId)
            .map { entity -> entity?.toDomain(groupMessageContentCodec) }
}
