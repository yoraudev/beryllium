package wtf.traumadev.beryllium.ui.layout

import wtf.traumadev.beryllium.ui.View
import wtf.traumadev.beryllium.ui.ViewGroup
import kotlin.math.max
import kotlin.math.min

class Grid : ViewGroup() {
	var columns: Int = 0
		set(value) {
			field = value
			requestLayout()
		}
	var minColumnWidth: Float = 0f
		set(value) {
			field = value
			requestLayout()
		}
	var maxColumns: Int = Int.MAX_VALUE
		set(value) {
			field = value
			requestLayout()
		}
	var gap: Float = 0f
		set(value) {
			field = value
			requestLayout()
		}
	var padding: Padding = Padding.ZERO
		set(value) {
			field = value
			requestLayout()
		}
	var stretchRowHeight: Boolean = false
		set(value) {
			field = value
			requestLayout()
		}
	var uniformRowHeight: Boolean = false
		set(value) {
			field = value
			requestLayout()
		}

	private var measuredCols = 1
	private var measuredCellWidth = 0f
	private val rowHeights = ArrayList<Float>()

	private fun resolveColumnCount(innerWidth: Float): Int {
		val cap = maxColumns.coerceAtLeast(1)
		if (columns > 0) return columns.coerceAtMost(cap)
		if (minColumnWidth > 0f && innerWidth.isFinite()) {
			val fit = ((innerWidth + gap) / (minColumnWidth + gap)).toInt().coerceAtLeast(1)
			return min(fit, cap)
		}
		return 1
	}

	override fun measure(availableWidth: Float, availableHeight: Float) {
		val innerWidth = if (availableWidth.isInfinite()) Float.POSITIVE_INFINITY else (availableWidth - padding.horizontal).coerceAtLeast(0f)
		val visible = children.filter { it.visible }
		measuredCols = resolveColumnCount(innerWidth)
		measuredCellWidth = if (innerWidth.isFinite()) ((innerWidth - gap * (measuredCols - 1)) / measuredCols).coerceAtLeast(0f) else Float.POSITIVE_INFINITY

		rowHeights.clear()
		var maxRowWidth = 0f
		var totalHeight = 0f
		var rowIndex = 0
		var col = 0
		var rowHeight = 0f
		var rowMaxChildW = 0f

		for (child in visible) {
			child.measure(measuredCellWidth, Float.POSITIVE_INFINITY)
			rowHeight = max(rowHeight, child.height)
			rowMaxChildW = max(rowMaxChildW, child.width)
			col++
			if (col == measuredCols) {
				rowHeights.add(rowHeight)
				totalHeight += rowHeight
				if (rowIndex > 0) totalHeight += gap
				val thisRowWidth = if (innerWidth.isFinite()) innerWidth else rowMaxChildW * measuredCols + gap * (measuredCols - 1)
				maxRowWidth = max(maxRowWidth, thisRowWidth)
				rowIndex++
				col = 0
				rowHeight = 0f
				rowMaxChildW = 0f
			}
		}
		if (col > 0) {
			rowHeights.add(rowHeight)
			totalHeight += rowHeight
			if (rowIndex > 0) totalHeight += gap
			val thisRowWidth = if (innerWidth.isFinite()) innerWidth else rowMaxChildW * col + gap * (col - 1)
			maxRowWidth = max(maxRowWidth, thisRowWidth)
		}

		if ((stretchRowHeight || uniformRowHeight) && visible.isNotEmpty()) {
			if (uniformRowHeight) {
				val uniformH = rowHeights.maxOrNull() ?: 0f
				for (i in rowHeights.indices) rowHeights[i] = uniformH
				totalHeight = uniformH * rowHeights.size + gap * (rowHeights.size - 1)
			}
			for ((index, child) in visible.withIndex()) {
				val targetH = rowHeights[index / measuredCols]
				if (child.height < targetH) {
					val previousSpec = child.heightSpec
					child.setHeightSpecSilent(Size.Fixed(targetH))
					child.measure(measuredCellWidth, targetH)
					child.setHeightSpecSilent(previousSpec)
				}
			}
		}

		width = resolveSize(widthSpec, availableWidth, maxRowWidth + padding.horizontal)
		height = resolveSize(heightSpec, availableHeight, totalHeight + padding.vertical)
	}

	override fun onArrange() {
		val visible = children.filter { it.visible }
		if (visible.isEmpty()) return
		val innerWidth = (width - padding.horizontal).coerceAtLeast(0f)
		val cols = measuredCols.coerceAtLeast(1)
		val cellW = ((innerWidth - gap * (cols - 1)) / cols).coerceAtLeast(0f)
		var cursorY = padding.top
		var col = 0
		var rowIdx = 0
		for (child in visible) {
			val x = padding.left + col * (cellW + gap)
			child.arrange(x, cursorY)
			col++
			if (col == cols) {
				cursorY += rowHeights.getOrElse(rowIdx) { child.height } + gap
				col = 0
				rowIdx++
			}
		}
	}
}
