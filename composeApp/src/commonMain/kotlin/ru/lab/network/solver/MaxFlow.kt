package ru.lab.network.solver

import ru.lab.network.model.Network
import kotlin.math.abs

enum class CapacityMode { FULL, AVAILABLE }

data class FlowResult(
    val value: Long,
    /** Знак потока относительно направления from → to в исходной линии. */
    val linkFlows: Map<Int, Long>,
    val nodeFlows: Map<Int, Long>,
    val cutNodes: Set<Int>,
    val cutLinks: Set<Int>,
)

data class NetworkEstimate(val optimal: FlowResult, val real: FlowResult)

fun estimate(network: Network, source: Int, sink: Int) = NetworkEstimate(
    maxFlow(network, source, sink, CapacityMode.FULL),
    maxFlow(network, source, sink, CapacityMode.AVAILABLE),
)

/** Эдмондс — Карп. Узел разделён на вход и выход, соединённые его ёмкостью. */
fun maxFlow(network: Network, source: Int, sink: Int, mode: CapacityMode): FlowResult {
    network.validate()
    require(source != sink) { "Источник и получатель должны отличаться." }
    val index = network.nodes.mapIndexed { i, node -> node.id to i }.toMap()
    require(source in index && sink in index) { "Выберите существующие узлы." }
    val size = network.nodes.size * 2
    val graph = Array(size) { mutableListOf<Arc>() }

    fun addArc(from: Int, to: Int, capacity: Long): Arc {
        val forward = Arc(to, graph[to].size, capacity, capacity)
        val reverse = Arc(from, graph[from].size, 0, 0)
        graph[from].add(forward)
        graph[to].add(reverse)
        return forward
    }
    fun input(id: Int) = index.getValue(id) * 2
    fun output(id: Int) = input(id) + 1
    fun available(capacity: Long, load: Long) = if (mode == CapacityMode.FULL) capacity else capacity - load

    for (node in network.nodes) addArc(input(node.id), output(node.id), available(node.capacity, node.load))
    val linkArcs = network.links.associate { link ->
        val capacity = available(link.capacity, link.load)
        link.id to (addArc(output(link.from), input(link.to), capacity) to
            addArc(output(link.to), input(link.from), capacity))
    }
    // Включаем ограничения источника и получателя, начиная до и заканчивая после их внутренних дуг.
    val start = input(source)
    val finish = output(sink)
    var total = 0L
    while (true) {
        val parentNode = IntArray(size) { -1 }
        val parentArc = IntArray(size) { -1 }
        val queue = ArrayDeque<Int>()
        parentNode[start] = start
        queue.addLast(start)
        while (queue.isNotEmpty() && parentNode[finish] == -1) {
            val u = queue.removeFirst()
            graph[u].forEachIndexed { i, arc ->
                if (arc.remaining > 0 && parentNode[arc.to] == -1) {
                    parentNode[arc.to] = u
                    parentArc[arc.to] = i
                    queue.addLast(arc.to)
                }
            }
        }
        if (parentNode[finish] == -1) break
        var amount = Long.MAX_VALUE
        var v = finish
        while (v != start) {
            val u = parentNode[v]
            amount = minOf(amount, graph[u][parentArc[v]].remaining)
            v = u
        }
        v = finish
        while (v != start) {
            val u = parentNode[v]
            val arc = graph[u][parentArc[v]]
            arc.remaining -= amount
            graph[v][arc.reverse].remaining += amount
            v = u
        }
        total += amount
    }

    val reachable = BooleanArray(size)
    val queue = ArrayDeque<Int>()
    queue.addLast(start)
    reachable[start] = true
    while (queue.isNotEmpty()) {
        val u = queue.removeFirst()
        for (arc in graph[u]) if (arc.remaining > 0 && !reachable[arc.to]) {
            reachable[arc.to] = true
            queue.addLast(arc.to)
        }
    }
    // Встречные потоки можно сократить: для одного источника и получателя это сохраняет максимум.
    val flows = linkArcs.mapValues { (_, arcs) ->
        val (a, b) = arcs
        (a.initial - a.remaining) - (b.initial - b.remaining)
    }
    val nodeFlows = network.nodes.associate { node ->
        val incoming = network.links.sumOf { link ->
            val flow = flows.getValue(link.id)
            when {
                link.to == node.id && flow > 0 -> flow
                link.from == node.id && flow < 0 -> abs(flow)
                else -> 0L
            }
        }
        node.id to if (node.id == source || node.id == sink) total else incoming
    }
    return FlowResult(
        total, flows, nodeFlows,
        network.nodes.filter { reachable[input(it.id)] && !reachable[output(it.id)] }.map { it.id }.toSet(),
        network.links.filter {
            (reachable[output(it.from)] && !reachable[input(it.to)]) ||
                (reachable[output(it.to)] && !reachable[input(it.from)])
        }.map { it.id }.toSet(),
    )
}

private class Arc(val to: Int, val reverse: Int, val initial: Long, var remaining: Long)
