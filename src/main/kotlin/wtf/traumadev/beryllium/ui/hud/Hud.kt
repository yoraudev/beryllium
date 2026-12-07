package wtf.traumadev.beryllium.ui.hud

import wtf.traumadev.beryllium.render.Renderer
import wtf.traumadev.beryllium.ui.dsl.UiScope

abstract class Hud(
	val elementId: String,
	var anchor: HudAnchor = HudAnchor.TOP_LEFT,
	var offsetX: Float = 0f,
	var offsetY: Float = 0f,
) {
	protected abstract fun UiScope.build()

	val defaultAnchor: HudAnchor = anchor
	val defaultOffsetX: Float = offsetX
	val defaultOffsetY: Float = offsetY

	var visible: Boolean = true

	private var element: HudElement? = null
	private var openFlag = false

	val isOpen: Boolean
		get() = openFlag

	fun toggle() {
		if (openFlag) close() else open()
	}

	fun open() {
		if (openFlag) return
		openFlag = true
		HudManager.opened(this)
	}

	fun close() {
		if (!openFlag) return
		openFlag = false
		HudManager.closed(this)
	}

	fun resetPosition() {
		anchor = defaultAnchor
		offsetX = defaultOffsetX.coerceIn(0f, 1f)
		offsetY = defaultOffsetY.coerceIn(0f, 1f)
		element?.requestLayout()
	}

	fun setAnchorPreservingPosition(newAnchor: HudAnchor) {
		if (anchor == newAnchor) return
		if (element == null) {
			anchor = newAnchor
			return
		}
		val currentX = screenX()
		val currentY = screenY()
		anchor = newAnchor
		setScreenPosition(currentX, currentY)
	}

	fun bounds(): HudBounds? {
		val currentElement = element ?: return null
		if (!visible || !currentElement.visible || currentElement.width <= 0f || currentElement.height <= 0f) return null
		return HudBounds(screenX(), screenY(), currentElement.width, currentElement.height)
	}

	internal fun element(): HudElement? = element

	internal fun createElement(): HudElement = HudElement(this).also { element = it }

	internal fun destroyElement() {
		element = null
	}

	internal fun buildContent(element: HudElement) = with(this) { UiScope(element).build() }

	internal fun anchoredX(guiWidth: Float, elementWidth: Float): Float {
		val span = (guiWidth - elementWidth).coerceAtLeast(0f)
		return if (anchor == HudAnchor.TOP_RIGHT || anchor == HudAnchor.BOTTOM_RIGHT) span * (1f - offsetX) else span * offsetX
	}

	internal fun anchoredY(guiHeight: Float, elementHeight: Float): Float {
		val span = (guiHeight - elementHeight).coerceAtLeast(0f)
		return if (anchor == HudAnchor.BOTTOM_LEFT || anchor == HudAnchor.BOTTOM_RIGHT) span * (1f - offsetY) else span * offsetY
	}

	internal fun screenX(): Float {
		val currentElement = element ?: return 0f
		val gui = Renderer.gui
		val maxX = (gui.guiWidth - currentElement.width).coerceAtLeast(0f)
		return anchoredX(gui.guiWidth, currentElement.width).coerceIn(0f, maxX)
	}

	internal fun screenY(): Float {
		val currentElement = element ?: return 0f
		val gui = Renderer.gui
		val maxY = (gui.guiHeight - currentElement.height).coerceAtLeast(0f)
		return anchoredY(gui.guiHeight, currentElement.height).coerceIn(0f, maxY)
	}

	internal fun setScreenPosition(screenX: Float, screenY: Float) {
		val currentElement = element ?: return
		val gui = Renderer.gui
		val spanX = (gui.guiWidth - currentElement.width).coerceAtLeast(0f)
		val spanY = (gui.guiHeight - currentElement.height).coerceAtLeast(0f)
		offsetX = if (spanX > 0f) {
			val ratio = (screenX / spanX).coerceIn(0f, 1f)
			if (anchor == HudAnchor.TOP_RIGHT || anchor == HudAnchor.BOTTOM_RIGHT) 1f - ratio else ratio
		} else {
			0f
		}
		offsetY = if (spanY > 0f) {
			val ratio = (screenY / spanY).coerceIn(0f, 1f)
			if (anchor == HudAnchor.BOTTOM_LEFT || anchor == HudAnchor.BOTTOM_RIGHT) 1f - ratio else ratio
		} else {
			0f
		}
		currentElement.requestLayout()
	}

	fun nudge(deltaX: Float, deltaY: Float) {
		val currentElement = element ?: return
		val gui = Renderer.gui
		val maxX = (gui.guiWidth - currentElement.width).coerceAtLeast(0f)
		val maxY = (gui.guiHeight - currentElement.height).coerceAtLeast(0f)
		setScreenPosition((screenX() + deltaX).coerceIn(0f, maxX), (screenY() + deltaY).coerceIn(0f, maxY))
	}

	internal fun onElementDrag(deltaX: Float, deltaY: Float) {
		val element = element ?: return
		val gui = Renderer.gui
		val spanX = (gui.guiWidth - element.width).coerceAtLeast(1f)
		val spanY = (gui.guiHeight - element.height).coerceAtLeast(1f)
		val xSign = if (anchor == HudAnchor.TOP_RIGHT || anchor == HudAnchor.BOTTOM_RIGHT) -1f else 1f
		val ySign = if (anchor == HudAnchor.BOTTOM_LEFT || anchor == HudAnchor.BOTTOM_RIGHT) -1f else 1f
		offsetX = (offsetX + deltaX * xSign / spanX).coerceIn(0f, 1f)
		offsetY = (offsetY + deltaY * ySign / spanY).coerceIn(0f, 1f)
		element.requestLayout()
	}
}
