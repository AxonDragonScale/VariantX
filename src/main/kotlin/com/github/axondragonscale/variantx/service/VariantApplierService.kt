package com.github.axondragonscale.variantx.service

import com.android.tools.idea.gradle.project.model.GradleAndroidModel
import com.android.tools.idea.gradle.variant.view.BuildVariantUpdater
import com.github.axondragonscale.variantx.VariantXBundle
import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.VariantSelection
import com.github.axondragonscale.variantx.util.notifyVariantX
import com.intellij.notification.NotificationType
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project

enum class VariantApplyResult {
    APPLIED,
    ALREADY_SELECTED,
    FAILED,
}

@Service(Service.Level.PROJECT)
class VariantApplierService(private val project: Project) {

    private val logger = thisLogger()

    fun applyVariant(selection: VariantSelection, moduleInfo: AndroidModuleInfo): VariantApplyResult {
        val variantName = moduleInfo.variantName(selection)

        if (!moduleInfo.isValidSelection(selection)) {
            logger.warn("Variant '$variantName' is not available for module '${moduleInfo.displayName}'")
            project.notifyVariantX(
                VariantXBundle.message("notification.variantSetFailed", "Invalid variant: $variantName"),
                NotificationType.WARNING,
            )
            return VariantApplyResult.FAILED
        }

        val module = ModuleManager.getInstance(project).findModuleByName(moduleInfo.moduleName)
        if (module == null) {
            logger.error("Module '${moduleInfo.moduleName}' not found in project")
            project.notifyVariantX(
                VariantXBundle.message("notification.variantSetFailed", "Module not found: ${moduleInfo.moduleName}"),
                NotificationType.ERROR,
            )
            return VariantApplyResult.FAILED
        }

        val currentVariant = GradleAndroidModel.get(module)?.selectedVariantName ?: moduleInfo.currentVariant
        if (variantName == currentVariant) {
            logger.info("Variant '$variantName' already selected on module '${moduleInfo.displayName}', skipping apply")
            return VariantApplyResult.ALREADY_SELECTED
        }

        return try {
            logger.info("Setting variant '$variantName' on module '${moduleInfo.displayName}' (${moduleInfo.gradlePath})")
            BuildVariantUpdater.getInstance(project)
                .updateSelectedBuildVariant(module, variantName)
            project.notifyVariantX(
                VariantXBundle.message("notification.variantSet", variantName),
                NotificationType.INFORMATION,
            )
            VariantApplyResult.APPLIED
        } catch (e: Exception) {
            logger.error("Failed to set variant '$variantName' on module '${moduleInfo.displayName}'", e)
            project.notifyVariantX(
                VariantXBundle.message("notification.variantSetFailed", e.message ?: "Unknown error"),
                NotificationType.ERROR,
            )
            VariantApplyResult.FAILED
        }
    }
}
