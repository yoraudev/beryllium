package wtf.traumadev.beryllium.ui.hud

import wtf.traumadev.beryllium.ui.ViewGroup

data class HudBounds(val x: Float, val y: Float, val width: Float, val height: Float)

interface HudEditorOverlay {
	val root: ViewGroup

	fun isOverlayHit(x: Float, y: Float): Boolean = false

	fun onStateChanged() {}
}
