package li.songe.selector

import li.songe.selector.connect.ConnectOperator
import li.songe.selector.connect.ConnectSegment
import li.songe.selector.connect.PolynomialExpression
import li.songe.selector.connect.TupleExpression
import li.songe.selector.parser.SelectorParser
import li.songe.selector.property.CompareOperator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParserUnitTest {

    @Test
    fun value() {
        assertTrue(SelectorParser("null").readValueExpression().value == null)
        assertTrue(SelectorParser("true").readValueExpression().value == true)
        assertTrue(SelectorParser("false").readValueExpression().value == false)
        assertTrue(SelectorParser("123").readValueExpression().value == 123)
        assertTrue(SelectorParser("-123").readValueExpression().value == -123)
        assertTrue(SelectorParser("``").readValueExpression().value == "")
        assertTrue(SelectorParser("'abc\\\"'").readValueExpression().value == "abc\"")
        assertTrue(SelectorParser("abc.xyz").readValueExpression().value == "abc.xyz")
        SelectorParser("abc.xyz .m(null, false,a,\n\t\r-123,``)").readValueExpression().let {
            assertTrue(it.value == "abc.xyz.m(null,false,a,-123,\"\")")
        }
    }

    @Test
    fun regexp() {
        SelectorParser("[x~=`.*`]")
            .readUnitSelectorExpression()
            .stringify().let {
                assertTrue(it == "[x~=\".*\"]")
            }
        SelectorParser("[x!~=`\\\\d+`]")
            .readUnitSelectorExpression()
            .stringify().let {
                assertTrue(it == "[x!~=\"\\\\d+\"]")
            }
    }

    @Test
    fun expression() {
        SelectorParser("((((a>null&&b>true&&c>1||d>1 || abc.xyz .m(null, false,a,\n\t\n-123,``)>``))))")
            .readExpression()
            .stringify().let {
                assertTrue(it == "(a>null && b>true && c>1) || d>1 || abc.xyz.m(null,false,a,-123,\"\")>\"\"")
            }
        SelectorParser("View[a>1&&b>1&&c>1||d>1&&x^=1]")
            .readUnitSelectorExpression()
            .stringify().let {
                assertTrue(it == "View[(a>1 && b>1 && c>1) || (d>1 && x^=1)]")
            }
    }

    @Test
    fun propertySegment() {
        SelectorParser("*").readPropertySegment()
        SelectorParser("View[a>1&&b>1&&c>1||d>1&&x^=1]").readPropertySegment()
        SelectorParser("@View[a>1&&b>1&&c>1||d>1&&x^=1][a!=b&&c>d.z11]").readPropertySegment()
        assertEquals(
            "[a=\"\\\"\"][a=\"'\"][a=\" \\n😄\"][a=\" \"][a=\"` \"][a=\"\\t\\n\\r\\b\\x00\\t\\x1d\"]",
            SelectorParser("[a='\\\"'][a=\"'\"][a=`\\x20\\n\\uD83D\\uDE04`][a=`\\x20`][a=\"`\u0020\"][a=`\\t\\n\\r\\b\\x00\\x09\\x1d`]").readPropertySegment()
                .stringify(),
        )
    }

    @Test
    fun connectSegment() {
        assertTrue(SelectorParser("+").readConnectSegment() == ConnectSegment(ConnectOperator.BeforeBrother))
        assertTrue(SelectorParser("->").readConnectSegment() == ConnectSegment(ConnectOperator.Previous))
        assertTrue(
            SelectorParser(">(1,2,3)").readConnectSegment() == ConnectSegment(
                ConnectOperator.Ancestor,
                TupleExpression(listOf(1, 2, 3))
            )
        )
        assertTrue(
            SelectorParser("<<10n").readConnectSegment() == ConnectSegment(
                ConnectOperator.Descendant,
                PolynomialExpression(a = 10, b = 0)
            )
        )
        assertTrue(
            SelectorParser("-(9n+1)").readConnectSegment() == ConnectSegment(
                ConnectOperator.AfterBrother,
                PolynomialExpression(a = 9, b = 1)
            )
        )
        assertTrue(
            SelectorParser("-(-2n+9)").readConnectSegment() == ConnectSegment(
                ConnectOperator.AfterBrother,
                PolynomialExpression(a = -2, b = 9)
            )
        )
    }

    @Test
    fun selector() {
        SelectorParser("[_id=15] >(1,2,9) X + Z >(7+9n) *").readUnitSelectorExpression()
        SelectorParser("A > @B[a>''&&b>1&&c>1||d>1&&x^=1][a!=b&&c>d.z11][a>b.plus(null)] + C[a>b]").readUnitSelectorExpression()
        SelectorParser("A").readSelector()
        assertTrue(
            SelectorParser("([text=`a`||id=`b`||vid=`c`])||([text=`d`||id=`e`||vid=`f`])")
                .readSelector()
                .fastQueryList == listOf(
                FastQuery.Text("a", CompareOperator.Equal),
                FastQuery.Id("b"),
                FastQuery.Vid("c"),
                FastQuery.Text("d", CompareOperator.Equal),
                FastQuery.Id("e"),
                FastQuery.Vid("f"),
            )
        )
        assertEquals(
            "(A + @B[a>1]) || (@C + D[f=\"\"])",
            SelectorParser("(A + @B[a>1]) || (@C + D[f=``])").readSelector().toString(),
        )
    }

    @Test
    fun query_selector() {
        val text =
            "@[vid=\"rv_home_tab\"] <<(99-n) [vid=\"header_container\"] -(-2n+9) [vid=\"layout_refresh\"] +2 [vid=\"home_v10_frag_content\"]"
        val selector = Selector.parse(text)
        val targets = transform.querySelectorAll(Snapshots.tabs, selector)
        val contexts = transform.querySelectorAllContext(Snapshots.tabs, selector)
        assertEquals(278, targets.single().id)
        assertEquals(278, contexts.single().target.id)
    }

    @Test
    fun check_tuple() {
        fun ids(offset: String) = transform.querySelectorAll(
            Snapshots.history,
            Selector.parse("[_id=15] >$offset *"),
        ).map { it.id }.toList()

        val singles = (1..6).associateWith { ids(it.toString()) }
        assertEquals(listOf(3, 5, 21, 29, 30, 60), singles.values.map { it.size })
        for (first in 1..5) {
            for (second in first + 1..6) {
                val tuple = "($first,$second)"
                val expected = singles.getValue(first) + singles.getValue(second)
                val actual = ids(tuple)
                assertEquals(expected.size, actual.size, tuple)
                assertEquals(expected.toSet(), actual.toSet(), tuple)
            }
        }
    }

    @Test
    fun ast() {
        val source =
            "(A + B) || (A +(3n+1) @B[a.b.c(a,b)>1 || b>null && (b~=`233` ) && a=1 ][b=true][(a>b || (c> 0  ))][(a>1 || a>1) && a>1])"
        val ast = Selector.parseAst(source)
        assertEquals(0, ast.start)
        assertEquals(source.length, ast.end)
        assertEquals("LogicalSelectorExpression", ast.children.single().name)
        assertEquals(Selector.parse(source).toString(), ast.value.toString())
        assertTrue(ast.stringify().startsWith("{name:\"Selector\", range:[0, ${source.length}], children:"))
    }

    @Test
    fun root() {
        assertTrue(Selector.parse("[null=parent]").isMatchRoot)
        assertTrue(Selector.parse("[parent=null]").isMatchRoot)
    }
}
