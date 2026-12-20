package com.github.axondragonscale.variantx

import com.github.axondragonscale.variantx.model.VariantSelection
import org.junit.Assert.assertEquals
import org.junit.Test

class VariantSelectionTest {

    @Test
    fun `no dimensions returns build type only`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            selectedBuildType = "debug",
        )
        assertEquals("debug", selection.composeVariantName(emptyList()))
    }

    @Test
    fun `single dimension composes correctly`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            selectedBuildType = "debug",
        )
        assertEquals("stagingDebug", selection.composeVariantName(listOf("environment")))
    }

    @Test
    fun `multiple dimensions composes in order`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf(
                "environment" to "staging",
                "tier" to "free",
            ),
            selectedBuildType = "release",
        )
        assertEquals(
            "stagingFreeRelease",
            selection.composeVariantName(listOf("environment", "tier")),
        )
    }

    @Test
    fun `three dimensions composes correctly`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf(
                "environment" to "staging",
                "tier" to "premium",
                "api" to "minApi21",
            ),
            selectedBuildType = "debug",
        )
        assertEquals(
            "stagingPremiumMinApi21Debug",
            selection.composeVariantName(listOf("environment", "tier", "api")),
        )
    }

    @Test
    fun `release build type`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("env" to "prod"),
            selectedBuildType = "release",
        )
        assertEquals("prodRelease", selection.composeVariantName(listOf("env")))
    }

    @Test
    fun `empty flavor selections returns build type unchanged`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            selectedBuildType = "debug",
        )
        assertEquals("debug", selection.composeVariantName(listOf("environment", "tier")))
    }

    @Test
    fun `empty flavor value is skipped`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mapOf("environment" to ""),
            selectedBuildType = "debug",
        )
        assertEquals("debug", selection.composeVariantName(listOf("environment")))
    }

    @Test
    fun `missing dimension is skipped and first present flavor is lowercased`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("tier" to "free"),
            selectedBuildType = "debug",
        )
        assertEquals("freeDebug", selection.composeVariantName(listOf("environment", "tier")))
    }

    @Test
    fun `fromVariantName decomposes no-flavor variant`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "debug",
            moduleGradlePath = ":app",
            dimensionOrder = emptyList(),
            flavorsPerDimension = emptyMap(),
            buildTypes = listOf("debug", "release"),
        )
        assertEquals("debug", selection?.selectedBuildType)
        assertEquals(emptyMap<String, String>(), selection?.flavorSelections)
    }

    @Test
    fun `fromVariantName decomposes single dimension`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "stagingDebug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment"),
            flavorsPerDimension = mapOf("environment" to listOf("staging", "prod")),
            buildTypes = listOf("debug", "release"),
        )
        assertEquals("staging", selection?.flavorSelections?.get("environment"))
        assertEquals("debug", selection?.selectedBuildType)
    }

    @Test
    fun `fromVariantName decomposes multiple dimensions`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "stagingFreeRelease",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment", "tier"),
            flavorsPerDimension = mapOf(
                "environment" to listOf("staging", "prod"),
                "tier" to listOf("free", "premium"),
            ),
            buildTypes = listOf("debug", "release"),
        )
        assertEquals("staging", selection?.flavorSelections?.get("environment"))
        assertEquals("free", selection?.flavorSelections?.get("tier"))
        assertEquals("release", selection?.selectedBuildType)
    }

    @Test
    fun `fromVariantName prefers longest flavor match to avoid prefix ambiguity`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "proPlusDebug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("tier"),
            flavorsPerDimension = mapOf("tier" to listOf("pro", "proPlus")),
            buildTypes = listOf("debug"),
        )
        assertEquals("proPlus", selection?.flavorSelections?.get("tier"))
        assertEquals("debug", selection?.selectedBuildType)
    }

    @Test
    fun `fromVariantName round-trips composeVariantName`() {
        val dimensions = listOf("environment", "tier", "api")
        val flavorsPerDimension = mapOf(
            "environment" to listOf("staging", "prod"),
            "tier" to listOf("free", "premium"),
            "api" to listOf("minApi21", "minApi24"),
        )
        val original = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf(
                "environment" to "staging",
                "tier" to "premium",
                "api" to "minApi21",
            ),
            selectedBuildType = "release",
        )
        val variantName = original.composeVariantName(dimensions)
        val decomposed = VariantSelection.fromVariantName(
            variantName = variantName,
            moduleGradlePath = ":app",
            dimensionOrder = dimensions,
            flavorsPerDimension = flavorsPerDimension,
            buildTypes = listOf("debug", "release"),
        )
        assertEquals(original.flavorSelections, decomposed?.flavorSelections)
        assertEquals(original.selectedBuildType, decomposed?.selectedBuildType)
    }

    @Test
    fun `fromVariantName backtracks when a longer flavor prefix breaks later dimensions`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "stagingBetaDebug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment", "tier"),
            flavorsPerDimension = mapOf(
                "environment" to listOf("staging", "stagingBeta"),
                "tier" to listOf("beta", "free"),
            ),
            buildTypes = listOf("debug"),
        )
        assertEquals("staging", selection?.flavorSelections?.get("environment"))
        assertEquals("beta", selection?.flavorSelections?.get("tier"))
        assertEquals("debug", selection?.selectedBuildType)
    }

    @Test
    fun `fromVariantName ignores declared dimensions with no flavors`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "debug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment"),
            flavorsPerDimension = mapOf("environment" to emptyList()),
            buildTypes = listOf("debug", "release"),
        )
        assertEquals("debug", selection?.selectedBuildType)
        assertEquals(emptyMap<String, String>(), selection?.flavorSelections)
    }

    @Test
    fun `fromVariantName returns null for empty variant name`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment"),
            flavorsPerDimension = mapOf("environment" to listOf("staging")),
            buildTypes = listOf("debug"),
        )
        assertEquals(null, selection)
    }

    @Test
    fun `fromVariantName returns null when flavored variant has no flavor part`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "Debug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment"),
            flavorsPerDimension = mapOf("environment" to listOf("staging")),
            buildTypes = listOf("debug"),
        )
        assertEquals(null, selection)
    }

    @Test
    fun `fromVariantName returns null for unknown variant`() {
        val selection = VariantSelection.fromVariantName(
            variantName = "unknownDebug",
            moduleGradlePath = ":app",
            dimensionOrder = listOf("environment"),
            flavorsPerDimension = mapOf("environment" to listOf("staging", "prod")),
            buildTypes = listOf("debug", "release"),
        )
        assertEquals(null, selection)
    }
}
