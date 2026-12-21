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
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.ConstructorPageParser

class ConstructorPageParserTest {
    private fun lens(arg: String = "", optional: Boolean = false) =
        ConstructorPageParser().parse(skyPage("По делению",
            "Синтаксис" to "Новый Линза($arg)",
            "Параметры" to if (arg.isEmpty()) "" else skyParam("Шаг", optional),
            "Описание" to "Сборка линзы.",
            "Примечание" to "Нужна оправа.",
            "Доступность" to "<p>Сервер.</p>",
        ))

    @Test fun label() = assertEquals("По делению", lens().name)
    @Test fun empty() = assertTrue(lens().parameters.isEmpty())
    @Test fun syntax() = assertEquals("Новый Линза(<Шаг>)", lens("&lt;Шаг&gt;").syntax)
    @Test fun optional() = assertTrue(lens("&lt;Шаг&gt;", true).parameters.single().isOptional)
    @Test fun description() = assertEquals("Сборка линзы.", lens().description)
    @Test fun note() = assertEquals("Нужна оправа.", lens().note)
}
