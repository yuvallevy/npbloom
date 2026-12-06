@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

@JsExport
data class PositionedFloatingTree(
    override val id: Id,
    override val nodes: EntitySet<PositionedNode>,
    @Suppress("NON_EXPORTABLE_TYPE") val roots: List<Id>,
    override val position: CoordsInPlot,
) : PositionedTreeBase {
    override val visualBottomBound = 0.0

    // Empty floating trees are removed from their plot, so there is always at least one node here
    override val width = nodes.map { node -> node.position.treeX }.max()

    val rootsAsArray get() = roots.toTypedArray()

    /**
     * Returns the leaf nodes of the tree, from left to right.
     */
    private fun getLeafNodesInOrder(): List<PositionedFloatingNode> {
        fun leavesUnder(nodeId: Id): List<PositionedFloatingNode> {
            val node = nodes[nodeId] as? PositionedFloatingNode ?: return emptyList()
            return if (node.isLeaf) listOf(node) else node.children.flatMap(::leavesUnder)
        }
        return roots.flatMap(::leavesUnder)
    }

    fun getSentence() = getLeafNodesInOrder().joinToString(" ") { it.label }
}
