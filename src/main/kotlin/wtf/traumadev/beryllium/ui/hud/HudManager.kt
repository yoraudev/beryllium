package wtf.traumadev.beryllium.ui.hud

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import wtf.traumadev.beryllium.render.Renderer
import wtf.traumadev.beryllium.ui.UiHost
import kotlin.math.abs

object HudManager {
	const val DEFAULT_SAFE_MARGIN = 10f
	private const val SNAP_THRESHOLD = 5f
	private const val NUDGE_STEP = 1f
	private const val NUDGE_FAST_STEP = 5f

	private data class SnapResult(val position: Float, val guide: Float?)

	private val registered = LinkedHashMap<String, Hud>()
	private val huds = LinkedHashMap<String, Hud>()
	private val host = UiHost(HudRoot(), drawGate = { visible() }, surface = Renderer.hud)
	private var editorOpen = false
	private var initialized = false
	private var activeEditor: HudEditorScreen? = null

	var editorOverlayFactory: (() -> HudEditorOverlay)? = null
	var safeMargin: Float = DEFAULT_SAFE_MARGIN
	var snapEnabled: Boolean = true
		private set

	var hoveredHud: Hud? = null
		private set
	var selectedHud: Hud? = null
		private set
	var draggingHud: Hud? = null
		private set
	var snapGuideX: Float? = null
		private set
	var snapGuideY: Float? = null
		private set

	private var dragStartMouseX = 0f
	private var dragStartMouseY = 0f
	private var dragStartElemX = 0f
	private var dragStartElemY = 0f

	val editMode: Boolean
		get() = editorOpen

	internal fun init() {
		if (initialized) return
		initialized = true
		HudInputPolicy.attach(this)
	}

	fun register(hud: Hud) {
		val id = hud.elementId.lowercase()
		check(!registered.containsKey(id)) { "Duplicate HUD element: ${hud.elementId}" }
		registered[id] = hud
	}

	fun unregister(hud: Hud) {
		val id = hud.elementId.lowercase()
		if (registered.remove(id) == null) return
		hud.close()
	}

	fun find(name: String): Hud? = registered[name.lowercase()]

	fun allHuds(): Collection<Hud> = registered.values

	fun openHuds(): Collection<Hud> = huds.values

	fun hasOpenHuds(): Boolean = huds.values.any { it.visible && it.element()?.visible == true }

	fun toggleSnap() {
		snapEnabled = !snapEnabled
		if (!snapEnabled) clearSnapGuides()
		notifyEditorChanged()
	}

	fun selectHud(hud: Hud?) {
		if (selectedHud === hud) return
		selectedHud = hud
		clearSnapGuides()
		notifyEditorChanged()
	}

	fun setSelectedAnchor(anchor: HudAnchor) {
		val target = selectedHud ?: return
		target.setAnchorPreservingPosition(anchor)
		clearSnapGuides()
		notifyEditorChanged()
	}

	fun resetSelected() {
		val target = selectedHud ?: return
		target.resetPosition()
		clearSnapGuides()
		notifyEditorChanged()
	}

	fun resetAll() {
		for (hud in huds.values) hud.resetPosition()
		clearSnapGuides()
		notifyEditorChanged()
	}

	internal fun opened(hud: Hud) {
		check(!huds.containsKey(hud.elementId.lowercase())) { "HUD already open: ${hud.elementId}" }
		val element = hud.createElement()
		element.buildContent()
		huds[hud.elementId.lowercase()] = hud
		host.root.addChild(element)
		element.visible = hud.visible
		host.markLayoutDirty()
		notifyEditorChanged()
	}

	internal fun closed(hud: Hud) {
		val element = hud.element() ?: return
		huds.remove(hud.elementId.lowercase())
		host.root.removeChild(element)
		hud.destroyElement()
		host.markLayoutDirty()
		if (hoveredHud === hud) hoveredHud = null
		if (selectedHud === hud) selectedHud = null
		if (draggingHud === hud) {
			draggingHud = null
			clearSnapGuides()
		}
		notifyEditorChanged()
	}

	internal fun host(): UiHost = host

	internal fun hudAt(x: Float, y: Float): Hud? {
		for (hud in huds.values.reversed()) {
			val element = hud.element() ?: continue
			if (!element.visible || !hud.visible) continue
			if (element.containsPoint(x, y)) return hud
		}
		return null
	}

