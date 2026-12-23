# BSL Platform Context Plus

[![Сборка и тесты](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/actions/workflows/ci.yml)
[![Standard](https://img.shields.io/badge/Standard-0.4.0--beta.2-blue)](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/releases/tag/v0.4.0-beta.2)
[![Java 17](https://img.shields.io/badge/Java-17-orange)](DEVELOPMENT.md)
[![MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

Локальный MCP-сервер для русского синтаксис-помощника **1С:Предприятия**. Позволяет спросить AI-ассистента, какие параметры принимает метод, как создать объект и что проверить при работе в режиме совместимости. Сервер читает `shcntx_ru.hbk` установленной платформы и строит индекс в памяти. Доступ к информационной базе не требуется.

**[Скачать Standard.zip](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/releases/download/v0.4.0-beta.2/mcp-bsl-platform-context-plus-0.4.0-beta.2-Standard.zip)** · [Подключение](#подключение) · [Автозапуск в Windows](#автозапуск-в-windows) · [Сравнение с оригиналом](#сравнение-с-оригиналом) · [Сборка и тесты](DEVELOPMENT.md) · [Сообщить о проблеме](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/issues)

## Быстрый старт

1. Установите Java 17 и проверьте `java -version`. Если клиент не видит Java в PATH, укажите полный путь к `java.exe`.
2. Распакуйте [Standard.zip](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/releases/tag/v0.4.0-beta.2) в доступный для записи каталог, например `C:/Tools/BSL`. В нём должен лежать исполняемый JAR. Собирать проект не требуется.
3. Найдите каталог с файлом `shcntx_ru.hbk`. В Windows это обычно `bin` конкретной версии платформы. Справка и сама 1С в поставку не входят.
4. Выберите один из вариантов подключения, замените пути и перезапустите клиент. В режиме stdio клиент сам запускает Java. Отдельно держать терминал открытым не нужно.

**Первая проверка** — попросите ассистента вызвать `getIndexInfo` и показать версию платформы, число методов и ошибки разбора. Затем попробуйте такой запрос.

> Найди в справке Массив.Добавить, покажи сигнатуру и уточни, можно ли вызвать метод без аргументов.

Если сервер не появился, проверьте путь к JAR, наличие HBK и доступ к файлу журнала. По умолчанию сервер пишет в `mcp-server.log` в рабочем каталоге. Путь можно изменить через `LOG_FILE`.

## Подключение

### Один сервер для нескольких чатов Codex

В **0.4.0-beta.2** появился Streamable HTTP. Один процесс Java обслуживает несколько чатов через общий индекс. Codex подключается по URL без прокси. Закрытие Codex не останавливает сервер.

Запустите сервер вручную **или** настройте [автозапуск в Windows](#автозапуск-в-windows). Для ручного запуска откройте PowerShell в каталоге распакованного Standard и укажите свой путь к платформе.

```powershell
java -Xmx512m "-Dfile.encoding=UTF-8" -jar mcp-bsl-platform-context-plus-0.4.0-beta.2.jar --mode streamable-http --port 18383 --platform-path "C:/Program Files/1cv8/8.3.27.2214/bin"
```

В `~/.codex/config.toml` замените прежнюю секцию `[mcp_servers.bsl83]` и её `[mcp_servers.bsl83.env]` следующим блоком. Удалите старые `command` и `args` для этого сервера. Настройки разрешений отдельных инструментов можно сохранить.

```toml
[mcp_servers.bsl83]
enabled = true
startup_timeout_sec = 45
url = "http://127.0.0.1:18383/mcp"
```

Полностью перезапустите Codex и вызовите `getIndexInfo`. Проверьте `build`, `platform` и `parseErrors`. При первом обращении к справке сервер загружает индекс. Для второй платформы используйте отдельный порт и журнал или включайте `bsl85` по необходимости через stdio.

В примере выбран порт `18383`. Без `--port` сервер использует `8080`. Сервер принимает JSON-RPC через POST на `/mcp`, работает без сессий и возвращает 202 для уведомлений. При открытии адреса в браузере ожидается HTTP 405 для GET. Запросы с заголовком `Origin` отклоняются. Аутентификации нет. Оставьте привязку к `127.0.0.1` и используйте сервер только на доверенном компьютере.

### Автозапуск в Windows

Планировщик запускает сервер в фоне при входе выбранного пользователя в Windows. Для этого не требуется открывать Codex или держать терминал открытым. Если сервер уже запущен вручную, остановите его сочетанием Ctrl+C перед первым запуском задачи.

#### Установка скриптом

Скачайте [Install-BslAutostart.ps1](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/releases/download/v0.4.0-beta.2/Install-BslAutostart.ps1) **отдельно** из релиза и положите рядом с JAR из распакованного Standard. Установите Java 17 и откройте Windows PowerShell 5.1 или PowerShell 7 в этом каталоге под своей учётной записью.

Проверьте содержимое скрипта и SHA-256 файла из релиза. Следующая команда снимает метку загрузки из Интернета только при совпадении суммы.

```powershell
$scriptPath = '.\Install-BslAutostart.ps1'
if ((Get-FileHash -LiteralPath $scriptPath -Algorithm SHA256).Hash -ne '97EDD4CCEAE434AEBE252CCC1DE690D8ADE769083415EDE683AB42836CB25ABA') {
    throw 'SHA-256 mismatch'
}
Unblock-File -LiteralPath $scriptPath
```

Укажите каталог своей платформы с файлом `shcntx_ru.hbk`. Команда задаёт политику RemoteSigned только для запускаемого процесса PowerShell. Если в организации действуют ограничения на запуск скриптов, используйте ручную настройку ниже.

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\Install-BslAutostart.ps1 -PlatformPath "C:\Program Files\1cv8\8.3.27.2214\bin"
```

Скрипт создаёт задачу `BSLContextPlus-bsl83` с параметрами из инструкции ниже, сразу запускает её и проверяет список MCP-инструментов. При успехе появятся имя задачи, адрес, PID, число инструментов и путь к журналу. Затем [подключите Codex по URL](#один-сервер-для-нескольких-чатов-codex). Скрипт не меняет конфигурацию клиента.

| Дополнительный параметр | Когда использовать |
|---|---|
| `-WhatIf` | Проверить пути, имя задачи и порт без регистрации и запуска |
| `-JavawPath "C:\Program Files\Java\jdk-17\bin\javaw.exe"` | Если `javaw.exe` нет в PATH или установлено несколько версий Java |
| `-JarPath "C:\Tools\BSL\mcp-bsl-platform-context-plus-0.4.0-beta.2.jar"` | Если JAR находится отдельно от скрипта |
| `-Instance bsl85 -Port 18385` | Для второй задачи с отдельным журналом. Укажите соответствующий каталог платформы и порт в клиенте |

Повторный запуск с теми же параметрами проверит существующую задачу скрипта. Задачи с другими настройками, в том числе созданные вручную, скрипт не перезаписывает. Если запуск завершился ошибкой после регистрации, проверьте задачу и журнал перед повторной попыткой.

#### Ручная настройка

1. В каталоге с JAR создайте папку `logs`. Проверьте, что у пользователя есть права записи. В примере каталог сервера — `C:\Tools\BSL`. Java 17 устанавливается отдельно. Найти путь к исполняемому файлу можно командой `(Get-Command javaw.exe).Source`, если Java есть в PATH.
2. Откройте `taskschd.msc` и выберите **Создать задачу**. На вкладке **Общие** задайте имя `BSLContextPlus-bsl83`, выберите свою учётную запись и выполнение только для вошедшего пользователя. Повышенные права не нужны.
3. На вкладке **Триггеры** создайте триггер **При входе в систему** для этого пользователя.
4. На вкладке **Действия** выберите **Запуск программы**. Заполните три поля по таблице ниже. Замените пути на свои и оставьте аргументы одной строкой.
5. На вкладке **Условия** снимите ограничения на запуск и работу от батареи, если сервер должен работать на ноутбуке без подключения к сети питания.
6. На вкладке **Параметры** разрешите запуск по требованию. При сбое задайте перезапуск через 1 минуту, до 3 попыток. Отключите ограничение времени выполнения. Если задача уже выполняется, выберите **Не запускать новый экземпляр**.
7. Сохраните задачу и нажмите **Выполнить**. В дальнейшем она будет запускаться при входе в Windows.

| Поле действия | Пример значения |
|---|---|
| Программа или сценарий | `C:\Program Files\Java\jdk-17\bin\javaw.exe` |
| Добавить аргументы | `-Xmx512m -Dfile.encoding=UTF-8 -Dserver.address=127.0.0.1 -DLOG_FILE=logs/bsl83-http.log -jar mcp-bsl-platform-context-plus-0.4.0-beta.2.jar --mode streamable-http --port 18383 --platform-path "C:/Program Files/1cv8/8.3.27.2214/bin"` |
| Рабочая папка | `C:\Tools\BSL` |

После запуска задачи выполните в PowerShell две команды.

```powershell
Get-ScheduledTask -TaskName 'BSLContextPlus-bsl83' | Select-Object TaskName, State
Get-NetTCPConnection -LocalPort 18383 -State Listen | Select-Object LocalAddress, OwningProcess
```

Ожидается состояние `Running` и один слушающий процесс на `127.0.0.1`. При повторном нажатии **Выполнить** PID должен остаться прежним. Если порт не открылся, проверьте результат последнего запуска в Планировщике, рабочую папку, имя JAR и журнал `logs/bsl83-http.log`. Для диагностики ошибок запуска замените `javaw.exe` на `java.exe` и выполните команду вручную в терминале из рабочей папки.

При обновлении остановите задачу, поместите новую версию JAR в рабочую папку, измените имя файла в аргументах и снова запустите задачу. На время остановки все подключённые клиенты потеряют доступ к справке.

### Codex через stdio

Добавьте в [конфигурацию Codex](https://developers.openai.com/codex/mcp/) `~/.codex/config.toml` нужные секции. В этом режиме каждое подключение запускает свой процесс Java. Если `bsl83` уже подключён по URL, пропустите обе его секции ниже. Если нужна только одна платформа, оставьте её секцию вместе с `env`.

```toml
[mcp_servers.bsl83]
command = "java"
args = ["-Xmx512m", "-Dfile.encoding=UTF-8", "-jar", "C:/Tools/BSL/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar", "--mode", "stdio", "--platform-path", "C:/Program Files/1cv8/8.3.27.2214/bin"]
startup_timeout_sec = 45

[mcp_servers.bsl83.env]
LOG_FILE = "C:/Tools/BSL/bsl83.log"

[mcp_servers.bsl85]
enabled = false
command = "java"
args = ["-Xmx512m", "-Dfile.encoding=UTF-8", "-jar", "C:/Tools/BSL/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar", "--mode", "stdio", "--platform-path", "C:/Program Files/1cv8/8.5.1.1529/bin"]
startup_timeout_sec = 45

[mcp_servers.bsl85.env]
LOG_FILE = "C:/Tools/BSL/bsl85.log"
```

Проверьте регистрацию командой `codex mcp list`. В примере `bsl85` отключён. Для сравнения версий установите в его секции `enabled = true`, перезапустите Codex и попросите ассистента вызвать один и тот же инструмент через `bsl83` и `bsl85`.

### Cursor

Пример для [Cursor](https://cursor.com/docs/context/mcp) в `.cursor/mcp.json`. Если файл уже существует, добавьте только запись `bsl83` в объект `mcpServers`.

```json
{
  "mcpServers": {
    "bsl83": {
      "command": "java",
      "args": ["-Xmx512m", "-Dfile.encoding=UTF-8", "-jar", "C:/Tools/BSL/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar", "--mode", "stdio", "--platform-path", "C:/Program Files/1cv8/8.3.27.2214/bin"],
      "env": { "LOG_FILE": "C:/Tools/BSL/cursor-bsl83.log" }
    }
  }
}
```

### VS Code

Пример для [VS Code](https://code.visualstudio.com/docs/copilot/reference/mcp-configuration) в `.vscode/mcp.json`. Здесь корневой ключ называется `servers`.

```json
{
  "servers": {
    "bsl83": {
      "type": "stdio",
      "command": "java",
      "args": ["-Xmx512m", "-Dfile.encoding=UTF-8", "-jar", "C:/Tools/BSL/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar", "--mode", "stdio", "--platform-path", "C:/Program Files/1cv8/8.3.27.2214/bin"],
      "env": { "LOG_FILE": "C:/Tools/BSL/vscode-bsl83.log" }
    }
  }
}
```

### Проверка без AI-клиента

Из корня исходников с Python 3.9+ и Java 17 выполните в PowerShell

```powershell
python scripts/smoke.py "C:/Tools/BSL/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar" "C:/Program Files/1cv8/8.3.27.2214/bin"
```

Скрипт проверит семь инструментов, контрольную сумму справки, поиск и получение метода. При ручном запуске через `java -jar` в режиме stdio процесс ожидает JSON-RPC на стандартном вводе.

## Сравнение с оригиналом

Plus — независимая разработка на базе [alkoleft/mcp-bsl-platform-context v0.3.2](https://github.com/alkoleft/mcp-bsl-platform-context/tree/v0.3.2). Сравнение относится к этому тегу. В Plus учтены изменения из [PR 25](https://github.com/alkoleft/mcp-bsl-platform-context/pull/25), [PR 27](https://github.com/alkoleft/mcp-bsl-platform-context/pull/27) и [PR 28](https://github.com/alkoleft/mcp-bsl-platform-context/pull/28). [Авторы и происхождение кода](NOTICE.md).

| Задача | Оригинал v0.3.2 | Plus 0.4.0-beta.2 |
|---|---|---|
| Искать методы, свойства, типы и конструкторы | Пять инструментов поиска и просмотра | Те же пять инструментов с доработками разбора сигнатур, конструкторов и разрешения одноимённых типов |
| Выбрать объём ответа | Формат задаёт инструмент | Пять режимов `detail`, от проверки наличия до примеров |
| Проверить ограничения API | Отдельного инструмента нет | `checkCompatibility` учитывает платформу, режим конфигурации и контекст выполнения |
| Проверить загруженную справку | Отдельного инструмента нет | `getIndexInfo` возвращает версию, SHA-256, счётчики и диагностику разбора |

## Примеры работы

| Запрос к ассистенту | Как проверить результат |
|---|---|
| «Есть ли СтрРазделить в обеих версиях?» | Выполнить `search` с `detail=exists` у каждого сервера и сверить точное имя через `info` |
| «Можно ли вызвать СтрРазделить на сервере при совместимости 8.3.9?» | Вызвать `checkCompatibility` с явным режимом и контекстом, прочитать основания оценки |
| «Покажи варианты создания массива» | Запросить `getConstructors` с `detail=signature`, затем уточнить описание через `full` |

При проверке Standard на локальных файлах справки `getIndexInfo` показал **7 172 метода** для 8.3.27.2214 и **7 215** для 8.5.1.1529. На другой сборке или с другим HBK счётчики могут отличаться.

На обеих проверенных версиях запрос `search` из таблицы ниже вернул «СтрРазделить — есть», а `checkCompatibility` для серверного контекста и режима 8.3.9 дал оценку `OK`.

## Аргументы инструментов

| Инструмент | Пример аргументов | Что проверить |
|---|---|---|
| getIndexInfo | `{}` | Версия, SHA-256 файла, счётчики и ошибки разбора |
| search | `{"query":"СтрРазделить","detail":"exists"}` | Есть ли совпадения |
| info | `{"name":"СтрРазделить","type":"method","detail":"full"}` | Сведения о глобальном методе |
| getMember | `{"typeName":"Массив","memberName":"Добавить","kind":"method"}` | Сигнатура члена типа |
| getMembers | `{"typeName":"Массив","detail":"brief"}` | Список членов |
| getConstructors | `{"typeName":"Массив","detail":"signature"}` | Варианты создания |
| checkCompatibility | `{"name":"СтрРазделить","kind":"method","context":"Сервер","compatibilityMode":"8.3.9"}` | Ограничения для выбранного контекста |

Для пяти инструментов поиска и просмотра `detail` принимает `exists` (наличие), `signature` (сигнатура), `brief` (краткая справка), `full` (подробности), `examples` (с примерами, если доступны). Для search и getMembers по умолчанию используется brief, для остальных трёх — signature. При неоднозначности уточните вид через `kind`, номер варианта через `variant` с единицы или модуль глобального события через `module` в поддерживающих их инструментах.

## Границы проверки

При необходимости добавьте `"-Dbsl.compatibility=Version8_3_9"` перед `"-jar"`. Режим конкретного запроса имеет приоритет. Сервер не читает настройки конфигурации автоматически.

Версия появления метода и минимальный режим совместимости могут различаться. Сервер сопоставляет текст справки, контекст выполнения, версию платформы и режим. Версию берёт из имени каталога или аргумента `platformVersion`. Если передать другую версию, справка останется прежней. Для сравнения запустите второй процесс с нужным HBK.

- **OK** — известных ограничений не обнаружено. **WARN** — есть особенности поведения.
- **REVIEW** — требуется ручная проверка. **BLOCK** — найдено явное ограничение.
- **UNKNOWN** — недостаточно сведений. **INVALID** — проверьте параметры запроса.

Проверяйте спорные случаи на целевой платформе. Часть страниц HBK содержит навигацию, шаблоны, параметры форм и язык запросов. Число HTML-страниц и число элементов API измеряют разные вещи. Отсутствие результата поиска само по себе не доказывает отсутствие API.

Используйте доверенные локальные файлы. Клиент может передавать ответы модели. Учитывайте это при выборе клиента и публикации журналов. Для одного клиента подойдёт stdio. Для общего индекса используйте Streamable HTTP на локальном интерфейсе. Не открывайте SSE и Streamable HTTP в недоверенной сети.

## Standard 0.4.0-beta.2

Сборка поддерживает stdio, SSE и Streamable HTTP. Из поставки исключены неиспользуемые компоненты XML, кэширования, компиляции выражений, шаблонов и подсчёта токенов. [Лицензии библиотек](THIRD-PARTY-NOTICES.md) · [Исходники](SOURCES.md). После сборки выполните `python scripts/check_licenses.py build/libs/mcp-bsl-platform-context-plus-0.4.0-beta.2.jar`.

## Сборка и тестирование

Для сборки из исходников нужен JDK 17. Выполните `./gradlew clean build` в Linux или macOS, либо `.\gradlew.bat clean build` в Windows. Готовый JAR появится в `build/libs/`.

[GitHub Actions](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/actions/workflows/ci.yml) проверяет исходники и Gradle Wrapper, собирает JAR, выполняет автономные тесты и сверяет библиотеки и лицензии. Интеграционные тесты с установленной платформой запускаются [локально](DEVELOPMENT.md). Не добавляйте файлы справки и журналы в репозиторий.

## English

Local MCP server for Russian 1C:Enterprise platform help. Download [Standard](https://github.com/ivan-vs38/mcp-bsl-platform-context-plus/releases/tag/v0.4.0-beta.2), install Java 17 and set `--platform-path` to the directory containing your own `shcntx_ru.hbk`. Use `--mode streamable-http --port 18383` to share a single index across clients at `http://127.0.0.1:18383/mcp`. See the Codex, Cursor and VS Code configurations above. No database connection is required.
