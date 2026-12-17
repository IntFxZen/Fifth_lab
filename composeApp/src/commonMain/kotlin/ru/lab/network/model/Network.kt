package ru.lab.network.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val MAX_CAPACITY = 1_000_000L
const val MAX_NODES = 30

@Serializable
data class NetworkNode(
    val id: Int,
    val capacity: Long = 300,
    val load: Long = 0,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

@Serializable
data class NetworkLink(
    val id: Int,
    val from: Int,
    val to: Int,
    val capacity: Long = 100,
    val load: Long = 0,
)

@Serializable
data class Network(
    val name: String = "Моя сеть",
    val nodes: List<NetworkNode>,
    val links: List<NetworkLink>,
) {
    fun degree(id: Int) = links.count { it.from == id || it.to == id }
    val isCubic: Boolean get() = nodes.all { degree(it.id) == 3 }

    fun validate() {
        require(name.isNotBlank() && name.length <= 80) { "Название должно содержать от 1 до 80 символов." }
        require(nodes.size in 2..MAX_NODES) { "В сети должно быть от 2 до $MAX_NODES узлов." }
        val ids = nodes.map { it.id }.toSet()
        require(ids.size == nodes.size && ids.all { it in 1..999 }) { "Номера узлов должны быть уникальными, от 1 до 999." }
        require(links.map { it.id }.toSet().size == links.size) { "Номера линий должны быть уникальными." }
        val pairs = mutableSetOf<Pair<Int, Int>>()
        for (node in nodes) {
            validateCapacity(node.capacity, node.load, "Узел ${node.id}")
            require(node.x.isFinite() && node.y.isFinite() && node.x in 0f..1f && node.y in 0f..1f) {
                "Координаты узла ${node.id} должны быть от 0 до 1."
            }
            require(degree(node.id) <= 3) { "У узла ${node.id} больше трёх линий." }
        }
        for (link in links) {
            require(link.from in ids && link.to in ids) { "Линия ${link.id} ссылается на отсутствующий узел." }
            require(link.from != link.to) { "Петли не поддерживаются." }
            require(pairs.add(minOf(link.from, link.to) to maxOf(link.from, link.to))) { "Между двумя узлами допустима одна линия." }
            validateCapacity(link.capacity, link.load, "Линия ${link.id}")
        }
    }
}

private fun validateCapacity(capacity: Long, load: Long, label: String) {
    require(capacity in 0..MAX_CAPACITY) { "$label: ёмкость должна быть от 0 до $MAX_CAPACITY Мбит/с." }
    require(load in 0..capacity) { "$label: нагрузка должна быть от 0 до ёмкости." }
}

object NetworkJson {
    private val format = Json { prettyPrint = true; encodeDefaults = true }
    fun encode(network: Network): String {
        network.validate()
        return format.encodeToString(network)
    }
    fun decode(text: String): Network {
        require(text.length <= 100_000) { "Файл слишком большой (максимум 100 КБ текста)." }
        return format.decodeFromString<Network>(text).also { it.validate() }
    }
}

object NetworkFactory {
    /** Кольцо + паросочетание противоположных вершин: связный граф степени 3. */
    fun cubic(count: Int): Network {
        require(count in 4..MAX_NODES && count % 2 == 0) { "Нужно чётное число узлов от 4 до $MAX_NODES." }
        val nodes = List(count) { i ->
            val angle = 2 * PI * i / count - PI / 2
            NetworkNode(i + 1, x = (0.5 + 0.39 * cos(angle)).toFloat(), y = (0.5 + 0.37 * sin(angle)).toFloat())
        }
        val pairs = (0 until count).map { it to (it + 1) % count } +
            (0 until count / 2).map { it to it + count / 2 }
        return Network("Сеть из $count узлов", nodes, pairs.mapIndexed { i, (a, b) ->
            NetworkLink(i + 1, a + 1, b + 1)
        })
    }

    fun demo(): Network {
        val positions = listOf(
            .10f to .14f, .90f to .14f, .90f to .86f, .10f to .86f,
            .33f to .37f, .67f to .37f, .67f to .63f, .33f to .63f,
        )
        val nodes = positions.mapIndexed { i, (x, y) -> NetworkNode(i + 1, 300, 30, x, y) }
        val pairs = listOf(1 to 2, 2 to 3, 3 to 4, 4 to 1, 5 to 6, 6 to 7, 7 to 8, 8 to 5, 1 to 5, 2 to 6, 3 to 7, 4 to 8)
        val capacities = listOf(100L, 80L, 100L, 120L, 100L, 80L, 100L, 120L, 80L, 100L, 120L, 80L)
        val loads = listOf(20L, 20L, 30L, 40L, 30L, 20L, 20L, 30L, 20L, 30L, 40L, 20L)
        return Network("Учебная сеть", nodes, pairs.mapIndexed { i, (a, b) ->
            NetworkLink(i + 1, a, b, capacities[i], loads[i])
        })
    }
}
