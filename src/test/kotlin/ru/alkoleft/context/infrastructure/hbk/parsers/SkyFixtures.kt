package ru.alkoleft.context.infrastructure.hbk.parsers

// Fictional observatory. Only the markup vocabulary is part of the parser contract.
internal fun skyPage(heading: String, vararg sections: Pair<String, String>, owner: String? = null, since: String? = null) =
    buildString {
        append("<html><head></head><body>")
        if (owner != null) append("""<p class="V8SH_title">$owner</p>""")
        append("""<p class="V8SH_heading">$heading</p>""")
        if (since != null) append("""<div class="__SINCE_SHOW_STYLE__"><p class="not_used">Доступен, начиная с версии $since.</p></div>""")
        for ((key, value) in sections) {
            append("""<p class="V8SH_chapter">$key:</p>$value""")
        }
        append("</body></html>")
    }.byteInputStream()

internal fun skyParam(name: String, optional: Boolean): String {
    val mode = if (optional) "необязательный" else "обязательный"
    return """<div class="V8SH_rubric">&lt;$name&gt; ($mode)</div>Тип: Число.<br>Отсчёт прибора."""
}
