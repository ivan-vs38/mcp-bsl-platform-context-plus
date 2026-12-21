package ru.alkoleft.context.infrastructure.hbk

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import ru.alkoleft.context.infrastructure.hbk.reader.HbkContainerReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path

class SyntheticContainerTest {
    @TempDir lateinit var dir: Path

    private fun sample(next: Int = 210, size: Int = 6): Path {
        val data = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN)
        fun page(at: Int, length: Int, capacity: Int, link: Int = Int.MAX_VALUE) {
            data.position(at)
            data.put("\r\n%08x %08x %08x \r\n".format(length, capacity, link).toByteArray())
        }
        page(16, 12, 12)
        data.putInt(64).putInt(150).putInt(Int.MAX_VALUE)
        page(64, 32, 32)
        data.put(ByteArray(20)).put("Луна".toByteArray(Charsets.UTF_16LE)).putInt(0)
        page(150, size, 2, next)
        data.put("ab".toByteArray())
        page(210, 0, 4)
        data.put("cdef".toByteArray())
        return dir.resolve("sample.bin").toFile().apply { writeBytes(data.array()) }.toPath()
    }

    @Test fun followsNonAdjacentPages() {
        HbkContainerReader().readHbk(sample()) {
            assertEquals("abcdef", getEntity("Луна")!!.decodeToString())
            assertNull(getEntity("Марс"))
        }
    }

    private fun rejected(path: Path) {
        assertThrows<IllegalArgumentException> {
            HbkContainerReader().readHbk(path) { getEntity("Луна") }
        }
    }

    @Test fun cycle() = rejected(sample(next = 150))
    @Test fun missingPage() = rejected(sample(next = Int.MAX_VALUE))
    @Test fun outsideFile() = rejected(sample(next = 900))
    @Test fun excessiveLength() = rejected(sample(size = 1024))
}
