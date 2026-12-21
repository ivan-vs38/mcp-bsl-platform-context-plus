/*
 * Copyright (c) 2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package ru.alkoleft.context.infrastructure.hbk

import io.github.oshai.kotlinlogging.KotlinLogging
import ru.alkoleft.context.exceptions.PlatformContextLoadException
import ru.alkoleft.context.infrastructure.hbk.models.*
import ru.alkoleft.context.infrastructure.hbk.parsers.PlatformContextPagesParser

private val log = KotlinLogging.logger {}

internal enum class Section(val directory: String) {
    METHOD("methods"), PROPERTY("properties"), EVENT("events"), CONSTRUCTOR("ctors");

    companion object {
        private val folders = entries.associateBy { it.directory }
        private val grouping = Regex("catalog[0-9]+")

        fun of(page: Page): Section? {
            // Global methods and events can live under one or more numbered groups.
            val directories = page.htmlPath.split('/').dropLast(1)
            return folders[directories.lastOrNull { !grouping.matches(it) }]
        }
    }
}

/** Only navigation nodes are transparent. A document owns its entire subtree. */
internal object Contents {
    private val catalog = Regex("""catalog[0-9]+\.html""")
    private val enumerationHeadings = setOf("Системные наборы значений", "Системные перечисления")

    fun roots(pages: List<Page>): PagesVisitor.RootPages {
        val byRole = pages.filterNot { it.htmlPath.isBlank() }.groupBy { node ->
            when {
                node.htmlPath.substringAfterLast('/') == "Global context.html" -> PageType.GLOBAL_CONTEXT
                node.title.en in enumerationHeadings || node.title.ru in enumerationHeadings -> PageType.ENUMS_CATALOG
                else -> PageType.TYPES_CATALOG
            }
        }
        val global = byRole[PageType.GLOBAL_CONTEXT]?.singleOrNull()
            ?: throw PlatformContextLoadException("В оглавлении требуется один глобальный контекст")
        return PagesVisitor.RootPages(global, byRole[PageType.ENUMS_CATALOG].orEmpty(),
            byRole[PageType.TYPES_CATALOG].orEmpty())
    }

    fun documents(parent: Page): Sequence<Page> = sequence {
        val pending = ArrayDeque<Iterator<Page>>()
        pending.addLast(parent.children.iterator())
        while (pending.isNotEmpty()) {
            val cursor = pending.last()
            if (!cursor.hasNext()) {
                pending.removeLast()
                continue
            }
            val item = cursor.next()
            val file = item.htmlPath.substringAfterLast('/')
            if (file.isBlank() || catalog.matches(file)) {
                pending.addLast(item.children.iterator())
            } else {
                yield(item)
            }
        }
    }

    // Query schema pages share the TOC, but have a different grammar.
    fun apiPages(catalog: Page) = documents(catalog).filter {
        it.htmlPath.trimStart('/').substringBefore('/') == "objects"
    }

    fun members(owner: Page, template: (Page) -> Unit): Map<Section, List<Page>> {
        val buckets = mutableMapOf<Section, MutableList<Page>>()
        for (doc in documents(owner)) {
            val kind = Section.of(doc) ?: continue
            if (kind == Section.PROPERTY && doc.title.ru.trimStart().firstOrNull() == '<') {
                template(doc)
            } else {
                buckets.getOrPut(kind) { mutableListOf() }.add(doc)
            }
        }
        return buckets
    }
}

class PagesVisitor(private val parser: PlatformContextPagesParser) {
    data class RootPages(val globalContext: Page, val enums: List<Page>, val types: List<Page>)

    fun collectPages(pages: List<Page>) = Contents.roots(pages)

    fun visitEnumPage(page: Page): EnumInfo {
        val info = parser.parseEnumPage(page)
        val unique = Contents.documents(page)
            .filter { Section.of(it) == Section.PROPERTY }
            .distinctBy { it.htmlPath }
        unique.mapTo(info.values, parser::parseEnumValuePage)
        return info.copy(tocName = page.title.ru.ifBlank { null })
    }

    fun visitTypePage(page: Page): ObjectInfo {
        val parts = Contents.members(page, parser::recordTemplate)
        return parser.parseObjectPage(page).copy(
            methods = parts[Section.METHOD]?.map(parser::parseMethodPage),
            constructors = parts[Section.CONSTRUCTOR]?.map(parser::parseConstructorPage),
            events = parts[Section.EVENT]?.mapNotNull(::event),
            properties = parts[Section.PROPERTY]?.map(parser::parsePropertyPage),
            tocName = page.title.ru.ifBlank { null },
        )
    }

    fun visitPropertiesPage(page: Page) = Contents.members(page, parser::recordTemplate)
        .getOrElse(Section.PROPERTY) { emptyList() }.asSequence().map(parser::parsePropertyPage)

    fun visitMethodsPage(page: Page) = Contents.documents(page)
        .filter { Section.of(it) == Section.METHOD }.map(parser::parseMethodPage)

    fun visitEventsPage(page: Page) = Contents.documents(page)
        .filter { Section.of(it) == Section.EVENT }.mapNotNull(::event)

    private fun event(item: Page): MethodInfo? = try {
        parser.parseMethodPage(item)
    } catch (failure: PlatformContextLoadException) {
        log.warn { "Пропущено событие ${item.htmlPath}: ${failure.message}" }
        null
    }
}
