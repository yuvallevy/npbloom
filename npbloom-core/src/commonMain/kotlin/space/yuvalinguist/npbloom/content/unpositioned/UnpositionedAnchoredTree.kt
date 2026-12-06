@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content.unpositioned

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import space.yuvalinguist.npbloom.NoSuchNodeException
import space.yuvalinguist.npbloom.content.*
import space.yuvalinguist.npbloom.content.positioned.CoordsInPlot
import space.yuvalinguist.npbloom.content.generateNodeId
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport
import kotlin.js.JsName

@JsExport
@Serializable
data class UnpositionedAnchoredTree(
    @SerialName("i") override val id: Id,
    @SerialName("s") override val sentence: Sentence,
    @SerialName("n") override val nodes: EntitySet<UnpositionedNode>,
    @SerialName("-") val strikethroughs: List<StringSlice> = emptyList(),
    @SerialName("o") override val coordsInPlot: CoordsInPlot = CoordsInPlot.ZERO,
) : UnpositionedTreeBase, WithSentence {
    init {
        require(nodes.none { it is UnpositionedFloatingNode }) { "Anchored tree $id contains floating nodes" }
    }

    val strikethroughsAsArray get() = strikethroughs.toTypedArray()

    override fun withNodes(newNodes: EntitySet<UnpositionedNode>) = copy(nodes = newNodes)

    override fun withCoordsInPlot(newCoordsInPlot: CoordsInPlot) = copy(coordsInPlot = newCoordsInPlot)

    @JsName("getNodeIdsAssignedToSliceAsKtSet")
    fun getNodeIdsAssignedToSlice(slice: StringSlice): Set<Id> =
        // If the slice is of length 0 (as in a zero-length selection),
        if (slice.isZeroLength)
        // check whether it is within the node slice or at either of its boundaries
            filterNodeIdsByNode { node -> node is UnpositionedTerminalNode && node.slice.start <= slice.start && slice.start <= node.slice.endExclusive }
        // otherwise use a simple overlap check where adjacent slices are not counted as overlapping
        else filterNodeIdsByNode { node -> node is UnpositionedTerminalNode && slice overlapsWith node.slice }

    @JsName("getNodeIdsAssignedToSlice")
    fun getNodeIdsAssignedToSliceAsArray(slice: StringSlice): Array<Id> =
        getNodeIdsAssignedToSlice(slice).toTypedArray()

    internal fun findSliceStart(nodeId: Id): SliceStart? =
        (nodes[nodeId] as? UnpositionedTerminalNode)?.slice?.start
            ?: (nodes[nodeId] as? UnpositionedBranchingNode)?.children?.mapNotNull(::findSliceStart)?.minOrNull()

    private fun findSliceEndExclusive(nodeId: Id): SliceEndExclusive? =
        (nodes[nodeId] as? UnpositionedTerminalNode)?.slice?.endExclusive
            ?: (nodes[nodeId] as? UnpositionedBranchingNode)?.children?.mapNotNull(::findSliceEndExclusive)?.maxOrNull()

    fun findSlice(nodeId: Id): StringSlice? {
        val start = findSliceStart(nodeId)
        val endExclusive = findSliceEndExclusive(nodeId)
        if (start != null && endExclusive != null) return StringSlice(start, endExclusive)
        return null
    }
}
