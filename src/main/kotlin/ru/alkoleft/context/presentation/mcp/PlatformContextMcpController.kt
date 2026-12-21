/*
 * Copyright (c) 2024-2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package ru.alkoleft.context.presentation.mcp

import ru.alkoleft.context.business.entities.*
import ru.alkoleft.context.business.services.Compatibility
import ru.alkoleft.context.exceptions.DomainException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Service
import ru.alkoleft.context.business.services.ContextSearchService
import ru.alkoleft.context.business.services.ResponseFormatterService

private val logger = KotlinLogging.logger {}

/**
 * MCP Service для поиска API платформы 1С
 *
 * Presentation Layer компонент, предоставляющий MCP интерфейс для поиска API
 */
@Service
class PlatformContextMcpController(
    private val searchService: ContextSearchService,
    private val formatter: ResponseFormatterService,
    private val storage: ru.alkoleft.context.infrastructure.persistent.storage.PlatformContextStorage,
) {
    @Tool(name = "getIndexInfo", description = "Паспорт индекса HBK, версия, SHA-256, состав, коллизии и диагностика загрузки.")
    fun getIndexInfo(): String {
        storage.load()
        return com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(storage.passport)
    }

    private fun alternatives(name: String): String {
        val others = storage.types.filter { it.tocName.equals(name,true) && !it.name.equals(name,true) }
        return if (others.isEmpty()) "" else "\nДругие варианты (запросите полное имя): " + others.joinToString { it.name }
    }

    /**
     * Поиск по API платформы 1С Предприятие
     */
    @Tool(
        name = "search",
        description = "Поиск по API платформы 1С Предприятие. Используйте конкретные термины 1С для получения точных результатов.",
    )
    fun search(
        @ToolParam(
            description =
                "Поисковый запрос. Используйте конкретные термины из 1С: " +
                    "методы ('СтрНайти', 'ВыполнитьПроверкуПравДоступа'), " +
                    "типы ('Справочник', 'Документ'), " +
                    "свойства ('БезопасноеХранилище', 'ПланыСчетов', 'СредстваМультимедиа')",
        )
        query: String,
        @ToolParam(
            description =
                "Тип искомого элемента API: " +
                    "'method' - глобальные методы, " +
                    "'property' - глобальные свойства, " +
                    "'type' - типы данных, " +
                    "null - все типы",
        )
        type: String? = null,
        @ToolParam(description = "Максимальное количество результатов (по умолчанию 10, максимум 50)")
        limit: Int? = null,
        @ToolParam(required = false, description = "exists | signature | brief | full | examples. По умолчанию brief для search/getMembers, иначе signature.")
        detail: String? = null,
    ): String {
        logger.debug { "search called with query='$query', type='$type', limit='$limit'" }
        try {
            val render = DepthFormatter(formatter, detail ?: "brief")
            val result = searchService.searchAll(query, type, limit)
            logger.debug { "search result size: ${result.size}" }
            if (detail.equals("exists",true) && result.any { it is PlatformTypeDefinition && it.tocName.equals(query,true) })
                return result.filterIsInstance<PlatformTypeDefinition>().filter { it.tocName.equals(query,true) }
                    .joinToString("\n") { render.card(it) } + alternatives(query)
            return render.search(result, query) + if (result.any { it is PlatformTypeDefinition }) alternatives(query) else ""
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            return "Варианты | " + e.message
        } catch (e: Exception) {
            logger.error(e) { "Ошибка при выполнении поиска" }
            return formatter.formatError(e)
        }
    }

    /**
     * Получение детальной информации об API элементе
     */
    @Tool(
        name = "info",
        description = "Получение детальной информации об элементе API платформы 1С. Требует точное имя элемента.",
    )
    fun getInfo(
        @ToolParam(description = "Точное имя элемента API в 1С. Примеры: 'НайтиПоСсылке', 'СправочникСсылка', 'Ссылка', 'Код'")
        name: String,
        @ToolParam(
            description =
                "Уточнение типа элемента: " +
                    "'method' - метод/функция, " +
                    "'property' - свойство/реквизит, " +
                    "'type' - тип данных",
        )
        type: String,
        @ToolParam(required = false, description = "exists | signature | brief | full | examples. По умолчанию brief для search/getMembers, иначе signature.")
        detail: String? = null,
    ): String {
        logger.debug { "getInfo called with name='$name', type='$type'" }
        try {
            val render = DepthFormatter(formatter, detail ?: "signature")
            val definition = searchService.getInfo(name, type)
            logger.debug { "getInfo result: $definition" }
            return render.card(definition) + if (definition is PlatformTypeDefinition) alternatives(name) else ""
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            return "Варианты | " + e.message
        } catch (e: Exception) {
            logger.error(e) { "Ошибка при получении информации об элементе" }
            return "❌ **Ошибка:** ${e.message}"
        }
    }

    /**
     * Получение информации об элементе типа (методе или свойстве)
     */
    @Tool(
        name = "getMember",
        description = "Получение информации о методе, свойстве или событии конкретного типа 1С. Используйте точные имена типов и элементов. Глобальные методы, свойства и события (ПередНачаломРаботыСистемы, ПриНачалеРаботыСистемы и т.п.) — тип 'ГлобальныйКонтекст'.",
    )
    fun getMember(
        @ToolParam(description = "Имя типа 1С. Примеры: 'СправочникСсылка', 'ДокументОбъект', 'Строка', 'Число', 'Дата'")
        typeName: String,
        @ToolParam(description = "Имя метода, свойства или события типа. Примеры: 'НайтиПоКоду', 'Записать', 'Код', 'Наименование', 'Длина', 'ПриОткрытии'")
        memberName: String,
        @ToolParam(required = false, description = "method, property или event") kind: String? = null,
        @ToolParam(required = false, description = "Номер варианта внутри вида элемента, начиная с 1") variant: Int? = null,
        @ToolParam(required = false, description = "Модуль глобального события, например Модуль сеанса") module: String? = null,
        @ToolParam(required = false, description = "exists | signature | brief | full | examples. По умолчанию brief для search/getMembers, иначе signature.")
        detail: String? = null,
    ): String {
        logger.debug { "getMember called with typeName='$typeName', memberName='$memberName'" }
        try {
            val render = DepthFormatter(formatter, detail ?: "signature")
            val member = searchService.select(typeName, memberName, kind, variant, module)
            logger.debug { "getMember result: $member" }
            val source = (member.definition as? MethodDefinition)?.ownerType
            val moduleLabel = if (source?.startsWith("ГлобальныйКонтекст (") == true) "\n$source" else ""
            return render.card(member.definition, member.ownerName) + moduleLabel + alternatives(typeName)
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            return "Варианты | " + e.message
        } catch (e: Exception) {
            logger.error(e) { "Ошибка при получении информации об элементе типа" }
            return formatter.formatError(e)
        }
    }

    /**
     * Получение полного списка всех методов и свойств для указанного типа 1С
     */
    @Tool(
        name = "getMembers",
        description = "Получение полного списка всех методов, свойств и событий для указанного типа 1С. Полный справочник API типа.",
    )
    fun getMembers(
        @ToolParam(
            description =
                "Имя типа 1С для получения полного списка методов и свойств. " +
                    "Примеры: 'СправочникСсылка', 'ДокументОбъект', 'Строка', 'ТаблицаЗначений', 'Запрос'",
        )
        typeName: String,
        @ToolParam(required = false, description = "exists | signature | brief | full | examples. По умолчанию brief для search/getMembers, иначе signature.")
        detail: String? = null,
    ): String {
        logger.debug { "getMembers called with typeName='$typeName'" }
        try {
            val render = DepthFormatter(formatter, detail ?: "brief")
            val definition = searchService.findTypeMembers(typeName)
            logger.debug { "getMembers result size: ${definition.size}" }
            return render.members(definition)
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            return "Варианты | " + e.message
        } catch (e: Exception) {
            logger.error(e) { "Ошибка при получении информации об элементе типа" }
            return formatter.formatError(e)
        }
    }

    /**
     * Получение списка конструкторов для указанного типа 1С
     */
    @Tool(
        name = "getConstructors",
        description = "Получение списка конструкторов для указанного типа 1С. Показывает способы создания объектов данного типа.",
    )
    fun getConstructors(
        @ToolParam(
            description =
                "Имя типа 1С для получения конструкторов. " +
                    "Примеры: 'СправочникМенеджер', 'ДокументМенеджер', 'Запрос', 'ТаблицаЗначений'",
        )
        typeName: String,
        @ToolParam(required = false, description = "exists | signature | brief | full | examples. По умолчанию brief для search/getMembers, иначе signature.")
        detail: String? = null,
    ): String {
        logger.debug { "getConstructors called with typeName='$typeName'" }
        try {
            val render = DepthFormatter(formatter, detail ?: "signature")
            val result = searchService.findConstructors(typeName)
            logger.debug { "getConstructors result size: ${result.size}" }
            return render.constructors(result, typeName)
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            return "Варианты | " + e.message
        } catch (e: Exception) {
            logger.error(e) { "Ошибка при получении информации об элементе типа" }
            return formatter.formatError(e)
        }
    }

    @Tool(name = "checkCompatibility", description = "Статическая оценка по локальной справке 1С. OK — нет выявленных ограничений, WARN — особое поведение, REVIEW — нужна проверка, BLOCK — явное ограничение.")
    fun checkCompatibility(
        @ToolParam(description = "Имя элемента. Для конструктора — имя типа") name: String,
        @ToolParam(description = "Сервер, тонкий клиент, толстый клиент, веб-клиент, внешнее соединение либо точное имя из HBK") context: String,
        @ToolParam(required = false, description = "Тип-владелец метода, свойства или события") typeName: String? = null,
        @ToolParam(required = false, description = "method, type, property, event или constructor") kind: String? = null,
        @ToolParam(required = false, description = "8.3.9, Version8_3_9 или DontUse. Пропуск — неизвестен, если не задан bsl.compatibility") compatibilityMode: String? = null,
        @ToolParam(required = false, description = "По умолчанию версия каталога HBK") platformVersion: String? = null,
        @ToolParam(required = false, description = "Номер варианта внутри вида элемента, начиная с 1") variant: Int? = null,
        @ToolParam(required = false, description = "Модуль глобального события, например Модуль сеанса") module: String? = null,
    ): String {
        val mode = compatibilityMode ?: System.getProperty("bsl.compatibility")
        fun assess(status: ApiStatus, note: String, description: String) =
            Compatibility.evaluate(status,note,description,context,mode,platformVersion,Compatibility.source())
        return try {
            if (kind == "constructor") {
                val variants = searchService.findConstructors(name)
                val owner = searchService.getInfo(name, "type")?.apiStatus
                return variants.joinToString("\n\n") {
                    val status = it.status.copy(availability = it.status.availability ?: owner?.availability)
                    name + " / " + it.name + "\n" + assess(status,it.note,it.description)
                }.ifEmpty { "UNKNOWN | Нет вариантов конструктора" }
            }
            val item = if (typeName != null) searchService.select(typeName,name,kind,variant,module).definition
                else searchService.getInfo(name,kind ?: "method") ?: return "UNKNOWN | Не найдено в индексе MCP: $name"
            val note = when (item) {
                is MethodDefinition -> item.note
                is PropertyDefinition -> item.note
                is PlatformTypeDefinition -> item.note
            }
            assess(item.apiStatus,note,item.description)
        } catch (e: ru.alkoleft.context.exceptions.AmbiguousElement) {
            "REVIEW | " + e.message
        } catch (e: DomainException) {
            "UNKNOWN | " + e.message
        } catch (e: IllegalArgumentException) {
            "INVALID | " + e.message
        }
    }
}
