@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ru.lab.network

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.lab.network.model.*
import ru.lab.network.solver.*
import kotlin.math.abs
import kotlin.math.roundToInt

private val Ink = Color(0xFF202C34)
private val Muted = Color(0xFF7C8790)
private val Green = Color(0xFF19745B)
private val PaleGreen = Color(0xFFEDF6F1)
private val Border = Color(0xFFE5E9EC)
private val Background = Color(0xFFF6F7F9)
private val Amber = Color(0xFFB77C21)
private val CardShape = RoundedCornerShape(18.dp)

private sealed interface EditTarget {
    data class Node(val id: Int) : EditTarget
    data class Link(val id: Int) : EditTarget
}

@Composable
fun App() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green, onPrimary = Color.White, surface = Color.White,
            background = Background, onSurface = Ink, onBackground = Ink,
            outline = Border, secondary = Muted,
        ),
        typography = Typography(
            bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
            bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
            labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        ),
    ) {
        var network by remember { mutableStateOf(NetworkFactory.demo()) }
        var source by remember { mutableStateOf(1) }
        var sink by remember { mutableStateOf(7) }
        var result by remember { mutableStateOf<NetworkEstimate?>(estimate(network, source, sink)) }
        var edit by remember { mutableStateOf<EditTarget?>(null) }
        var newDialog by remember { mutableStateOf(false) }
        var addDialog by remember { mutableStateOf(false) }
        var help by remember { mutableStateOf(false) }
        var notice by remember { mutableStateOf<String?>(null) }
        var error by remember { mutableStateOf<String?>(null) }

        fun update(next: Network) {
            network = next
            result = null
            notice = null
        }
        fun replace(next: Network) {
            update(next)
            source = next.nodes.first().id
            sink = next.nodes.last().id
            edit = null
        }

        Box(Modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxSize(), color = Background) {
            Column {
                BoxWithConstraints(Modifier.fillMaxWidth().background(Color.White)) {
                val compact = maxWidth < 600.dp
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = if (compact) 12.dp else 28.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NetworkMark()
                    if (!compact) {
                        Text("сеть", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("/ 05", fontSize = 23.sp, color = Muted)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { help = true }) { Text(if (compact) "?" else "О работе") }
                    OutlinedButton(onClick = {
                        openNetworkFile({ text ->
                            try { replace(NetworkJson.decode(text)); notice = "Топология загружена" }
                            catch (e: Exception) { error = e.message ?: "Некорректный JSON." }
                        }, { error = it })
                    }, shape = RoundedCornerShape(9.dp)) { Text("Открыть") }
                    OutlinedButton(onClick = {
                        saveNetworkFile(NetworkJson.encode(network), { notice = "Файл сохранён / передан браузеру" }, { error = it })
                    }, shape = RoundedCornerShape(9.dp)) { Text("Сохранить") }
                }
                }
                HorizontalDivider(color = Border)
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth >= 1050.dp
                    val sidePadding = if (maxWidth < 700.dp) 16.dp else 32.dp
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(sidePadding),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("ТЕЛЕКОММУНИКАЦИОННЫЕ СЕТИ", fontSize = 10.sp, letterSpacing = 1.8.sp, color = Green, fontWeight = FontWeight.Bold)
                                Text("Пропускная способность сети", fontSize = if (wide) 30.sp else 25.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                                Text("Задайте топологию и узнайте, какой поток может передать сеть.", color = Muted)
                            }
                            if (wide) Badge("Лабораторная работа № 5", Color.White, Muted)
                        }
                        notice?.let { message ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(PaleGreen).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(message, Modifier.weight(1f), color = Green)
                                Text("Закрыть", color = Green, modifier = Modifier.clickable { notice = null })
                            }
                        }
                        val topology: @Composable (Modifier) -> Unit = { modifier ->
                            Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                TopologyCard(network, source, sink, result?.real, { newDialog = true }, { edit = it })
                                ParameterCard(network, result?.real, { edit = it }, { addDialog = true })
                            }
                        }
                        val analysis: @Composable (Modifier) -> Unit = { modifier ->
                            Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                AnalysisCard(network, source, sink, result,
                                    onSource = { source = it; result = null },
                                    onSink = { sink = it; result = null },
                                    onCalculate = {
                                        try { result = estimate(network, source, sink); notice = null }
                                        catch (e: IllegalArgumentException) { error = e.message }
                                    },
                                )
                                MethodCard { help = true }
                            }
                        }
                        if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.Top) {
                            topology(Modifier.weight(1f))
                            analysis(Modifier.width(324.dp))
                        } else {
                            topology(Modifier.fillMaxWidth())
                            analysis(Modifier.fillMaxWidth())
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Сеть / 05", color = Muted, fontSize = 11.sp)
                            Text("Kotlin Multiplatform · Desktop + Web", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        edit?.let { target ->
            val node = (target as? EditTarget.Node)?.let { t -> network.nodes.first { it.id == t.id } }
            val link = (target as? EditTarget.Link)?.let { t -> network.links.first { it.id == t.id } }
            CapacityDialog(
                title = node?.let { "Узел R${it.id}" } ?: "Линия R${link!!.from} — R${link.to}",
                capacity = node?.capacity ?: link!!.capacity,
                load = node?.load ?: link!!.load,
                onDismiss = { edit = null },
                onSave = { capacity, load ->
                    update(if (node != null) network.copy(nodes = network.nodes.map { if (it.id == node.id) it.copy(capacity = capacity, load = load) else it })
                    else network.copy(links = network.links.map { if (it.id == link!!.id) it.copy(capacity = capacity, load = load) else it }))
                    edit = null
                },
                onDelete = link?.let { l -> { update(network.copy(links = network.links.filter { it.id != l.id })); edit = null } },
            )
        }
        if (newDialog) NewNetworkDialog(
            onDismiss = { newDialog = false },
            onCreate = { replace(it); newDialog = false },
        )
        if (addDialog) AddLinkDialog(network, { addDialog = false }, { a, b ->
            val id = (network.links.maxOfOrNull { it.id } ?: 0) + 1
            update(network.copy(links = network.links + NetworkLink(id, a, b)))
            addDialog = false
        })
        if (help) InfoDialog { help = false }
        error?.let { message ->
            AppDialog(onDismissRequest = { error = null }, title = { Text("Не удалось выполнить действие") },
                text = { Text(message.take(500)) }, confirmButton = { TextButton(onClick = { error = null }) { Text("Понятно") } })
        }
        }
    }
}

