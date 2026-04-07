/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.analysis.api.fir.components

import org.jetbrains.kotlin.analysis.api.KaIdeApi
import org.jetbrains.kotlin.analysis.api.components.KaSubstitutorProvider
import org.jetbrains.kotlin.analysis.api.components.KaUnificationSubstitutorPolicy
import org.jetbrains.kotlin.analysis.api.fir.KaFirSession
import org.jetbrains.kotlin.analysis.api.fir.symbols.KaFirTypeParameterSymbol
import org.jetbrains.kotlin.analysis.api.fir.symbols.KaFirTypeParameterSymbolBase
import org.jetbrains.kotlin.analysis.api.fir.types.KaFirGenericSubstitutor
import org.jetbrains.kotlin.analysis.api.fir.types.KaFirMapBackedSubstitutor
import org.jetbrains.kotlin.analysis.api.fir.types.KaFirType
import org.jetbrains.kotlin.analysis.api.fir.utils.firSymbol
import org.jetbrains.kotlin.analysis.api.impl.base.components.KaBaseSessionComponent
import org.jetbrains.kotlin.analysis.api.lifetime.withValidityAssertion
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaTypeParameterSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaSubstitutor
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.analysis.api.types.KaTypeParameterType
import org.jetbrains.kotlin.backend.common.pop
import org.jetbrains.kotlin.fir.resolve.calls.overloads.ConeSimpleConstraintSystemImpl
import org.jetbrains.kotlin.fir.resolve.inference.ConeTypeParameterBasedTypeVariable
import org.jetbrains.kotlin.fir.resolve.inference.inferenceComponents
import org.jetbrains.kotlin.fir.resolve.inference.model.ConeFixVariableConstraintPosition
import org.jetbrains.kotlin.fir.resolve.substitution.ConeSubstitutorByMap
import org.jetbrains.kotlin.fir.resolve.substitution.chain
import org.jetbrains.kotlin.fir.resolve.substitution.substitutorByMap
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.scopes.substitutorForSuperType
import org.jetbrains.kotlin.fir.symbols.ConeTypeParameterLookupTag
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.asCone
import org.jetbrains.kotlin.resolve.calls.inference.components.ConstraintSystemCompletionMode
import org.jetbrains.kotlin.resolve.calls.inference.components.TypeVariableDirectionCalculator
import org.jetbrains.kotlin.resolve.calls.inference.model.InferredEmptyIntersectionWarning
import org.jetbrains.kotlin.types.AbstractTypeChecker

