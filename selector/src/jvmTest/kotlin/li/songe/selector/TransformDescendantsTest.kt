package li.songe.selector

import li.songe.selector.connect.PolynomialExpression
import kotlin.test.Test
import kotlin.test.assertEquals

class TransformDescendantsTest {
    private val visited = mutableListOf<String>()
    private val children: (String) -> Sequence<String> = {
        visited.add(it)
        when (it) {
            "root" -> sequenceOf("A", "B")
            "A" -> sequenceOf("A1", "A2")
            "A1" -> sequenceOf("A1a")
            "B" -> sequenceOf("B1")
            else -> emptySequence()
        }
    }
    private val transform = Transform<String>(
        getAttr = { _, _ -> null },
        getName = { it },
        getChildren = children,
        getParent = { null },
    )

    @Test
    fun preorderIsLazyAndDoesNotIncludeRoot() {
        val nodes = transform.getDescendants("root")
        assertEquals(emptyList(), visited)
        assertEquals(listOf("A", "A1", "A1a", "A2", "B", "B1"), nodes.toList())
        assertEquals(emptyList(), transform.getDescendants("B1").toList())
    }

    @Test
    fun unboundedTraversalStopsWhenConsumerStops() {
        val nodes = transform.traverseDescendants("root", PolynomialExpression(2, -1))
        assertEquals(listOf("A", "A1a"), nodes.take(2).toList())
        assertEquals(listOf("root", "A", "A1"), visited)
    }

    @Test
    fun boundedTraversalIsIndependentOfCustomDescendantsAndDoesNotExpandLastMatch() {
        val custom = Transform<String>(
            getAttr = { _, _ -> null },
            getName = { it },
            getChildren = children,
            getParent = { null },
            getDescendants = { sequenceOf("custom") },
        )
        assertEquals(listOf("custom"), custom.getDescendants("root").toList())
        val nodes = custom.traverseDescendants("root", PolynomialExpression(-2, 5))
        assertEquals(emptyList(), visited)
        assertEquals(listOf("A", "A1a"), nodes.toList())
        assertEquals(listOf("root", "A", "A1"), visited)
    }
}
