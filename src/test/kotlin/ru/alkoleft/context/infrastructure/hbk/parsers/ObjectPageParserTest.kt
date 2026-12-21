/*
 * Copyright (c) 2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package ru.alkoleft.context.infrastructure.hbk.parsers

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.ObjectPageParser

class ObjectPageParserTest {
    private fun parse() = ObjectPageParser().parse(skyPage("Спектр (Spectrum)",
        "Описание" to "Синяя полоса.",
        "Пример" to "<pre>Полоса = 3;<br>Свет = Полоса;</pre>",
        "См. также" to """<a href="v8help://sky/Lens.html">Линза</a>""",
        "Доступность" to "<p>Сервер.</p>",
    ))

    @Test fun links() {
        val link = parse().relatedObjects.orEmpty().single()
        assertEquals("Линза", link.name)
        assertEquals("v8help://sky/Lens.html", link.href)
    }

    @Test fun multilineExample() =
        assertEquals(listOf("Полоса = 3;", "Свет = Полоса;"), parse().example.orEmpty().lines())

    @Test fun names() = parse().let {
        assertEquals("Спектр", it.nameRu)
        assertEquals("Spectrum", it.nameEn)
    }
    @Test fun description() = assertEquals("Синяя полоса.", parse().description)
    @Test fun availability() = assertEquals("Сервер.", parse().status.availability)
}
