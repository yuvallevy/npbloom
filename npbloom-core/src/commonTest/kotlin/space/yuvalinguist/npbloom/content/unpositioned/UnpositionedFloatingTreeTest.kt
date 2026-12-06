package space.yuvalinguist.npbloom.content.unpositioned

import space.yuvalinguist.npbloom.content.EntitySet
import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.StringSlice
import kotlin.test.*

class UnpositionedFloatingTreeTest {
    private fun leaf(id: Id, label: String) = UnpositionedFloatingNode(id, label)

    private fun parent(id: Id, label: String, vararg children: Id) =
        UnpositionedFloatingNode(id, label, children = children.toList())

    private fun tree(roots: List<Id>, vararg nodes: UnpositionedNode) =
        UnpositionedFloatingTree("t", EntitySet(*nodes), roots)

    private fun UnpositionedTreeBase.floatingNode(nodeId: Id) = node(nodeId) as UnpositionedFloatingNode

    /** [S [NP Cleo] [VP laughed]] */
    private val fullTree = tree(
        listOf("s"),
        parent("s", "S", "np", "vp"),
        parent("np", "NP", "cleo"),
        leaf("cleo", "Cleo"),
        parent("vp", "VP", "laughed"),
        leaf("laughed", "laughed"),
    )

    @Test
    fun leavesAreOrderedByRootsThenChildren() {
        assertEquals(listOf("cleo", "laughed"), fullTree.leafIdsInOrder())
        assertEquals("Cleo laughed", fullTree.getSentence())
    }

    @Test
    fun buildBottomUp() {
        val words = tree(listOf("cleo", "laughed"), leaf("cleo", "Cleo"), leaf("laughed", "laughed"))
        val withNp = words.insertNode(InsertedFloatingNode("np", "NP", null, setOf("cleo")))
        assertEquals(listOf("np", "laughed"), withNp.roots)

        val withVp = withNp.insertNode(InsertedFloatingNode("vp", "VP", null, setOf("laughed")))
        assertEquals(listOf("np", "vp"), withVp.roots)

        // Children are given out of order on purpose - we're testing that the tree correctly orders them regardless
        val withS = withVp.insertNode(InsertedFloatingNode("s", "S", null, setOf("vp", "np")))
        assertEquals(listOf("s"), withS.roots)
        assertEquals(listOf("np", "vp"), withS.floatingNode("s").children)
        assertEquals("Cleo laughed", withS.getSentence())
    }

    @Test
    fun buildTopDown() {
        val root = tree(listOf("s"), leaf("s", "S"))
        val result = root
            .insertNode(InsertedFloatingNode("np", "NP", "s", emptySet()))
            .insertNode(InsertedFloatingNode("vp", "VP", "s", emptySet()))
        assertEquals(listOf("s"), result.roots)
        assertEquals(listOf("np", "vp"), result.floatingNode("s").children)
        assertEquals(listOf("np", "vp"), result.leafIdsInOrder())
    }

    @Test
    fun newStandaloneNodeBecomesLastRoot() {
        val result = fullTree.insertNode(InsertedFloatingNode("adv", "loudly", null, emptySet()))
        assertEquals(listOf("s", "adv"), result.roots)
        assertEquals("Cleo laughed loudly", result.getSentence())
    }

    @Test
    fun deletedRootIsReplacedByItsChildren() {
        val result = fullTree.deleteNodes(setOf("s")) as UnpositionedFloatingTree
        assertEquals(listOf("np", "vp"), result.roots)
    }

    @Test
    fun deletedRootIsReplacedByItsChildrenInPlace() {
        val tree = tree(
            listOf("before", "s", "after"),
            leaf("before", "Yesterday"),
            parent("s", "S", "cleo", "laughed"),
            leaf("cleo", "Cleo"),
            leaf("laughed", "laughed"),
            leaf("after", "loudly"),
        )
        val result = tree.deleteNodes(setOf("s")) as UnpositionedFloatingTree
        assertEquals(listOf("before", "cleo", "laughed", "after"), result.roots)
    }

    @Test
    fun disownedLeftmostChildIsPlacedBeforeFormerParent() {
        val result = fullTree.disownNodes("s", setOf("np")) as UnpositionedFloatingTree
        assertEquals(listOf("np", "s"), result.roots)
        assertEquals(listOf("vp"), result.floatingNode("s").children)
        assertEquals("Cleo laughed", result.getSentence())
    }

    @Test
    fun disownedRightmostChildIsPlacedAfterFormerParent() {
        val result = fullTree.disownNodes("s", setOf("vp")) as UnpositionedFloatingTree
        assertEquals(listOf("s", "vp"), result.roots)
    }

    @Test
    fun adoptNodeToTheRight() {
        val tree = tree(listOf("np", "laughed"), parent("np", "NP", "cleo"), leaf("cleo", "Cleo"), leaf("laughed", "laughed"))
        val result = tree.adoptNodes("np", setOf("laughed"))
        assertEquals(listOf("np"), result.roots)
        assertEquals(listOf("cleo", "laughed"), result.floatingNode("np").children)
    }

    @Test
    fun adoptNodeToTheLeft() {
        val tree = tree(listOf("cleo", "vp"), leaf("cleo", "Cleo"), parent("vp", "VP", "laughed"), leaf("laughed", "laughed"))
        val result = tree.adoptNodes("vp", setOf("cleo"))
        assertEquals(listOf("vp"), result.roots)
        assertEquals(listOf("cleo", "laughed"), result.floatingNode("vp").children)
    }

    @Test
    fun adoptingLeafBecomesParentWithoutChangingType() {
        val tree = tree(listOf("x", "cleo"), leaf("x", "X"), leaf("cleo", "Cleo"))
        val result = tree.adoptNodes("x", setOf("cleo"))
        assertEquals(listOf("cleo"), result.floatingNode("x").children)
    }

    @Test
    fun nodeLosingLastChildBecomesLeaf() {
        val result = fullTree.deleteNodes(setOf("cleo"))
        assertIs<UnpositionedFloatingTree>(result)
        val np = result.node("np")
        assertIs<UnpositionedFloatingNode>(np)
        assertTrue(np.isLeaf)
        assertEquals(listOf("np", "laughed"), result.leafIdsInOrder())
    }

    @Test
    fun floatingTreeRejectsAnchoredNodes() {
        assertFailsWith<IllegalArgumentException> {
            tree(listOf("b"), UnpositionedBranchingNode("b", "NP", TreeCoordsOffset.ZERO, emptySet()))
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
