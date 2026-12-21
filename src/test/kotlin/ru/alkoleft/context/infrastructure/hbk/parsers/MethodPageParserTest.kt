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
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.MethodPageParser

class MethodPageParserTest {
    private fun measure() = MethodPageParser().parse(skyPage("Замер (Measure)",
        "Синтаксис" to "Замер(&lt;Луч&gt;, &lt;Фаза&gt;)",
        "Параметры" to skyParam("Луч", false) + skyParam("Фаза", true),
        "Возвращаемое значение" to "Тип: Число.<br>Яркость.",
        "Описание" to "Оценка блика.",
        "Пример" to "<pre>Замер(7)</pre>",
        owner = "Призма (Prism)",
    ))

    @Test fun names() = measure().let {
        assertEquals("Замер", it.nameRu)
        assertEquals("Measure", it.nameEn)
    }
    @Test fun parameterTypes() = assertEquals(listOf("Число", "Число"),
        measure().signatures.single().parameters.map { it.type })
    @Test fun order() = assertEquals(listOf("Луч", "Фаза"),
        measure().signatures.single().parameters.map { it.name })
    @Test fun optionality() = assertEquals(listOf(false, true),
        measure().signatures.single().parameters.map { it.isOptional })
    @Test fun returns() = assertEquals("Число", measure().returnValue?.type)
    @Test fun syntax() = assertEquals("Замер(<Луч>, <Фаза>)", measure().signatures.single().syntax)
    @Test fun example() = assertTrue(measure().example.orEmpty().contains("Замер(7)"))

    @Test fun variants() {
        val result = MethodPageParser().parse(skyPage("Замер (Measure)",
            "Вариант синтаксиса: Утро" to "",
            "Синтаксис" to "Замер()",
            "Вариант синтаксиса: Вечер" to "",
            "Синтаксис" to "Замер(&lt;Луч&gt;)",
            "Описание" to "Два режима.",
        ))
        assertEquals(listOf("Замер()", "Замер(<Луч>)"), result.signatures.map { it.syntax })
    }
}
