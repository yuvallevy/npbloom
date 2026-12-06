@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.NoSuchNodeException
import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.WithId
import space.yuvalinguist.npbloom.content.isNodeTopLevel
import space.yuvalinguist.npbloom.ui.NODE_AREA_HEIGHT
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// Base class for positioned anchored trees and positioned floating trees
@JsExport
sealed interface PositionedTreeBase : WithId {
    val nodes: EntitySet<PositionedNode>

    val position: CoordsInPlot

    val width: Width

    fun node(nodeId: Id) = nodes[nodeId] ?: throw NoSuchNodeException(nodeId)

    // tree.position.plotX and tree.position.plotY are at the top left of the sentence area.
    // The tree's bounding box extends to the right by tree.width, upwards by -tree.topBound,
    // and downwards by tree.bottomBound.
    val visualTopBound get() =
        if (nodes.isEmpty()) 0.0
        else nodes.minOf { it.position.treeY } - NODE_AREA_HEIGHT

    val visualBottomBound: Double

    val visualHeight get() = visualBottomBound - visualTopBound

    val visualTopLeftCorner get() = CoordsInPlot(position.plotX, position.plotY + visualTopBound)

    val visualBottomRightCorner get() = CoordsInPlot(position.plotX + width, position.plotY + visualBottomBound)

    operator fun contains(nodeId: Id) = nodeId in nodes

    /**
     * Returns nodes matching the given predicate in the given tree.
     */
    fun filterNodes(predicate: (node: PositionedNode) -> Boolean): EntitySet<PositionedNode> =
        nodes.filter(predicate)

    /**
     * Returns nodes with the given IDs in the given tree.
     */
    fun filterNodesById(nodeIds: Set<Id>): EntitySet<PositionedNode> = nodes.filter { it.id in nodeIds }

    /**
     * Returns an ID map consisting of the top-level nodes in the given tree.
     */
    fun getTopLevelNodes(): EntitySet<PositionedNode> =
        nodes.filter { isNodeTopLevel(nodes, it.id) }

    /**
     * Receives a set of node IDs in the given tree and returns them sorted by X-coordinate.
     */
    fun sortNodesByXCoord(nodeIds: Set<Id>): List<Id> =
        nodeIds.sortedBy { nodes[it]!!.position.treeX }
}
