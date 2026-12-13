package li.songe.selector

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

class Node(val id: Int, val parent: Node?) {
    // The loader appends this node after construction.
    val index = parent?.children?.size ?: 0
    val children = mutableListOf<Node>()
    val attr = mutableMapOf<String, JsonPrimitive>()

    override fun toString() = id.toString()
}

@Serializable
private data class Snapshot(val parents: List<Int>, val attributes: List<Attribute>)

@Serializable
private data class Attribute(val name: String, val value: JsonPrimitive, val ids: List<Int>)

// Preserve the original traversal order, not captured screens. An index in parents is the
// node ID; attributes contain only synthetic values or literals needed by the selectors.
internal object Snapshots {
    val history by lazy { read("history") }
    val reminder by lazy { read("reminder") }
    val splash by lazy { read("splash") }
    val layout by lazy { read("layout") }
    val images by lazy { read("images") }
    val tabs by lazy { read("tabs") }

    private fun read(name: String): Node {
        val path = "/snapshots/$name.json"
        val data = checkNotNull(javaClass.getResourceAsStream(path)) { "Missing test resource: $path" }
            .bufferedReader().use { it.readText() }
        val (parents, attributes) = Json.decodeFromString<Snapshot>(data)
        require(parents.first() == -1)
        val nodes = ArrayList<Node>(parents.size)
        parents.forEachIndexed { id, pid ->
            val parent = if (id == 0) null else nodes[pid]
            val node = Node(id, parent)
            parent?.children?.add(node)
            nodes.add(node)
        }
        for ((key, value, ids) in attributes) {
            for (id in ids) {
                check(nodes[id].attr.put(key, value) == null) { "Duplicate $key on $name node $id" }
            }
        }
        return nodes.first()
    }
}

private fun getNodeAttr(node: Node, name: String): Any? {
    if (name == "_id") return node.id
    if (name == "_pid") return node.parent?.id ?: -1
    if (name == "index") return node.index
    if (name == "childCount") return node.children.size
    if (name == "parent") return node.parent
    val value = node.attr[name] ?: return null
    if (value is JsonNull) return null
    if (value.isString) {
        return value.content
    }
    return value.intOrNull ?: value.booleanOrNull ?: value.content
}

private fun getNodeInvoke(target: Node, name: String, args: List<Any>): Any? {
    when (name) {
        "getChild" -> {
            val arg = args.getInt()
            return target.children.getOrNull(arg)
        }
    }
    return null
}

val transform by lazy {
    Transform<Node>(
        getAttr = { target, name ->
            when (target) {
                is QueryContext<*> -> when (name) {
                    "prev" -> target.prev
                    "current" -> target.current
                    else -> getNodeAttr(target.current as Node, name)
                }

                is Node -> getNodeAttr(target, name)
                is String -> getCharSequenceAttr(target, name)

                else -> null
            }
        },
        getInvoke = { target, name, args ->
            when (target) {
                is Boolean -> getBooleanInvoke(target, name, args)
                is Int -> getIntInvoke(target, name, args)
                is CharSequence -> getCharSequenceInvoke(target, name, args)
                is Node -> getNodeInvoke(target, name, args)
                is QueryContext<*> -> when (name) {
                    "getPrev" -> {
                        args.getInt().let { target.getPrev(it) }
                    }

                    else -> getNodeInvoke(target.current as Node, name, args)
                }

                else -> null
            }
        },
        getName = { node -> node.attr["name"]?.content },
        getChildren = { node -> node.children.asSequence() },
        getParent = { node -> node.parent }
    )
}
