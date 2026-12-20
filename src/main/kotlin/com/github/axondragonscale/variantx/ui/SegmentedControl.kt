package com.github.axondragonscale.variantx.ui

import com.intellij.openapi.observable.properties.PropertyGraph
import com.intellij.ui.dsl.builder.bind
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import javax.swing.JPanel

class SegmentedControl(
    items: List<String>,
    selectedItem: String?,
    private val onSelectionChanged: (String) -> Unit,
) : JPanel(BorderLayout()) {

    private var currentItems: List<String> = items
    private var selected: String = selectedItem ?: items.firstOrNull() ?: ""

    init {
        isOpaque = false
        border = JBUI.Borders.empty()
        rebuild(items, selected)
    }

    /** Programmatic update; does not invoke [onSelectionChanged]. */
    fun setSelected(item: String) {
        if (item in currentItems && item != selected) {
            selected = item
            rebuild(currentItems, item)
        }
    }

    /** Programmatic update; does not invoke [onSelectionChanged]. */
    fun updateItems(newItems: List<String>, selected: String?) {
        val newSelected = (if (selected != null && selected in newItems) selected
                           else newItems.firstOrNull()) ?: ""
        currentItems = newItems
        this.selected = newSelected
        rebuild(newItems, newSelected)
    }

    private fun rebuild(items: List<String>, selectedItem: String) {
        removeAll()
        if (items.isEmpty()) { revalidate(); repaint(); return }

        // Fresh graph + property per rebuild so old bindings are cleanly released.
        val graph = PropertyGraph()
        val prop = graph.property(selectedItem)
        prop.afterChange { newVal ->
            selected = newVal
            onSelectionChanged(newVal)
        }

        val content = panel {
            row {
                @Suppress("UnstableApiUsage")
                segmentedButton(items) { text = it }.bind(prop)
            }
        }.apply {
            isOpaque = false
            border = JBUI.Borders.empty()
        }

        add(content, BorderLayout.CENTER)
        revalidate()
        repaint()
    }
}
