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
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.PropertyPageParser

class PropertyPageParserTest {
    private fun phase(mode: String = "Только чтение.") =
        PropertyPageParser().parse(skyPage("Фаза (Phase)",
            "Описание" to "Тип: Число.<br>Доля оборота.",
            "Использование" to mode,
            "Примечание" to "Отсчёт от полудня.",
            owner = "Орбита (Orbit)",
        ))

    @Test fun russian() = assertEquals("Фаза", phase().nameRu)
    @Test fun english() = assertEquals("Phase", phase().nameEn)
    @Test fun locked() = assertTrue(phase().readonly)
    @Test fun editable() = assertEquals(false, phase("Чтение и запись.").readonly)
    @Test fun type() = assertEquals("Число", phase().typeName)
    @Test fun note() = assertEquals("Отсчёт от полудня.", phase().note)
}
