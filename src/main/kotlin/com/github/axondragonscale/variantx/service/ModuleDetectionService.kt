package com.github.axondragonscale.variantx.service

import com.android.tools.idea.gradle.model.IdeAndroidProjectType
import com.android.tools.idea.gradle.project.model.GradleAndroidModel
import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project
import org.jetbrains.android.facet.AndroidFacet
import org.jetbrains.plugins.gradle.util.GradleUtil

@Service(Service.Level.PROJECT)
class ModuleDetectionService(private val project: Project) {

    private val logger = thisLogger()

    fun getAppModules(): List<AndroidModuleInfo> =
        ModuleManager.getInstance(project).modules.mapNotNull { module ->
            try {
                // Source-set sub-modules (app.main, app.unitTest) have no Gradle module data node.
                GradleUtil.findGradleModuleData(module) ?: return@mapNotNull null
                AndroidFacet.getInstance(module) ?: return@mapNotNull null
                val androidModel = GradleAndroidModel.get(module) ?: return@mapNotNull null
                val androidProject = androidModel.androidProject
                if (androidProject.projectType != IdeAndroidProjectType.PROJECT_TYPE_APP) return@mapNotNull null

                val rawFlavorsPerDimension = androidModel.productFlavorNamesByFlavorDimension
                val flavorDimensions = androidProject.flavorDimensions.toList()
                val flavorsPerDimension = flavorDimensions.associateWith {
                    rawFlavorsPerDimension[it].orEmpty()
                }
                val gradlePath = androidProject.projectPath.projectPath

                AndroidModuleInfo(
                    moduleName = module.name,
                    displayName = gradlePath.removePrefix(":").ifEmpty { module.name },
                    gradlePath = gradlePath,
                    flavorDimensions = flavorDimensions,
                    flavorsPerDimension = flavorsPerDimension,
                    buildTypes = androidModel.buildTypeNames.toList(),
                    availableVariants = androidModel.filteredVariantNames.toSet(),
                    currentVariant = androidModel.selectedVariantName,
                )
            } catch (e: Exception) {
                logger.warn("Failed to read variant info for module ${module.name}", e)
                null
            }
        }.distinctBy { it.gradlePath }
}
