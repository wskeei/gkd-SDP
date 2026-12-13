package li.songe.selector

import li.songe.selector.connect.ConnectExpression
import kotlin.js.JsExport
import kotlin.sequences.forEach

private fun <T> traverseDescendantsDfs(
    node: T,
    getChildren: (T) -> Sequence<T>,
    connectExpression: ConnectExpression? = null,
): Sequence<T> = sequence {
    val stack = getChildren(node).toMutableList()
    stack.reverse()
    val maxOffset = connectExpression?.maxOffset
    var offset = 0
    while (stack.isNotEmpty()) {
        val top = stack.removeAt(stack.lastIndex)
        if (connectExpression == null || connectExpression.checkOffset(offset)) yield(top)
        if (maxOffset != null && offset >= maxOffset) return@sequence
        offset++

        // Reverse only the newly pushed children to visit siblings in source order.
        val start = stack.size
        stack.addAll(getChildren(top))
        if (stack.size - start > 1) stack.subList(start, stack.size).reverse()
    }
}

@Suppress("unused")
@JsExport
class Transform<T> @JsExport.Ignore constructor(
    val getAttr: (Any, String) -> Any?,
    val getInvoke: (Any, String, List<Any>) -> Any? = { _, _, _ -> null },
    val getName: (T) -> CharSequence?,
    val getChildren: (T) -> Sequence<T>,
    val getParent: (T) -> T?,

    val getRoot: (T) -> T? = { node ->
        var parentVar: T? = getParent(node)
        while (parentVar != null) {
            parentVar = getParent(parentVar)
        }
        parentVar
    },
    val getDescendants: (T) -> Sequence<T> = { node ->
        traverseDescendantsDfs(node, getChildren)
    },

    val traverseChildren: (T, ConnectExpression) -> Sequence<T> = { node, connectExpression ->
        getChildren(node).let {
            if (connectExpression.maxOffset != null) {
                it.take(connectExpression.maxOffset!! + 1)
            } else {
                it
            }
        }.filterIndexed { i, _ ->
            connectExpression.checkOffset(
                i
            )
        }
    },
    val traverseAncestors: (T, ConnectExpression) -> Sequence<T> = { node, connectExpression ->
        sequence {
            var parentVar: T? = getParent(node) ?: return@sequence
            var offset = 0
            while (parentVar != null) {
                parentVar.let {
                    if (connectExpression.checkOffset(offset)) {
                        yield(it)
                    }
                    offset++
                    connectExpression.maxOffset?.let { maxOffset ->
                        if (offset > maxOffset) {
                            return@sequence
                        }
                    }
                    parentVar = getParent(it)
                }
            }
        }
    },
    val traverseBeforeBrothers: (T, ConnectExpression) -> Sequence<T> = { node, connectExpression ->
        val parentVal = getParent(node)
        if (parentVal != null) {
            val list = getChildren(parentVal).takeWhile { it != node }.toMutableList()
            list.reverse()
            list.asSequence().filterIndexed { i, _ ->
                connectExpression.checkOffset(
                    i
                )
            }
        } else {
            emptySequence()
        }
    },
    val traverseAfterBrothers: (T, ConnectExpression) -> Sequence<T> = { node, connectExpression ->
        val parentVal = getParent(node)
        if (parentVal != null) {
            getChildren(parentVal).dropWhile { it != node }.drop(1).let {
                if (connectExpression.maxOffset != null) {
                    it.take(connectExpression.maxOffset!! + 1)
                } else {
                    it
                }
            }.filterIndexed { i, _ ->
                connectExpression.checkOffset(
                    i
                )
            }
        } else {
            emptySequence()
        }
    },
    val traverseDescendants: (T, ConnectExpression) -> Sequence<T> = { node, connectExpression ->
        traverseDescendantsDfs(node, getChildren, connectExpression)
    },

    val traverseFastQueryDescendants: (T, List<FastQuery>) -> Sequence<T> = { _, _ -> emptySequence() }
) {

    @JsExport.Ignore
    fun querySelectorAll(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): Sequence<T> = sequence {
        (if (option.fastQuery && selector.fastQueryList.isNotEmpty()) {
            traverseFastQueryDescendants(node, selector.fastQueryList)
        } else {
            getDescendants(node)
        }).forEach { childNode ->
            selector.match(childNode, this@Transform, option)?.let { yield(it) }
        }
    }

    fun querySelector(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): T? {
        return querySelectorAll(node, selector, option).firstOrNull()
    }

    @JsExport.Ignore
    fun querySelectorAllContext(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): Sequence<QueryResult<T>> {
        return sequence {
            getDescendants(node).forEach { childNode ->
                selector.matchContext(childNode, this@Transform, option).let {
                    if (it.matched) {
                        yield(it)
                    }
                }
            }
        }
    }

    fun querySelectorContext(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): QueryResult<T>? {
        return querySelectorAllContext(node, selector, option).firstOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    fun querySelectorAllArray(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): Array<T> {
        val result = querySelectorAll(node, selector, option).toList()
        return (result as List<Any>).toTypedArray() as Array<T>
    }

    fun querySelectorAllContextArray(
        node: T,
        selector: Selector,
        option: MatchOption = MatchOption.default,
    ): Array<QueryResult<T>> {
        return querySelectorAllContext(node, selector, option).toList().toTypedArray()
    }

    companion object {
        fun <T> multiplatformBuild(
            getAttr: (Any, String) -> Any?,
            getInvoke: (Any, String, List<Any>) -> Any?,
            getName: (T) -> String?,
            getChildren: (T) -> Array<T>,
            getParent: (T) -> T?,
        ): Transform<T> {
            return Transform(
                getAttr = getAttr,
                getInvoke = { target, name, args -> getInvoke(target, name, args) },
                getName = getName,
                getChildren = { node -> getChildren(node).asSequence() },
                getParent = getParent,
            )
        }
    }
}