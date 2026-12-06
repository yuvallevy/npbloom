@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.positioned

import space.yuvalinguist.npbloom.NodeTreeTypeMismatchException
import space.yuvalinguist.npbloom.WrongTreeTypeException
import space.yuvalinguist.npbloom.content.*
import space.yuvalinguist.npbloom.content.unpositioned.*
import space.yuvalinguist.npbloom.ui.NODE_AREA_HEIGHT
import space.yuvalinguist.npbloom.ui.NODE_AREA_RELATIVE_X
import space.yuvalinguist.npbloom.ui.NODE_AREA_RELATIVE_Y
import space.yuvalinguist.npbloom.ui.NODE_AREA_WIDTH
import space.yuvalinguist.npbloom.ui.NODE_ENCLOSURE_MARGIN_X
import space.yuvalinguist.npbloom.ui.NODE_ENCLOSURE_MARGIN_Y
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

const val DEFAULT_TERMINAL_NODE_Y = -2.0
const val DEFAULT_TRIANGLE_NODE_Y = -20.0
const val DEFAULT_NODE_LEVEL_DIFF = -40.0

typealias StrWidthFunc = (str: String) -> Double

internal fun determineNaturalParentNodePosition(childNodePositions: Set<CoordsInTree>): CoordsInTree =
    // Branching nodes are positioned as follows:
    // X - average of all X positions of its direct descendants (regardless of any descendants further down the tree)
    // Y - a certain distance above the topmost child node
    CoordsInTree(
        treeX = childNodePositions.map { it.treeX }.average(),
        treeY = childNodePositions.minOf { it.treeY } + DEFAULT_NODE_LEVEL_DIFF
    )

internal fun determineParentNodePosition(
    alreadyPositionedNodes: EntitySet<PositionedNode>,
    node: UnpositionedNode,
): CoordsInTree {
    val children = (node as? WithChildren)?.children ?: error("Node ${node.id} has no children to be positioned by")
    val positionedChildNodes = alreadyPositionedNodes.filter { it.id in children }
    val naturalPosition =
        determineNaturalParentNodePosition(positionedChildNodes.map { it.position }.toSet())
    return CoordsInTree(
        treeX = naturalPosition.treeX + node.offset.dTreeX,
        treeY = naturalPosition.treeY + node.offset.dTreeY,
    )
}

/**
 * Returns a positioned node corresponding to the given unpositioned node, based on already assigned node positions,
 * width calculation function and sentence associated with the tree.
 */
internal fun applyNodePosition(
    alreadyPositionedNodes: EntitySet<PositionedNode>,
    strWidthFunc: StrWidthFunc,
    unpositionedTree: UnpositionedTreeBase,
    node: UnpositionedNode,
): PositionedNode {
    if (unpositionedTree is UnpositionedFloatingTree) {
        if (node !is UnpositionedFloatingNode) error("Unexpected node type ${node::class} in floating tree")
        // Leaf nodes are positioned separately (see applyNodePositionsFloating),
        // so only nodes with children should reach this point
        return PositionedFloatingNode(
            id = node.id, label = node.label, children = node.children, yAlignMode = node.yAlignMode,
            position = determineParentNodePosition(alreadyPositionedNodes, node),
            triangle = determineFloatingNodeTriangleRange(alreadyPositionedNodes, strWidthFunc, node),
        )
    }

    unpositionedTree as? UnpositionedAnchoredTree ?: throw WrongTreeTypeException(
        treeId = unpositionedTree.id,
        expectedType = UnpositionedAnchoredTree::class,
        actualType = unpositionedTree::class
    )

    return when (node) {
        is UnpositionedBranchingNode ->
            // If a branching node is folded, it will be displayed as if it were a terminal node,
            // so when positioning we simply use a terminal node as a stand-in
            if (node.folded) {
                val slice = unpositionedTree.findSlice(node.id) ?: throw IllegalStateException(
                    "Cannot fold ${node.label} node with ID ${node.id} because its slice cannot be determined"
                )
                val terminalNode = UnpositionedTerminalNode(
                    id = node.id, label = node.label, slice = slice, triangle = true, offset = node.offset,
                    folded = true, yAlignMode = node.yAlignMode,
                )
                applyNodePosition(alreadyPositionedNodes, strWidthFunc, unpositionedTree, terminalNode)
            } else PositionedBranchingNode(
                id = node.id, label = node.label, children = node.children, yAlignMode = node.yAlignMode,
                position = determineParentNodePosition(alreadyPositionedNodes, node),
            )

        is UnpositionedTerminalNode -> PositionedTerminalNode(
            id = node.id, label = node.label, slice = node.slice, folded = node.folded, yAlignMode = node.yAlignMode,
            triangle = determineTerminalNodeTriangleRange(strWidthFunc, unpositionedTree.sentence, node),
            position = determineTerminalNodePosition(strWidthFunc, unpositionedTree.sentence, node),
        )

        is UnpositionedStrandedNode -> PositionedStrandedNode(
            id = node.id, label = node.label, yAlignMode = node.yAlignMode,
            position = determineStrandedNodePosition(strWidthFunc, unpositionedTree, node),
        )

        is UnpositionedFloatingNode -> throw NodeTreeTypeMismatchException(node.id, node::class, unpositionedTree::class)
    }
}

