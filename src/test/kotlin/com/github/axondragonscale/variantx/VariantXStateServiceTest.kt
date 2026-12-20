package com.github.axondragonscale.variantx

import com.github.axondragonscale.variantx.model.FavoriteVariant
import com.github.axondragonscale.variantx.model.VariantSelection
import com.github.axondragonscale.variantx.state.VariantXStateService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantXStateServiceTest {

    private fun favorite(
        variantName: String = "stagingFreeDebug",
        moduleGradlePath: String = ":app",
        flavor: String = "staging",
    ) = FavoriteVariant(
        moduleGradlePath = moduleGradlePath,
        flavorSelections = mutableMapOf("environment" to flavor, "tier" to "free"),
        buildType = "debug",
        variantName = variantName,
    )

    @Test
    fun `addFavorite rejects duplicates`() {
        val service = VariantXStateService()
        assertTrue(service.addFavorite(favorite()))
        assertFalse(service.addFavorite(favorite()))
        assertFalse(service.addFavorite(favorite(variantName = "differentStoredName")))
        assertEquals(1, service.getFavorites().size)
    }

    @Test
    fun `addFavorite puts newest first`() {
        val service = VariantXStateService()
        val first = favorite()
        val second = favorite(variantName = "productionFreeDebug", flavor = "production")
        assertTrue(service.addFavorite(first))
        assertTrue(service.addFavorite(second))
        assertEquals(listOf(second, first), service.getFavorites())
    }

    @Test
    fun `addFavorite enforces maximum`() {
        val service = VariantXStateService()
        repeat(VariantXStateService.MAX_FAVORITES) { index ->
            assertTrue(service.addFavorite(favorite(variantName = "stagingFreeDebug$index", flavor = "staging$index")))
        }
        assertFalse(service.canAddFavorite())
        assertFalse(service.addFavorite(favorite(variantName = "extra", flavor = "extra")))
        assertEquals(VariantXStateService.MAX_FAVORITES, service.getFavorites().size)
    }

    @Test
    fun `removeFavorite removes only the matching entry`() {
        val service = VariantXStateService()
        val first = favorite()
        val second = favorite(variantName = "productionFreeDebug", flavor = "production")
        service.addFavorite(first)
        service.addFavorite(second)
        service.removeFavorite(first)
        assertEquals(listOf(second), service.getFavorites())
        assertTrue(service.canAddFavorite())
    }

    @Test
    fun `findFavorite and isFavorite locate a pinned selection`() {
        val service = VariantXStateService()
        val fav = favorite()
        service.addFavorite(fav)
        assertTrue(service.isFavorite(fav.toVariantSelection()))
        assertEquals(fav, service.findFavorite(fav.toVariantSelection()))
        assertFalse(service.isFavorite(fav.toVariantSelection().copy(selectedBuildType = "release")))
    }

    @Test
    fun `loadState restores persisted selection and favorites`() {
        val service = VariantXStateService()
        val fav = favorite()
        service.loadState(
            VariantXStateService.VariantXState(
                lastModule = ":app",
                lastFlavors = mutableMapOf("environment" to "staging"),
                lastBuildType = "release",
                favorites = mutableListOf(fav),
            )
        )
        assertEquals(listOf(fav), service.getFavorites())
        val selection = service.loadSelection()
        assertEquals(":app", selection.selectedModuleGradlePath)
        assertEquals("staging", selection.flavorSelections["environment"])
        assertEquals("release", selection.selectedBuildType)
    }

    @Test
    fun `saveSelection copies flavor selections`() {
        val service = VariantXStateService()
        val flavors = mutableMapOf("environment" to "staging")
        val selection = VariantSelection(
            selectedModuleGradlePath = ":app",
            flavorSelections = flavors,
            selectedBuildType = "debug",
        )
        service.saveSelection(selection)
        flavors["environment"] = "production"

        assertEquals("staging", service.loadSelection().flavorSelections["environment"])
    }

    @Test
    fun `loadSelection is independent of later state changes`() {
        val service = VariantXStateService()
        service.saveSelection(
            VariantSelection(
                selectedModuleGradlePath = ":app",
                flavorSelections = mapOf("environment" to "staging"),
                selectedBuildType = "debug",
            )
        )
        val loaded = service.loadSelection()
        service.getState().lastFlavors["environment"] = "production"

        assertEquals("staging", loaded.flavorSelections["environment"])
    }
}
