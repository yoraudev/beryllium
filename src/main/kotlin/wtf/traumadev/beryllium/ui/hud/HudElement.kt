package wtf.traumadev.beryllium.ui.hud

import com.mojang.blaze3d.platform.InputConstants
import wtf.traumadev.beryllium.ui.layout.Box

internal class HudElement internal constructor(internal val hud: Hud) : Box() {
	init {
		manuallyPositioned = true
	}

	internal fun buildContent() {
		hud.buildContent(this)
	}

	internal fun anchoredX(guiWidth: Float): Float = hud.anchoredX(guiWidth, width)

	internal fun anchoredY(guiHeight: Float): Float = hud.anchoredY(guiHeight, height)

	override fun onPress(button: Int): Boolean = HudManager.editMode && button == InputConstants.MOUSE_BUTTON_LEFT

	override fun onDrag(button: Int, deltaX: Float, deltaY: Float): Boolean {
		if (!HudManager.editMode || button != InputConstants.MOUSE_BUTTON_LEFT) return false
		val currentHost = host ?: return false
		HudManager.dragHud(hud, currentHost.mouseX, currentHost.mouseY)
		return true
	}

	override fun onRelease(button: Int, inside: Boolean): Boolean {
		if (HudManager.editMode) HudManager.endDrag()
		return true
	}
}
