@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.NoSuchNodeException
import space.yuvalinguist.npbloom.content.*
import space.yuvalinguist.npbloom.ui.NODE_AREA_HEIGHT
import space.yuvalinguist.npbloom.ui.SENTENCE_AREA_HEIGHT
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

@JsExport
data class PositionedAnchoredTree(
    override val id: Id,
    override val sentence: Sentence,
    val nodes: EntitySet<PositionedNode>,
    val position: CoordsInPlot,
    val width: Width,
    val strikethroughXRanges: List<TreeXRange> = emptyList(),
) : TreeBase {
    fun node(nodeId: Id) = nodes[nodeId] ?: throw NoSuchNodeException(nodeId)

    // tree.position.plotX and tree.position.plotY are at the top left of the sentence area.
    // The tree's bounding box extends to the right by tree.width, upwards by -tree.topBound,
    // and downwards by tree.bottomBound.
    val visualTopBound =
        if (nodes.isEmpty()) 0.0
        else nodes.minOf { it.position.treeY } - NODE_AREA_HEIGHT
    val visualBottomBound = SENTENCE_AREA_HEIGHT

    val visualHeight = visualBottomBound - visualTopBound

    val visualTopLeftCorner = CoordsInPlot(position.plotX, position.plotY + visualTopBound)
    val visualBottomRightCorner = CoordsInPlot(position.plotX + width, position.plotY + visualBottomBound)

    val strikethroughXRangesAsArray get() = strikethroughXRanges.toTypedArray()

    internal operator fun contains(nodeId: Id) = nodeId in nodes

    /**
     * Returns nodes matching the given predicate in the given tree.
     */
    internal fun filterNodes(predicate: (node: PositionedNode) -> Boolean): EntitySet<PositionedNode> =
        nodes.filter(predicate)

    /**
     * Returns nodes with the given IDs in the given tree.
     */
    internal fun filterNodesById(nodeIds: Set<Id>): EntitySet<PositionedNode> = nodes.filter { it.id in nodeIds }

    /**
     * Returns an ID map consisting of the top-level nodes in the given tree.
     */
    internal fun getTopLevelNodes(): EntitySet<PositionedNode> =
        nodes.filter { isPositionedNodeTopLevel(nodes, it.id) }

    /**
     * Receives a set of node IDs in the given tree and returns them sorted by X-coordinate.
     */
    internal fun sortNodesByXCoord(nodeIds: Set<Id>): List<Id> =
        nodeIds.sortedBy { nodes[it]!!.position.treeX }

    /**
     * Returns true if there are no nodes assigned to any slices overlapping the given one.
     */
    internal fun isSliceUnassigned(slice: StringSlice) =
        nodes.none { it is PositionedTerminalNode && it.slice overlapsWith slice }
}