@Composable
private fun NetworkMark() {
    Canvas(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Green).padding(7.dp)) {
        val points = listOf(Offset(0f, size.height * .25f), Offset(size.width, 0f), Offset(size.width * .7f, size.height), Offset(0f, size.height * .25f))
        for (i in 0..2) drawLine(Color.White.copy(alpha = .7f), points[i], points[i + 1], 1.4.dp.toPx())
        points.take(3).forEach { drawCircle(Color.White, 2.4.dp.toPx(), it) }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(CardShape).background(Color.White).border(1.dp, Border, CardShape), content = content)
}

@Composable
private fun Badge(text: String, background: Color = PaleGreen, color: Color = Green) {
    Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(background).padding(horizontal = 10.dp, vertical = 6.dp))
}

@Composable
private fun TopologyCard(network: Network, source: Int, sink: Int, flow: FlowResult?, onNew: () -> Unit, onEdit: (EditTarget) -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Топология сети", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(network.name, color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = onNew) { Text("Новая сеть") }
        }
        HorizontalDivider(color = Border)
        Graph(network, source, sink, flow, onEdit)
        HorizontalDivider(color = Border)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Legend(Green, "Поток")
            Legend(Amber, "Узкое место")
            Spacer(Modifier.weight(1f))
            Text("${network.nodes.size} узлов · ${network.links.size} линий", fontSize = 11.sp, color = Muted)
        }
    }
}

