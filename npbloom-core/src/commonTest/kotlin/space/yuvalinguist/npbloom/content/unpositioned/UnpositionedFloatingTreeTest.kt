package space.yuvalinguist.npbloom.content.unpositioned

import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.StringSlice
import space.yuvalinguist.npbloom.content.isNodeTopLevel
import kotlin.test.*

class UnpositionedFloatingTreeTest {
    private fun leaf(id: Id, label: String) = UnpositionedFloatingNode(id, label)

    private fun parent(id: Id, label: String, vararg children: Id) =
        UnpositionedFloatingNode(id, label, children = children.toList())

    private fun tree(vararg nodes: UnpositionedNode) =
        UnpositionedFloatingTree("t", EntitySet(*nodes))

    private fun UnpositionedTreeBase.floatingNode(nodeId: Id) = node(nodeId) as UnpositionedFloatingNode

    private val UnpositionedTreeBase.roots get() = nodes.filter { isNodeTopLevel(nodes, it.id) }.map { it.id }

    /** [S [NP Cleo] [VP laughed]] */
    private val fullTree = tree(
        parent("s", "S", "np", "vp"),
        parent("np", "NP", "cleo"),
        leaf("cleo", "Cleo"),
        parent("vp", "VP", "laughed"),
        leaf("laughed", "laughed"),
    )

    @Test
    fun buildBottomUp() {
        val words = tree(leaf("cleo", "Cleo"), leaf("laughed", "laughed"))
        val withNp = words.insertNode(InsertedFloatingNode("np", "NP", null, setOf("cleo")))

        val withVp = withNp.insertNode(InsertedFloatingNode("vp", "VP", null, setOf("laughed")))
        assertEquals(listOf("np", "vp"), withVp.roots)

        val withS = withVp.insertNode(InsertedFloatingNode("s", "S", null, setOf("np", "vp")))
        assertEquals(listOf("s"), withS.roots)
        assertEquals(listOf("np", "vp"), withS.floatingNode("s").children)
        assertEquals(listOf("cleo"), withS.floatingNode("np").children)
        assertEquals(listOf("laughed"), withS.floatingNode("vp").children)
    }

    @Test
    fun buildTopDown() {
        val root = tree(leaf("s", "S"))
        val result = root
            .insertNode(InsertedFloatingNode("np", "NP", "s", emptySet()))
            .insertNode(InsertedFloatingNode("vp", "VP", "s", emptySet()))
        assertEquals(listOf("s"), result.roots)
        assertEquals(listOf("np", "vp"), result.floatingNode("s").children)
    }

    @Test
    fun deletedRootIsReplacedByItsChildren() {
        val result = fullTree.deleteNodes(setOf("s")) as UnpositionedFloatingTree
        assertEquals(listOf("np", "vp"), result.roots)
    }

    @Test
    fun adoptingLeafBecomesParentWithoutChangingType() {
        val tree = tree(leaf("x", "X"), leaf("cleo", "Cleo"))
        val result = tree.adoptNodes("x", setOf("cleo"))
        assertEquals(listOf("cleo"), result.floatingNode("x").children)
    }

    @Test
    fun floatingTreeRejectsAnchoredNodes() {
        assertFailsWith<IllegalArgumentException> {
            tree(UnpositionedBranchingNode("b", "NP", TreeCoordsOffset.ZERO, emptySet()))
        }
    }

    @Test
    fun anchoredTreeRejectsFloatingNodes() {
        assertFailsWith<IllegalArgumentException> {
            UnpositionedAnchoredTree("a", "Cleo", EntitySet(leaf("cleo", "Cleo")))
        }
    }

    @Test
    fun floatingTreeRejectsAnchoredInsertions() {
        assertFailsWith<IllegalArgumentException> {
            fullTree.insertNode(InsertedTerminalNode("n", "N", null, StringSlice(0, 4), false))
        }
    }
}
