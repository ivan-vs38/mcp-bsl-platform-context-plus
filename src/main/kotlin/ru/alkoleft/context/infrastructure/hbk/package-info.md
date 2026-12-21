# Пакет ru.alkoleft.context.infrastructure.hbk

Пакет для работы с HBK (Help Book) файлами платформы 1С:Предприятие.

Этот пакет содержит компоненты для извлечения, парсинга и обработки
справочной информации из HBK файлов, которые содержат документацию по
объектам, методам и свойствам платформы 1С:Предприятие.

## Основные компоненты

- HbkContainerReader читает каталог и связанные сегменты файла.
- HbkContentReader открывает оглавление и архив страниц.
- PlatformContextReader сопоставляет страницы с элементами API.
- Специализированные парсеры извлекают данные из разделов HTML.

## Происхождение

В исходном проекте отмечена связь с [1c-syntax/bsl-context](https://github.com/1c-syntax/bsl-context). Изменения ридера и сведения о лицензиях описаны в корневом NOTICE.md.

---

*Copyright (c) 2025 alkoleft. All rights reserved.*
*This file is part of the mcp-bsl-context project.*
*Licensed under the MIT License. See LICENSE file in the project root for full license information.*