@Composable
private fun Graph(network: Network, source: Int, sink: Int, flow: FlowResult?, onEdit: (EditTarget) -> Unit) {
    val measurer = rememberTextMeasurer()
    val textStyle = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = Muted)
    Canvas(Modifier.fillMaxWidth().height(360.dp).background(Color(0xFFFCFDFE)).pointerInput(network) {
        detectTapGestures { point ->
            fun position(node: NetworkNode) = Offset(38.dp.toPx() + node.x * (size.width - 76.dp.toPx()), 32.dp.toPx() + node.y * (size.height - 64.dp.toPx()))
            val node = network.nodes.firstOrNull { (position(it) - point).getDistance() <= 27.dp.toPx() }
            if (node != null) onEdit(EditTarget.Node(node.id))
            else network.links.minByOrNull { link ->
                segmentDistance(point, position(network.nodes.first { it.id == link.from }), position(network.nodes.first { it.id == link.to }))
            }?.let { link ->
                if (segmentDistance(point, position(network.nodes.first { it.id == link.from }), position(network.nodes.first { it.id == link.to })) < 14.dp.toPx()) onEdit(EditTarget.Link(link.id))
            }
        }
    }) {
        val paddingX = 38.dp.toPx()
        val paddingY = 32.dp.toPx()
        val positions = network.nodes.associate { it.id to Offset(paddingX + it.x * (size.width - paddingX * 2), paddingY + it.y * (size.height - paddingY * 2)) }
        val grid = 22.dp.toPx()
        for (x in 0..(size.width / grid).toInt()) for (y in 0..(size.height / grid).toInt()) {
            drawCircle(Color(0xFFE4E9ED), .7.dp.toPx(), Offset(x * grid, y * grid))
        }
        for (link in network.links) {
            val a = positions.getValue(link.from)
            val b = positions.getValue(link.to)
            val value = flow?.linkFlows?.get(link.id) ?: 0L
            val isCut = flow?.cutLinks?.contains(link.id) == true
            val color = when { isCut -> Amber; value != 0L -> Green; else -> Color(0xFFBFCBD1) }
            drawLine(color.copy(alpha = if (value != 0L || isCut) .8f else .65f), a, b, (if (value != 0L || isCut) 2.4.dp else 1.7.dp).toPx(), StrokeCap.Round)
            if (value != 0L) {
                val direction = (if (value > 0) b - a else a - b).let { it / it.getDistance() }
                val center = if (value > 0) a + (b - a) * .70f else b + (a - b) * .70f
                val side = Offset(-direction.y, direction.x)
                val arrow = Path().apply {
                    moveTo(center.x + direction.x * 5.dp.toPx(), center.y + direction.y * 5.dp.toPx())
                    val left = center - direction * 4.dp.toPx() + side * 3.dp.toPx()
                    val right = center - direction * 4.dp.toPx() - side * 3.dp.toPx()
                    lineTo(left.x, left.y); lineTo(right.x, right.y); close()
                }
                drawPath(arrow, color)
            }
            val label = if (flow == null) "${link.capacity - link.load}" else "${abs(value)} / ${link.capacity - link.load}"
            val measured = measurer.measure(label, textStyle.copy(color = color))
            val middle = (a + b) / 2f
            val labelOrigin = middle - Offset(measured.size.width / 2f, measured.size.height / 2f)
            drawRoundRect(Color(0xFFFCFDFE), labelOrigin - Offset(5.dp.toPx(), 2.dp.toPx()),
                androidx.compose.ui.geometry.Size(measured.size.width + 10.dp.toPx(), measured.size.height + 4.dp.toPx()),
                androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
            drawText(measured, topLeft = labelOrigin)
        }
        for (node in network.nodes) {
            val point = positions.getValue(node.id)
            val isSource = node.id == source
            val isSink = node.id == sink
            val isCut = flow?.cutNodes?.contains(node.id) == true
            val color = when { isCut -> Amber; isSource -> Green; isSink -> Ink; else -> Color.White }
            drawCircle(Color(0xFFF0F3F4), 25.dp.toPx(), point + Offset(0f, 2.dp.toPx()))
            drawCircle(if (isSource || isSink || isCut) color.copy(alpha = .12f) else Color(0xFFE2E9EC), 25.dp.toPx(), point)
            drawCircle(color, 20.dp.toPx(), point)
            val label = measurer.measure("R${node.id}", TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isSource || isSink || isCut) Color.White else Ink))
            drawText(label, topLeft = point - Offset(label.size.width / 2f, label.size.height / 2f))
            if (isSource || isSink) {
                val caption = measurer.measure(if (isSource) "ИСТОЧНИК" else "ПОЛУЧАТЕЛЬ", textStyle.copy(fontSize = 8.sp, letterSpacing = .7.sp, color = if (isSource) Green else Ink))
                drawText(caption, topLeft = point + Offset(-caption.size.width / 2f, 29.dp.toPx()))
            }
        }
        val caption = measurer.measure(if (flow == null) "Доступная ёмкость, Мбит/с" else "Поток / доступно, Мбит/с", textStyle.copy(fontSize = 10.sp))
        drawText(caption, topLeft = Offset(18.dp.toPx(), 12.dp.toPx()))
    }
}

