@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.unpositioned

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.generateNodeId
import space.yuvalinguist.npbloom.content.isNodeTopLevel
import space.yuvalinguist.npbloom.content.positioned.CoordsInPlot
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/**
 * A tree made entirely of unpositioned floating nodes, with no sentence string.
 * The order of the words is determined by the order of `roots` and of each node's children.
 */
@JsExport
@Serializable
data class UnpositionedFloatingTree(
    @SerialName("i") override val id: Id,
    @SerialName("n") override val nodes: EntitySet<UnpositionedNode>,
    @Suppress("NON_EXPORTABLE_TYPE") @SerialName("r") val roots: List<Id>,
    @SerialName("o") override val coordsInPlot: CoordsInPlot = CoordsInPlot.ZERO,
) : UnpositionedTreeBase {
    init {
        require(nodes.all { it is UnpositionedFloatingNode }) { "Floating tree $id contains non-floating nodes" }
    }

    /**
     * Returns the IDs of all leaf nodes in the tree, from left to right.
     */
    internal fun leafIdsInOrder(): List<Id> {
        val visited = mutableSetOf<Id>()
        fun leavesUnder(nodeId: Id): List<Id> {
            if (!visited.add(nodeId)) return emptyList()
            val node = nodes[nodeId] as? UnpositionedFloatingNode ?: return emptyList()
            return if (node.isLeaf) listOf(nodeId) else node.children.flatMap(::leavesUnder)
        }
        return roots.flatMap(::leavesUnder)
    }

    fun getSentence() = leafIdsInOrder().joinToString(" ") { node(it).label }

    /**
     * Returns a function giving, for each node in [newNodes], the position in this tree's leaf order
     * of the leftmost leaf it dominates in [newNodes].
     * Nodes that dominate no leaf known to this tree are ranked last.
     */
    private fun leafOrderRanker(newNodes: EntitySet<UnpositionedNode>): (Id) -> Int {
        val oldLeafIndex = leafIdsInOrder().withIndex().associate { (index, leafId) -> leafId to index }
        val memo = mutableMapOf<Id, Int>()
        fun rank(nodeId: Id): Int = memo.getOrPut(nodeId) {
            memo[nodeId] = Int.MAX_VALUE  // guard against cycles
            val node = newNodes[nodeId] as? UnpositionedFloatingNode ?: return@getOrPut Int.MAX_VALUE
            if (node.isLeaf) oldLeafIndex[nodeId] ?: Int.MAX_VALUE
            else node.children.minOfOrNull(::rank) ?: Int.MAX_VALUE
        }
        return ::rank
    }

    /**
     * Returns the top-level nodes in [newNodes], ordered so that words keep their current order where possible.
     * Existing roots keep their relative order; new top-level nodes are slotted in according to their leftmost leaf,
     * and those with no known leaves are placed at the end.
     */
    private fun reconcileRoots(newNodes: EntitySet<UnpositionedNode>): List<Id> {
        val rank = leafOrderRanker(newNodes)
        val existingRoots = roots.filter { it in newNodes && isNodeTopLevel(newNodes, it) }
        val newRoots = newNodes.filter { it.id !in existingRoots && isNodeTopLevel(newNodes, it.id) }.ids
        return (existingRoots + newRoots).sortedBy(rank)
    }

    override fun withNodes(newNodes: EntitySet<UnpositionedNode>) =
        copy(nodes = newNodes, roots = reconcileRoots(newNodes))

    override fun withCoordsInPlot(newCoordsInPlot: CoordsInPlot) = copy(coordsInPlot = newCoordsInPlot)

    /**
     * Inserts the given node into the tree.
     * A new parent node takes the place of its children among the roots, and its children are ordered by leaf order.
     * A new child node is added as the last child of its parent.
     * A node with neither children nor a parent becomes the last root.
     */
    override fun insertNode(node: InsertedNode): UnpositionedFloatingTree {
        require(node is InsertedFloatingNode) { "Cannot insert ${node::class.simpleName} into floating tree $id" }
        val newNodes = nodes.insertNode(node)
        val rank = leafOrderRanker(newNodes)
        return withNodes(newNodes.transformNodes(setOf(node.id)) {
            (it as UnpositionedFloatingNode).copy(children = it.children.sortedBy(rank))
        })
    }

    /**
     * Creates parent-child relationships between the given parent node and child nodes.
     * If any of the nodes to be adopted is already a child of another node, that relationship is severed first.
     * Unlike in anchored trees, a node left without children simply becomes a leaf.
     */
    override fun adoptNodes(adoptingNodeId: Id, adoptedNodeIds: Set<Id>): UnpositionedFloatingTree {
        if (adoptingNodeId in adoptedNodeIds) return this  // can't adopt yourself
        val nodesWithoutExistingConnections = nodes.mapToNewEntitySet { nodes.unassignAsChildren(adoptedNodeIds, it) }
        val adoptingNode = nodesWithoutExistingConnections[adoptingNodeId] as UnpositionedFloatingNode
        val nodesWithNewConnections =
            nodesWithoutExistingConnections + adoptingNode.copy(children = adoptingNode.children + adoptedNodeIds)
        val rank = leafOrderRanker(nodesWithNewConnections)
        return withNodes(nodesWithNewConnections.transformNodes(setOf(adoptingNodeId)) {
            (it as UnpositionedFloatingNode).copy(children = it.children.sortedBy(rank))
        })
    }

    override fun regenerateNodeIds(): UnpositionedFloatingTree {
        val newNodeIds = nodeIds.associateWith { generateNodeId() }
        return copy(
            nodes = nodes.mapToNewEntitySet<UnpositionedNode> {
                (it as UnpositionedFloatingNode).copy(
                    id = newNodeIds.getValue(it.id),
                    children = it.children.map(newNodeIds::getValue),
                )
            },
            roots = roots.map(newNodeIds::getValue),
        )
    }
}
