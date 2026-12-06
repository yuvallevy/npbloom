@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.unpositioned

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.generateNodeId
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
    @SerialName("o") override val coordsInPlot: CoordsInPlot = CoordsInPlot.ZERO,
) : UnpositionedTreeBase {
    init {
        require(nodes.all { it is UnpositionedFloatingNode }) { "Floating tree $id contains non-floating nodes" }
    }

    override fun withNodes(newNodes: EntitySet<UnpositionedNode>) = copy(nodes = newNodes)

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
        return withNodes(newNodes.transformNodes(setOf(node.id)) { it as UnpositionedFloatingNode })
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
        return withNodes(nodesWithNewConnections
            .transformNodes(setOf(adoptingNodeId)) { it as UnpositionedFloatingNode })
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
        )
    }
}
