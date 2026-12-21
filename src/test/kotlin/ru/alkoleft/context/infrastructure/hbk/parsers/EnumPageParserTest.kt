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
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.EnumPageParser

class EnumPageParserTest {
    private fun parse() = EnumPageParser().parse(skyPage("Свет (Light)",
        "Описание" to "Синяя полоса.",
        "Доступность" to "<p>Сервер.</p>",
    ))

    @Test fun names() = parse().let {
        assertEquals("Свет", it.nameRu)
        assertEquals("Light", it.nameEn)
    }
    @Test fun description() = assertEquals("Синяя полоса.", parse().description)
    @Test fun availability() = assertEquals("Сервер.", parse().status.availability)
}
