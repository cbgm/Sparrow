package com.cbgm.sparrow.detekt.rule

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression

/**
 * `runCatching` also catches `CancellationException` and never logs; app code uses `safeCall` / `safeSuspendCall` from
 * `core.util.result`. Tests, the server and the build logic are not checked.
 */
class NoRunCatchingRule(
    config: Config,
) : Rule(
    config = config,
    description =
        "Use safeCall or safeSuspendCall instead of runCatching in app code.",
) {

    override fun visitCallExpression(
        expression: KtCallExpression,
    ) {
        super.visitCallExpression(expression)

        if (expression.calleeExpression?.text != "runCatching" || !expression.isInsideAppSource()) {
            return
        }

        report(
            Finding(
                entity = Entity.from(expression),
                message = "Use safeCall or safeSuspendCall (core.util.result) instead of runCatching.",
            ),
        )
    }
}

private fun KtCallExpression.isInsideAppSource(): Boolean {
    val path = containingKtFile.virtualFilePath.replace('\\', '/')
    val packageName = containingKtFile.packageFqName.asString()
    val isTestSource = listOf(
        "/commonTest/",
        "/androidHostTest/",
        "/androidDeviceTest/",
        "/jvmTest/",
        "/iosTest/",
        "/test/",
        "/androidTest/",
    ).any(path::contains)
    val isOutsideApp = listOf(
        "com.cbgm.sparrow.server",
        "com.cbgm.sparrow.buildlogic",
        "com.cbgm.sparrow.detekt",
    ).any(packageName::startsWith)
    return path.contains("/src/") && !isTestSource && !isOutsideApp
}
