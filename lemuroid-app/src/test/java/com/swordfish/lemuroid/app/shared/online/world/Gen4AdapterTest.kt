package com.swordfish.lemuroid.app.shared.online.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Platinum (US, rev 1) read from real memory: PLATINUM_ROM is the game, WORLD_E2E/platinum
 * holds main RAM dumps and screenshots taken in a desktop emulator. Skipped without them.
 */
class Gen4AdapterTest {
    private fun adapter(): Gen4Adapter? {
        val rom = System.getenv("PLATINUM_ROM")?.let(::File)?.takeIf { it.exists() } ?: return null
        return RandomAccessFile(rom, "r").use { WorldAdapters.forDs(it.channel) } as Gen4Adapter?
    }

    private fun memory(file: File) =
        GameMemory(listOf(GameMemory.Region(GameMemory.SYSTEM_RAM_BASE, ByteBuffer.wrap(file.readBytes()))))

    private fun folder() = System.getenv("WORLD_E2E")?.let { File(it, "platinum") }?.takeIf { it.isDirectory }

    @Test
    fun `the player in the bedroom, projected onto their own feet`() {
        val adapter = adapter()
        val folder = folder()
        assumeTrue(adapter != null && folder != null)
        val avatar = adapter!!.read(memory(File(folder, "pt-bedroom.ram")))
        assertNotNull(avatar)
        avatar!!
        assertTrue("indoors: ${avatar.map}", avatar.map != "0")
        assertEquals(8, avatar.x % 16)
        assertEquals(8, avatar.y % 16)
        // Our own feet: the middle of the top screen, a little below the centre.
        val (x, y) = adapter.project(avatar.x, avatar.y)!!
        assertTrue("x $x", abs(x - 128f) < 2f)
        assertTrue("y $y", y in 90f..110f)
        val sprite = adapter.sprite(avatar.look)
        assertNotNull(sprite)
        assertEquals(32, sprite!!.width)

        // For a picture to look at: where someone one step right, one up, and two left one
        // down would stand, and the sprite drawn there (composited by a script).
        System.getenv("WORLD_E2E_OUT")?.let { out ->
            val look = Look(Gen4Adapter.SPRITE_HEROINE, 4, false)
            val picture = adapter.sprite(look)!!
            val lines =
                listOf(16 to 0, 0 to -16, -32 to 16).map { (dx, dy) ->
                    val (fx, fy) = adapter.project(avatar.x + dx, avatar.y + dy)!!
                    "$fx $fy"
                }
            File(out).mkdirs()
            File(out, "spots.txt").writeText(lines.joinToString("\n"))
            val bytes = ByteBuffer.allocate(picture.pixels.size * 4)
            picture.pixels.forEach { bytes.putInt(it) }
            File(out, "sprite.argb").writeBytes(bytes.array())
        }
    }

    @Test
    fun `walking shows a step frame`() {
        val adapter = adapter()
        val folder = folder()
        assumeTrue(adapter != null && folder != null && File(folder, "pt-walk.ram").exists())
        val avatar = adapter!!.read(memory(File(folder, "pt-walk.ram")))!!
        assertEquals(Facing.DOWN, avatar.facing)
        assertTrue(avatar.look.frame in 4..7)
    }
}
