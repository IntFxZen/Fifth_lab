package ru.lab.network

import kotlin.test.*
import ru.lab.network.model.*

class NetworkTest {
    @Test
    fun jsonRoundTripPreservesAllParameters() {
        val network = NetworkFactory.demo()
        assertEquals(network, NetworkJson.decode(NetworkJson.encode(network)))
    }

    @Test
    fun malformedAndOversizedJsonAreRejected() {
        assertFails { NetworkJson.decode("не JSON") }
        assertFails { NetworkJson.decode(" ".repeat(100_001)) }
        assertFails { NetworkJson.decode("""{"nodes":[],"links":[]}""") }
    }

    @Test
    fun invalidCapacitiesAndCoordinatesAreRejected() {
        val base = NetworkFactory.cubic(4)
        for (bad in listOf(
            base.nodes[0].copy(capacity = -1),
            base.nodes[0].copy(load = 301),
            base.nodes[0].copy(capacity = MAX_CAPACITY + 1),
            base.nodes[0].copy(x = Float.NaN),
            base.nodes[0].copy(y = 1.1f),
        )) assertFailsWith<IllegalArgumentException> { base.copy(nodes = listOf(bad) + base.nodes.drop(1)).validate() }
    }

    @Test
    fun loopsDuplicatesAndUnknownNodesAreRejected() {
        val base = NetworkFactory.cubic(4)
        assertFailsWith<IllegalArgumentException> { base.copy(nodes = base.nodes + base.nodes.first()).validate() }
        assertFailsWith<IllegalArgumentException> { base.copy(links = listOf(NetworkLink(1, 1, 1))).validate() }
        assertFailsWith<IllegalArgumentException> { base.copy(links = listOf(NetworkLink(1, 1, 99))).validate() }
        assertFailsWith<IllegalArgumentException> { base.copy(links = listOf(NetworkLink(1, 1, 2), NetworkLink(2, 2, 1))).validate() }
        assertFailsWith<IllegalArgumentException> { base.copy(links = listOf(NetworkLink(1, 1, 2), NetworkLink(1, 2, 3))).validate() }
    }

    @Test
    fun degreeAboveThreeIsRejectedButDraftTopologyIsAccepted() {
        val base = NetworkFactory.cubic(6)
        assertFailsWith<IllegalArgumentException> { base.copy(links = base.links + NetworkLink(99, 1, 3)).validate() }
        val draft = base.copy(links = base.links.drop(1))
        draft.validate()
        assertFalse(draft.isCubic)
    }
}
