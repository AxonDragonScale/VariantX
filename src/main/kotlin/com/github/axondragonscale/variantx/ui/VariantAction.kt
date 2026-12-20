package com.github.axondragonscale.variantx.ui

import com.intellij.icons.AllIcons
import icons.GradleIcons
import java.awt.event.KeyEvent
import javax.swing.Icon

internal enum class VariantAction(
    val labelKey: String,
    val icon: Icon,
    val mnemonic: Int? = null,
) {
    SYNC("dialog.set", GradleIcons.GradleLoadChanges, KeyEvent.VK_S),
    BUILD("dialog.build", AllIcons.Actions.Compile, KeyEvent.VK_B),
    RUN("dialog.run", AllIcons.Actions.Execute, KeyEvent.VK_R),
    PIN("dialog.pin", AllIcons.Actions.PinTab, KeyEvent.VK_P),
    UNPIN("dialog.unpin", AllIcons.Actions.PinTab),
}
