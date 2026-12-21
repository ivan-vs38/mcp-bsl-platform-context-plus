package ru.alkoleft.context.infrastructure.hbk

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.alkoleft.context.exceptions.PlatformContextLoadException
import ru.alkoleft.context.infrastructure.hbk.models.DoubleLanguageString
import ru.alkoleft.context.infrastructure.hbk.models.Page
import kotlin.test.assertEquals

class ContentsRoutingTest {
    private fun node(path: String, label: String = "", vararg nested: Page) =
        Page(DoubleLanguageString("", label), path, nested.toMutableList())

    @Test fun exactGlobalFileAndLocalizedEnums() {
        val global = node("/objects/Global context.html")
        val sibling = node("/objects/Global context.html.extra")
        val colors = node("catalog1.html", "Системные перечисления")
        val roots = Contents.roots(listOf(colors, sibling, global))
        assertEquals(global, roots.globalContext)
        assertEquals(listOf(colors), roots.enums)
        assertEquals(listOf(sibling), roots.types)
    }

    @Test fun duplicateGlobal() {
        assertThrows<PlatformContextLoadException> {
            Contents.roots(List(2) { node("Global context.html") })
        }
    }

    @Test fun nestedGroupsPreserveOrderAndOwnership() {
        val first = node("/objects/alpha.html", "", node("methods/hidden.html"))
        val second = node("/objects/catalog2.html.copy")
        val parent = node("", "", node("/catalog1.html", "", node("", "", first)), second)
        assertEquals(listOf(first, second), Contents.documents(parent).toList())
    }

    @Test fun querySchemaIsNotAnApiType() {
        val star = node("/objects/star.html")
        val group = node("", "", node("/tables/star.html"), star)
        assertEquals(listOf(star), Contents.apiPages(group).toList())
    }

    @Test fun numberedGroupsBelongToTheirSection() {
        assertEquals(Section.METHOD, Section.of(node("methods/catalog11/catalog3/light.html")))
        assertEquals(Section.EVENT, Section.of(node("events/catalog18/flash.html")))
        assertEquals(null, Section.of(node("methods/catalogExtra/other.html")))
    }

    @Test fun deeplyNestedCatalog() {
        var item = node("star.html")
        repeat(10000) { item = node("", "", item) }
        assertEquals("star.html", Contents.documents(item).single().htmlPath)
    }

    @Test fun routesByDirectoryAndRecordsTemplatesSeparately() {
        val removed = mutableListOf<Page>()
        val dynamic = node("properties/t.html", "<Луч>")
        val owner = node("planet.html", "", node("", "Любая группа",
            node("properties/p.html"), dynamic, node("methods/m.html"),
            node("events/e.html"), node("ctors/c.html"), node("methods/other/x.html")))
        val groups = Contents.members(owner) { removed.add(it) }
        assertEquals(listOf(dynamic), removed)
        assertEquals(Section.entries.toSet(), groups.keys)
        assertEquals("properties/p.html", groups.getValue(Section.PROPERTY).single().htmlPath)
        assertEquals("methods/m.html", groups.getValue(Section.METHOD).single().htmlPath)
    }
}
