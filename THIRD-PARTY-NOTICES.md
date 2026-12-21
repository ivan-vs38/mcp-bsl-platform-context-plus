# Условия распространения Standard 0.4.0-beta.1

MIT относится к коду проекта. Сохраняйте LICENSE, NOTICE.md и дерево licenses вместе с поставкой. Внутри исполняемого JAR они находятся в META-INF. Вложенные библиотеки сохранены побайтно. [Реестр](DEPENDENCIES.md) связывает их с декларациями издателей. Уведомления из архивов продублированы в licenses/third-party.

* Spring Boot Loader 3.5.3 и компоненты Apache-2.0 используют текст Apache-2.0.txt. Сохранены уведомления загрузчика и Netty. [Дополнительные уведомления Netty](https://github.com/netty/netty/tree/netty-4.1.122.Final/license) относятся к отдельным частям проекта.
* Для Logback 1.5.18 выбран EPL-1.0, для Jakarta Annotation API 2.1.1 выбран EPL-2.0. См. EPL-1.0.txt, logback-1.5.18-LICENSE.txt и файлы jakarta.annotation-api в licenses/third-party. [Получение исходников](SOURCES.md).
* SLF4J и jul-to-slf4j 2.0.17 поставляются по MIT с уведомлениями в архивах. Для mcp и mcp-spring-webflux 0.10.0 действует [MIT Java SDK](https://github.com/modelcontextprotocol/java-sdk/blob/v0.10.0/LICENSE).
* Для reactive-streams 1.0.4 действует [MIT-0](https://spdx.org/licenses/MIT-0.html). LatencyUtils 2.0.3 распространяется по [CC0](https://creativecommons.org/publicdomain/zero/1.0/legalcode). У HdrHistogram 2.2.2 сохранены декларация CC0 и альтернативный текст BSD-2-Clause.

Each contributor disclaims, to the extent permitted by applicable law, all express and implied warranties, including title, non-infringement, merchantability and fitness for a particular purpose, and all liability for direct, indirect, special, incidental or consequential damages, including lost profits. Nothing in this distribution limits rights to the source under the applicable Eclipse Public License.

В licenses/third-party сохранены MCP-LICENSE.txt, MIT-0.txt, CC0-1.0.txt и все указанные в NOTICE дополнительные тексты Netty с префиксом netty-. Тексты для ASM, CGLIB и Objenesis включены в лицензию Spring Core, для FastDoubleParser сохранены файлы из Jackson Core.
