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
import ru.alkoleft.context.infrastructure.hbk.parsers.specialized.PropertyPageParser
import ru.alkoleft.context.infrastructure.persistent.storage.toEntity

/**
 * Раздел «Примечание:» должен доходить до сущностей хранилища (раньше терялся в Mapper).
 * Синтетический пример для вымышленной обсерватории.
 */
class NoteMappingTest {
    private val methodWithNote = skyPage("Зажечь (Ignite)",
        "Синтаксис" to "Зажечь()",
        "Описание" to "Запуск маяка.",
        "Доступность" to "<p>Сервер.<br>Нужен фильтр.</p>",
        "Примечание" to """Для <a href="v8help://sky/A.html">Полюса</a> выберите <a href="v8help://sky/B.html">Вспышку</a>.""",
        owner = "Маяк (Beacon)",
    )

    private val propertyWithoutNote = skyPage("Радиус (Radius)",
        "Описание" to "Тип: Число.<br>Размер туманности.",
        owner = "Ореол (Halo)",
    )

    @Test
    fun `method note reaches entity`() {
        val method = MethodPageParser().parse(methodWithNote).toEntity()

        assertTrue(method.note.contains("Полюса"), method.note)
        assertTrue(method.note.contains("Вспышку"), method.note)
        assertEquals("Сервер.\nНужен фильтр.", method.status.availability)
    }

    @Test
    fun `missing note is empty, not null`() {
        val property = PropertyPageParser().parse(propertyWithoutNote).toEntity()

        assertEquals("", property.note)
    }
}
