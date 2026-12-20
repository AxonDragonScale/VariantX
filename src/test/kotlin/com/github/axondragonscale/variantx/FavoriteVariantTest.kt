package com.github.axondragonscale.variantx

import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.FavoriteVariant
import com.github.axondragonscale.variantx.model.VariantSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteVariantTest {

    private val sampleModuleInfo = AndroidModuleInfo(
        moduleName = "app",
        displayName = "app",
        gradlePath = ":app",
        flavorDimensions = listOf("environment", "tier"),
        flavorsPerDimension = mapOf(
            "environment" to listOf("staging", "production"),
            "tier" to listOf("free", "premium"),
        ),
        buildTypes = listOf("debug", "release"),
        availableVariants = setOf(
            "stagingFreeDebug", "stagingFreeRelease",
            "stagingPremiumDebug", "stagingPremiumRelease",
            "productionFreeDebug", "productionFreeRelease",
            "productionPremiumDebug", "productionPremiumRelease",
        ),
        currentVariant = "stagingFreeDebug",
    )

    @Test
    fun `matches returns true for identical selection`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            selectedBuildType = "debug",
        )
        assertTrue(fav.matches(selection))
    }

    @Test
    fun `matches returns false for different module`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            buildType = "debug",
            variantName = "stagingDebug",
        )
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app2",
            flavorSelections = mutableMapOf("environment" to "staging"),
            selectedBuildType = "debug",
        )
        assertFalse(fav.matches(selection))
    }

    @Test
    fun `matches returns false for different flavor`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            buildType = "debug",
            variantName = "stagingDebug",
        )
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "production"),
            selectedBuildType = "debug",
        )
        assertFalse(fav.matches(selection))
    }

    @Test
    fun `matches returns false for different build type`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            buildType = "debug",
            variantName = "stagingDebug",
        )
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            selectedBuildType = "release",
        )
        assertFalse(fav.matches(selection))
    }

    @Test
    fun `isValid returns true for valid favorite`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertTrue(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false for null module info`() {
        val fav = FavoriteVariant(variantName = "stagingFreeDebug")
        assertFalse(fav.isValid(null))
    }

    @Test
    fun `isValid returns false when variant name not in available variants`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "nonExistentVariant",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when flavor dimension does not exist`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "nonexistent" to "value"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when flavor value does not exist in dimension`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "enterprise"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when build type does not exist`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "beta",
            variantName = "stagingFreeDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when a flavor dimension is missing`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when stored variant name disagrees with flavors`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingPremiumDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns false when favorite belongs to a different module`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":other",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertFalse(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `isValid returns true when module has no flavors and variant matches build type`() {
        val noFlavorModule = sampleModuleInfo.copy(
            flavorDimensions = emptyList(),
            flavorsPerDimension = emptyMap(),
            buildTypes = listOf("debug"),
            availableVariants = setOf("debug"),
        )
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf(),
            buildType = "debug",
            variantName = "debug",
        )
        assertTrue(fav.isValid(noFlavorModule))
    }

    @Test
    fun `isValid accepts favorite when module variant data is unavailable`() {
        val moduleWithoutVariantData = sampleModuleInfo.copy(availableVariants = emptySet())
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        assertTrue(fav.isValid(moduleWithoutVariantData))
    }

    @Test
    fun `toVariantSelection preserves all fields`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging", "tier" to "free"),
            buildType = "debug",
            variantName = "stagingFreeDebug",
        )
        val selection = fav.toVariantSelection()
        assertEquals(":app", selection.selectedModuleGradlePath)
        assertEquals(mapOf("environment" to "staging", "tier" to "free"), selection.flavorSelections)
        assertEquals("debug", selection.selectedBuildType)
    }

    @Test
    fun `fromSelection creates a valid favorite`() {
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = mapOf("environment" to "staging", "tier" to "free"),
            selectedBuildType = "debug",
        )
        val fav = FavoriteVariant.fromSelection(selection, sampleModuleInfo)
        assertEquals(":app", fav.moduleGradlePath)
        assertEquals(mapOf("environment" to "staging", "tier" to "free"), fav.flavorSelections)
        assertEquals("debug", fav.buildType)
        assertEquals("stagingFreeDebug", fav.variantName)
        assertTrue(fav.isValid(sampleModuleInfo))
    }

    @Test
    fun `toVariantSelection returns independent copy of flavor selections`() {
        val fav = FavoriteVariant(
            moduleGradlePath = ":app",
            flavorSelections = mutableMapOf("environment" to "staging"),
            buildType = "debug",
            variantName = "stagingDebug",
        )
        val selection = fav.toVariantSelection()
        fav.flavorSelections["environment"] = "production"
        assertEquals("staging", selection.flavorSelections["environment"])
    }
}

