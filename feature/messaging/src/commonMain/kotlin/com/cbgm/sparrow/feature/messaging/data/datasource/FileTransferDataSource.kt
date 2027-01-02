package com.cbgm.sparrow.feature.messaging.data.datasource

/** Runs one file transfer's requests on a route of their own. */
internal interface FileTransferDataSource {
    suspend fun <T> transfer(block: suspend (FileTransferRouteDataSource) -> T): T
}
