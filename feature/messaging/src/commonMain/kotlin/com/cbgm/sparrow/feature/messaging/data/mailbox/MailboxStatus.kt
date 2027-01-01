package com.cbgm.sparrow.feature.messaging.data.mailbox

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.messaging.data.route.circuit.CircuitMailboxUnreachableException
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxGoneException
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxNodeUnavailableException
import com.cbgm.sparrow.feature.messaging.domain.rule.isRecoverableConnectivityFailure
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode

/** A 5xx from the node's proxy means the node is down, a missing mailbox that it is gone; anything else is an error. */
internal suspend fun HttpResponse.checkMailboxStatus(
    action: String,
    accepted: Boolean
) {
    when {
        accepted -> Unit
        status in NODE_DOWN -> throw MailboxNodeUnavailableException(IllegalStateException("$action failed with $status"))
        status in MAILBOX_GONE -> throw MailboxGoneException(status.value)
        // The node names why it refused (for example MAILBOX_NOT_FOUND or MAILBOX_QUOTA_EXCEEDED); keep it for the log.
        else -> error("$action failed with $status ${safeCall(logFailure = false) { bodyAsText().take(MAX_REASON_LENGTH) }.getOrDefault("")}".trim())
    }
}

/** The mailbox no longer exists for this capability; revoking it again can never succeed. */
internal val MAILBOX_GONE = setOf(HttpStatusCode.NotFound, HttpStatusCode.Gone, HttpStatusCode.Unauthorized)

private val NODE_DOWN = setOf(HttpStatusCode.BadGateway, HttpStatusCode.ServiceUnavailable, HttpStatusCode.GatewayTimeout)

/**
 * A node that does not answer, directly or to the session node at the end of the circuit, is down for now: an expected
 * failure that the next sync retries, not an error.
 */
internal fun <T> Result<T>.markingNodeUnavailable(): Result<T> =
    exceptionOrNull()
        ?.takeIf { error ->
            error is ServerResponseException ||
                error is CircuitMailboxUnreachableException ||
                error.isRecoverableConnectivityFailure()
        }
        ?.let { error -> Result.failure(MailboxNodeUnavailableException(error)) }
        ?: this

private const val MAX_REASON_LENGTH = 200
