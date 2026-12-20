package com.github.axondragonscale.variantx.ui

import com.github.axondragonscale.variantx.VariantXBundle
import com.github.axondragonscale.variantx.model.AndroidModuleInfo
import com.github.axondragonscale.variantx.model.FavoriteVariant
import com.intellij.icons.AllIcons
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.BorderLayout
import java.awt.Cursor
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JMenuItem
import javax.swing.JPanel
import javax.swing.JPopupMenu

class FavoritesPanel(
    private var favorites: List<FavoriteVariant>,
    private val moduleInfoMap: Map<String, AndroidModuleInfo>,
    private val onSelect: (FavoriteVariant) -> Unit,
    private val onSet: (FavoriteVariant) -> Unit,
    private val onBuild: (FavoriteVariant) -> Unit,
    private val onRun: (FavoriteVariant) -> Unit,
    private val onRemove: (FavoriteVariant) -> Unit,
) : JPanel() {

    companion object {
        private const val NAME_TO_BUTTONS_GAP = 8
    }

    init {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        isOpaque = false
        border = JBUI.Borders.empty(0, 0, 4, 0)
        buildContent()
    }

    fun refresh(newFavorites: List<FavoriteVariant>) {
        favorites = newFavorites
        buildContent()
    }

    private fun buildContent() {
        removeAll()
        for (fav in favorites) {
            val isValid = fav.isValid(moduleInfoMap[fav.moduleGradlePath])
            add(createFavoriteRow(fav, isValid))
        }
        revalidate()
        repaint()
    }

    private fun createFavoriteRow(fav: FavoriteVariant, isValid: Boolean): JPanel {
        val row = JPanel(BorderLayout(JBUI.scale(NAME_TO_BUTTONS_GAP), 0))
        row.isOpaque = false
        row.border = JBUI.Borders.empty(2, 4)

        val displayName = if (moduleInfoMap.size > 1) {
            val moduleName = moduleInfoMap[fav.moduleGradlePath]?.displayName ?: fav.moduleGradlePath
            "$moduleName: ${fav.variantName}"
        } else {
            fav.variantName
        }
        val nameLabel = object : JBLabel(displayName) {
            private val hoverHelper = HoverPaintHelper(this).also { it.install() }

            override fun paintComponent(g: Graphics) {
                if (isValid) {
                    val g2 = g.create() as Graphics2D
                    try { hoverHelper.paintBackground(g2, width, height) } finally { g2.dispose() }
                }
                super.paintComponent(g)
            }

            init {
                font = UIUtil.getLabelFont()
                border = JBUI.Borders.empty(1, 4)
                if (isValid) {
                    cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                    addMouseListener(object : MouseAdapter() {
                        override fun mouseClicked(e: MouseEvent) {
                            if (e.button == MouseEvent.BUTTON1 && !e.isPopupTrigger) onSelect(fav)
                        }
                    })
                } else {
                    foreground = JBColor.GRAY
                    icon = AllIcons.General.Warning
                    iconTextGap = JBUI.scale(4)
                    toolTipText = VariantXBundle.message("favorites.stale")
                }
            }
        }
        row.add(nameLabel, BorderLayout.CENTER)
        installRemovePopup(nameLabel, fav)

        val buttonPanel = JPanel(FlowLayout(FlowLayout.RIGHT, JBUI.scale(4), 0))
        buttonPanel.isOpaque = false
        installRemovePopup(buttonPanel, fav)

        val buttons = listOf(
            toolbarButton(VariantAction.SYNC, isValid) { onSet(fav) },
            toolbarButton(VariantAction.BUILD, isValid) { onBuild(fav) },
            toolbarButton(VariantAction.RUN, isValid) { onRun(fav) },
            toolbarButton(VariantAction.UNPIN) { onRemove(fav) },
        )
        buttons.forEach { button ->
            installRemovePopup(button, fav)
            buttonPanel.add(button)
        }

        row.add(buttonPanel, BorderLayout.EAST)
        installRemovePopup(row, fav)

        return row
    }

    /**
     * Adds the right-click "Remove" menu to every interactive part of the row; Swing mouse
     * events do not bubble from the label or buttons up to the row itself.
     */
    private fun installRemovePopup(component: JComponent, fav: FavoriteVariant) {
        component.addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) = maybeShowPopup(e)
            override fun mouseReleased(e: MouseEvent) = maybeShowPopup(e)

            private fun maybeShowPopup(e: MouseEvent) {
                if (!e.isPopupTrigger) return
                val popup = JPopupMenu()
                val removeItem = JMenuItem(VariantXBundle.message("favorites.remove"))
                removeItem.addActionListener { onRemove(fav) }
                popup.add(removeItem)
                popup.show(e.component, e.x, e.y)
            }
        })
    }

    private fun toolbarButton(
        descriptor: VariantAction,
        enabled: Boolean = true,
        action: () -> Unit,
    ): JButton {
        val tooltip = VariantXBundle.message(descriptor.labelKey)
        val size = Dimension(JBUI.scale(28), JBUI.scale(28))
        return object : JButton(descriptor.icon) {
            private val hoverHelper = HoverPaintHelper(this).also { it.install() }

            override fun paintComponent(g: Graphics) {
                val g2 = g.create() as Graphics2D
                try { hoverHelper.paintBackground(g2, width, height, isEnabled) } finally { g2.dispose() }
                super.paintComponent(g)
            }

            init {
                toolTipText = tooltip
                getAccessibleContext().accessibleName = tooltip
                isEnabled = enabled
                isFocusable = false
                isContentAreaFilled = false
                isBorderPainted = false
                isOpaque = false
                margin = JBUI.emptyInsets()
                preferredSize = size
                minimumSize = size
                maximumSize = size
                addActionListener { action() }
            }
        }
    }
}
