package com.cbgm.sparrow.feature.identity.domain.model

/** The keys belong to a different identity than the one stored on this device. */
class IdentityMismatchException : IllegalStateException("The keys belong to a different identity")