	internal fun pressHud(hud: Hud, x: Float, y: Float, button: Int) {
		hud.element()?.let { host.pressView(it, x, y, button) }
	}

	internal fun isPointOverEditorOverlay(x: Float, y: Float): Boolean =
		activeEditor?.isOverlayHit(x, y) == true

	internal fun routeEditMove(x: Float, y: Float) {
		if (draggingHud != null) {
			host.routeMouseMove(x, y)
			return
		}
		hoveredHud = if (isPointOverEditorOverlay(x, y)) null else hudAt(x, y)
	}

	internal fun routeEditClick(x: Float, y: Float, button: Int, action: Int): Boolean {
		if (action == InputConstants.PRESS) {
			if (isPointOverEditorOverlay(x, y)) return false
			val hud = hudAt(x, y)
			if (hud == null) {
				if (selectedHud != null) {
					selectedHud = null
					clearSnapGuides()
					notifyEditorChanged()
				}
				return false
			}
			if (button != InputConstants.MOUSE_BUTTON_LEFT) return false
			beginDrag(hud, x, y)
			pressHud(hud, x, y, button)
			return true
		}
		val wasDragging = draggingHud != null
		val consumed = host.routeMouseClick(x, y, button, action, 0)
		if (wasDragging || draggingHud != null) {
			endDrag(x, y)
			return true
		}
		return consumed
	}

	internal fun routeEditKey(key: Int, action: Int, mods: Int): Boolean {
		if (action != InputConstants.PRESS && action != InputConstants.REPEAT) return false
		if (key == InputConstants.KEY_ESCAPE) {
			if (action == InputConstants.PRESS) closeEditor()
			return true
		}
		val target = selectedHud ?: return false
		val step = if (mods and InputConstants.MOD_SHIFT != 0) NUDGE_FAST_STEP else NUDGE_STEP
		when (key) {
			InputConstants.KEY_LEFT -> target.nudge(-step, 0f)
			InputConstants.KEY_RIGHT -> target.nudge(step, 0f)
			InputConstants.KEY_UP -> target.nudge(0f, -step)
			InputConstants.KEY_DOWN -> target.nudge(0f, step)
			else -> return false
		}
		clearSnapGuides()
		notifyEditorChanged()
		return true
	}

	internal fun dragHud(hud: Hud, mouseX: Float, mouseY: Float) {
		if (draggingHud !== hud) return
		val element = hud.element() ?: return
		val gui = Renderer.gui
		val width = element.width
		val height = element.height
		val maxX = (gui.guiWidth - width).coerceAtLeast(0f)
		val maxY = (gui.guiHeight - height).coerceAtLeast(0f)
		val rawX = (dragStartElemX + (mouseX - dragStartMouseX)).coerceIn(0f, maxX)
		val rawY = (dragStartElemY + (mouseY - dragStartMouseY)).coerceIn(0f, maxY)

		if (!snapEnabled) {
			clearSnapGuides()
			hud.setScreenPosition(rawX, rawY)
			notifyEditorChanged()
			return
		}

		val snapX = computeSnapX(hud, rawX, width, gui.guiWidth, maxX)
		val snapY = computeSnapY(hud, rawY, height, gui.guiHeight, maxY)
		snapGuideX = snapX.guide
		snapGuideY = snapY.guide
		hud.setScreenPosition(snapX.position, snapY.position)
		notifyEditorChanged()
	}

	internal fun endDrag(mouseX: Float = host.mouseX, mouseY: Float = host.mouseY) {
		draggingHud = null
		clearSnapGuides()
		hoveredHud = if (isPointOverEditorOverlay(mouseX, mouseY)) null else hudAt(mouseX, mouseY)
		notifyEditorChanged()
	}

	internal fun visible(): Boolean = Minecraft.getInstance().level != null || editorOpen

	fun openEditor(onClosed: () -> Unit = {}) {
		if (editorOpen) return
		editorOpen = true
		clearEditorState()
		host.clearFocus()
		val overlay = editorOverlayFactory?.invoke() ?: HudEditorScreen.defaultOverlay()
		lateinit var screen: HudEditorScreen
		screen = HudEditorScreen(overlay) {
			if (activeEditor === screen) activeEditor = null
			editorOpen = false
			clearEditorState()
			onClosed()
		}
		activeEditor = screen
		Minecraft.getInstance().gui.setScreen(screen)
	}

