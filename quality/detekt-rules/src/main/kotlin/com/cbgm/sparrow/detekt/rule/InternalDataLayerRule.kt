package com.cbgm.sparrow.detekt.rule

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedDeclaration

/**
 * Only `domain` of a feature is its public API: repositories, datasources, DTOs and mappers stay `internal`, so another
 * module can reach a feature's data only through its use cases.
 */
class InternalDataLayerRule(
    config: Config,
) : Rule(
    config = config,
    description =
        "Top-level declarations in a feature's data layer must be internal or private.",
) {

    override fun visitKtFile(
        file: KtFile,
    ) {
        super.visitKtFile(file)

        if (!file.packageFqName.asString().isFeatureDataPackage()) {
            return
        }

        file.declarations
            .filterIsInstance<KtNamedDeclaration>()
            .filterNot { declaration ->
                declaration.hasModifier(KtTokens.INTERNAL_KEYWORD) ||
                    declaration.hasModifier(KtTokens.PRIVATE_KEYWORD) ||
                    declaration.hasModifier(KtTokens.ACTUAL_KEYWORD)
            }
            .forEach { declaration ->
                report(
                    Finding(
                        entity = Entity.from(declaration),
                        message = "${declaration.name} is in a feature's data layer and must be internal.",
                    ),
                )
            }
    }

    private fun String.isFeatureDataPackage(): Boolean {
        val segments = split('.')
        val feature = segments.indexOf("feature")
        return feature >= 0 && "data" in segments.drop(feature + 2)
    }
}
