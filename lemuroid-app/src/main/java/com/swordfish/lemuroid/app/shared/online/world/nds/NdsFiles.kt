package com.swordfish.lemuroid.app.shared.online.world.nds

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads [length] bytes at [offset] of a DS ROM file (they are too big to load whole). */
fun interface NdsSource {
    fun read(
        offset: Long,
        length: Int,
    ): ByteArray?
}

/**
 * A DS ROM's header and its file system (the name table and the allocation table), to fetch
 * single files such as "data/mmodel/mmodel.narc".
 */
class NdsRom private constructor(
    private val source: NdsSource,
    val gameCode: String,
    val revision: Int,
    private val fnt: ByteBuffer,
    private val fat: ByteBuffer,
) {
    /** The bytes of the file at [path], or null when the ROM has no such file. */
    fun file(path: String): ByteArray? {
        val id = fileId(path) ?: return null
        if ((id + 1) * 8 > fat.capacity()) return null
        val start = fat.getInt(id * 8).toLong() and 0xFFFFFFFFL
        val end = fat.getInt(id * 8 + 4).toLong() and 0xFFFFFFFFL
        if (end < start || end - start > MAX_FILE) return null
        return source.read(start, (end - start).toInt())
    }

    private fun fileId(path: String): Int? {
        var directory = 0
        val parts = path.trim('/').split('/')
        for ((index, part) in parts.withIndex()) {
            val entry = directory * 8
            if (entry + 8 > fnt.capacity()) return null
            var offset = fnt.getInt(entry)
            var fileId = fnt.getShort(entry + 4).toInt() and 0xFFFF
            var found: Int? = null
            while (offset < fnt.capacity()) {
                val type = fnt.get(offset).toInt() and 0xFF
                offset++
                if (type == 0) break
                val length = type and 0x7F
                if (offset + length > fnt.capacity()) return null
                val name = String(ByteArray(length) { fnt.get(offset + it) }, Charsets.ISO_8859_1)
                offset += length
                if (type and 0x80 != 0) {
                    val subdirectory = (fnt.getShort(offset).toInt() and 0xFFFF) and 0x0FFF
                    offset += 2
                    if (name == part && index < parts.size - 1) found = subdirectory
                } else {
                    if (name == part && index == parts.size - 1) return fileId
                    fileId++
                }
            }
            directory = found ?: return null
        }
        return null
    }

    companion object {
        private const val MAX_FILE = 32L * 1024 * 1024

        fun open(source: NdsSource): NdsRom? {
            val header = source.read(0, 0x200)?.let { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN) } ?: return null
            val gameCode = String(ByteArray(4) { header.get(0x0C + it) }, Charsets.US_ASCII)
            val revision = header.get(0x1E).toInt() and 0xFF
            val fntOffset = header.getInt(0x40).toLong() and 0xFFFFFFFFL
            val fntSize = header.getInt(0x44)
            val fatOffset = header.getInt(0x48).toLong() and 0xFFFFFFFFL
            val fatSize = header.getInt(0x4C)
            if (fntSize !in 8..(4 * 1024 * 1024) || fatSize !in 8..(4 * 1024 * 1024)) return null
            val fnt = source.read(fntOffset, fntSize) ?: return null
            val fat = source.read(fatOffset, fatSize) ?: return null
            return NdsRom(
                source,
                gameCode,
                revision,
                ByteBuffer.wrap(fnt).order(ByteOrder.LITTLE_ENDIAN),
                ByteBuffer.wrap(fat).order(ByteOrder.LITTLE_ENDIAN),
            )
        }
    }
}

/** A NARC archive: numbered files packed together. */
class Narc(private val data: ByteArray) {
    private val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
    private val entries: List<Pair<Int, Int>>
    private val base: Int

    init {
        require(data.size > 0x20 && String(data, 0, 4, Charsets.US_ASCII) == "NARC")
        var offset = buffer.getShort(0x0C).toInt() and 0xFFFF
        require(String(data, offset, 4, Charsets.US_ASCII) == "BTAF")
        val size = buffer.getInt(offset + 4)
        val count = buffer.getInt(offset + 8)
        entries = (0 until count).map { buffer.getInt(offset + 12 + it * 8) to buffer.getInt(offset + 16 + it * 8) }
        offset += size
        require(String(data, offset, 4, Charsets.US_ASCII) == "BTNF")
        offset += buffer.getInt(offset + 4)
        require(String(data, offset, 4, Charsets.US_ASCII) == "GMIF")
        base = offset + 8
    }

