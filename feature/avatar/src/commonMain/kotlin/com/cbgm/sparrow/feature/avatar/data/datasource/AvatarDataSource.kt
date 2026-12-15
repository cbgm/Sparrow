package com.cbgm.sparrow.feature.avatar.data.datasource

import com.cbgm.sparrow.feature.avatar.domain.model.Avatar
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class AvatarDataSource(
    private val localProfilePicture: LocalProfilePictureDataSource,
    private val contactProfilePictures: ContactProfilePictureDataSource,
    private val groupAvatars: GroupAvatarDataSource
) {
    fun observe(target: AvatarTarget): Flow<Avatar> =
        when (target) {
            AvatarTarget.LocalUser ->
                localProfilePicture.observe().map { picture ->
                    Avatar(target = target, changedAtEpochMilliseconds = picture.changedAtEpochMilliseconds, bytes = picture.bytes)
                }

            is AvatarTarget.User ->
                contactProfilePictures.observe(target.id).map { picture ->
                    Avatar(target = target, changedAtEpochMilliseconds = picture.changedAtEpochMilliseconds, bytes = picture.bytes)
                }

            is AvatarTarget.Group ->
                groupAvatars.observe(target.id).map { avatar ->
                    Avatar(target = target, changedAtEpochMilliseconds = avatar.changedAtEpochMilliseconds, bytes = avatar.bytes)
                }
        }
}
