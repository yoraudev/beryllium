package wtf.traumadev.beryllium.ui.hud

import wtf.traumadev.beryllium.render.Colors
import wtf.traumadev.beryllium.ui.UiHost
import wtf.traumadev.beryllium.ui.UiScreen
import wtf.traumadev.beryllium.ui.ViewGroup
import wtf.traumadev.beryllium.ui.component.Panel
import wtf.traumadev.beryllium.ui.dsl.box
import wtf.traumadev.beryllium.ui.dsl.button
import wtf.traumadev.beryllium.ui.dsl.panel
import wtf.traumadev.beryllium.ui.dsl.row
import wtf.traumadev.beryllium.ui.dsl.text
import wtf.traumadev.beryllium.ui.dsl.ui
import wtf.traumadev.beryllium.ui.layout.Alignment
import wtf.traumadev.beryllium.ui.layout.CrossAlignment
import wtf.traumadev.beryllium.ui.layout.Padding
import wtf.traumadev.beryllium.ui.layout.Size

internal class HudEditorScreen(
	private val overlay: HudEditorOverlay,
	onClosed: () -> Unit,
) : UiScreen(UiHost(overlay.root), onClosed) {

	internal fun isOverlayHit(x: Float, y: Float): Boolean = overlay.isOverlayHit(x, y)

	internal fun onStateChanged() = overlay.onStateChanged()

	companion object {
		internal fun buildRoot(): ViewGroup =
			(HudManager.editorOverlayFactory?.invoke() ?: defaultOverlay()).root

		internal fun defaultOverlay(): HudEditorOverlay {
			lateinit var dock: Panel
			val root = ui {
				box(width = Size.Fill(), height = Size.Fill(), alignment = Alignment.BOTTOM_CENTER) {
					dock = panel(
						radius = 8f,
						fill = Colors.hex("#E614141B"),
						borderColor = Colors.hex("#3C3C46"),
						borderWidth = 1f,
					) {
						row(gap = 10f, padding = Padding(10f, 6f, 10f, 6f), crossAlignment = CrossAlignment.CENTER) {
							text("HUD Editor", size = 12f)
							val done = button("Done") { HudManager.closeEditor() }
							done.padding = Padding(10f, 4f, 10f, 4f)
						}.apply {
							interceptsInput = false
						}
					}
				}.apply {
					padding = Padding(12f, 0f, 12f, 14f)
					interceptsInput = false
				}
			}
			return object : HudEditorOverlay {
				override val root: ViewGroup = root
				override fun isOverlayHit(x: Float, y: Float): Boolean = dock.containsPoint(x, y)
			}
		}
	}
}
