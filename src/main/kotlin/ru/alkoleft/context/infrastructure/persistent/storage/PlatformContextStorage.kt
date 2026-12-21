/*
 * Copyright (c) 2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package ru.alkoleft.context.infrastructure.persistent.storage

import io.github.oshai.kotlinlogging.KotlinLogging
import ru.alkoleft.context.business.entities.MethodDefinition
import ru.alkoleft.context.business.entities.PlatformTypeDefinition
import ru.alkoleft.context.business.entities.PropertyDefinition
import ru.alkoleft.context.infrastructure.hbk.models.MethodInfo
import ru.alkoleft.context.infrastructure.hbk.models.PropertyInfo
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

private val logger = KotlinLogging.logger {}

const val GLOBAL_CONTEXT_TYPE = "ГлобальныйКонтекст"

class PlatformContextStorage(
    private val loader: PlatformContextLoader,
    val platformPath: Path,
) {
    var methods: List<MethodDefinition> = emptyList()
    var properties: List<PropertyDefinition> = emptyList()
    var types: List<PlatformTypeDefinition> = emptyList()
    var passport: Map<String,Any> = emptyMap()
        private set
    private val indexInitialized = AtomicBoolean(false)
    private val lock = ReentrantReadWriteLock()

    fun load() {
        logger.debug { "Вызвана загрузка платформенного контекста" }
        // Быстрая проверка с read lock
        lock.read {
            if (indexInitialized.get()) {
                logger.debug { "Контекст уже инициализирован (read lock)" }
                return
            }
        }

        // Инициализация с write lock
        return lock.write {
            // Двойная проверка в write lock
            if (indexInitialized.get()) {
                logger.debug { "Контекст уже инициализирован (write lock)" }
                return
            } else {
                logger.info { "Инициализация платформенного контекста..." }
                loadPlatformContext()
                logger.info { "Платформенный контекст успешно инициализирован" }
            }
        }
    }

    private fun loadPlatformContext() {
        if (indexInitialized.get()) {
            logger.debug { "Контекст уже инициализирован (loadPlatformContext)" }
            return
        }
        logger.info { "Загрузка платформенного контекста..." }
        loader.loadPlatformContext(platformPath) {
            methods = globalMethods().map(MethodInfo::toEntity).toList()
            properties = globalProperties().map(PropertyInfo::toEntity).toList()
            val objectTypes = types().map { it.toEntity() }.toList()
            val enumTypes = enums().map { it.toEntity() }.toList()
            logger.info { "Загружено перечислений: ${enumTypes.size}" }
            val globalEvents = globalEvents().map { (module, event) -> event.toEventEntity("$GLOBAL_CONTEXT_TYPE ($module)") }
            logger.info { "Загружено глобальных событий: ${globalEvents.size}" }
            // Псевдотип «ГлобальныйКонтекст»: getMember/getMembers по глобальным методам, свойствам и событиям
            val globalContext =
                PlatformTypeDefinition(
                    name = GLOBAL_CONTEXT_TYPE,
                    description = "Глобальный контекст: глобальные методы, свойства и события модулей приложения, сеанса и внешнего соединения.",
                    methods = methods,
                    properties = properties,
                    constructors = emptyList(),
                    events = globalEvents,
                )
            types = disambiguateTypeNames(objectTypes + enumTypes + globalContext)
            val missing = hbk.unresolved()
            val collisions = types.sumOf { type ->
                val members = type.methods + type.events + type.properties
                members.size - members.distinctBy { it.name.lowercase() }.size
            }
            val catalog = Regex("""/catalog\d+\.html$""")
            val aliases = types.filter { !it.tocName.isNullOrBlank() && !it.name.equals(it.tocName,true) }
            val canonical = types.map { it.name.lowercase() }.toSet()
            passport = linkedMapOf(
                "build" to (PlatformContextStorage::class.java.`package`.implementationVersion ?: "dev"),
                "loadedUTC" to java.time.Instant.now().toString(),
                "platform" to (file.map { it.toString() }.lastOrNull { it.matches(Regex("""\d+(?:\.\d+){2,3}""")) } ?: "?"),
                "file" to file.fileName.toString(), "sha256" to sha,
                "htmlPages" to hbk.html.size, "parsedUnique" to hbk.parsed.size,
                "repairedPaths" to hbk.recovered, "parseErrors" to hbk.errors.size,
                "errorSample" to hbk.errors.take(10), "unclassified" to missing.size,
                "unclassifiedSample" to missing.take(10), "dynamicTemplates" to hbk.templates.size,
                "queryPages" to hbk.html.count { it.startsWith("tables/") },
                "formParameters" to hbk.html.count { "/formparams/" in it },
                "navigation" to hbk.html.count { catalog.containsMatchIn(it) || it=="objects/Global context.html" },
                "objectTypes" to objectTypes.size, "enums" to enumTypes.size,
                "enumValues" to enumTypes.sumOf { it.properties.size },
                "methods" to types.sumOf { it.methods.size }, "globalMethods" to methods.size,
                "properties" to types.filterNot { it.isEnum }.sumOf { it.properties.size },
                "events" to types.sumOf { it.events.size }, "constructors" to types.sumOf { it.constructors.size },
                "tocAliases" to aliases.size, "ambiguousAliasGroups" to aliases.groupBy { it.tocName!!.lowercase() }.count { it.value.size > 1 },
                "sharedTypeNames" to aliases.count { it.tocName!!.lowercase() in canonical },
                "additionalMemberVariants" to collisions
            )
            val renamedCount = types.count { it.description.contains(RENAMED_TYPE_NOTE) }
            logger.info { "Одноимённых типов переименовано: $renamedCount" }
        }
        logger.info { "Загружено: методы=${methods.size}, свойства=${properties.size}, типы=${types.size}" }
        indexInitialized.set(true)
    }
}
