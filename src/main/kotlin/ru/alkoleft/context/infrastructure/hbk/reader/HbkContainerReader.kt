/*
 * Copyright (c) 2025 alkoleft. All rights reserved.
 * This file is part of the mcp-bsl-context project.
 *
 * Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */


package ru.alkoleft.context.infrastructure.hbk.reader

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path

/**
 * Plus implementation for the binary HBK directory and its linked pages.
 * See NOTICE.md for the origins of the earlier reader, which used a mapped buffer.
 */
class HbkContainerReader {
    fun readHbk(path: Path, block: EntitiesScope.() -> Unit) {
        RandomAccessFile(path.toFile(), "r").use { file ->
            val directory = ByteBuffer.wrap(file.chain(16)).order(ByteOrder.LITTLE_ENDIAN)
            require(directory.remaining() % 12 == 0) { "Invalid HBK directory size" }
            val addresses = buildMap {
                while (directory.hasRemaining()) {
                    val metadata = file.chain(directory.int)
                    val content = directory.int
                    require(directory.int == Int.MAX_VALUE) { "Malformed HBK entry" }
                    require(metadata.size >= 24 && metadata.size % 2 == 0) { "Invalid HBK name" }
                    val key = String(metadata, 20, metadata.size - 20, Charsets.UTF_16LE).trimEnd('\u0000')
                    put(key, content)
                }
            }
            EntitiesScope { key -> addresses[key]?.let { file.chain(it) } }.block()
        }
    }

    class EntitiesScope internal constructor(private val lookup: (String) -> ByteArray?) {
        fun getEntity(name: String): ByteArray? = lookup(name)
    }
}

private data class Segment(val length: Int, val capacity: Int, val next: Int)

private val frame = Regex("""\r\n([a-fA-F0-9]{8}) ([a-fA-F0-9]{8}) ([a-fA-F0-9]{8}) \r\n""")

private fun RandomAccessFile.segment(at: Int): Segment {
    require(at >= 16 && at.toLong() + 31 <= length()) { "HBK segment outside file" }
    seek(at.toLong())
    val header = ByteArray(31).also { readFully(it) }.toString(Charsets.US_ASCII)
    val fields = requireNotNull(frame.matchEntire(header)) { "Invalid HBK frame at $at" }.destructured
    val (total, capacity, next) = fields
    return Segment(total.toInt(16), capacity.toInt(16), next.toInt(16))
}

private fun RandomAccessFile.chain(first: Int): ByteArray {
    var part = segment(first)
    require(part.length.toLong() <= length()) { "Invalid HBK payload length" }
    val result = ByteArray(part.length)
    val visited = mutableSetOf(first)
    var written = 0
    while (written < result.size) {
        val count = minOf(result.size - written, part.capacity)
        require(count > 0 && count <= length() - filePointer) { "Truncated HBK segment" }
        readFully(result, written, count)
        written += count
        if (written == result.size) break
        require(part.next != Int.MAX_VALUE && visited.add(part.next)) { "Broken HBK chain" }
        part = segment(part.next)
    }
    return result
}
