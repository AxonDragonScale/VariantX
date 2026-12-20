package com.github.axondragonscale.variantx.ui

import com.github.axondragonscale.variantx.VariantXBundle
import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.DEFAULT_BUILD_TYPE
import com.github.axondragonscale.variantx.model.FavoriteVariant
import com.github.axondragonscale.variantx.model.VariantSelection
import com.github.axondragonscale.variantx.service.AppRunnerService
import com.github.axondragonscale.variantx.service.VariantApplierService
import com.github.axondragonscale.variantx.service.VariantApplyResult
import com.github.axondragonscale.variantx.state.VariantXStateService
import com.intellij.icons.AllIcons
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.JBColor
import com.intellij.ui.TitledSeparator
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import org.jetbrains.plugins.gradle.settings.GradleSettings
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import javax.swing.AbstractAction
import javax.swing.Action
import javax.swing.BoxLayout
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.KeyStroke

class VariantXDialog(
    private val project: Project,
    private val appModules: List<AndroidModuleInfo>,
) : DialogWrapper(project) {

    init {
        require(appModules.isNotEmpty()) { "VariantXDialog requires at least one app module" }
    }

    private val stateService = project.service<VariantXStateService>()
    private val applierService = project.service<VariantApplierService>()
    private val runnerService = project.service<AppRunnerService>()

    private var selectedModule: AndroidModuleInfo = appModules.first()
    private val flavorSelections = mutableMapOf<String, String>()
    private lateinit var selectedBuildType: String
    private lateinit var currentSelection: VariantSelection

    private var buildTypeSegmentedControl: SegmentedControl? = null
    private var variantPreviewLabel = JBLabel("")
    private var moduleSegmentedControl: SegmentedControl? = null
    private var flavorsContainer: JPanel? = null
    private var favoritesSection: JPanel? = null
    private var favoritesPanel: FavoritesPanel? = null
    private var contentPanel: JPanel? = null

    private lateinit var pinAction: Action
    private lateinit var offlineAction: Action
    private lateinit var setAction: Action
    private lateinit var buildAction: Action
    private lateinit var runAction: Action

    init {
        title = VariantXBundle.message("dialog.title")
        restoreFromState()
        init()
        updatePreview()
        registerKeyboardShortcuts()
        getButton(runAction)?.let { getRootPane().defaultButton = it }
    }

    override fun createCenterPanel(): JComponent {
        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = JBUI.Borders.empty(8, 12)
        }

        val favorites = stateService.getFavorites()
        if (favorites.isNotEmpty()) {
            favoritesSection = createFavoritesSection(favorites)
            panel.add(favoritesSection)
        }

        if (appModules.size > 1) {
            panel.add(TitledSeparator(VariantXBundle.message("dialog.module")))
            val moduleRow = createRow("")
            moduleSegmentedControl = SegmentedControl(
                items = appModules.map { it.displayName },
                selectedItem = selectedModule.displayName,
            ) { newName ->
                val newModule = appModules.find { it.displayName == newName } ?: return@SegmentedControl
                selectedModule = newModule
                rebuildSegmentedControls()
                updatePreview()
            }
            moduleRow.add(moduleSegmentedControl, createFillConstraints())
            panel.add(moduleRow)
            panel.add(createVerticalSpacer())
        }

        val flavorsContainer = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            isOpaque = false
        }
        this.flavorsContainer = flavorsContainer
        buildFlavorRows()
        panel.add(flavorsContainer)

        panel.add(TitledSeparator(VariantXBundle.message("dialog.buildType")))

        val btRow = createRow("")
        buildTypeSegmentedControl = SegmentedControl(
            selectedModule.buildTypes,
            selectedBuildType,
        ) { chosen ->
            selectedBuildType = chosen
            updatePreview()
        }
        btRow.add(buildTypeSegmentedControl, createFillConstraints())
        panel.add(btRow)

        panel.add(createVerticalSpacer())
        val previewRow = createRow(VariantXBundle.message("dialog.variant"))
        variantPreviewLabel = JBLabel("").apply {
            font = UIUtil.getLabelFont().deriveFont(UIUtil.getLabelFont().size + 1f)
        }
        previewRow.add(variantPreviewLabel, createFillConstraints())
        panel.add(previewRow)

        contentPanel = panel
        return object : JPanel(java.awt.BorderLayout()) {
            override fun getPreferredSize(): java.awt.Dimension {
                val ps = super.getPreferredSize()
                return java.awt.Dimension(maxOf(ps.width, JBUI.scale(560)), ps.height)
            }
        }.apply {
            isOpaque = false
            add(panel, java.awt.BorderLayout.NORTH)
        }
    }

    override fun createLeftSideActions(): Array<Action> {
        pinAction = action(getPinButtonText(false), VariantAction.PIN.icon, VariantAction.PIN.mnemonic) { doTogglePin() }
        offlineAction = action(getOfflineButtonText(), AllIcons.Actions.OfflineMode) { doToggleOffline() }
        return arrayOf(pinAction, offlineAction)
    }

    override fun createActions(): Array<Action> {
        setAction = actionFor(VariantAction.SYNC) { doSet() }
        buildAction = actionFor(VariantAction.BUILD) { doBuild() }
        runAction = actionFor(VariantAction.RUN) { doRun() }
        return arrayOf(setAction, buildAction, runAction)
    }

    private fun actionFor(descriptor: VariantAction, handler: () -> Unit): Action =
        action(VariantXBundle.message(descriptor.labelKey), descriptor.icon, descriptor.mnemonic, handler)

    private fun action(text: String, icon: Icon, mnemonic: Int? = null, handler: () -> Unit): Action =
        object : AbstractAction(text) {
            init {
                putValue(Action.SMALL_ICON, icon)
                if (mnemonic != null) putValue(Action.MNEMONIC_KEY, mnemonic)
            }

            override fun actionPerformed(e: ActionEvent) = handler()
        }

    private fun restoreFromState() {
        val saved = stateService.loadSelection()
        val savedModule = appModules.find { it.gradlePath == saved.selectedModuleGradlePath }
        if (savedModule != null) selectedModule = savedModule

        val source = selectedModule.currentVariant?.let { selectedModule.selectionForVariant(it) } ?: saved
        flavorSelections.clear()
        flavorSelections.putAll(source.flavorSelections)
        selectedBuildType = source.selectedBuildType
        normalizeSelection()
    }

    private fun normalizeSelection() {
        val dimensions = selectedModule.activeFlavorDimensions
        flavorSelections.keys.retainAll(dimensions.toSet())
        for (dimension in dimensions) {
            val flavors = selectedModule.flavorsFor(dimension)
            if (flavorSelections[dimension] !in flavors) flavorSelections[dimension] = flavors.first()
        }
        if (selectedBuildType !in selectedModule.buildTypes) {
            selectedBuildType = selectedModule.buildTypes.firstOrNull() ?: DEFAULT_BUILD_TYPE
        }
    }

    private fun updatePreview() {
        currentSelection = buildSelection()
        val variantName = selectedModule.variantName(currentSelection)
        val isValid = selectedModule.isValidSelection(currentSelection)

        if (isValid) {
            variantPreviewLabel.text = variantName
            variantPreviewLabel.foreground = UIUtil.getLabelForeground()
        } else {
            variantPreviewLabel.text = VariantXBundle.message("dialog.invalidVariant")
            variantPreviewLabel.foreground = JBColor.RED
        }

        setAction.isEnabled = isValid
        buildAction.isEnabled = isValid
        runAction.isEnabled = isValid

        val isFavorite = stateService.isFavorite(currentSelection)
        pinAction.putValue(Action.NAME, getPinButtonText(isFavorite))
        val canPin = isFavorite || (isValid && stateService.canAddFavorite())
        pinAction.isEnabled = canPin
        val pinTooltip = when {
            canPin -> null
            !isValid -> VariantXBundle.message("dialog.invalidVariant")
            else -> VariantXBundle.message("favorites.maxReached", VariantXStateService.MAX_FAVORITES)
        }
        pinAction.putValue(Action.SHORT_DESCRIPTION, pinTooltip)
    }

    private fun getPinButtonText(isFavorite: Boolean): String =
        VariantXBundle.message(if (isFavorite) VariantAction.UNPIN.labelKey else VariantAction.PIN.labelKey)

    private fun isGradleOffline(): Boolean = GradleSettings.getInstance(project).isOfflineWork

    private fun getOfflineButtonText(): String =
        if (isGradleOffline()) VariantXBundle.message("dialog.gradleOffline")
        else VariantXBundle.message("dialog.gradleOnline")

    private fun doSet() = runSelectionAction(selectedModule, currentSelection, ::applyVariantAction)

    private fun doBuild() = runSelectionAction(selectedModule, currentSelection, ::buildVariantAction)

    private fun doRun() = runSelectionAction(selectedModule, currentSelection, ::runVariantAction)

    private fun applyVariantAction(moduleInfo: AndroidModuleInfo, selection: VariantSelection): Boolean =
        applierService.applyVariant(selection, moduleInfo) != VariantApplyResult.FAILED

    private fun buildVariantAction(moduleInfo: AndroidModuleInfo, selection: VariantSelection): Boolean =
        runnerService.applyAndAssemble(selection, moduleInfo)

    private fun runVariantAction(moduleInfo: AndroidModuleInfo, selection: VariantSelection): Boolean =
        runnerService.applyAndRun(selection, moduleInfo)

    private fun runSelectionAction(
        moduleInfo: AndroidModuleInfo,
        selection: VariantSelection,
        execute: (AndroidModuleInfo, VariantSelection) -> Boolean,
    ) {
        if (!execute(moduleInfo, selection)) return
        stateService.saveSelection(selection)
        close(OK_EXIT_CODE)
    }

    private fun doToggleOffline() {
        val settings = GradleSettings.getInstance(project)
        settings.isOfflineWork = !settings.isOfflineWork
        offlineAction.putValue(Action.NAME, getOfflineButtonText())
    }

    private fun doTogglePin() {
        val favorite = stateService.findFavorite(currentSelection)
        if (favorite != null) {
            stateService.removeFavorite(favorite)
            updateFavoritesSection(stateService.getFavorites())
        } else if (selectedModule.isValidSelection(currentSelection)) {
            if (stateService.addFavorite(FavoriteVariant.fromSelection(currentSelection, selectedModule))) {
                updateFavoritesSection(stateService.getFavorites())
            }
        }
        updatePreview()
    }

    private fun executeFavoriteAction(
        fav: FavoriteVariant,
        action: (AndroidModuleInfo, VariantSelection) -> Boolean,
    ) {
        val moduleInfo = appModules.find { it.gradlePath == fav.moduleGradlePath } ?: return
        if (!fav.isValid(moduleInfo)) return
        runSelectionAction(moduleInfo, fav.toVariantSelection(), action)
    }

    private fun doSetFromFavorite(fav: FavoriteVariant) = executeFavoriteAction(fav, ::applyVariantAction)

    private fun doBuildFromFavorite(fav: FavoriteVariant) = executeFavoriteAction(fav, ::buildVariantAction)

    private fun doRunFromFavorite(fav: FavoriteVariant) = executeFavoriteAction(fav, ::runVariantAction)

    private fun loadFromFavorite(fav: FavoriteVariant) {
        val moduleInfo = appModules.find { it.gradlePath == fav.moduleGradlePath } ?: return
        if (!fav.isValid(moduleInfo)) return

        selectedModule = moduleInfo
        moduleSegmentedControl?.setSelected(moduleInfo.displayName)
        flavorSelections.clear()
        flavorSelections.putAll(fav.flavorSelections)
        selectedBuildType = fav.buildType
        rebuildSegmentedControls()
        updatePreview()
    }

    private fun removeFavorite(fav: FavoriteVariant) {
        stateService.removeFavorite(fav)
        updateFavoritesSection(stateService.getFavorites())
        updatePreview()
    }

    private fun rebuildSegmentedControls() {
        normalizeSelection()
        buildFlavorRows()
        buildTypeSegmentedControl?.updateItems(selectedModule.buildTypes, selectedBuildType)
        currentSelection = buildSelection()
    }

    private fun buildFlavorRows() {
        val container = flavorsContainer ?: return
        container.removeAll()
        val dimensions = selectedModule.activeFlavorDimensions
        if (dimensions.isNotEmpty()) {
            container.add(TitledSeparator(VariantXBundle.message("dialog.flavors")))
            for (dimension in dimensions) {
                val flavors = selectedModule.flavorsFor(dimension)
                val preSelected = flavorSelections[dimension]?.takeIf { it in flavors } ?: flavors.first()
                val row = createRow("$dimension:")
                val control = SegmentedControl(flavors, preSelected) { chosen ->
                    flavorSelections[dimension] = chosen
                    updatePreview()
                }
                row.add(control, createFillConstraints())
                container.add(row)
            }
            container.add(createVerticalSpacer())
        }
        container.revalidate()
        container.repaint()
    }

    private fun createFavoritesPanel(favorites: List<FavoriteVariant>) = FavoritesPanel(
        favorites = favorites,
        moduleInfoMap = appModules.associateBy { it.gradlePath },
        onSelect = { fav -> loadFromFavorite(fav) },
        onSet = { fav -> doSetFromFavorite(fav) },
        onBuild = { fav -> doBuildFromFavorite(fav) },
        onRun = { fav -> doRunFromFavorite(fav) },
        onRemove = { fav -> removeFavorite(fav) },
    )

    private fun createFavoritesSection(favorites: List<FavoriteVariant>): JPanel {
        val panel = createFavoritesPanel(favorites)
        favoritesPanel = panel
        return JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            isOpaque = false
            add(TitledSeparator(VariantXBundle.message("favorites.title")))
            add(panel)
            add(createVerticalSpacer())
        }
    }

    private fun updateFavoritesSection(favorites: List<FavoriteVariant>) {
        if (favorites.isEmpty()) {
            hideFavoritesSection()
            return
        }
        val existing = favoritesPanel
        if (existing != null) existing.refresh(favorites) else showFavoritesSection(favorites)
    }

    private fun showFavoritesSection(favorites: List<FavoriteVariant>) {
        val content = contentPanel ?: return
        favoritesSection = createFavoritesSection(favorites)
        content.add(favoritesSection, 0)
        content.revalidate()
        content.repaint()
    }

    private fun hideFavoritesSection() {
        favoritesSection?.let { contentPanel?.remove(it) }
        favoritesSection = null
        favoritesPanel = null
        contentPanel?.revalidate()
        contentPanel?.repaint()
    }

    private fun registerKeyboardShortcuts() {
        val panel = contentPanel ?: return
        bindShortcut(panel, KeyEvent.VK_R, runAction) { doRun() }
        bindShortcut(panel, KeyEvent.VK_B, buildAction) { doBuild() }
        bindShortcut(panel, KeyEvent.VK_S, setAction) { doSet() }
    }

    private fun bindShortcut(panel: JPanel, keyCode: Int, action: Action, handler: () -> Unit) {
        val key = "shortcut-$keyCode"
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyCode, 0), key)
        panel.actionMap.put(key, object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) {
                if (action.isEnabled) handler()
            }
        })
    }

    private fun buildSelection(): VariantSelection = VariantSelection(
        selectedModuleGradlePath = selectedModule.gradlePath,
        flavorSelections = flavorSelections.toMap(),
        selectedBuildType = selectedBuildType,
    )

    private fun createRow(label: String): JPanel {
        val panel = JPanel(GridBagLayout()).apply {
            isOpaque = false
            border = JBUI.Borders.empty(2, 0)
        }
        if (label.isNotEmpty()) {
            val lbl = JBLabel(label).apply { border = JBUI.Borders.emptyRight(8) }
            panel.add(lbl, GridBagConstraints().apply {
                gridx = 0; gridy = 0
                anchor = GridBagConstraints.WEST
                fill = GridBagConstraints.NONE
            })
        }
        return panel
    }

    private fun createFillConstraints() = GridBagConstraints().apply {
        gridx = 1; gridy = 0
        weightx = 1.0
        anchor = GridBagConstraints.WEST
        fill = GridBagConstraints.HORIZONTAL
    }

    private fun createVerticalSpacer() = JPanel().apply {
        isOpaque = false
        preferredSize = java.awt.Dimension(0, JBUI.scale(8))
        maximumSize = java.awt.Dimension(Int.MAX_VALUE, JBUI.scale(8))
    }
}
