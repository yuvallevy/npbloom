@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.unpositioned

import kotlinx.serialization.Serializable
import space.yuvalinguist.npbloom.NoSuchNodeException
import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.WithChildren
import space.yuvalinguist.npbloom.content.WithId
import space.yuvalinguist.npbloom.content.generateNodeId
import space.yuvalinguist.npbloom.content.positioned.CoordsInPlot
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

// Base class for unpositioned anchored trees and unpositioned floating trees
@JsExport
@Serializable
sealed interface UnpositionedTreeBase : WithId {
    val nodes: EntitySet<UnpositionedNode>

    val coordsInPlot: CoordsInPlot

    val nodeIds get() = nodes.ids

    val nodesAsArray get() = nodes.toJsArray()

    val nodeCount get() = nodes.size

    val hasNodes get() = nodes.isNotEmpty()

    fun node(nodeId: Id) = nodes[nodeId] ?: throw NoSuchNodeException(nodeId)

    operator fun contains(nodeId: Id) = nodeId in nodes

    fun setNode(node: UnpositionedNode) = withNodes(nodes + node)

    fun removeNode(nodeId: Id) = withNodes(nodes - nodeId)

    fun changePosition(offsetD: PlotCoordsOffset) = withCoordsInPlot(coordsInPlot + offsetD)

    fun anyNodes(predicate: (node: UnpositionedNode) -> Boolean) = nodes.any(predicate)

    /**
     * Returns whether ancestorNodeId dominates descendantNodeId in the tree.
     */
    private fun dominates(ancestorNodeId: Id, descendantNodeId: Id): Boolean =
        (node(ancestorNodeId) as? WithChildren)
            ?.let {
                it.children.contains(descendantNodeId) ||
                        it.children.any { childId -> dominates(childId, descendantNodeId) }
            } ?: false

    /**
     * Inserts the given node into the tree, assigning it the given ID.
     */
    fun insertNode(node: InsertedNode): UnpositionedTreeBase =
        withNodes(nodes.insertNode(node))

    /**
     * Transforms the node with the given ID using the given transform function
     * at any point in the given tree.
     */
    fun transformNode(nodeId: Id, transformFunc: NodeTransformFunc): UnpositionedTreeBase =
        withNodes(nodes.transformNodes(setOf(nodeId), transformFunc))

    /**
     * Transforms the nodes with the given IDs using the given transform function
     * at any point in the given tree.
     */
    fun transformNodes(nodeIds: Set<Id>, transformFunc: NodeTransformFunc): UnpositionedTreeBase =
        withNodes(nodes.transformNodes(nodeIds, transformFunc))

    /**
     * Transforms the children of the nodes with the given IDs using the given transform function
     * at any point in the given tree.
     */
    fun transformChildrenOfNodes(nodeIds: Set<Id>, transformFunc: NodeTransformFunc): UnpositionedTreeBase =
        withNodes(nodes.transformNodes(getChildNodeIds(nodeIds), transformFunc))

    /**
     * Transforms all nodes in the given tree using the given transform function.
     */
    fun transformAllNodes(transformFunc: NodeTransformFunc): UnpositionedTreeBase =
        withNodes(EntitySet(nodes.map(transformFunc)))

    /**
     * Deletes the nodes with the given IDs from the given tree.
     */
    fun deleteNodes(nodeIds: Set<Id>): UnpositionedTreeBase = withNodes(nodes.deleteNodes(nodeIds))

    /**
     * Creates parent-child relationships between the given parent node and child nodes.
     * If any of the nodes to be adopted is already a child of another node, that relationship is severed first.
     * If any node ends up without children after the change, it becomes stranded.
     */
    fun adoptNodes(adoptingNodeId: Id, adoptedNodeIds: Set<Id>): UnpositionedTreeBase =
        if (adoptingNodeId in adoptedNodeIds) this  // can't adopt yourself
        else {
            val treeWithoutExistingConnections =
                transformAllNodes { nodes.unassignAsChildren(adoptedNodeIds, it) }
            treeWithoutExistingConnections.transformNode(adoptingNodeId) {
                UnpositionedBranchingNode(
                    id = it.id,
                    label = it.label,
                    offset = TreeCoordsOffset.ZERO,
                    children = (if (it is UnpositionedBranchingNode) it.children else emptySet()) + adoptedNodeIds,
                )
            }
        }

    /**
     * Cuts parent-child relationships between the given parent node and child nodes.
     * If any node ends up without children after the change, it becomes stranded.
     */
    fun disownNodes(disowningNodeId: Id, disownedNodeIds: Set<Id>): UnpositionedTreeBase =
        if (disowningNodeId in disownedNodeIds) this  // can't disown yourself
        else transformNode(disowningNodeId) { node -> nodes.unassignAsChildren(disownedNodeIds, node) }

    fun filterNodeIdsByNode(predicate: (node: UnpositionedNode) -> Boolean): Set<Id> =
        nodes.filter(predicate).ids

    fun getParentNodeIds(nodeIds: Set<Id>): Set<Id> =
        filterNodeIdsByNode { node ->
            node is WithChildren && nodeIds.any { selectedNodeId -> selectedNodeId in node.children }
        }

    fun getChildNodeIds(nodeIds: Set<Id>): Set<Id> =
        nodeIds.flatMap { nodeId ->
            val node = nodes[nodeId]
            if (node is WithChildren) node.children else emptySet()
        }.toSet()

    /**
     * Finds the ID of the first (lowest) ancestor of the given node that has more than one child.
     * If the node has no such ancestor, returns null.
     */
    private fun getFirstMultiBranchingAncestorId(nodeId: Id): Id? =
        getParentNodeIds(setOf(nodeId)).singleOrNull()
            ?.let { parentId ->
                val parent = node(parentId) as WithChildren
                if (parent.children.size > 1) parentId
                else getFirstMultiBranchingAncestorId(parentId)
            }

    /**
     * Returns whether cCommandingNodeId c-commands cCommandedNodeId in the tree.
     * This is true if:
     * 1. Neither node dominates the other.
     * 2. The first ancestor of cCommandingNodeId that has more than one child dominates cCommandedNodeId.
     */
    private fun cCommands(cCommandingNodeId: Id, cCommandedNodeId: Id): Boolean =
        cCommandingNodeId != cCommandedNodeId &&
                !dominates(cCommandingNodeId, cCommandedNodeId) && !dominates(cCommandedNodeId, cCommandingNodeId) &&
                getFirstMultiBranchingAncestorId(cCommandingNodeId)?.let { dominates(it, cCommandedNodeId) } == true

    /**
     * Returns the set of IDs of nodes that c-command the node with the given ID.
     */
    fun getCCommandingNodeIds(nodeId: Id): Set<Id> = filterNodeIdsByNode { cCommands(it.id, nodeId) }

    /**
     * Returns the set of IDs of nodes that the node with the given ID c-commands.
     */
    fun getCCommandedNodeIds(nodeId: Id): Set<Id> = filterNodeIdsByNode { cCommands(nodeId, it.id) }

    fun regenerateNodeIds(): UnpositionedTreeBase {
        val newNodeIds = nodeIds.associateWith { generateNodeId() }
        return transformAllNodes {
            if (it is UnpositionedBranchingNode)
                it.withId(newNodeIds.getValue(it.id)).copy(children = it.children.map(newNodeIds::getValue).toSet())
            else it.withId(newNodeIds.getValue(it.id))
        }
    }

    fun withNodes(newNodes: EntitySet<UnpositionedNode>): UnpositionedTreeBase

    fun withCoordsInPlot(newCoordsInPlot: CoordsInPlot): UnpositionedTreeBase
}
