package com.github.axondragonscale.variantx.model

/**
 * A pinned variant combination.
 * Mutable properties with defaults are required for XML state serialization.
 */
data class FavoriteVariant(
    var moduleGradlePath: String = "",
    var flavorSelections: MutableMap<String, String> = mutableMapOf(),
    var buildType: String = DEFAULT_BUILD_TYPE,
    var variantName: String = "",
) {
    fun toVariantSelection(): VariantSelection = VariantSelection(
        selectedModuleGradlePath = moduleGradlePath,
        flavorSelections = flavorSelections.toMap(),
        selectedBuildType = buildType,
    )

    fun matches(selection: VariantSelection): Boolean = toVariantSelection() == selection

    fun sameVariantAs(other: FavoriteVariant): Boolean = toVariantSelection() == other.toVariantSelection()

    fun isValid(moduleInfo: AndroidModuleInfo?): Boolean {
        if (moduleInfo == null) return false
        val selection = toVariantSelection()
        return moduleInfo.isValidSelection(selection) && variantName == moduleInfo.variantName(selection)
    }

    companion object {
        fun fromSelection(selection: VariantSelection, moduleInfo: AndroidModuleInfo): FavoriteVariant =
            FavoriteVariant(
                moduleGradlePath = selection.selectedModuleGradlePath,
                flavorSelections = selection.flavorSelections.toMutableMap(),
                buildType = selection.selectedBuildType,
                variantName = moduleInfo.variantName(selection),
            )
    }
}
