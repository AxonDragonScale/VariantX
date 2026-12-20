package com.github.axondragonscale.variantx.service

import com.android.tools.idea.gradle.project.model.GradleAndroidModel
import com.android.tools.idea.gradle.project.sync.GradleSyncListener
import com.android.tools.idea.gradle.project.sync.GradleSyncState
import com.android.tools.idea.run.AndroidRunConfiguration
import com.android.tools.idea.run.AndroidRunConfigurationType
import com.github.axondragonscale.variantx.VariantXBundle
import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.VariantSelection
import com.github.axondragonscale.variantx.model.uppercaseFirstChar
import com.github.axondragonscale.variantx.util.notifyVariantX
import com.intellij.execution.ProgramRunnerUtil
import com.intellij.execution.RunManager
import com.intellij.execution.RunnerAndConfigurationSettings
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.notification.NotificationType
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.externalSystem.model.execution.ExternalSystemTaskExecutionSettings
import com.intellij.openapi.externalSystem.util.ExternalSystemUtil
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.util.Alarm
import org.jetbrains.plugins.gradle.util.GradleConstants
import java.util.concurrent.atomic.AtomicBoolean

@Service(Service.Level.PROJECT)
class AppRunnerService(private val project: Project) : Disposable {

    private val logger = thisLogger()
    private val applierService by lazy { project.service<VariantApplierService>() }

    override fun dispose() = Unit

    private fun assembleApp(moduleInfo: AndroidModuleInfo, variantName: String) {
        executeVariantTask(moduleInfo, "assemble", variantName)
    }

    private fun runApp(moduleInfo: AndroidModuleInfo, variantName: String) {
        // Sync listeners may complete off the EDT, so do RunManager work on the EDT.
        ApplicationManager.getApplication().invokeLater {
            val module = ModuleManager.getInstance(project).findModuleByName(moduleInfo.moduleName)
            val settings = module?.let { findOrCreateAndroidRunConfiguration(it) }
            if (settings == null) {
                logger.info("No Android run configuration available for '${moduleInfo.displayName}', falling back to install task")
                executeVariantTask(moduleInfo, "install", variantName)
                return@invokeLater
            }

            logger.info("Launching app with run configuration '${settings.name}' for module '${moduleInfo.displayName}'")
            try {
                ProgramRunnerUtil.executeConfiguration(settings, DefaultRunExecutor.getRunExecutorInstance())
            } catch (e: Exception) {
                logger.warn("Failed to launch Android run configuration '${settings.name}'", e)
                executeVariantTask(moduleInfo, "install", variantName)
            }
        }
    }

    private fun findOrCreateAndroidRunConfiguration(module: Module): RunnerAndConfigurationSettings? {
        val runManager = RunManager.getInstance(project)
        val type = AndroidRunConfigurationType.getInstance()
        val existing = runManager.getConfigurationSettingsList(type).filter { settings ->
            val configuration = settings.configuration as? AndroidRunConfiguration ?: return@filter false
            configuration.modules.contains(module)
        }
        existing.firstOrNull { it == runManager.selectedConfiguration }?.let { return it }
        existing.firstOrNull()?.let { return it }

        return try {
            val settings = runManager.createConfiguration(
                runManager.suggestUniqueName("VariantX ${module.name}", type),
                type.factory,
            )
            val configuration = settings.configuration as? AndroidRunConfiguration ?: return null
            configuration.setModule(module)
            settings.isTemporary = true
            runManager.addConfiguration(settings)
            settings
        } catch (e: Exception) {
            logger.warn("Failed to create Android run configuration for module '${module.name}'", e)
            null
        }
    }

    private fun executeVariantTask(moduleInfo: AndroidModuleInfo, taskPrefix: String, variantName: String) {
        val taskPath = "${moduleInfo.gradlePath}:$taskPrefix${variantName.uppercaseFirstChar()}"
        logger.info("Executing Gradle task: $taskPath")
        runGradleTask(taskPath)
    }

    private fun runGradleTask(taskPath: String) {
        val basePath = project.basePath ?: return
        val taskSettings = ExternalSystemTaskExecutionSettings().apply {
            externalProjectPath = basePath
            taskNames = listOf(taskPath)
            externalSystemIdString = GradleConstants.SYSTEM_ID.id
        }
        ApplicationManager.getApplication().invokeLater {
            ExternalSystemUtil.runTask(
                taskSettings,
                DefaultRunExecutor.EXECUTOR_ID,
                project,
                GradleConstants.SYSTEM_ID,
            )
        }
    }

