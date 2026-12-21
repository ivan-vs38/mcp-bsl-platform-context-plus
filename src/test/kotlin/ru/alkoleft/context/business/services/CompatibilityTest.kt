package ru.alkoleft.context.business.services

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import ru.alkoleft.context.business.entities.ApiStatus

class CompatibilityTest {
    private fun check(mode: String?, availability: String? = "Сервер.", extra: String = "", note: String = "") =
        Compatibility.evaluate(ApiStatus(since="Доступен, начиная с версии 8.3.10" + extra,
            availability=availability), note, "", "Сервер", mode, null, "8.3.27.1000").substringBefore(" |")
    @Test fun numericOrder() = assertEquals("REVIEW", check("Version8_3_9"))
    @Test fun unknownMode() = assertEquals("REVIEW", check(null))
    @Test fun disabled() = assertEquals("OK", check("DontUse"))
    @Test fun missingContextData() = assertEquals("REVIEW", check("8.3.10", null))
    @Test fun mobileIsDifferent() = assertEquals("BLOCK", check("8.3.10", "Мобильное приложение (сервер)."))
    @Test fun explicitMinimum() = assertEquals("BLOCK", check("8.3.10", extra=" (в режиме совместимости с версией 8.3.12 и последующими)."))
    @Test fun inclusiveBoundary() = assertEquals("WARN", check("8.3.10", note="В режиме совместимости Версия8_3_10 и ниже другое поведение."))
    @Test fun aboveBoundary() = assertEquals("OK", check("8.3.11", note="В режиме совместимости Версия8_3_10 и ниже другое поведение."))
}
