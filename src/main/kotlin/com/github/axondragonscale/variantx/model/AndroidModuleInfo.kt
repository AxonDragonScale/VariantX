package com.github.axondragonscale.variantx.model

/**
 * @property moduleName IntelliJ module name, used to look up the [com.intellij.openapi.module.Module] instance.
 * @property gradlePath Gradle project path, used for tasks and persisted state.
 */
data class AndroidModuleInfo(
    val moduleName: String,
    val displayName: String,
    val gradlePath: String,
    val flavorDimensions: List<String>,
    val flavorsPerDimension: Map<String, List<String>>,
    val buildTypes: List<String>,
    val availableVariants: Set<String>,
    val currentVariant: String?,
) {
    val activeFlavorDimensions: List<String>
        get() = activeDimensions(flavorDimensions, flavorsPerDimension)

    fun flavorsFor(dimension: String): List<String> = flavorsPerDimension[dimension].orEmpty()

    fun variantName(selection: VariantSelection): String =
        selection.composeVariantName(activeFlavorDimensions)

    fun selectionForVariant(variantName: String): VariantSelection? =
        VariantSelection.fromVariantName(
            variantName = variantName,
            moduleGradlePath = gradlePath,
            dimensionOrder = activeFlavorDimensions,
            flavorsPerDimension = flavorsPerDimension,
            buildTypes = buildTypes,
        )

    fun isValidSelection(selection: VariantSelection): Boolean {
        if (selection.selectedModuleGradlePath != gradlePath) return false
        if (selection.selectedBuildType !in buildTypes) return false

        val dimensions = activeFlavorDimensions
        if (selection.flavorSelections.keys != dimensions.toSet()) return false
        if (dimensions.any { selection.flavorSelections[it] !in flavorsFor(it) }) return false

        return isVariantAvailable(variantName(selection))
    }

    private fun isVariantAvailable(variantName: String): Boolean =
        availableVariants.isEmpty() || variantName in availableVariants
}
