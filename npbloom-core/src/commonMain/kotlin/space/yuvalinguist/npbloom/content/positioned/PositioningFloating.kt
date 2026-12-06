package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.unpositioned.UnpositionedFloatingNode
import space.yuvalinguist.npbloom.content.unpositioned.UnpositionedFloatingTree

/**
 * Returns the horizontal range of the triangle connecting the given node to its children,
 * spanning from the left edge of the leftmost child's label to the right edge of the rightmost child's label.
 * Returns null if the node is not a triangle node.
 */
internal fun determineFloatingNodeTriangleRange(
    alreadyPositionedNodes: EntitySet<PositionedNode>,
    strWidthFunc: StrWidthFunc,
    node: UnpositionedFloatingNode,
): TreeXRange? {
    if (!node.triangle) return null
    val positionedChildNodes = node.children.mapNotNull { alreadyPositionedNodes[it] }
    if (positionedChildNodes.isEmpty()) return null
    return TreeXRange(
        treeX1 = positionedChildNodes.minOf { it.position.treeX - strWidthFunc(it.label) / 2 },
        treeX2 = positionedChildNodes.maxOf { it.position.treeX + strWidthFunc(it.label) / 2 },
    )
}

internal fun applyNodePositionsFloating(
    unpositionedTree: UnpositionedFloatingTree,
    strWidthFunc: StrWidthFunc,
): EntitySet<PositionedNode> {
    val nodes = unpositionedTree.nodes
    val alreadyPositionedNodes = mutableListOf<PositionedNode>()

    // Calculating X positions is slightly more involved.
    // A primary consideration is that leaf nodes corresponding to successive slices in the sentence should always be
    // positioned further to the right. Not all standard algorithms guarantee this (e.g. Reingold-Tilford).

    // Starting from each root, traverse the tree in post-order,
    // and assign increasing X positions to each leaf node
    var nextX = 0.0

    // Assign X positions to nodes in a post-order traversal manner, starting from the roots.
    // If there are multiple roots, they will be positioned in order, with X increasing accordingly.
    fun assignX(nodeId: Id, level: Int = 0) {
        val node = nodes[nodeId] as? UnpositionedFloatingNode ?: return
        if (!node.isLeaf) {
            node.children.forEach { assignX(it, level + 1) }
        } else {
            val lastNodePositioned = alreadyPositionedNodes.lastOrNull()
            val yAtLevel = level * -DEFAULT_NODE_LEVEL_DIFF
            val dx =
                if (lastNodePositioned == null) 0.0
                else if (lastNodePositioned.position.treeY != yAtLevel) 30.0
                else 60.0
            nextX += dx
            val newNodePosition = CoordsInTree(nextX, yAtLevel)
            val newPositionedNode = PositionedFloatingNode(
                id = node.id,
                label = node.label,
                position = newNodePosition,
                yAlignMode = node.yAlignMode,
            )
            alreadyPositionedNodes.add(newPositionedNode)
        }
    }
    unpositionedTree.roots.forEach { assignX(it) }

    // All leaf nodes now have assigned positions, so we can let applyNodePositions handle the rest
    // TODO: The positions calculated here will start at 0. To match anchored trees, and to serve the usual bottom-up
    // construction, we'd want an extra step shifting the nodes up to negative Y values so they _end_ at 0.
    val positionedLeaves = EntitySet(alreadyPositionedNodes)
    return applyNodePositions(
        nodes = nodes - positionedLeaves.ids,
        unpositionedTree = unpositionedTree,
        strWidthFunc = strWidthFunc,
        alreadyPositionedNodes = positionedLeaves,
    )
}