	fun closeEditor() {
		if (!editorOpen) return
		editorOpen = false
		clearEditorState()
		val screen = Minecraft.getInstance().gui.screen()
		if (screen is HudEditorScreen) Minecraft.getInstance().gui.setScreen(null)
		activeEditor = null
	}

	fun toggleEditor() {
		if (editorOpen) closeEditor() else openEditor()
	}

	private fun beginDrag(hud: Hud, mouseX: Float, mouseY: Float) {
		selectedHud = hud
		draggingHud = hud
		hoveredHud = hud
		dragStartMouseX = mouseX
		dragStartMouseY = mouseY
		dragStartElemX = hud.screenX()
		dragStartElemY = hud.screenY()
		clearSnapGuides()
		notifyEditorChanged()
	}

	private fun computeSnapX(hud: Hud, rawX: Float, width: Float, guiWidth: Float, maxX: Float): SnapResult {
		var bestPos = rawX
		var bestDist = SNAP_THRESHOLD + 0.001f
		var bestGuide: Float? = null

		fun trySnap(candidatePos: Float, guide: Float) {
			if (candidatePos < -0.001f || candidatePos > maxX + 0.001f) return
			val clamped = candidatePos.coerceIn(0f, maxX)
			val dist = abs(clamped - rawX)
			if (dist < bestDist) {
				bestDist = dist
				bestPos = clamped
				bestGuide = guide
			}
		}

		trySnap(safeMargin, safeMargin)
		trySnap(guiWidth - safeMargin - width, guiWidth - safeMargin)

		val centerX = guiWidth / 2f
		trySnap(centerX - width / 2f, centerX)
		trySnap(centerX, centerX)
		trySnap(centerX - width, centerX)

		for (other in huds.values) {
			if (other === hud || !other.visible) continue
			val otherElement = other.element() ?: continue
			if (!otherElement.visible || otherElement.width <= 0f || otherElement.height <= 0f) continue
			val otherLeft = other.screenX()
			val otherRight = otherLeft + otherElement.width
			val otherCenter = otherLeft + otherElement.width / 2f
			trySnap(otherLeft, otherLeft)
			trySnap(otherRight - width, otherRight)
			trySnap(otherCenter - width / 2f, otherCenter)
			trySnap(otherRight, otherRight)
			trySnap(otherLeft - width, otherLeft)
		}

		return SnapResult(bestPos, bestGuide)
	}

	private fun computeSnapY(hud: Hud, rawY: Float, height: Float, guiHeight: Float, maxY: Float): SnapResult {
		var bestPos = rawY
		var bestDist = SNAP_THRESHOLD + 0.001f
		var bestGuide: Float? = null

		fun trySnap(candidatePos: Float, guide: Float) {
			if (candidatePos < -0.001f || candidatePos > maxY + 0.001f) return
			val clamped = candidatePos.coerceIn(0f, maxY)
			val dist = abs(clamped - rawY)
			if (dist < bestDist) {
				bestDist = dist
				bestPos = clamped
				bestGuide = guide
			}
		}

		trySnap(safeMargin, safeMargin)
		trySnap(guiHeight - safeMargin - height, guiHeight - safeMargin)

		val centerY = guiHeight / 2f
		trySnap(centerY - height / 2f, centerY)
		trySnap(centerY, centerY)
		trySnap(centerY - height, centerY)

		for (other in huds.values) {
			if (other === hud || !other.visible) continue
			val otherElement = other.element() ?: continue
			if (!otherElement.visible || otherElement.width <= 0f || otherElement.height <= 0f) continue
			val otherTop = other.screenY()
			val otherBottom = otherTop + otherElement.height
			val otherCenter = otherTop + otherElement.height / 2f
			trySnap(otherTop, otherTop)
			trySnap(otherBottom - height, otherBottom)
			trySnap(otherCenter - height / 2f, otherCenter)
			trySnap(otherBottom, otherBottom)
			trySnap(otherTop - height, otherTop)
		}

		return SnapResult(bestPos, bestGuide)
	}

	private fun clearSnapGuides() {
		snapGuideX = null
		snapGuideY = null
	}

	private fun clearEditorState() {
		hoveredHud = null
		selectedHud = null
		draggingHud = null
		clearSnapGuides()
	}

	private fun notifyEditorChanged() {
		activeEditor?.onStateChanged()
	}
}
