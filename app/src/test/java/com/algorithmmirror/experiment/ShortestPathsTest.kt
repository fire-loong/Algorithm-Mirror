package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortestPathsTest {
    private val sample = GraphCase(
        3, listOf(GraphEdge(0, 1, 9), GraphEdge(0, 2, 1), GraphEdge(2, 1, 1)), source = 0, target = 1,
    )

    @Test
    fun bfsAndDijkstraOptimizeDifferentObjectives() {
        val bfs = graphTrace(sample, GraphMethod.BFS).last()
        val dijkstra = graphTrace(sample, GraphMethod.DIJKSTRA).last()
        assertEquals(listOf(0, 1), bfs.path)
        assertEquals(1L, bfs.distances[1])
        assertEquals(9L, sample.pathWeight(bfs.path))
        assertEquals(listOf(0, 2, 1), dijkstra.path)
        assertEquals(2L, dijkstra.distances[1])
        assertEquals(2L, sample.pathWeight(dijkstra.path))
    }

    @Test
    fun queueViewsShowFifoAndPriorityOrderWithStableSnapshots() {
        val bfs = graphTrace(sample, GraphMethod.BFS)
        val weighted = graphTrace(sample, GraphMethod.DIJKSTRA)
        assertEquals(listOf(0L, null, null), bfs.first().distances)
        assertEquals(listOf(1, 2), bfs.first { it.queue.size == 2 }.queue.map { it.node })
        assertEquals(listOf(2, 1), weighted.first { it.queue.size == 2 }.queue.map { it.node })
        assertEquals(weighted, graphTrace(sample, GraphMethod.DIJKSTRA))
        val firstRoute = weighted.first { it.action == GraphAction.IMPROVE && it.edge == sample.edges.first() }
        assertEquals(9L, firstRoute.distances[1])
        assertEquals(2L, weighted.last().distances[1])
    }

    @Test
    fun handlesZeroWeightsDisconnectedNodesAndLargeWeightedDistances() {
        val network = GraphCase(4, listOf(GraphEdge(0, 1, 0), GraphEdge(1, 2, Int.MAX_VALUE)), 0, 2)
        assertEquals(Int.MAX_VALUE.toLong(), graphTrace(network, GraphMethod.DIJKSTRA).last().distances[2])
        val longPath = network.copy(edges = listOf(GraphEdge(0, 1, Int.MAX_VALUE), GraphEdge(1, 2, Int.MAX_VALUE)))
        assertEquals(2L * Int.MAX_VALUE, graphTrace(longPath, GraphMethod.DIJKSTRA).last().distances[2])
        val disconnected = graphTrace(network.copy(target = 3), GraphMethod.DIJKSTRA).last()
        assertTrue(disconnected.path.isEmpty())
        assertNull(disconnected.distances[3])
        assertEquals(listOf(0), graphTrace(network.copy(target = 0), GraphMethod.BFS).last().path)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeWeights() {
        sample.copy(edges = listOf(GraphEdge(0, 1, -1)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsParallelUndirectedEdges() {
        sample.copy(edges = listOf(GraphEdge(0, 1, 1), GraphEdge(1, 0, 2)))
    }
}
