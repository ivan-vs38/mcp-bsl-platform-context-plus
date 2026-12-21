/*
 * Copyright (c) 2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package ru.alkoleft.context.infrastructure.hbk.parsers

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.alkoleft.context.infrastructure.hbk.PlatformContextReader
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.MethodPageParser
import ru.alkoleft.context.infrastructure.persistent.storage.toEntity
import ru.alkoleft.context.infrastructure.persistent.storage.toEventEntity

/**
 * События (разбираются парсером методов) и описание возвращаемого значения.
 * Синтетический пример для вымышленной обсерватории.
 */
class EventsAndReturnValueTest {
    private val eventPage = skyPage("ПриЗатмении (OnEclipse)",
        "Синтаксис" to "ПриЗатмении(&lt;Луч&gt;, &lt;Круг&gt;)",
        "Параметры" to skyParam("Луч", false) + skyParam("Круг", false),
        "Описание" to "Луна закрыла маяк.",
        "Доступность" to "<p>Тонкий клиент, веб-клиент.</p>",
        owner = "Купол (Dome)", since = "8.3.24",
    )

    private val asyncPage = skyPage("НайтиЛуну (FindMoon)",
        "Синтаксис" to "НайтиЛуну()",
        "Возвращаемое значение" to "Тип: Обещание.<br>Координаты лунного маяка.",
        "Описание" to "Поиск отражения.",
        owner = "Телескоп (Telescope)",
    )

    @Test
    fun `event page is parsed and mapped as event of owner type`() {
        val info = MethodPageParser().parse(eventPage)
        val event = info.toEventEntity("Купол")

        assertEquals("ПриЗатмении", event.name)
        assertTrue(event.isEvent)
        assertEquals("Купол", event.ownerType)
        assertEquals(1, event.signature.size)
        assertEquals(listOf("Луч", "Круг"), event.signature.first().parameters.map { it.name })
        assertEquals("Доступен, начиная с версии 8.3.24.", event.status.since)
        assertEquals("Тонкий клиент, веб-клиент.", event.status.availability)
    }

    @Test
    fun `return value description is kept`() {
        val method = MethodPageParser().parse(asyncPage).toEntity()

        assertFalse(method.isEvent)
        assertEquals("Обещание", method.returnType)
        assertTrue(method.returnDescription.contains("Координаты лунного маяка"), method.returnDescription)
    }

    @Test
    fun `global event catalogs are mapped to module names`() {
        assertEquals("Модуль приложения", PlatformContextReader.eventModuleName("События приложения"))
        assertEquals("Модуль внешнего соединения", PlatformContextReader.eventModuleName("События внешнего соединения"))
        assertEquals("Новый раздел", PlatformContextReader.eventModuleName("Новый раздел"))
    }
}