internal class KaFirSubstitutorProvider(
    override val analysisSessionProvider: () -> KaFirSession
) : KaBaseSessionComponent<KaFirSession>(), KaSubstitutorProvider, KaFirSessionComponent {
    override fun createInheritanceTypeSubstitutor(subClass: KaClassSymbol, superClass: KaClassSymbol): KaSubstitutor? {
        withValidityAssertion {
            if (subClass == superClass) return KaSubstitutor.Empty(token)

            val baseFirSymbol = subClass.firSymbol
            val superFirSymbol = superClass.firSymbol
            val inheritancePath = collectInheritancePath(baseFirSymbol, superFirSymbol) ?: return null
            val substitutors = inheritancePath.map { (type, symbol) ->
                type.substitutorForSuperType(rootModuleSession, symbol)
            }
            return when (substitutors.size) {
                0 -> KaSubstitutor.Empty(token)
                else -> {
                    val chained = substitutors.reduce { left, right -> left.chain(right) }
                    firSymbolBuilder.typeBuilder.buildSubstitutor(chained)
                }
            }
        }
    }

    private fun collectInheritancePath(
        baseSymbol: FirClassSymbol<*>,
        superSymbol: FirClassSymbol<*>,
    ): List<Pair<ConeClassLikeType, FirRegularClassSymbol>>? {
        val stack = mutableListOf<Pair<ConeClassLikeType, FirRegularClassSymbol>>()
        var result: List<Pair<ConeClassLikeType, FirRegularClassSymbol>>? = null

        fun dfs(symbol: FirClassSymbol<*>) {
            for (superType in symbol.resolvedSuperTypes) {
                if (result != null) {
                    return
                }
                if (superType !is ConeClassLikeType) continue
                val superClassSymbol = superType.toRegularClassSymbol(rootModuleSession) ?: continue
                stack += superType to superClassSymbol
                if (superClassSymbol == superSymbol) {
                    result = stack.toList()
                    check(stack.removeLast().second == superClassSymbol)
                    break
                }
                dfs(superClassSymbol)
                check(stack.removeLast().second == superClassSymbol)
            }
        }

        dfs(baseSymbol)
        return result?.reversed()
    }

    override fun createSubstitutor(mappings: Map<KaTypeParameterSymbol, KaType>): KaSubstitutor = withValidityAssertion {
        if (mappings.isEmpty()) return KaSubstitutor.Empty(token)

        val substitution = buildMap {
            mappings.forEach { (typeParameterSymbol, type) ->
                check(typeParameterSymbol is KaFirTypeParameterSymbolBase<*>)
                check(type is KaFirType)
                put(typeParameterSymbol.firSymbol, type.coneType)
            }
        }

        return when (val coneSubstitutor = substitutorByMap(substitution, analysisSession.firSession)) {
            is ConeSubstitutorByMap -> KaFirMapBackedSubstitutor(coneSubstitutor, analysisSession.firSymbolBuilder)
            else -> KaFirGenericSubstitutor(coneSubstitutor, analysisSession.firSymbolBuilder)
        }
    }

    @KaIdeApi
    override fun createUnificationSubstitutor(
        candidateType: KaType,
        targetType: KaType,
        constructionPolicy: KaUnificationSubstitutorPolicy,
    ): KaSubstitutor? = withValidityAssertion {
        createUnificationSubstitutor(listOf(candidateType to targetType), constructionPolicy)
    }

    override fun createUnificationSubstitutor(
        candidateTypesToTargetTypes: List<Pair<KaType, KaType>>,
        constructionPolicy: KaUnificationSubstitutorPolicy
    ): KaSubstitutor? = withValidityAssertion {
        with(analysisSession) {
            /**
             * Retrieves all top-level type arguments involved in the signature of [this].
             *
             * MyClass<A, Pair<A, B>, List<Int>>.unwrapTypeArguments() -> {A, B}
             */
            fun KaType.collectTypeArgumentsFromTheSignature(): Set<KaTypeParameterSymbol> {
                return when (this) {
                    is KaTypeParameterType -> setOf(symbol)
                    is KaClassType -> this.typeArguments.flatMapTo(mutableSetOf()) { typeProjection ->
                        typeProjection.type?.collectTypeArgumentsFromTheSignature() ?: emptySet()
                    }
                    else -> emptySet()
                }
            }

            /**
             * Retrieves all type arguments [this] depends on. This includes direct type arguments as well as their transitive bounds.
             */
            fun KaType.getAllTypeArgumentDependencies(): Set<KaTypeParameterSymbol> {
                val processingList = collectTypeArgumentsFromTheSignature().toMutableList()
                val result = processingList.toMutableSet()
                while (processingList.isNotEmpty()) {
                    val typeArgument = processingList.pop()
                    val upperBounds = typeArgument.upperBounds.flatMap { it.collectTypeArgumentsFromTheSignature() }.ifEmpty { continue }
                    upperBounds.forEach { upperBound ->
                        if (result.add(upperBound)) {
                            processingList.add(upperBound)
                        }
                    }
                }
                return result
            }

            if (candidateTypesToTargetTypes.isEmpty()) {
                return KaSubstitutor.Empty(analysisSession.token)
            }

            val candidateTypeParameters = mutableSetOf<KaTypeParameterSymbol>()
            val targetTypeParameters = mutableSetOf<KaTypeParameterSymbol>()
            candidateTypesToTargetTypes.forEach { (candidateType, targetType) ->
                candidateTypeParameters.addAll(candidateType.getAllTypeArgumentDependencies())
                targetTypeParameters.addAll(targetType.getAllTypeArgumentDependencies())
            }

            /**
             * If types in all the pairs do not depend on any type parameters,
             * a regular [org.jetbrains.kotlin.analysis.api.components.KaTypeRelationChecker.isSubtypeOf] is called.
             */
            if (targetTypeParameters.isEmpty() && candidateTypeParameters.isEmpty()) {
                return KaSubstitutor.Empty(analysisSession.token).takeIf {
                    candidateTypesToTargetTypes.all { (candidateType, targetType) ->
                        candidateType.isSubtypeOf(targetType)
                    }
                }
            }

            /**
             * Contains all free type parameters. Free type parameters are parameters for which the constraint system will try
             * to find a mapping to satisfy the constraints.
             *
             * The final list depends on the [constructionPolicy].
             * If we have to check whether the constraints are valid for any values of the type parameters ([KaUnificationSubstitutorPolicy.UNIVERSAL]),
             * we have to exclude type parameters involved in the candidate types.
             * If we include candidate type parameters as well, the constraint system could assign any types to them to satisfy the constraint system.
             * ```kotlin
             * fun <TARGET: Number> foo(target: TARGET) {}
             *
             * fun <CANDIDATE: Any> bar(candidate: CANDIDATE) {}
             * ```
             * Here `CANDIDATE` type is not necessarily a subtype of `TARGET`. However, if we include `CANDIDATE` in the constraint system,
             * the constraint system will not have any contradictions as `CANDIDATE -> TARGET` mapping satisfies the `CANDIDATE <: TARGET` constraint.
             *
             * If we just need to find any mapping for which the constraints hold ([KaUnificationSubstitutorPolicy.EXISTENTIAL]),
             * we include candidate type parameters as well.
             */
            val allInvolvedTypeParameters = if (constructionPolicy == KaUnificationSubstitutorPolicy.UNIVERSAL) {
                targetTypeParameters - candidateTypeParameters
            } else {
                targetTypeParameters + candidateTypeParameters
            }.distinct()

            val coneTypeParameterList = allInvolvedTypeParameters.map { kaTypeParameter ->
                require(kaTypeParameter is KaFirTypeParameterSymbol)
                ConeTypeParameterLookupTag(kaTypeParameter.firSymbol)
            }

            val constraintSystem = ConeSimpleConstraintSystemImpl(firSession.inferenceComponents.createConstraintSystem(), firSession)
            val typeSubstitutor = constraintSystem.registerTypeVariables(coneTypeParameterList)

            with(constraintSystem.context) {
                candidateTypesToTargetTypes.forEach { (candidateType, targetType) ->
                    val preparedCandidateType = AbstractTypeChecker.prepareType(
                        constraintSystem.context,
                        typeSubstitutor.safeSubstitute(candidateType.coneType)
                    ).let {
                        /**
                         * Here it's important to use [org.jetbrains.kotlin.types.model.TypeSystemInferenceExtensionContext.captureFromExpression] whenever possible.
                         * It sets the capture status to [org.jetbrains.kotlin.types.model.CaptureStatus.FROM_EXPRESSION] for captured types
                         * instead of [org.jetbrains.kotlin.types.model.CaptureStatus.FOR_SUBTYPING],
                         * which helps to avoid approximation of captured types during the constraint calculation.
                         *
                         * Otherwise, it can produce unwanted constraints like UPPER(Nothing) and LOWER(Any?) (from CapturedType(*) <:> TypeVariable(E))
                         * in the type inference context due to the approximation of captured types.
                         *
                         * @see org.jetbrains.kotlin.resolve.calls.inference.components.ConstraintInjector.TypeCheckerStateForConstraintInjector.addNewIncorporatedConstraint
                         */
                        constraintSystem.context.captureFromExpression(it) ?: it
                    }

                    val substitutedTargetType = typeSubstitutor.safeSubstitute(targetType.coneType)

                    constraintSystem.addSubtypeConstraint(preparedCandidateType, substitutedTargetType)
                }
            }

            if (constraintSystem.hasContradiction()) {
                return null
            }

            val substitutor = constraintSystem.fixTypeVariablesAndGetSubstitutor()

            return substitutor.takeIf {
                // Some errors in the system like can occur during the variable fixation, so they need to be additionally checked.
                // `constraintSystem.hasContradiction` checks ERROR-level errors in the system.
                // We also explicitly check for a WARNING-level error InferredEmptyIntersectionWarning to avoid mappings involving empty intersection types.
                // It can be reported either as an ERROR (InferredEmptyIntersectionError) or a WARNING level issue depending on the language settings.
                !constraintSystem.hasContradiction()
                        && constraintSystem.system.errors.none { error -> error is InferredEmptyIntersectionWarning }
                        && it.isUnificationCorrect(candidateTypesToTargetTypes)
            }
        }
    }

    /**
     * Fixes variables in [this] and provides a substitutor from the stored constraints.
     */
    private fun ConeSimpleConstraintSystemImpl.fixTypeVariablesAndGetSubstitutor(): KaSubstitutor {
        with(system) {
            val inferenceComponents = session.inferenceComponents

            while (notFixedTypeVariables.isNotEmpty()) {
                val variableForFixation =
                    inferenceComponents.variableFixationFinder.findFirstVariableForFixation(
                        allTypeVariables = notFixedTypeVariables.keys.toList(),
                        postponedKtPrimitives = emptyList(),
                        completionMode = ConstraintSystemCompletionMode.FULL,
                        // Can be any type. Only affects the fixation with completionMode = ConstraintSystemCompletionMode.PARTIAL
                        topLevelType = analysisSession.builtinTypes.nullableAny.coneType,
                    ) ?: break

                val variableWithConstraints = notFixedTypeVariables.getValue(variableForFixation.variable)
                val resultType = inferenceComponents.resultTypeResolver.findResultType(
                    variableWithConstraints,
                    TypeVariableDirectionCalculator.ResolveDirection.UNKNOWN,
                )

                fixVariable(
                    variableWithConstraints.typeVariable,
                    resultType,
                    ConeFixVariableConstraintPosition(variableWithConstraints.typeVariable),
                )
            }


            /**
             * The substitutor acquired from the fixation is [org.jetbrains.kotlin.fir.resolve.substitution.ConeTypeSubstitutorByTypeConstructor].
             * For debug / rendering purposes and simplicity, it has to be turned into a map-based substitutor.
             */
            val substitution = fixedTypeVariables.mapNotNull { (constructor, type) ->
                val variable = allTypeVariables[constructor] as? ConeTypeParameterBasedTypeVariable ?: return@mapNotNull null
                variable.typeParameterSymbol to type.asCone()
            }.toMap()

            val coneSubstitutorByMap = substitutorByMap(
                substitution,
                analysisSession.firSession,
                allowIdenticalSubstitution = false
            )
            return coneSubstitutorByMap.toKaSubstitutor()
        }
    }

    private fun KaSubstitutor.isUnificationCorrect(candidateTypesToTargetTypes: List<Pair<KaType, KaType>>): Boolean {
        with(analysisSession) {
            return candidateTypesToTargetTypes.all { (candidate, target) ->
                substitute(candidate).isSubtypeOf(substitute(target))
            }
        }
    }
}