    fun applyAndAssemble(selection: VariantSelection, moduleInfo: AndroidModuleInfo): Boolean =
        applyAndExecute(selection, moduleInfo, "notification.building") { variantName ->
            assembleApp(moduleInfo, variantName)
        }

    fun applyAndRun(selection: VariantSelection, moduleInfo: AndroidModuleInfo): Boolean =
        applyAndExecute(selection, moduleInfo, "notification.running") { variantName ->
            runApp(moduleInfo, variantName)
        }

    private fun applyAndExecute(
        selection: VariantSelection,
        moduleInfo: AndroidModuleInfo,
        notificationKey: String,
        task: (variantName: String) -> Unit,
    ): Boolean {
        val variantName = moduleInfo.variantName(selection)
        val result = applierService.applyVariant(selection, moduleInfo)
        if (result == VariantApplyResult.FAILED) return false

        project.notifyVariantX(
            VariantXBundle.message(notificationKey, moduleInfo.displayName, variantName),
            NotificationType.INFORMATION,
        )

        if (result == VariantApplyResult.APPLIED) {
            waitForVariantApplied(moduleInfo, variantName) { task(variantName) }
        } else {
            task(variantName)
        }
        return true
    }

    /**
     * Variant switches either trigger a Gradle sync or update a cached variant model.
     * Waiting on the live selected variant covers both, and prevents running a build task
     * against the pre-switch variant when sync is still pending.
     */
    private fun waitForVariantApplied(
        moduleInfo: AndroidModuleInfo,
        variantName: String,
        onApplied: () -> Unit,
    ) {
        val module = ModuleManager.getInstance(project).findModuleByName(moduleInfo.moduleName)
        if (module == null) {
            logger.warn("Module '${moduleInfo.moduleName}' disappeared while waiting for variant '$variantName'; task not started")
            project.notifyVariantX(
                VariantXBundle.message("notification.moduleUnavailable", moduleInfo.moduleName),
                NotificationType.ERROR,
            )
            return
        }

        val disposable = Disposer.newDisposable(this, "VariantX:SyncListener")
        val handled = AtomicBoolean(false)
        val deadline = System.currentTimeMillis() + VARIANT_CHANGE_TIMEOUT_MS
        val alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, disposable)

        fun proceed() {
            if (handled.compareAndSet(false, true)) {
                Disposer.dispose(disposable)
                onApplied()
            }
        }

        fun abort(logMessage: String, notificationKey: String, vararg args: Any, type: NotificationType = NotificationType.ERROR) {
            if (handled.compareAndSet(false, true)) {
                Disposer.dispose(disposable)
                logger.warn(logMessage)
                project.notifyVariantX(VariantXBundle.message(notificationKey, *args), type)
            }
        }

        GradleSyncState.subscribe(project, object : GradleSyncListener {
            override fun syncFailed(project: Project, errorMessage: String) {
                abort("Sync failed after variant change: $errorMessage", "notification.syncFailed", errorMessage)
            }

            override fun syncCancelled(project: Project) {
                abort(
                    "Sync cancelled after variant change; task not started",
                    "notification.syncCancelled",
                    type = NotificationType.WARNING,
                )
            }
        }, disposable)

        fun poll() {
            if (handled.get()) return
            val syncInProgress = GradleSyncState.getInstance(project).isSyncInProgress
            val currentVariant = GradleAndroidModel.get(module)?.selectedVariantName
            if (!syncInProgress && currentVariant == variantName) {
                logger.info("Variant '$variantName' is now selected on '${moduleInfo.displayName}', proceeding with task")
                proceed()
                return
            }

            if (System.currentTimeMillis() >= deadline) {
                abort(
                    "Timed out waiting for variant '$variantName' on '${moduleInfo.displayName}' (current: $currentVariant)",
                    "notification.variantChangeTimeout",
                )
                return
            }
            alarm.addRequest({ poll() }, VARIANT_CHANGE_POLL_MS)
        }

        alarm.addRequest({ poll() }, VARIANT_CHANGE_POLL_MS)
    }

    private companion object {
        const val VARIANT_CHANGE_POLL_MS = 250
        const val VARIANT_CHANGE_TIMEOUT_MS = 120_000L
    }
}
