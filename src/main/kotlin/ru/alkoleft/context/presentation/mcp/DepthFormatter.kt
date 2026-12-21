package ru.alkoleft.context.presentation.mcp

import ru.alkoleft.context.business.entities.*
import ru.alkoleft.context.business.services.ResponseFormatterService

/** Создаётся для каждого вызова. Состояние разных запросов не пересекается. */
internal class DepthFormatter(private val md: ResponseFormatterService, detail: String) {
    private val level = detail.trim().lowercase()
    private val full = level == "full" || level == "examples"

    init {
        require(level in setOf("exists", "signature", "brief", "full", "examples")) {
            "detail: exists | signature | brief | full | examples"
        }
    }

    private fun details(status: ApiStatus, note: String, description: String): String {
        val lines = mutableSetOf<String>()
        status.deprecated?.takeIf { it.isNotBlank() }?.let { lines += "⚠ $it" }
        if (level == "brief") {
            description.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }?.let { lines += it.take(200) }
            status.since?.let { lines += it }
            status.availability?.let { lines += it }
        }
        listOfNotNull(status.since, status.availability, note, description).forEach { text ->
            text.lineSequence().filter { warning.containsMatchIn(it) }.forEach { lines += it }
        }
        return lines.joinToString("\n", prefix = if (lines.isEmpty()) "" else "\n")
    }

    private fun Signature.args(event: Boolean = false) =
        parameters.joinToString(", ", "(", ")") { p ->
            val optional = if (p.required || event) "" else "?"
            val type = if (p.type.isBlank()) "" else ": " + p.type.replace(",", "|")
            val default = if (event) null else p.defaultValue ?: defaultPattern.find(p.description)?.groupValues?.get(1)
            p.name.replace(">,...,<", "…") + optional + type + (default?.let { " = $it" } ?: "")
        }

    private fun example(text: String): String = when {
        level != "examples" -> ""
        text.isBlank() -> "\nПример из справки не получен.\n"
        else -> "\nПример из справки 1С\n~~~bsl\n$text\n~~~\n"
    }

    fun card(d: Definition?, owner: String? = null): String {
        if (d == null) return md.formatMember(null)
        val name = (owner?.let { "$it." } ?: "") + d.name
        if (full) return md.formatMember(d, owner) + example(when (d) {
            is MethodDefinition -> d.example
            is PlatformTypeDefinition -> d.example
            is PropertyDefinition -> ""
        })
        val note = when (d) {
            is MethodDefinition -> d.note
            is PropertyDefinition -> d.note
            is PlatformTypeDefinition -> d.note
        }
        val suffix = details(d.apiStatus, note, d.description)
        if (level == "exists") return "$name — есть$suffix"
        val compact = if (level == "brief") DepthFormatter(md, "signature") else this
        val body = when (d) {
            is MethodDefinition -> d.signature.joinToString("\n") {
                (if (d.isEvent) "Событие " else "") + name + it.args(d.isEvent) +
                    (if (d.returnType.isBlank()) "" else " → " + d.returnType)
            }.ifEmpty { "$name — сигнатура не извлечена" }
            is PropertyDefinition -> name + ": " + d.propertyType + if (d.isReadOnly) " (чтение)" else ""
            is PlatformTypeDefinition -> if (d.isEnum) {
                name + " = " + d.properties.joinToString { it.name }
            } else {
                "Тип $name\n" + (d.methods + d.properties + d.events).joinToString("\n") { compact.card(it) } +
                    if (d.constructors.isEmpty()) "" else "\n" + compact.constructors(d.constructors, name)
            }
        }
        return body + suffix
    }

    fun search(items: List<Definition>, query: String): String {
        if (items.isEmpty()) return "Нет результатов"
        if (level == "exists") {
            val exact = items.filter { it.name.equals(query.trim(), true) }
            if (exact.isNotEmpty()) return exact.joinToString("\n") { card(it) }
            return "В выдаче нет точного совпадения. Похожие:\n" + members(items)
        }
        return members(items)
    }

    fun members(items: List<Definition>): String {
        if (items.isEmpty()) return "Нет элементов"
        val rows = items.map { card(it) }
        if (full || items.size == 1) return rows.joinToString("\n\n")
        // Общие ограничения и контексты вынесены в легенду без удаления предупреждений.
        val legend = rows.flatMap { it.lines().drop(1) }.filter { it.length > 45 }
            .groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            .mapIndexed { i, line -> line to "[#"+(i+1)+"]" }.toMap()
        return buildString {
            rows.forEach { row ->
                val lines = row.lines()
                append(lines.first())
                for (line in lines.drop(1)) append(legend[line]?.let { " $it" } ?: "\n$line")
                appendLine()
            }
            legend.forEach { (text, id) -> appendLine("$id $text") }
        }.trimEnd()
    }

    fun constructors(items: List<Signature>, name: String): String {
        if (items.isEmpty()) return "Нет описаний конструкторов $name"
        if (full) {
            val text = md.formatConstructors(items, name)
            if (level == "full") return text
            val samples = items.filter { it.example.isNotBlank() }
            return text + if (samples.isEmpty()) example("") else samples.joinToString("\n") { it.name + example(it.example) }
        }
        return items.joinToString("\n") {
            (if (level == "exists") "$name — есть (" + it.name + ")" else "Новый $name" + it.args()) +
                details(it.status, it.note, it.description)
        }
    }

    companion object {
        private val warning = Regex("совместимост|устарел|устарев|не рекомендуется|недоступен|только на", RegexOption.IGNORE_CASE)
        private val defaultPattern = Regex("Значение по умолчанию:\\s*`([^`]+)`")
    }
}