/**
 * Receives an ID map of unpositioned nodes and returns an equivalent map of nodes with assigned positions.
 * This function is recursive and progressively assigns positions to more and more nodes until the whole tree is filled.
 */
internal tailrec fun applyNodePositions(
    nodes: EntitySet<UnpositionedNode>,
    unpositionedTree: UnpositionedTreeBase,
    strWidthFunc: StrWidthFunc,
    alreadyPositionedNodes: EntitySet<PositionedNode> = EntitySet(),
): EntitySet<PositionedNode> {
    // If no unpositioned nodes are left, we're done
    if (nodes.isEmpty()) return alreadyPositionedNodes.mapToNewEntitySet { positionedNode ->
        // If this node has a YAlignMode other than the natural one for this tree type,
        // we need to do extra repositioning based on its parents and siblings.
        // Natural positioning for anchored trees is bottom-aligned; for floating trees, top-aligned.
        if (unpositionedTree is UnpositionedAnchoredTree && positionedNode.yAlignMode == YAlignMode.Top ||
            unpositionedTree is UnpositionedFloatingTree && positionedNode.yAlignMode == YAlignMode.Bottom) {
            val parent = alreadyPositionedNodes
                .find { it is WithChildren && positionedNode.id in it.children } as? WithChildren
            if (parent == null) return@mapToNewEntitySet positionedNode  // Not a child, nothing to do

            val siblings = (parent.children - positionedNode.id).mapNotNull { alreadyPositionedNodes[it] }
            if (siblings.isEmpty()) return@mapToNewEntitySet positionedNode  // Only child, nothing to do

            val commonTreeY = when (positionedNode.yAlignMode) {
                YAlignMode.Top -> siblings.minOf { it.position.treeY }
                YAlignMode.Bottom -> siblings.maxOf { it.position.treeY }
            }
            return@mapToNewEntitySet positionedNode.withPosition(positionedNode.position.treeX, commonTreeY)
        } else positionedNode
    }

    // First figure out which nodes should not be rendered at all
    // Currently this only includes descendants of folded branching nodes
    val hiddenNodes = nodes.descendantsOfFolded()

    // Nodes that can be positioned at this point in the process are:
    // * Terminal nodes, whose position is entirely based on their assigned slice
    // * Folded branching nodes, which are treated as terminal nodes for rendering purposes
    // * Stranded nodes, which internally store the descendants or slice that they once had
    // * Branching nodes whose children all have known positions
    val nodesToPositionNow = nodes.filter { unpositionedNode ->
        unpositionedNode !is WithChildren ||
                unpositionedNode.children.all { it in alreadyPositionedNodes } ||
                (unpositionedNode is UnpositionedBranchingNode && unpositionedNode.folded)
    } - hiddenNodes

    // Assign positions to all the nodes we've determined to be ready for positioning
    val newPositionedNodes = nodesToPositionNow.map {
        applyNodePosition(alreadyPositionedNodes, strWidthFunc, unpositionedTree, it)
    }

    // All other nodes will be positioned in one of the next iterations
    val nodesToPositionNext = nodes.filter { it.id !in nodesToPositionNow } - hiddenNodes

    // Repeat the process, using as unpositioned nodes only those nodes that are have not been assigned positions yet
    return applyNodePositions(
        nodes = nodesToPositionNext,
        unpositionedTree = unpositionedTree,
        strWidthFunc = strWidthFunc,
        alreadyPositionedNodes = alreadyPositionedNodes + newPositionedNodes
    )
}

