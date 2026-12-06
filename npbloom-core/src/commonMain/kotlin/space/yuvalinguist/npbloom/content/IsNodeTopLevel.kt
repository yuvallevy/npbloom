@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

@JsExport
fun isNodeTopLevel(nodes: EntitySet<out NodeBase>, nodeId: Id) =
    nodes.none { it is WithChildren && nodeId in it.children }
