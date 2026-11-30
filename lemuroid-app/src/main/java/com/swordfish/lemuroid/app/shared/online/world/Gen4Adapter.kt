package com.swordfish.lemuroid.app.shared.online.world

import com.swordfish.lemuroid.app.shared.online.world.nds.Btx
import com.swordfish.lemuroid.app.shared.online.world.nds.Narc
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

/**
 * Pokémon Platinum (Nintendo DS). Addresses come from the pret decompilation project
 * (pokeplatinum) and were checked on the US game, revision 1.
 *
 * The world is 3D: positions are in world units (16 a step, x across, z down the screen), and
 * other players are placed on screen through the game's own camera ([project]). Everything is
 * drawn on the top screen only.
 *
 * Pictures: each character is a texture sheet in data/mmodel/mmodel.narc, 32×32 frames named
 * "<name>.<n>": 1-4 facing up, 5-8 down, 9-12 left, 13-16 right (stand, step, stand, step).
 */
class Gen4Adapter(
    private val layout: Layout,
    // The characters' texture sheets, by name ("hero", "heroine"...).
    private val sheets: Map<String, Btx>,
) : WorldAdapter {
    data class Layout(
        val world: String,
        // The static pointer to the field system (null while not in the field).
        val fieldSystem: Long,
    )

    override val world: String get() = layout.world
    override val screenWidth: Int = 256
    override val screenHeight: Int = 384
    override val overlayHeight: Int = 192

    private class Camera(
        val position: FloatArray,
        val target: FloatArray,
        val up: FloatArray,
        val focal: Float,
        val aspect: Float,
        val height: Float,
    )

    @Volatile private var camera: Camera? = null

    private val pictures = ConcurrentHashMap<Int, SpriteImage>()

    private fun ram(address: Long): Long = GameMemory.SYSTEM_RAM_BASE + (address - MAIN_RAM)

    private fun pointer(
        memory: GameMemory,
        address: Long,
    ): Long? = memory.u32(ram(address))?.takeIf { it in MAIN_RAM until MAIN_RAM + MAIN_RAM_SIZE }

    private fun fx(
        memory: GameMemory,
        address: Long,
    ): Float? = memory.s32(ram(address))?.let { it / 4096f }

    override fun read(memory: GameMemory): Avatar? {
        val field = pointer(memory, layout.fieldSystem) ?: return null
        if (memory.u32(ram(field + FS_RUNNING_FIELD_MAP)) == 0L) return null
        val location = pointer(memory, field + FS_LOCATION) ?: return null
        val avatar = pointer(memory, field + FS_PLAYER_AVATAR) ?: return null
        val matrix = pointer(memory, field + FS_MAP_MATRIX) ?: return null
        val cameraAddress = pointer(memory, field + FS_CAMERA) ?: return null
        val player = pointer(memory, avatar + PA_MAP_OBJECT) ?: return null

        val mapHeader = memory.s32(ram(location)) ?: return null
        val matrixId = memory.u8(ram(matrix + MM_MATRIX_ID)) ?: return null
        val x = fx(memory, player + MO_POS) ?: return null
        val height = fx(memory, player + MO_POS + 4) ?: return null
        val z = fx(memory, player + MO_POS + 8) ?: return null
        val facing = memory.s32(ram(player + MO_FACING)) ?: return null
        val gender = memory.s32(ram(avatar + PA_GENDER)) ?: 0
        if (facing !in 0..3) return null

        camera = readCamera(memory, cameraAddress, height)

        // Between two steps the position isn't on a step's centre: show a step frame (left or
        // right foot by the step's parity).
        val inStep = ((x - 8f) % 16f != 0f) || ((z - 8f) % 16f != 0f)
        val stepParity = (((x / 16f).toInt() + (z / 16f).toInt()) and 1)
        val phase = if (!inStep) 0 else if (stepParity == 0) 1 else 3
        return Avatar(
            // The outdoors is one coordinate space (map matrix 0); each building is its own.
            map = if (matrixId == 0) "0" else "$matrixId.$mapHeader",
            x = x.toInt(),
            y = z.toInt(),
            look = Look(if (gender == 1) SPRITE_HEROINE else SPRITE_HERO, facing * 4 + phase, false),
            screenX = 0,
            screenY = 0,
            covered = (memory.u32(ram(field + FS_TASK)) ?: 0L) != 0L,
            facing = FACINGS[facing],
        )
    }

    private fun readCamera(
        memory: GameMemory,
        address: Long,
        height: Float,
    ): Camera? {
        val sin = fx(memory, address + CAM_SIN_FOV) ?: return null
        val cos = fx(memory, address + CAM_COS_FOV) ?: return null
        val aspect = fx(memory, address + CAM_ASPECT) ?: return null
        if (sin <= 0f || aspect <= 0f) return null
        fun vector(at: Long) = FloatArray(3) { fx(memory, at + it * 4L) ?: 0f }
        return Camera(vector(address + CAM_POSITION), vector(address + CAM_TARGET), vector(address + CAM_UP), cos / sin, aspect, height)
    }

    /** Where a character standing at ([x], [y]) is drawn on the game picture: its feet. */
    override fun project(
        x: Int,
        y: Int,
    ): Pair<Float, Float>? {
        val c = camera ?: return null
        val forward = normalize(sub(c.position, c.target))
        val right = normalize(cross(c.up, forward))
        val upward = cross(forward, right)
        val v = sub(floatArrayOf(x.toFloat(), c.height, y.toFloat()), c.position)
        val depth = -dot(v, forward)
        if (depth <= 1f) return null
        val sx = TOP_WIDTH / 2f + TOP_WIDTH / 2f * (c.focal / c.aspect) * dot(v, right) / depth
        val sy = TOP_HEIGHT / 2f - TOP_HEIGHT / 2f * c.focal * dot(v, upward) / depth
        return sx to sy
    }

    override fun sprite(look: Look): SpriteImage? {
        val key = (look.sprite shl 8) or look.frame
        pictures[key]?.let { return it }
        val sheet = sheets[if (look.sprite == SPRITE_HEROINE) "heroine" else "hero"] ?: return null
        val wanted = "${if (look.sprite == SPRITE_HEROINE) "heroine" else "hero"}.${look.frame + 1}"
        val index = sheet.textures.indexOfFirst { it.name == wanted }.takeIf { it >= 0 } ?: return null
        val texture = sheet.textures[index]
        val pixels = sheet.pixels(index) ?: return null
        return SpriteImage(texture.width, texture.height, pixels).also { pictures[key] = it }
    }

    companion object {
        private const val MAIN_RAM = 0x02000000L
        private const val MAIN_RAM_SIZE = 0x00400000L
        private const val TOP_WIDTH = 256f
        private const val TOP_HEIGHT = 192f

        // FieldSystem
        private const val FS_TASK = 0x10L
        private const val FS_LOCATION = 0x1CL
        private const val FS_CAMERA = 0x24L
        private const val FS_MAP_MATRIX = 0x2CL
        private const val FS_PLAYER_AVATAR = 0x3CL
        private const val FS_RUNNING_FIELD_MAP = 0x68L

        // PlayerAvatar, MapObject, MapMatrix
        private const val PA_GENDER = 0x20L
        private const val PA_MAP_OBJECT = 0x30L
        private const val MO_FACING = 0x28L
        private const val MO_POS = 0x70L
        private const val MM_MATRIX_ID = 2L

        // Camera: sinFovY, cosFovY, aspect, then lookAt position, target and up.
        private const val CAM_SIN_FOV = 0x00L
        private const val CAM_COS_FOV = 0x04L
        private const val CAM_ASPECT = 0x08L
        private const val CAM_POSITION = 0x14L
        private const val CAM_TARGET = 0x20L
        private const val CAM_UP = 0x2CL

        const val SPRITE_HERO = 0
        const val SPRITE_HEROINE = 1
        val SHEET_NAMES = listOf("hero", "heroine")
        private val FACINGS = arrayOf(Facing.UP, Facing.DOWN, Facing.LEFT, Facing.RIGHT)

        private val PLATINUM_US_1 = Layout(world = "sinnoh-pt", fieldSystem = 0x021BF680L)

        /** The layout for a DS game by its header code and revision, or null. */
        fun layoutFor(
            gameCode: String,
            revision: Int,
        ): Layout? =
            when {
                gameCode == "CPUE" && revision == 1 -> PLATINUM_US_1
                else -> null
            }

        /** The character sheets the adapter draws with, from the game's mmodel.narc. */
        fun sheets(narc: Narc): Map<String, Btx> {
            val found = HashMap<String, Btx>()
            for (i in 0 until narc.size) {
                val file = narc.file(i) ?: continue
                if (file.size < 4 || String(file, 0, 4, Charsets.US_ASCII) != "BTX0") continue
                val sheet = runCatching { Btx(file) }.getOrNull() ?: continue
                val name = sheet.textures.firstOrNull()?.name?.substringBeforeLast('.') ?: continue
                if (name in SHEET_NAMES && name !in found) found[name] = sheet
                if (found.size == SHEET_NAMES.size) break
            }
            return found
        }

        private fun sub(
            a: FloatArray,
            b: FloatArray,
        ) = FloatArray(3) { a[it] - b[it] }

        private fun dot(
            a: FloatArray,
            b: FloatArray,
        ) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

        private fun cross(
            a: FloatArray,
            b: FloatArray,
        ) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

        private fun normalize(a: FloatArray): FloatArray {
            val length = sqrt(dot(a, a)).takeIf { it > 0f } ?: 1f
            return FloatArray(3) { a[it] / length }
        }
    }
}
