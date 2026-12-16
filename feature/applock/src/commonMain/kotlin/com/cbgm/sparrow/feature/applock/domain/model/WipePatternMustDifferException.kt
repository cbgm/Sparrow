package com.cbgm.sparrow.feature.applock.domain.model

import com.cbgm.sparrow.core.util.result.ExpectedFailure

class WipePatternMustDifferException :
    IllegalArgumentException(
        "The wipe pattern must be different from the unlock pattern"
    ),
    ExpectedFailure
