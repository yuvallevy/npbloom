package space.yuvalinguist.npbloom.content.unpositioned

import space.yuvalinguist.npbloom.content.*

typealias NodeTransformFunc = (oldNode: UnpositionedNode) -> UnpositionedNode
typealias TreeTransformFunc = (oldTree: UnpositionedTreeBase) -> UnpositionedTreeBase

sealed interface InsertedNode : NodeBase {
    override val label: NodeLabel
    val targetParentId: Id?
}

internal data class InsertedBranchingNode(
    override val id: Id,
    override val label: NodeLabel,
    override val targetParentId: Id?,
    val targetChildIds: Set<Id>,
    override val yAlignMode: YAlignMode = YAlignMode.Bottom,
) : InsertedNode

internal data class InsertedTerminalNode(
    override val id: Id,
    override val label: NodeLabel,
    override val targetParentId: Id?,
    val targetSlice: StringSlice,
    val triangle: Boolean,
    override val yAlignMode: YAlignMode = YAlignMode.Bottom,
) : InsertedNode

internal data class InsertedFloatingNode(
    override val id: Id,
    override val label: NodeLabel,
    override val targetParentId: Id?,
    val targetChildIds: Set<Id>,
    val triangle: Boolean = false,
    override val yAlignMode: YAlignMode = YAlignMode.Bottom,
) : InsertedNode

internal fun EntitySet<UnpositionedNode>.descendantIds(node: WithChildren): Set<Id> {
    val directChildren = node.children.map { this[it] }
    val indirectDescendantIds = directChildren.filterIsInstance<WithChildren>().flatMap(::descendantIds)
    return node.children.toSet() + indirectDescendantIds
}

internal fun EntitySet<UnpositionedNode>.descendantsOf(node: WithChildren): EntitySet<UnpositionedNode> =
    EntitySet(descendantIds(node).map { this[it]!! })

/**
 * Returns the IDs of all nodes that are descendants of folded branching nodes.
 * These nodes should be hidden when rendering the tree.
 */
internal fun EntitySet<UnpositionedNode>.descendantsOfFolded(): EntitySet<UnpositionedNode> =
    filter { it is UnpositionedBranchingNode && it.folded }
        .flatMap { descendantIds(it as UnpositionedBranchingNode) }
        .toSet()
        .let { EntitySet(it.map { this[it]!! }) }

internal fun EntitySet<UnpositionedNode>.toStrandedNode(node: UnpositionedNode): UnpositionedStrandedNode =
    when (node) {
        is UnpositionedBranchingNode ->
            UnpositionedFormerlyBranchingNode(node.id, node.label, node.offset, descendantsOf(node))

        is UnpositionedTerminalNode ->
            UnpositionedFormerlyTerminalNode(node.id, node.label, node.offset, node.slice, node.triangle)

        else -> UnpositionedPlainStrandedNode(node.id, node.label, node.offset)
    }

internal fun EntitySet<UnpositionedNode>.unassignAsChildren(
    nodeIds: Set<Id>,
    node: UnpositionedNode
): UnpositionedNode = when (node) {
    // A floating node can have any number of children including zero.
    // Unassigning nodes as children simply removes them from the floating node's children set.
    is UnpositionedFloatingNode -> {
        val filteredChildren = node.children - nodeIds
        if (node.children == filteredChildren) node else node.copy(children = filteredChildren)
    }

    // A branching node in an anchored tree must have at least one child.
    // If all children are unassigned, the node becomes stranded.
    is UnpositionedBranchingNode -> {
        val filteredChildren = node.children - nodeIds
        if (node.children == filteredChildren) node
        else if (filteredChildren.isEmpty()) toStrandedNode(node)
        else node.copy(children = filteredChildren)
    }

    // Nodes that aren't branching are irrelevant in this context, since they cannot have children to unassign.
    else -> node
}

internal fun EntitySet<UnpositionedNode>.insertNode(insertedNode: InsertedNode): EntitySet<UnpositionedNode> {
    val nodeMapWithNewNode: EntitySet<UnpositionedNode> = when (insertedNode) {
        is InsertedBranchingNode -> mapToNewEntitySet {
            if (it is UnpositionedBranchingNode) it.copy(children = it.children - insertedNode.targetChildIds)
            else it
        } + UnpositionedBranchingNode(
            insertedNode.id,
            insertedNode.label,
            TreeCoordsOffset.ZERO,
            insertedNode.targetChildIds,
        )

        is InsertedTerminalNode -> this + UnpositionedTerminalNode(
            insertedNode.id,
            insertedNode.label,
            TreeCoordsOffset.ZERO,
            insertedNode.targetSlice,
            insertedNode.triangle,
        )

        // Child order for floating nodes is handled by UnpositionedFloatingTree, which knows the leaf order
        is InsertedFloatingNode -> mapToNewEntitySet {
            if (it is UnpositionedFloatingNode) it.copy(children = it.children - insertedNode.targetChildIds)
            else it
        } + UnpositionedFloatingNode(
            insertedNode.id,
            insertedNode.label,
            TreeCoordsOffset.ZERO,
            insertedNode.targetChildIds.toList(),
            insertedNode.triangle,
        )
    }
    return if (insertedNode.targetParentId != null) {
        nodeMapWithNewNode.transformNodes(setOf(insertedNode.targetParentId!!)) {
            when (it) {
                is UnpositionedBranchingNode -> it.copy(children = it.children + insertedNode.id)
                is UnpositionedFloatingNode -> it.copy(children = it.children + insertedNode.id)
                else -> it
            }
        }
    } else nodeMapWithNewNode
}

internal fun EntitySet<UnpositionedNode>.transformNodes(
    nodeIds: Set<Id>,
    transformFunc: NodeTransformFunc,
): EntitySet<UnpositionedNode> =
    nodeIds.fold(this) { transformedNodes, nodeId ->
        if (nodeId in this) transformedNodes + transformFunc(this[nodeId]!!)
        else transformedNodes
    }

internal fun EntitySet<UnpositionedNode>.deleteNodes(nodeIds: Set<Id>): EntitySet<UnpositionedNode> {
    if (nodeIds.isEmpty() || isEmpty()) return this
    val filteredNodes = filter { it.id !in nodeIds }
    return filteredNodes.mapToNewEntitySet { unassignAsChildren(nodeIds, it) }
}

internal fun EntitySet<UnpositionedTreeBase>.transformTrees(
    treeIds: Set<Id>,
    transformFunc: TreeTransformFunc,
): EntitySet<UnpositionedTreeBase> =
    treeIds.fold(this) { transformedTrees, treeId ->
        if (treeId in this) transformedTrees + transformFunc(this[treeId]!!)
        else transformedTrees
    }

internal fun EntitySet<UnpositionedTreeBase>.deleteTrees(treeIds: Set<Id>): EntitySet<UnpositionedTreeBase> =
    if (treeIds.isEmpty() || isEmpty()) this else filter { it.id !in treeIds }
