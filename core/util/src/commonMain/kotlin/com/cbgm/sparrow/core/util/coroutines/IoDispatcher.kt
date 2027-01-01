package com.cbgm.sparrow.core.util.coroutines

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Dispatchers.IO for shared code. On iOS it needs the import kotlinx.coroutines.IO, which Android sees as unused; the
 * platforms provide it here, so shared code needs neither.
 */
expect val ioDispatcher: CoroutineDispatcher
