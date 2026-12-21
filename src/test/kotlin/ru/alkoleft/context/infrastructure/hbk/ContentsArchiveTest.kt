package ru.alkoleft.context.infrastructure.hbk

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.alkoleft.context.exceptions.PlatformContextLoadException
import ru.alkoleft.context.infrastructure.hbk.reader.unpackContents
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

class ContentsArchiveTest {
    private fun archive(vararg names: String): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                if (!name.endsWith("/") && name != "empty") zip.write("sky-$name".toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test fun primaryEntryCanFollowMetadata() =
        assertContentEquals("sky-0".toByteArray(), unpackContents(archive("aux", "0")))

    @Test fun singleFileWithAnotherName() =
        assertContentEquals("sky-toc".toByteArray(), unpackContents(archive("folder/", "toc")))

    private fun rejected(data: ByteArray?, limit: Int = 100) {
        val failure = assertThrows<PlatformContextLoadException> { unpackContents(data, limit) }
        assertTrue("PackBlock" in failure.message.orEmpty())
    }

    @Test fun missing() = rejected(null)
    @Test fun invalidContainer() = rejected(byteArrayOf(1, 2, 3))
    @Test fun emptyArchive() = rejected(archive())
    @Test fun emptyDocument() = rejected(archive("empty"))
    @Test fun ambiguous() = rejected(archive("one", "two"))
    @Test fun oversized() = rejected(archive("0"), 4)

    @Test fun damagedChecksum() {
        val data = archive("0")
        val offset = (0..data.size - 4).first { i ->
            data[i] == 80.toByte() && data[i + 1] == 75.toByte() &&
                data[i + 2] == 1.toByte() && data[i + 3] == 2.toByte()
        }
        data[offset + 16] = (data[offset + 16].toInt() xor 1).toByte()
        val failure = assertThrows<PlatformContextLoadException> { unpackContents(data) }
        assertTrue("CRC" in failure.message.orEmpty())
    }
}
