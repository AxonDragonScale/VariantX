package com.github.axondragonscale.variantx.model

const val DEFAULT_BUILD_TYPE = "debug"

data class VariantSelection(
    val selectedModuleGradlePath: String = "",
    val flavorSelections: Map<String, String> = emptyMap(),
    val selectedBuildType: String = DEFAULT_BUILD_TYPE,
) {
    fun composeVariantName(dimensionOrder: List<String>): String {
        val flavors = dimensionOrder.mapNotNull { dimension ->
            flavorSelections[dimension]?.takeIf { it.isNotEmpty() }
        }
        if (flavors.isEmpty()) return selectedBuildType

        val flavorPart = flavors.mapIndexed { index, flavor -> flavorSegment(flavor, index) }.joinToString("")
        return flavorPart + selectedBuildType.uppercaseFirstChar()
    }

    companion object {
        fun fromVariantName(
            variantName: String,
            moduleGradlePath: String,
            dimensionOrder: List<String>,
            flavorsPerDimension: Map<String, List<String>>,
            buildTypes: List<String>,
        ): VariantSelection? {
            if (variantName.isEmpty()) return null
            val dimensions = activeDimensions(dimensionOrder, flavorsPerDimension)

            for (buildType in buildTypes.sortedByDescending { it.length }) {
                if (dimensions.isEmpty()) {
                    if (variantName == buildType) {
                        return VariantSelection(moduleGradlePath, emptyMap(), buildType)
                    }
                    continue
                }

                val suffix = buildType.uppercaseFirstChar()
                if (!variantName.endsWith(suffix) || variantName.length <= suffix.length) continue

                val flavorPart = variantName.dropLast(suffix.length)
                val flavors = decomposeFlavors(flavorPart, dimensions, flavorsPerDimension) ?: continue
                return VariantSelection(moduleGradlePath, flavors, buildType)
            }
            return null
        }

        private fun decomposeFlavors(
            flavorPart: String,
            dimensionOrder: List<String>,
            flavorsPerDimension: Map<String, List<String>>,
        ): Map<String, String>? {
            val result = linkedMapOf<String, String>()

            fun search(index: Int, remaining: String): Boolean {
                if (index == dimensionOrder.size) return remaining.isEmpty()
                val dimension = dimensionOrder[index]
                val candidates = flavorsPerDimension[dimension]?.sortedByDescending { it.length }
                    ?: return false
                for (candidate in candidates) {
                    val segment = flavorSegment(candidate, index)
                    if (segment.isEmpty() || !remaining.startsWith(segment)) continue
                    result[dimension] = candidate
                    if (search(index + 1, remaining.substring(segment.length))) return true
                    result.remove(dimension)
                }
                return false
            }

            return if (search(0, flavorPart)) result else null
        }
    }
}

internal fun activeDimensions(
    dimensionOrder: List<String>,
    flavorsPerDimension: Map<String, List<String>>,
): List<String> = dimensionOrder.filter { !flavorsPerDimension[it].isNullOrEmpty() }

internal fun String.uppercaseFirstChar(): String = replaceFirstChar { it.uppercase() }

// AGP variant names lowercase the first flavor, then uppercase later flavors and the build type.
private fun flavorSegment(flavor: String, index: Int): String =
    if (index == 0) flavor.replaceFirstChar { it.lowercase() } else flavor.uppercaseFirstChar()

