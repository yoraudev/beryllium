package wtf.traumadev.beryllium.ui.layout

import wtf.traumadev.beryllium.event.EventBus
import wtf.traumadev.beryllium.event.impl.FrameEvent
import wtf.traumadev.beryllium.render.draw.Renderer2D
import wtf.traumadev.beryllium.ui.UiHost
import wtf.traumadev.beryllium.ui.View
import wtf.traumadev.beryllium.ui.component.Window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScrollViewTest {
	private class TallBox(private val fixedHeight: Float) : View() {
		init {
			widthSpec = Size.Fill()
			heightSpec = Size.Fixed(fixedHeight)
		}

		override fun measure(availableWidth: Float, availableHeight: Float) {
			width = resolveSize(widthSpec, availableWidth, 100f)
			height = resolveSize(heightSpec, availableHeight, fixedHeight)
		}
	}

	private fun stepFrames(frames: Int, sleepMs: Long = 10L) {
		EventBus.post(FrameEvent(FrameEvent.Phase.START))
		repeat(frames) {
			Thread.sleep(sleepMs)
			EventBus.post(FrameEvent(FrameEvent.Phase.START))
		}
	}

	@Test
	fun smoothScrollEasesAccumulatesReversesAndClamps() {
		val root = Box().apply {
			widthSpec = Size.Fill()
			heightSpec = Size.Fill()
		}
		val scroll = ScrollView().apply {
			widthSpec = Size.Fixed(200f)
			heightSpec = Size.Fixed(100f)
		}
		val content = TallBox(400f)
		scroll.addChild(content)
		root.addChild(scroll)

		val host = UiHost(root, drawGate = { false }, surface = Renderer2D())
		try {
			host.relayoutForTest(400f, 300f)
			assertEquals(300f, scroll.maxScroll)
			assertTrue(scroll.smoothScroll)

			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, -1.0))
			assertEquals(32f, scroll.targetScrollY)
			assertEquals(0f, scroll.scrollY)

			stepFrames(frames = 2, sleepMs = 12L)
			host.relayoutForTest(400f, 300f)
			assertTrue(scroll.scrollY > 0f && scroll.scrollY < 32f, "expected partial smooth scroll, got ${scroll.scrollY}")

			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, -2.0))
			assertEquals(96f, scroll.targetScrollY)

			val currentBeforeReverse = scroll.scrollY
			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, 1.0))
			assertEquals((currentBeforeReverse - 32f).coerceAtLeast(0f), scroll.targetScrollY)

			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, -10.0))
			assertEquals(300f, scroll.targetScrollY)
			stepFrames(frames = 45, sleepMs = 16L)
			host.relayoutForTest(400f, 300f)
			assertEquals(300f, scroll.scrollY)

			scroll.heightSpec = Size.Fixed(350f)
			host.relayoutForTest(400f, 400f)
			assertEquals(50f, scroll.maxScroll)
			assertEquals(50f, scroll.scrollY)
			assertEquals(50f, scroll.targetScrollY)

			scroll.scrollTo(0f)
			assertEquals(0f, scroll.scrollY)
			assertEquals(0f, scroll.targetScrollY)

			scroll.smoothScroll = false
			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, -1.0))
			assertEquals(32f, scroll.scrollY)
			assertEquals(32f, scroll.targetScrollY)
		} finally {
			host.dispose()
		}
	}

	@Test
	fun multiPassWindowMeasureDoesNotClampScrollOffset() {
		val root = Box().apply {
			widthSpec = Size.Fill()
			heightSpec = Size.Fill()
		}
		val window = Window().apply {
			titleBar = false
			scrollContent = false
			padding = Padding.ZERO
			screenMargin = 8f
			widthSpec = Size.Fixed(300f)
			heightSpec = Size.Fixed(240f)
		}
		val scroll = ScrollView().apply {
			widthSpec = Size.Fill()
			heightSpec = Size.Fill()
		}
		scroll.addChild(TallBox(400f))
		window.addChild(scroll)
		root.addChild(window)

		val host = UiHost(root, drawGate = { false }, surface = Renderer2D())
		try {
			host.relayoutForTest(400f, 240f)
			assertEquals(176f, scroll.maxScroll)
			assertTrue(host.routeMouseScroll(50f, 50f, 0.0, -20.0))
			assertEquals(176f, scroll.targetScrollY)
			stepFrames(frames = 45, sleepMs = 16L)
			host.relayoutForTest(400f, 240f)
			assertEquals(176f, scroll.maxScroll)
			assertEquals(176f, scroll.targetScrollY)
			assertEquals(176f, scroll.scrollY)
		} finally {
			host.dispose()
		}
	}
}