    val size: Int get() = entries.size

    fun file(index: Int): ByteArray? {
        val (start, end) = entries.getOrNull(index) ?: return null
        if (start < 0 || end < start || base + end > data.size) return null
        return data.copyOfRange(base + start, base + end)
    }
}

/** The textures and palettes of a BTX0 file (the DS's 3D texture format). */
class Btx(private val data: ByteArray) {
    class Texture(val name: String, val offset: Int, val width: Int, val height: Int, val format: Int, val color0Transparent: Boolean)

    private val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
    private val tex: Int
    private val texData: Int
    private val palData: Int
    val textures: List<Texture>
    private val palettes: List<Int>

    init {
        require(data.size > 0x20 && String(data, 0, 4, Charsets.US_ASCII) in setOf("BTX0", "BMD0"))
        val blocks = buffer.getShort(0x0E).toInt() and 0xFFFF
        var found = -1
        for (i in 0 until blocks) {
            val offset = buffer.getInt(0x10 + i * 4)
            if (offset in 0 until data.size - 4 && String(data, offset, 4, Charsets.US_ASCII) == "TEX0") found = offset
        }
        require(found >= 0)
        tex = found
        val texInfo = buffer.getShort(tex + 0x0E).toInt() and 0xFFFF
        texData = buffer.getInt(tex + 0x14)
        val palInfo = buffer.getInt(tex + 0x34)
        palData = buffer.getInt(tex + 0x38)
        textures =
            names(tex + texInfo).map { (name, entry) ->
                val params = buffer.getShort(entry + 2).toInt() and 0xFFFF
                Texture(
                    name,
                    (buffer.getShort(entry).toInt() and 0xFFFF) shl 3,
                    8 shl ((params shr 4) and 7),
                    8 shl ((params shr 7) and 7),
                    (params shr 10) and 7,
                    (params shr 13) and 1 == 1,
                )
            }
        palettes = names(tex + palInfo).map { (_, entry) -> (buffer.getShort(entry).toInt() and 0xFFFF) shl 3 }
    }

    // A 3D name dictionary: (name, entry offset) pairs.
    private fun names(offset: Int): List<Pair<String, Int>> {
        val count = data[offset + 1].toInt() and 0xFF
        val list = offset + 4 + 8 + count * 4
        val unit = buffer.getShort(list).toInt() and 0xFFFF
        val entries = list + 4
        val nameTable = entries + unit * count
        return (0 until count).map { i ->
            val raw = data.copyOfRange(nameTable + i * 16, nameTable + i * 16 + 16)
            String(raw, Charsets.ISO_8859_1).substringBefore('\u0000') to entries + i * unit
        }
    }

    /** ARGB pixels of texture [index] with palette [palette], or null for formats not handled. */
    fun pixels(
        index: Int,
        palette: Int = 0,
    ): IntArray? {
        val texture = textures.getOrNull(index) ?: return null
        val bits =
            when (texture.format) {
                2 -> 2
                3 -> 4
                4 -> 8
                else -> return null
            }
        val colors = 1 shl bits
        val paletteStart = tex + palData + (palettes.getOrNull(palette) ?: return null)
        val argb =
            IntArray(colors) { i ->
                val at = paletteStart + i * 2
                if (at + 1 >= data.size) 0 else bgr555(buffer.getShort(at).toInt() and 0xFFFF)
            }
        val start = tex + texData + texture.offset
        val count = texture.width * texture.height
        if (start + count * bits / 8 > data.size) return null
        return IntArray(count) { i ->
            val value =
                when (bits) {
                    8 -> data[start + i].toInt() and 0xFF
                    4 -> (data[start + i / 2].toInt() shr (4 * (i % 2))) and 0x0F
                    else -> (data[start + i / 4].toInt() shr (2 * (i % 4))) and 0x03
                }
            if (value == 0 && texture.color0Transparent) 0 else argb[value]
        }
    }

    private fun bgr555(color: Int): Int {
        val r = (color and 31) * 255 / 31
        val g = ((color shr 5) and 31) * 255 / 31
        val b = ((color shr 10) and 31) * 255 / 31
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
