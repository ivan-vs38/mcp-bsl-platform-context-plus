package ru.alkoleft.context.business.services

import ru.alkoleft.context.business.entities.ApiStatus
import java.nio.file.Path

internal object Compatibility {
    private val number = Regex("""\d+(?:\.\d+){1,3}""")
    private val since = Regex("""начиная с версии\s+($number)""", RegexOption.IGNORE_CASE)
    private val floor = Regex("""в режиме совместимости с версией\s+($number)\s+и последующими""", RegexOption.IGNORE_CASE)
    private val legacy = Regex("""в режиме совместимости\s+(?:Версия|Version)?(\d+[._]\d+(?:[._]\d+)?)\s+и ниже""", RegexOption.IGNORE_CASE)
    private val contexts = setOf("сервер", "тонкий клиент", "толстый клиент", "веб-клиент",
        "мобильный клиент", "внешнее соединение", "мобильное приложение (клиент)",
        "мобильное приложение (сервер)", "мобильный автономный сервер", "интеграция")

    private fun version(s: String): List<Int> {
        require(number.matches(s)) { "Некорректная версия $s" }
        return s.split('.').map { it.toInt() } + List(4 - s.count { it == '.' } - 1) { 0 }
    }

    private fun compare(a: String, b: String): Int =
        version(a).zip(version(b)).firstOrNull { it.first != it.second }?.let { it.first.compareTo(it.second) } ?: 0

    fun source(): String? = System.getProperty("platform.context.path")?.let { path ->
        Path.of(path).normalize().map { it.toString() }.lastOrNull { number.matches(it) }
    }

    fun evaluate(
        status: ApiStatus, note: String, description: String, context: String,
        mode: String?, target: String?, source: String?,
    ): String {
        val ctx = context.lowercase().trim().replace('ё','е')
        require(ctx in contexts) { "Уточните контекст: " + contexts.joinToString() }
        val platform = target?.trim() ?: source
        platform?.let { version(it) }
        val raw = mode?.trim()?.lowercase()
        val off = raw in setOf("не использовать", "dontuse", "off")
        val compat = if (off) null else raw?.replace(Regex("^(version|версия)"), "")?.replace('_','.')
        compat?.let {
            require(version(it).first() == 8) { "Ожидается режим 1С 8.x" }
            require(it.count { ch -> ch == '.' } <= 2) { "Укажите режим без номера сборки" }
            require(platform == null || compare(it, platform) <= 0) { "Режим выше целевой платформы" }
        }
        val reasons = mutableListOf<String>()
        val blocks = mutableListOf<String>()
        val review = mutableListOf<String>()
        val warnings = mutableSetOf<String>()
        val same = source != null && target?.let { compare(it.trim(),source)==0 } != false
        if (!same) review += "Версия справки не совпадает с целью или не определена"
        val introduced = since.find(status.since.orEmpty())?.groupValues?.get(1)
        val min = floor.find(status.since.orEmpty())?.groupValues?.get(1)
        if (introduced == null) review += "Нет версии появления"
        else {
            reasons += "API с $introduced"
            if (platform != null && compare(platform,introduced)<0) blocks += "Платформа младше $introduced"
            if (min == null && compat != null && compare(compat,introduced)<0)
                review += "API новее режима, явный порог не указан"
        }
        if (raw == null) review += "Режим не задан"
        if (min != null) {
            reasons += "Минимум режима $min"
            if (compat != null && compare(compat,min)<0) blocks += "Требуется режим от $min"
        } else if (status.since.orEmpty().contains("совместим",true)) review += status.since.orEmpty()
        val availability = status.availability.orEmpty().lowercase().replace('ё','е')
        val names = availability.substringBefore('.').split(',').map { it.trim() }
        when {
            ctx in names -> reasons += "Контекст указан"
            availability.isBlank() -> review += "Нет списка контекстов"
            names.all { it in contexts } && same -> blocks += "Контекст отсутствует в списке: $availability"
            else -> review += "Сверить контекст: $availability"
        }
        val extra = availability.substringAfter('.', "").trim()
        if (extra.isNotEmpty() && !extra.startsWith("возможен обмен с сервером. сериализуется.") &&
            !extra.startsWith("сериализуется.")) review += extra
        status.deprecated?.takeIf { it.isNotBlank() }?.let { warnings += it }
        for (line in (note + "\n" + description).lines()) {
            if (line.contains("совместимост",true)) {
                val boundary = legacy.find(line.replace("`",""))?.groupValues?.get(1)?.replace('_','.')
                if (boundary == null || raw == null) review += line
                else if (compat != null && compare(compat,boundary)<=0) warnings += line
            }
            if (Regex("устарев|устарел|не рекоменду",RegexOption.IGNORE_CASE).containsMatchIn(line) &&
                (!line.contains("при вызове на клиенте",true) || ctx.contains("клиент"))) warnings += line
        }
        val verdict = when {
            blocks.isNotEmpty() -> "BLOCK"
            review.isNotEmpty() -> "REVIEW"
            warnings.isNotEmpty() -> "WARN"
            else -> "OK"
        }
        return listOf(verdict, "Платформа " + (platform ?: "?"), "HBK " + (source ?: "?"),
            "Режим " + (if (off) "выключен" else compat ?: "?"), ctx).joinToString(" | ") +
            "\n" + (reasons + blocks + review + warnings).distinct().joinToString("\n")
    }
}
