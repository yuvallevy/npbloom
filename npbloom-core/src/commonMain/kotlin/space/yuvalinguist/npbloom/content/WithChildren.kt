@file:OptIn(ExperimentalJsExport::class)

package space.yuvalinguist.npbloom.content

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

/**
 * A node that refers to other nodes as its children.
 * In anchored trees the children are a set (their order is determined by the sentence);
 * in floating trees they are an ordered list (their order determines the order of the words).
 */
@JsExport
interface WithChildren {
    @Suppress("NON_EXPORTABLE_TYPE") val children: Collection<Id>
    val childrenAsArray: Array<Id>  // for easy JS interop
}
