package com.cbgm.sparrow

import org.koin.core.module.Module

/** The Play build adds nothing: files are chosen in the system file picker, without a storage permission. */
internal val distributionModules: List<Module> = emptyList()
