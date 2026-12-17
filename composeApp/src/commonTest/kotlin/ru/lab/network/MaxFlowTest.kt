package ru.lab.network

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.*
import ru.lab.network.model.*
import ru.lab.network.solver.*

class MaxFlowTest {
    @Test
    fun chainIsLimitedByTransitNode() {
        val network = Network("Цепочка", listOf(NetworkNode(1, 200), NetworkNode(2, 40, 15), NetworkNode(3, 200)),
            listOf(NetworkLink(1, 1, 2, 100, 10), NetworkLink(2, 2, 3, 80, 20)))
        val result = estimate(network, 1, 3)
        assertEquals(40, result.optimal.value)
        assertEquals(25, result.real.value)
        assertEquals(setOf(2), result.real.cutNodes)
        assertFlow(network, 1, 3, CapacityMode.AVAILABLE, result.real)
    }

    @Test
    fun capacityOfBothEndpointsIsIncluded() {
        val network = Network("Концы", listOf(NetworkNode(1, 60, 10), NetworkNode(2, 30, 5)), listOf(NetworkLink(1, 1, 2, 100)))
        assertEquals(30, maxFlow(network, 1, 2, CapacityMode.FULL).value)
        assertEquals(25, maxFlow(network, 1, 2, CapacityMode.AVAILABLE).value)
        assertEquals(25, maxFlow(network, 2, 1, CapacityMode.AVAILABLE).value)
    }

    @Test
    fun multipleRoutesAreAddedAndLinkOrientationIsNotAConstraint() {
        val network = Network("Ромб", (1..4).map { NetworkNode(it, 200) }, listOf(
            NetworkLink(1, 2, 1, 50), NetworkLink(2, 2, 4, 30),
            NetworkLink(3, 1, 3, 70), NetworkLink(4, 4, 3, 60),
        ))
        val result = maxFlow(network, 1, 4, CapacityMode.FULL)
        assertEquals(90, result.value)
        assertEquals(-30, result.linkFlows[1])
        assertFlow(network, 1, 4, CapacityMode.FULL, result)
    }

    @Test
    fun disconnectedAndFullyLoadedNetworksHaveZeroFlow() {
        val network = Network("Разрыв", listOf(NetworkNode(1), NetworkNode(2)), emptyList())
        assertEquals(0, estimate(network, 1, 2).real.value)
        val loaded = network.copy(links = listOf(NetworkLink(1, 1, 2, 80, 80)))
        assertEquals(80, estimate(loaded, 1, 2).optimal.value)
        assertEquals(0, estimate(loaded, 1, 2).real.value)
        assertEquals(setOf(1), estimate(loaded, 1, 2).real.cutLinks)
    }

    @Test
    fun equalOrMissingEndpointsAreRejected() {
        val network = NetworkFactory.demo()
        assertFailsWith<IllegalArgumentException> { estimate(network, 1, 1) }
        assertFailsWith<IllegalArgumentException> { estimate(network, 1, 99) }
    }

    @Test
    fun demoAndGeneratedTopologiesAreCubic() {
        val demo = NetworkFactory.demo()
        demo.validate()
        assertTrue(demo.isCubic)
        val result = estimate(demo, 1, 7)
        assertEquals(300, result.optimal.value)
        assertEquals(220, result.real.value)
        assertEquals(exhaustiveMinimumCut(demo, 1, 7, CapacityMode.FULL), result.optimal.value)
        assertEquals(exhaustiveMinimumCut(demo, 1, 7, CapacityMode.AVAILABLE), result.real.value)
        for (n in 4..30 step 2) {
            val network = NetworkFactory.cubic(n)
            network.validate()
            assertTrue(network.isCubic)
            assertEquals(3 * n / 2, network.links.size)
            assertEquals(300, estimate(network, 1, n).optimal.value)
        }
        assertFailsWith<IllegalArgumentException> { NetworkFactory.cubic(5) }
        assertFailsWith<IllegalArgumentException> { NetworkFactory.cubic(2) }
    }

    @Test
    fun randomizedResultsMatchExhaustiveMinimumCutAndRespectConservation() {
        val random = Random(501)
        repeat(30) {
            val base = NetworkFactory.cubic(if (it % 2 == 0) 4 else 6)
            val network = base.copy(
                nodes = base.nodes.map { node ->
                    val capacity = random.nextLong(0, 60)
                    node.copy(capacity = capacity, load = random.nextLong(0, capacity + 1))
                },
                links = base.links.map { link ->
                    val capacity = random.nextLong(0, 50)
                    link.copy(capacity = capacity, load = random.nextLong(0, capacity + 1))
                },
            )
            for (mode in CapacityMode.entries) {
                val sink = network.nodes.last().id
                val result = maxFlow(network, 1, sink, mode)
                assertEquals(exhaustiveMinimumCut(network, 1, sink, mode), result.value)
                assertFlow(network, 1, sink, mode, result)
                assertEquals(result.value, maxFlow(network, sink, 1, mode).value)
            }
            assertTrue(estimate(network, 1, network.nodes.last().id).real.value <= estimate(network, 1, network.nodes.last().id).optimal.value)
        }
    }

    private fun assertFlow(network: Network, source: Int, sink: Int, mode: CapacityMode, result: FlowResult) {
        fun capacity(full: Long, load: Long) = if (mode == CapacityMode.FULL) full else full - load
        for (link in network.links) assertTrue(abs(result.linkFlows.getValue(link.id)) <= capacity(link.capacity, link.load))
        for (node in network.nodes) {
            val outgoing = network.links.sumOf { link -> when (node.id) {
                link.from -> result.linkFlows.getValue(link.id)
                link.to -> -result.linkFlows.getValue(link.id)
                else -> 0L
            } }
            assertEquals(when (node.id) { source -> result.value; sink -> -result.value; else -> 0L }, outgoing)
            assertTrue(result.nodeFlows.getValue(node.id) <= capacity(node.capacity, node.load))
        }
        val cutCapacity = network.nodes.filter { it.id in result.cutNodes }.sumOf { capacity(it.capacity, it.load) } +
            network.links.filter { it.id in result.cutLinks }.sumOf { capacity(it.capacity, it.load) }
        assertEquals(result.value, cutCapacity)
    }

    /** Независимая проверка: перебор всех разрезов графа с разделёнными вершинами. */
    private fun exhaustiveMinimumCut(network: Network, source: Int, sink: Int, mode: CapacityMode): Long {
        val indices = network.nodes.mapIndexed { i, node -> node.id to i * 2 }.toMap()
        val start = indices.getValue(source)
        val end = indices.getValue(sink) + 1
        var best = Long.MAX_VALUE
        for (mask in 0 until (1 shl (network.nodes.size * 2))) {
            fun inside(index: Int) = mask and (1 shl index) != 0
            if (!inside(start) || inside(end)) continue
            fun capacity(full: Long, load: Long) = if (mode == CapacityMode.FULL) full else full - load
            var cost = network.nodes.sumOf { node ->
                val input = indices.getValue(node.id)
                if (inside(input) && !inside(input + 1)) capacity(node.capacity, node.load) else 0L
            }
            for (link in network.links) {
                val a = indices.getValue(link.from)
                val b = indices.getValue(link.to)
                if (inside(a + 1) && !inside(b)) cost += capacity(link.capacity, link.load)
                if (inside(b + 1) && !inside(a)) cost += capacity(link.capacity, link.load)
            }
            best = minOf(best, cost)
        }
        return best
    }
}
