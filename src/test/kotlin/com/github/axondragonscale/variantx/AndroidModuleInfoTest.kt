package com.github.axondragonscale.variantx

import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.VariantSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidModuleInfoTest {

    private val module = AndroidModuleInfo(
        moduleName = "app",
        displayName = "app",
        gradlePath = ":app",
        flavorDimensions = listOf("environment", "empty", "tier"),
        flavorsPerDimension = mapOf(
            "environment" to listOf("staging", "production"),
            "empty" to emptyList(),
            "tier" to listOf("free", "premium"),
        ),
        buildTypes = listOf("debug", "release"),
        availableVariants = setOf(
            "stagingFreeDebug",
            "stagingFreeRelease",
            "productionPremiumDebug",
        ),
        currentVariant = "stagingFreeDebug",
    )

    private val validSelection = VariantSelection(
        selectedModuleGradlePath = ":app",
        flavorSelections = mapOf("environment" to "staging", "tier" to "free"),
        selectedBuildType = "debug",
    )

    @Test
    fun `activeFlavorDimensions drops dimensions without flavors`() {
        assertEquals(listOf("environment", "tier"), module.activeFlavorDimensions)
    }

    @Test
    fun `variantName composes from active dimensions`() {
        assertEquals("stagingFreeDebug", module.variantName(validSelection))
    }

    @Test
    fun `selectionForVariant parses against the module`() {
        assertEquals(validSelection, module.selectionForVariant("stagingFreeDebug"))
        assertNull(module.selectionForVariant("unknownDebug"))
    }

    @Test
    fun `isValidSelection accepts an available variant`() {
        assertTrue(module.isValidSelection(validSelection))
    }

    @Test
    fun `isValidSelection rejects a different module`() {
        assertFalse(module.isValidSelection(validSelection.copy(selectedModuleGradlePath = ":other")))
    }

    @Test
    fun `isValidSelection rejects missing or stale dimensions`() {
        assertFalse(module.isValidSelection(validSelection.copy(
            flavorSelections = mapOf("environment" to "staging"),
        )))
        assertFalse(module.isValidSelection(validSelection.copy(
            flavorSelections = mapOf("environment" to "staging", "tier" to "free", "stale" to "x"),
        )))
    }

    @Test
    fun `isValidSelection rejects unknown flavor or build type`() {
        assertFalse(module.isValidSelection(validSelection.copy(
            flavorSelections = mapOf("environment" to "staging", "tier" to "enterprise"),
        )))
        assertFalse(module.isValidSelection(validSelection.copy(selectedBuildType = "qa")))
    }

    @Test
    fun `isValidSelection rejects variant missing from available variants`() {
        val unavailable = validSelection.copy(
            flavorSelections = mapOf("environment" to "production", "tier" to "free"),
        )
        assertFalse(module.isValidSelection(unavailable))
    }

    @Test
    fun `isValidSelection accepts known-shape selection when variant data is unavailable`() {
        val moduleWithoutVariantData = module.copy(availableVariants = emptySet())
        assertTrue(moduleWithoutVariantData.isValidSelection(validSelection))
    }
}
