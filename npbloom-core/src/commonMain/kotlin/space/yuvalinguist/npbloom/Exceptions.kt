package space.yuvalinguist.npbloom

import space.yuvalinguist.npbloom.content.Id
import space.yuvalinguist.npbloom.content.unpositioned.UnpositionedNode
import space.yuvalinguist.npbloom.content.unpositioned.UnpositionedTreeBase
import kotlin.reflect.KClass

abstract class NoSuchEntityException(entityType: String, entityId: Id) :
    Exception("$entityType with ID $entityId not found")

class NoSuchNodeException(nodeId: Id) : NoSuchEntityException("node", nodeId)

class NoSuchTreeException(treeId: Id) : NoSuchEntityException("tree", treeId)

class WrongTreeTypeException(treeId: Id, expectedType: KClass<out UnpositionedTreeBase>, actualType: KClass<out UnpositionedTreeBase>) :
    Exception("Referenced tree $treeId as ${expectedType.simpleName} but it is ${actualType.simpleName}")

class NodeTreeTypeMismatchException(nodeId: Id, nodeType: KClass<out UnpositionedNode>, treeType: KClass<out UnpositionedTreeBase>) :
    Exception("Encountered ${nodeType.simpleName} with ID $nodeId in ${treeType.simpleName}")
