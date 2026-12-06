@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.content.*
import space.yuvalinguist.npbloom.ui.SENTENCE_AREA_HEIGHT
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

@JsExport
data class PositionedAnchoredTree(
    override val id: Id,
    override val sentence: Sentence,
    override val nodes: EntitySet<PositionedNode>,
    override val position: CoordsInPlot,
    override val width: Width,
    val strikethroughXRanges: List<TreeXRange> = emptyList(),
) : PositionedTreeBase, WithSentence {
    override val visualBottomBound = SENTENCE_AREA_HEIGHT

    val strikethroughXRangesAsArray get() = strikethroughXRanges.toTypedArray()

    /**
     * Returns true if there are no nodes assigned to any slices overlapping the given one.
     */
    internal fun isSliceUnassigned(slice: StringSlice) =
        nodes.none { it is PositionedTerminalNode && it.slice overlapsWith slice }
}