/**
 * Returns a copy of the given tree with positions for all nodes.
 */
internal fun applyNodePositionsToTree(
    strWidthFunc: StrWidthFunc,
    tree: UnpositionedTreeBase,
): PositionedTreeBase =
    when (tree) {
        is UnpositionedFloatingTree -> PositionedFloatingTree(
            id = tree.id,
            nodes = applyNodePositionsFloating(tree, strWidthFunc),
            roots = tree.roots,
            position = CoordsInPlot(tree.coordsInPlot.plotX, tree.coordsInPlot.plotY),
        )

        is UnpositionedAnchoredTree -> PositionedAnchoredTree(
            id = tree.id,
            sentence = tree.sentence,
            nodes = applyNodePositions(tree.nodes, tree, strWidthFunc),
            position = CoordsInPlot(tree.coordsInPlot.plotX, tree.coordsInPlot.plotY),
            width = strWidthFunc(tree.sentence),
            strikethroughXRanges = tree.strikethroughs.map { slice ->
                determineStringSliceXRange(strWidthFunc, tree.sentence, slice)
            },
        )
    }

/**
 * Returns the drawable form of the given shape, based on the already positioned trees in its plot.
 * Free-standing shapes are already defined in plot coordinates and are drawable as they are.
 * Node-bound shapes get their bounds from their anchor node; if the anchor no longer exists, returns null.
 */
internal fun applyPositionToShape(
    positionedTrees: EntitySet<PositionedTreeBase>,
    shape: PersistentPlotShape,
): DrawablePlotShape? = when (shape) {
    // Free-standing shapes are already drawable as-is
    is FreeStandingPlotShape -> shape

    // Node-bound enclosures need some massaging -
    // to make them drawable we must first figure out what their positions are
    is NodeBoundEnclosureShape -> {
        val tree = positionedTrees[shape.nodeIndicatorInPlot.treeId]
        val node = tree?.nodes?.get(shape.nodeIndicatorInPlot.nodeId)
        if (tree == null || node == null) null
        else ResolvedNodeBoundEnclosureShape(
            id = shape.id,
            nodeIndicatorInPlot = shape.nodeIndicatorInPlot,
            cornerRadius = shape.cornerRadius,
            strokeColor = shape.strokeColor,
            strokeWidth = shape.strokeWidth,
            fillColor = shape.fillColor,
            anchorPlotX = tree.position.plotX,
            anchorPlotY = tree.position.plotY,
            treeX = node.position.treeX + NODE_AREA_RELATIVE_X - NODE_ENCLOSURE_MARGIN_X,
            treeY = node.position.treeY + NODE_AREA_RELATIVE_Y - NODE_ENCLOSURE_MARGIN_Y,
            width = NODE_AREA_WIDTH + NODE_ENCLOSURE_MARGIN_X * 2,
            height = NODE_AREA_HEIGHT + NODE_ENCLOSURE_MARGIN_Y * 2,
        )
    }
}

/**
 * Returns a copy of the given plot with positions for all trees and nodes, and drawable forms of all shapes.
 */
@JsExport
fun applyNodePositionsToPlot(strWidthFunc: StrWidthFunc, plot: UnpositionedPlot): PositionedPlot {
    val positionedTrees = plot.trees.mapToNewEntitySet { tree -> applyNodePositionsToTree(strWidthFunc, tree) }
    return PositionedPlot(
        trees = positionedTrees,
        shapes = EntitySet(plot.shapes.map { applyPositionToShape(positionedTrees, it) }.filterNotNull()),
    )
}

/**
 * Receives an array of node IDs in the given tree and returns them sorted by X-coordinate.
 */
internal fun sortNodesByXCoord(strWidthFunc: StrWidthFunc, tree: UnpositionedTreeBase, nodeIds: Set<Id>): List<Id> =
    applyNodePositionsToTree(strWidthFunc, tree).sortNodesByXCoord(nodeIds)