private fun segmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val d = b - a
    val length = d.x * d.x + d.y * d.y
    if (length == 0f) return (p - a).getDistance()
    val t = (((p.x - a.x) * d.x + (p.y - a.y) * d.y) / length).coerceIn(0f, 1f)
    return (p - (a + d * t)).getDistance()
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(text, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun AnalysisCard(network: Network, source: Int, sink: Int, result: NetworkEstimate?, onSource: (Int) -> Unit, onSink: (Int) -> Unit, onCalculate: () -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Расчёт потока", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("Между двумя выбранными узлами", color = Muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NodePicker("Источник", network.nodes.map { it.id }, source, onSource, Modifier.weight(1f))
                NodePicker("Получатель", network.nodes.map { it.id }, sink, onSink, Modifier.weight(1f))
            }
            Button(onClick = onCalculate, enabled = source != sink, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(9.dp)) {
                Text("Рассчитать пропускную способность", fontSize = 12.sp)
            }
            if (source == sink) Text("Выберите два разных узла.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            if (!network.isCubic) Text("В этой топологии не все узлы имеют степень 3. Для условия задания добавьте недостающие линии.", color = Amber, fontSize = 12.sp)
            HorizontalDivider(color = Border)
            Text("ОПТИМАЛЬНАЯ ОЦЕНКА", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium)
            ValueLine(result?.optimal?.value, Ink)
            Text("Полная ёмкость линий и узлов", color = Muted, fontSize = 12.sp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PaleGreen).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("РЕАЛЬНАЯ ОЦЕНКА", color = Green, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium)
                ValueLine(result?.real?.value, Green)
                Text("С учётом фоновой нагрузки", color = Green.copy(alpha = .8f), fontSize = 12.sp)
            }
            if (result != null) {
                val ratio = if (result.optimal.value > 0) result.real.value.toFloat() / result.optimal.value else 0f
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Доступно от максимума", color = Muted, fontSize = 12.sp)
                    Text(if (result.optimal.value == 0L) "—" else "${(ratio * 100).roundToInt()}%", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = Green, trackColor = Border)
                HorizontalDivider(color = Border)
                val bottlenecks = result.real.cutNodes.map { "узел R$it" } + network.links.filter { it.id in result.real.cutLinks }.map { "R${it.from}–R${it.to}" }
                Text(if (result.real.value == 0L) "Передача недоступна" else "Что ограничивает поток", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(if (bottlenecks.isEmpty()) "Между узлами нет доступного пути." else bottlenecks.joinToString(", ").replaceFirstChar { it.uppercase() }, color = Amber, fontSize = 12.sp)
                Text("На схеме показан один из вариантов максимального реального потока.", color = Muted, fontSize = 11.sp)
            } else Text("Параметры изменены. Выполните расчёт, чтобы обновить результат.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ValueLine(value: Long?, color: Color) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(value?.toString() ?: "—", fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text("Мбит/с", color = color.copy(alpha = .6f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
    }
}

@Composable
private fun NodePicker(label: String, ids: List<Int>, value: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Box {
            Row(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, Border, RoundedCornerShape(8.dp)).clickable { expanded = true }.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("R$value", fontSize = 13.sp)
                Text("⌄", color = Muted)
            }
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().heightIn(max = 160.dp).clip(RoundedCornerShape(8.dp)).background(Background).verticalScroll(rememberScrollState())) {
                ids.forEach { id ->
                    Text("Узел R$id", modifier = Modifier.fillMaxWidth().clickable { onSelect(id); expanded = false }.padding(12.dp), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MethodCard(onHelp: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 7.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Как это считается", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text("Максимальный поток по алгоритму Эдмондса — Карпа с ограничением ёмкости каждого узла.", color = Muted, fontSize = 12.sp)
        Text("Реальная ёмкость = полная ёмкость − фоновая нагрузка.", color = Muted, fontSize = 12.sp)
        Text("Модель и применение ИИ ↗", color = Green, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onHelp).padding(vertical = 5.dp))
    }
}

@Composable
private fun ParameterCard(network: Network, flow: FlowResult?, onEdit: (EditTarget) -> Unit, onAddRequest: () -> Unit) {
    var nodesTab by remember { mutableStateOf(false) }
    Panel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Параметры", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            FilterChip(selected = !nodesTab, onClick = { nodesTab = false }, label = { Text("Линии · ${network.links.size}", fontSize = 12.sp) })
            FilterChip(selected = nodesTab, onClick = { nodesTab = true }, label = { Text("Узлы · ${network.nodes.size}", fontSize = 12.sp) })
        }
        Row(Modifier.fillMaxWidth().background(Background).padding(horizontal = 22.dp, vertical = 9.dp)) {
            TableText(if (nodesTab) "Узел / степень" else "Линия", Modifier.weight(1.2f), header = true)
            TableText("Ёмкость", Modifier.weight(1f), header = true)
            TableText("Нагрузка", Modifier.weight(1f), header = true)
            TableText("Поток", Modifier.weight(.8f), header = true)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 210.dp).verticalScroll(rememberScrollState())) {
            if (nodesTab) network.nodes.forEach { node ->
                ParameterRow("R${node.id}  /  ${network.degree(node.id)}", node.capacity, node.load, flow?.nodeFlows?.get(node.id)) { onEdit(EditTarget.Node(node.id)) }
            } else network.links.forEach { link ->
                ParameterRow("R${link.from} — R${link.to}", link.capacity, link.load, flow?.linkFlows?.get(link.id)?.let { abs(it) }) { onEdit(EditTarget.Link(link.id)) }
            }
            if (!nodesTab && network.links.isEmpty()) Text("Линий пока нет. Добавьте соединения между узлами.", color = Muted, modifier = Modifier.padding(22.dp))
        }
        HorizontalDivider(color = Border)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Все значения в Мбит/с", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            if (!nodesTab) TextButton(onClick = onAddRequest) { Text("+ Добавить линию", fontSize = 12.sp) }
            else Badge(if (network.isCubic) "Степень всех узлов: 3" else "Есть узлы со степенью < 3", if (network.isCubic) PaleGreen else Background, if (network.isCubic) Green else Amber)
        }
    }
}

@Composable
private fun TableText(text: String, modifier: Modifier, header: Boolean = false) {
    Text(text, modifier, fontSize = if (header) 10.sp else 12.sp, color = if (header) Muted else Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ParameterRow(label: String, capacity: Long, load: Long, flow: Long?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        TableText(label, Modifier.weight(1.2f))
        TableText(capacity.toString(), Modifier.weight(1f))
        TableText(load.toString(), Modifier.weight(1f))
        TableText(flow?.toString() ?: "—", Modifier.weight(.8f))
        Text("↗", color = Muted, fontSize = 11.sp, modifier = Modifier.width(16.dp))
    }
    HorizontalDivider(color = Border.copy(alpha = .5f), modifier = Modifier.padding(horizontal = 20.dp))
}

@Composable
private fun CapacityDialog(title: String, capacity: Long, load: Long, onDismiss: () -> Unit, onSave: (Long, Long) -> Unit, onDelete: (() -> Unit)?) {
    var capacityText by remember { mutableStateOf(capacity.toString()) }
    var loadText by remember { mutableStateOf(load.toString()) }
    val c = capacityText.toLongOrNull()
    val l = loadText.toLongOrNull()
    val valid = c != null && l != null && c in 0..MAX_CAPACITY && l in 0..c
    AppDialog(onDismissRequest = onDismiss, title = { Text(title, fontSize = 20.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Целые значения в Мбит/с. Нулевая ёмкость отключает элемент.", color = Muted)
                OutlinedTextField(capacityText, { capacityText = it }, label = { Text("Пропускная способность") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(loadText, { loadText = it }, label = { Text("Фоновая нагрузка") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (!valid) Text("Ёмкость: 0…$MAX_CAPACITY. Нагрузка: 0…ёмкость. Используйте целые числа.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                onDelete?.let { TextButton(onClick = it) { Text("Удалить линию", color = MaterialTheme.colorScheme.error) } }
            }
        },
        confirmButton = { Button(onClick = { onSave(c!!, l!!) }, enabled = valid) { Text("Применить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun NewNetworkDialog(onDismiss: () -> Unit, onCreate: (Network) -> Unit) {
    var count by remember { mutableStateOf("8") }
    val n = count.toIntOrNull()
    val valid = n != null && n in 4..MAX_NODES && n % 2 == 0
    AppDialog(onDismissRequest = onDismiss, title = { Text("Новая сеть") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Text("Связная топология со степенью каждого узла 3. Текущая сеть будет заменена.", color = Muted)
            OutlinedTextField(count, { count = it }, label = { Text("Количество узлов") }, supportingText = { Text("Чётное число от 4 до $MAX_NODES") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            TextButton(onClick = { onCreate(NetworkFactory.demo()) }) { Text("Загрузить учебный пример") }
        }
    }, confirmButton = { Button(onClick = { onCreate(NetworkFactory.cubic(n!!)) }, enabled = valid) { Text("Создать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun AddLinkDialog(network: Network, onDismiss: () -> Unit, onAdd: (Int, Int) -> Unit) {
    var a by remember { mutableStateOf(network.nodes.first().id) }
    var b by remember { mutableStateOf(network.nodes.last().id) }
    val issue = when {
        a == b -> "Выберите разные узлы."
        network.links.any { (it.from == a && it.to == b) || (it.from == b && it.to == a) } -> "Эта линия уже существует."
        network.degree(a) >= 3 || network.degree(b) >= 3 -> "Узел уже имеет 3 линии. Сначала удалите одну из них."
        else -> null
    }
    AppDialog(onDismissRequest = onDismiss, title = { Text("Добавить линию") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NodePicker("Первый узел", network.nodes.map { it.id }, a, { a = it }, Modifier.weight(1f))
                NodePicker("Второй узел", network.nodes.map { it.id }, b, { b = it }, Modifier.weight(1f))
            }
            Text(issue ?: "Будет создана линия с ёмкостью 100 Мбит/с. Параметры можно изменить после добавления.", color = if (issue == null) Muted else Amber)
        }
    }, confirmButton = { Button(onClick = { onAdd(a, b) }, enabled = issue == null) { Text("Добавить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun InfoDialog(onDismiss: () -> Unit) {
    AppDialog(onDismissRequest = onDismiss, title = { Text("О лабораторной работе № 5") }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Приложение определяет максимальную скорость передачи между одним источником и одним получателем. Линии двунаправленные; поток можно распределять по нескольким путям.")
            Text("Оптимальная оценка использует полную ёмкость. Реальная использует ёмкость за вычетом заданной фоновой нагрузки. Ограничения узлов учитываются, включая оба конечных узла.")
            Text("Это выбранная учебная модель: она не измеряет скорость Интернета и не моделирует пакеты, задержки или одновременные запросы многих абонентов. Формулы с занятий не были предоставлены.")
            Text("Узкие места — элементы одного минимального разреза для реальной оценки. Это не обязательно все перегруженные элементы сети.")
            Text("Декларация об использовании ИИ", fontWeight = FontWeight.SemiBold)
            Text("При разработке использован ИИ-ассистент: для подготовки структуры KMP-проекта, генерации кода, тестов и пояснений. Код и документация требуют изучения и проверки автором перед сдачей. Автор должен уметь объяснить алгоритм и самостоятельно вносить изменения. Инструкция запуска находится в README.md.")
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Понятно") } })
}

/** Диалог в общем слое Compose: одинаковая обработка ввода на JVM и в браузере. */
@Composable
private fun AppDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(Ink.copy(alpha = .4f)).clickable(onClick = onDismissRequest))
        Surface(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(.92f).heightIn(max = maxHeight - 40.dp)
                .pointerInput(Unit) { detectTapGestures { /* Пустая область диалога поглощает нажатие. */ } },
            color = Color.White, shape = RoundedCornerShape(22.dp), shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)) { title() }
                Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { text() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}
