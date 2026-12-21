package com.swordfish.lemuroid.app.mobile.feature.game

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.swordfish.touchinput.radial.settings.TouchControllerID
import gg.padkit.PadKitScope
import gg.padkit.controls.ControlButton
import gg.padkit.controls.ControlCross
import gg.padkit.ids.Id

/**
 * The outlined, console-style keys of the Game Boy pad, for every other console: each console gets
 * the keys its own controller has, in the same places as on that controller, and one direction
 * control (the D-pad). On consoles whose games move with a stick (PSP, PlayStation, N64, arcade, DOS)
 * the D-pad steers the stick too, so there is never a second direction control on screen.
 */

/** A PlayStation face symbol, drawn as an outline. */
enum class KeyGlyph { TRIANGLE, CIRCLE, CROSS, SQUARE }

/** One key: what it sends and what it shows. */
data class PadKey(
    val keyCode: Int,
    val label: String = "",
    val glyph: KeyGlyph? = null,
)

/** How the main action keys are arranged. */
enum class FaceLayout {
    // One key (Atari).
    SINGLE,

    // Two keys in a row, the second on the right (B A, 1 2).
    PAIR,

    // Three keys in a row (Genesis A B C).
    ROW,

    // Four keys: top, left, right, bottom (SNES, PlayStation).
    DIAMOND,

    // Two rows of three (Genesis 6 buttons, arcade fighters): top row, then bottom row.
    GRID,

    // N64: B and A, with the four C keys up and to the right.
    N64,
}

data class ConsolePadSpec(
    val name: String,
    val face: List<PadKey>,
    val faceLayout: FaceLayout,
    val shoulderLeft: PadKey? = null,
    val shoulderRight: PadKey? = null,
    // Small keys under the shoulders (L2, R2, Z...).
    val extraLeft: List<PadKey> = emptyList(),
    val extraRight: List<PadKey> = emptyList(),
    // Small keys in the middle (Select, Start, Coin...).
    val center: List<PadKey> = emptyList(),
    val direction: Int = ComposeTouchLayouts.MOTION_SOURCE_DPAD,
    // Game picture shape and size, for the layout.
    val aspect: Float = 4f / 3f,
    val nativeWidth: Int = 320,
    val nativeHeight: Int = 240,
)

private fun key(code: Int, label: String = "") = PadKey(code, label)

private val SELECT = key(KeyEvent.KEYCODE_BUTTON_SELECT, "SELECT")
private val START = key(KeyEvent.KEYCODE_BUTTON_START, "START")
private val L = key(KeyEvent.KEYCODE_BUTTON_L1, "L")
private val R = key(KeyEvent.KEYCODE_BUTTON_R1, "R")

// PlayStation: triangle top, square left, circle right, cross bottom (keys as the old pad sent them).
private val PLAYSTATION_FACE =
    listOf(
        PadKey(KeyEvent.KEYCODE_BUTTON_X, glyph = KeyGlyph.TRIANGLE),
        PadKey(KeyEvent.KEYCODE_BUTTON_Y, glyph = KeyGlyph.SQUARE),
        PadKey(KeyEvent.KEYCODE_BUTTON_A, glyph = KeyGlyph.CIRCLE),
        PadKey(KeyEvent.KEYCODE_BUTTON_B, glyph = KeyGlyph.CROSS),
    )

/** The pad for a console, or null when it keeps its own (GB, GBA, DS and 3DS have theirs already). */
fun consolePadSpec(id: TouchControllerID): ConsolePadSpec? =
    when (id) {
        TouchControllerID.PSP ->
            ConsolePadSpec(
                name = "PSP",
                face = PLAYSTATION_FACE,
                faceLayout = FaceLayout.DIAMOND,
                shoulderLeft = L,
                shoulderRight = R,
                center = listOf(SELECT, START),
                direction = ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK,
                aspect = 480f / 272f,
                nativeWidth = 480,
                nativeHeight = 272,
            )
        TouchControllerID.PSX, TouchControllerID.PSX_DUALSHOCK ->
            ConsolePadSpec(
                name = "PlayStation",
                face = PLAYSTATION_FACE,
                faceLayout = FaceLayout.DIAMOND,
                shoulderLeft = key(KeyEvent.KEYCODE_BUTTON_L1, "L1"),
                shoulderRight = key(KeyEvent.KEYCODE_BUTTON_R1, "R1"),
                extraLeft = listOf(key(KeyEvent.KEYCODE_BUTTON_L2, "L2")),
                extraRight = listOf(key(KeyEvent.KEYCODE_BUTTON_R2, "R2")),
                center = listOf(SELECT, START),
                direction =
                    if (id == TouchControllerID.PSX_DUALSHOCK) {
                        ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK
                    } else {
                        ComposeTouchLayouts.MOTION_SOURCE_DPAD
                    },
            )
        TouchControllerID.N64 ->
            ConsolePadSpec(
                name = "N64",
                // B, A (keys as the old pad sent them).
                face = listOf(key(KeyEvent.KEYCODE_BUTTON_Y, "B"), key(KeyEvent.KEYCODE_BUTTON_B, "A")),
                faceLayout = FaceLayout.N64,
                // Z is the trigger games use all the time, so it gets the big left key; L is rarely used.
                shoulderLeft = key(KeyEvent.KEYCODE_BUTTON_L2, "Z"),
                shoulderRight = R,
                extraLeft = listOf(L),
                center = listOf(START),
                direction = ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK,
            )
        TouchControllerID.SNES ->
            ConsolePadSpec(
                name = "SNES",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_X, "X"),
                        key(KeyEvent.KEYCODE_BUTTON_Y, "Y"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "A"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "B"),
                    ),
                faceLayout = FaceLayout.DIAMOND,
                shoulderLeft = L,
                shoulderRight = R,
                center = listOf(SELECT, START),
                aspect = 4f / 3f,
                nativeWidth = 256,
                nativeHeight = 224,
            )
        TouchControllerID.NES ->
            pair("NES", "B", "A", center = listOf(SELECT, START), nativeWidth = 256, nativeHeight = 240)
        TouchControllerID.SMS -> pair("Master System", "1", "2", center = listOf(START), nativeWidth = 256, nativeHeight = 192)
        TouchControllerID.GG ->
            pair("Game Gear", "1", "2", center = listOf(START), aspect = 10f / 9f, nativeWidth = 160, nativeHeight = 144)
        TouchControllerID.PCE -> pair("PC Engine", "II", "I", center = listOf(SELECT, key(KeyEvent.KEYCODE_BUTTON_START, "RUN")), nativeWidth = 256, nativeHeight = 224)
        TouchControllerID.ATARI7800 -> pair("Atari 7800", "1", "2", center = listOf(SELECT, START), nativeWidth = 320, nativeHeight = 240)
        TouchControllerID.NGP ->
            pair("Neo Geo Pocket", "A", "B", center = listOf(key(KeyEvent.KEYCODE_BUTTON_START, "OPTION")), aspect = 160f / 152f, nativeWidth = 160, nativeHeight = 152)
        TouchControllerID.LYNX ->
            pair(
                "Lynx",
                "B",
                "A",
                center = listOf(key(KeyEvent.KEYCODE_BUTTON_L1, "OPT 1"), key(KeyEvent.KEYCODE_BUTTON_R1, "OPT 2"), START),
                aspect = 160f / 102f,
                nativeWidth = 160,
                nativeHeight = 102,
            )
        TouchControllerID.WS_PORTRAIT, TouchControllerID.WS_LANDSCAPE ->
            ConsolePadSpec(
                name = "WonderSwan",
                face =
                    if (id == TouchControllerID.WS_LANDSCAPE) {
                        // The second key pad (Y1-Y4 on the console) as a diamond; B and A below it.
                        listOf(
                            key(KeyEvent.KEYCODE_BUTTON_Y, "X1"),
                            key(KeyEvent.KEYCODE_BUTTON_B, "X4"),
                            key(KeyEvent.KEYCODE_BUTTON_X, "X2"),
                            key(KeyEvent.KEYCODE_BUTTON_A, "X3"),
                        )
                    } else {
                        listOf(key(KeyEvent.KEYCODE_BUTTON_B, "B"), key(KeyEvent.KEYCODE_BUTTON_A, "A"))
                    },
                faceLayout = if (id == TouchControllerID.WS_LANDSCAPE) FaceLayout.DIAMOND else FaceLayout.PAIR,
                center = listOf(START),
                aspect = 224f / 144f,
                nativeWidth = 224,
                nativeHeight = 144,
            )
        TouchControllerID.GENESIS_3 ->
            ConsolePadSpec(
                name = "Genesis",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_Y, "A"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "B"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "C"),
                    ),
                faceLayout = FaceLayout.ROW,
                center = listOf(key(KeyEvent.KEYCODE_BUTTON_SELECT, "MODE"), START),
            )
        TouchControllerID.GENESIS_6 ->
            ConsolePadSpec(
                name = "Genesis",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_L1, "X"),
                        key(KeyEvent.KEYCODE_BUTTON_X, "Y"),
                        key(KeyEvent.KEYCODE_BUTTON_R1, "Z"),
                        key(KeyEvent.KEYCODE_BUTTON_Y, "A"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "B"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "C"),
                    ),
                faceLayout = FaceLayout.GRID,
                center = listOf(key(KeyEvent.KEYCODE_BUTTON_SELECT, "MODE"), START),
            )
        TouchControllerID.ARCADE_4 ->
            ConsolePadSpec(
                name = "Arcade",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_X, "4"),
                        key(KeyEvent.KEYCODE_BUTTON_Y, "3"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "2"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "1"),
                    ),
                faceLayout = FaceLayout.DIAMOND,
                center = listOf(key(KeyEvent.KEYCODE_BUTTON_SELECT, "COIN"), START),
                direction = ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK,
            )
        TouchControllerID.ARCADE_6 ->
            ConsolePadSpec(
                name = "Arcade",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_Y, "3"),
                        key(KeyEvent.KEYCODE_BUTTON_X, "4"),
                        key(KeyEvent.KEYCODE_BUTTON_L1, "5"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "1"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "2"),
                        key(KeyEvent.KEYCODE_BUTTON_R1, "6"),
                    ),
                faceLayout = FaceLayout.GRID,
                center = listOf(key(KeyEvent.KEYCODE_BUTTON_SELECT, "COIN"), START),
                direction = ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK,
            )
        TouchControllerID.ATARI2600 ->
            ConsolePadSpec(
                name = "Atari 2600",
                face = listOf(key(KeyEvent.KEYCODE_BUTTON_B, "FIRE")),
                faceLayout = FaceLayout.SINGLE,
                extraLeft = listOf(key(KeyEvent.KEYCODE_BUTTON_L1, "DIFF A"), key(KeyEvent.KEYCODE_BUTTON_L2, "DIFF B")),
                center = listOf(SELECT, key(KeyEvent.KEYCODE_BUTTON_START, "RESET")),
                nativeWidth = 160,
                nativeHeight = 210,
            )
        TouchControllerID.DOS ->
            ConsolePadSpec(
                name = "DOS",
                face =
                    listOf(
                        key(KeyEvent.KEYCODE_BUTTON_X, "X"),
                        key(KeyEvent.KEYCODE_BUTTON_Y, "Y"),
                        key(KeyEvent.KEYCODE_BUTTON_A, "A"),
                        key(KeyEvent.KEYCODE_BUTTON_B, "B"),
                    ),
                faceLayout = FaceLayout.DIAMOND,
                shoulderLeft = key(KeyEvent.KEYCODE_BUTTON_L1, "L1"),
                shoulderRight = key(KeyEvent.KEYCODE_BUTTON_R1, "R1"),
                extraLeft = listOf(key(KeyEvent.KEYCODE_BUTTON_L2, "L2"), key(KeyEvent.KEYCODE_BUTTON_THUMBL, "KEYS")),
                extraRight = listOf(key(KeyEvent.KEYCODE_BUTTON_R2, "R2")),
                center = listOf(SELECT, START),
                direction = ComposeTouchLayouts.MOTION_SOURCE_DPAD_AND_LEFT_STICK,
                nativeWidth = 320,
                nativeHeight = 200,
            )
        else -> null
    }

private fun pair(
    name: String,
    left: String,
    right: String,
    center: List<PadKey>,
    aspect: Float = 4f / 3f,
    nativeWidth: Int,
    nativeHeight: Int,
) = ConsolePadSpec(
    name = name,
    face = listOf(key(KeyEvent.KEYCODE_BUTTON_B, left), key(KeyEvent.KEYCODE_BUTTON_A, right)),
    faceLayout = FaceLayout.PAIR,
    center = center,
    aspect = aspect,
    nativeWidth = nativeWidth,
    nativeHeight = nativeHeight,
)

// ---------------------------------------------------------------------------------------------
// Layouts

private val FACE_STEP = 62.dp
private val C_CROSS = 104.dp
private val ROW_HEIGHT = PILL_KEY.height

private fun faceSize(layout: FaceLayout): DpSize =
    when (layout) {
        FaceLayout.SINGLE -> DpSize(ROUND_KEY * 1.4f, ROUND_KEY * 1.4f)
        FaceLayout.PAIR -> DpSize(ROUND_KEY + 82.dp, ROUND_KEY + 22.dp)
        FaceLayout.ROW -> DpSize(ROUND_KEY + FACE_STEP * 2, ROUND_KEY + 22.dp)
        FaceLayout.DIAMOND -> DpSize(DIAMOND, DIAMOND)
        FaceLayout.GRID -> DpSize(ROUND_KEY + FACE_STEP * 2, ROUND_KEY + FACE_STEP)
        FaceLayout.N64 -> DpSize(184.dp, 172.dp)
    }

/** Portrait: shoulders and menu on top, small keys under them, D-pad and action keys low. */
@Composable
internal fun PadKitScope.ConsolePortraitControls(
    modifier: Modifier,
    scale: Float,
    spec: ConsolePadSpec,
) {
    val face = faceSize(spec.faceLayout)
    BoxWithConstraints(modifier = modifier) {
        // On narrow phones everything shrinks so the D-pad and the action keys never touch.
        val s = minOf(scale, maxWidth / (CROSS + face.width + 16.dp))
        val top = SHOULDER_KEY.height + 4.dp
        val height = maxOf(top + ROW_HEIGHT + 8.dp + face.height, 260.dp)
        Box(modifier = Modifier.fillMaxWidth().height(height * s)) {
            MenuButton(Modifier.align(Alignment.TopCenter), s)
            spec.shoulderLeft?.let { ShoulderButton(Modifier.align(Alignment.TopStart).offset((-3).dp * s, 4.5.dp * s), it.keyCode, it.label, true, s) }
            spec.shoulderRight?.let { ShoulderButton(Modifier.align(Alignment.TopEnd).offset(3.dp * s, 4.5.dp * s), it.keyCode, it.label, false, s) }
            TagRow(Modifier.align(Alignment.TopStart).offset(y = top * s), spec.extraLeft, s)
            TagRow(Modifier.align(Alignment.TopEnd).offset(y = top * s), spec.extraRight, s)
            TagRow(Modifier.align(Alignment.TopCenter).offset(y = top * s), spec.center, s)
            DPad(Modifier.align(Alignment.BottomStart).offset(x = (-3).dp * s), s, spec.direction)
            FaceKeys(Modifier.align(Alignment.BottomEnd).offset(x = 1.dp * s), spec, s)
        }
    }
}

/** Landscape: shoulders in the top corners; D-pad low left, action keys low right, small keys above them. */
@Composable
internal fun PadKitScope.ConsoleLandscapeControls(
    modifier: Modifier,
    scale: Float,
    spec: ConsolePadSpec,
) {
    val face = faceSize(spec.faceLayout)
    BoxWithConstraints(modifier = modifier) {
        val rows = { keys: List<PadKey> -> if (keys.isEmpty()) 0.dp else ROW_HEIGHT + 6.dp }
        val leftColumn = SHOULDER_KEY.height + rows(spec.extraLeft) + CROSS
        val rightColumn = SHOULDER_KEY.height + rows(spec.extraRight) + rows(spec.center) + face.height
        val underShoulder = (SHOULDER_KEY.height - 2.dp)
        val fit = minOf(1f, maxHeight / (maxOf(leftColumn, rightColumn) * scale))
        val s = scale * fit
        spec.shoulderLeft?.let { ShoulderButton(Modifier.align(Alignment.TopStart).offset((-3).dp * s, (-3.5).dp * s), it.keyCode, it.label, true, s) }
        spec.shoulderRight?.let { ShoulderButton(Modifier.align(Alignment.TopEnd).offset(3.dp * s, (-3.5).dp * s), it.keyCode, it.label, false, s) }
        MenuButton(Modifier.align(Alignment.TopCenter).offset(y = (-9).dp * s), s)
        // L2, R2...: right under their shoulder key.
        TagRow(Modifier.align(Alignment.TopStart).offset(y = underShoulder * s), spec.extraLeft, s)
        TagRow(Modifier.align(Alignment.TopEnd).offset(y = underShoulder * s), spec.extraRight, s)
        DPad(Modifier.align(Alignment.BottomStart).offset((-3).dp * s, 2.dp * s), s, spec.direction)
        // The small keys sit centered over the action keys, never past the screen edge.
        TagRow(Modifier.align(Alignment.BottomEnd).offset(y = -(face.height + 6.dp) * s), spec.center, s, centerWithin = face.width)
        FaceKeys(Modifier.align(Alignment.BottomEnd).offset(1.dp * s, 1.dp * s), spec, s)
    }
}

/** Small labeled keys in a row. [centerWithin]: centered over that width at the end. */
@Composable
private fun PadKitScope.TagRow(
    modifier: Modifier,
    keys: List<PadKey>,
    scale: Float,
    centerWithin: Dp? = null,
) {
    if (keys.isEmpty()) return
    val widths = keys.map { tagWidth(it.label) }
    val gap = 4.dp
    val total = widths.fold(0.dp) { a, b -> a + b } + gap * (keys.size - 1)
    // Placed at the end: move left to center over [centerWithin], but not right of the end.
    val shift = if (centerWithin != null) -((centerWithin - total) / 2).coerceAtLeast(0.dp) else 0.dp
    Box(modifier = modifier.offset(x = shift * scale).size(total * scale, PILL_KEY.height * scale)) {
        var x = 0.dp
        keys.forEachIndexed { index, key ->
            TagKey(Modifier.offset(x = x * scale), key, widths[index], scale)
            x += widths[index] + gap
        }
    }
}

private fun tagWidth(label: String): Dp = maxOf(PILL_KEY.width, (label.length * 7 + 22).dp)

/** A small pill with a word on it: Select, Start, L2, Z... */
@Composable
private fun PadKitScope.TagKey(
    modifier: Modifier,
    key: PadKey,
    width: Dp,
    scale: Float,
) {
    ControlButton(
        modifier = modifier.size(width * scale, PILL_KEY.height * scale),
        id = Id.Key(key.keyCode),
        foreground = { pressed ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                val shape = RoundedCornerShape(50)
                Box(
                    modifier =
                        Modifier
                            .size(width = (width - 10.dp) * scale, height = 22.dp * scale)
                            .background(if (pressed.value) ClassicGamePad.pressedFill else Color.Transparent, shape)
                            .border(ClassicGamePad.stroke, ClassicGamePad.outline, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = key.label,
                        color = ClassicGamePad.outline,
                        fontSize = ((if (key.label.length <= 3) 11f else 9.5f) * scale).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        },
        background = { },
    )
}

@Composable
private fun PadKitScope.FaceKeys(
    modifier: Modifier,
    spec: ConsolePadSpec,
    scale: Float,
) {
    val size = faceSize(spec.faceLayout)
    val keys = spec.face
    Box(modifier = modifier.size(size * scale)) {
        when (spec.faceLayout) {
            FaceLayout.SINGLE -> FaceKey(Modifier.align(Alignment.Center), keys[0], scale, ROUND_KEY * 1.4f)
            FaceLayout.PAIR -> {
                // The right key a little higher, as on the consoles.
                FaceKey(Modifier.align(Alignment.BottomStart), keys[0], scale)
                FaceKey(Modifier.align(Alignment.TopEnd), keys[1], scale)
            }
            FaceLayout.ROW -> {
                // A gentle upward slope, left to right.
                keys.forEachIndexed { i, k ->
                    FaceKey(Modifier.align(Alignment.BottomStart).offset(FACE_STEP * i * scale, -(11.dp * i) * scale), k, scale)
                }
            }
            FaceLayout.DIAMOND -> {
                FaceKey(Modifier.align(Alignment.TopCenter), keys[0], scale)
                FaceKey(Modifier.align(Alignment.CenterStart), keys[1], scale)
                FaceKey(Modifier.align(Alignment.CenterEnd), keys[2], scale)
                FaceKey(Modifier.align(Alignment.BottomCenter), keys[3], scale)
            }
            FaceLayout.GRID -> {
                keys.forEachIndexed { i, k ->
                    val column = i % 3
                    val row = i / 3
                    FaceKey(Modifier.align(Alignment.TopStart).offset(FACE_STEP * column * scale, FACE_STEP * row * scale), k, scale)
                }
            }
            FaceLayout.N64 -> {
                // B up left of A; the C keys up right, steering the right stick (the camera).
                FaceKey(Modifier.align(Alignment.TopStart).offset(0.dp, 52.dp * scale), keys[0], scale)
                FaceKey(Modifier.align(Alignment.BottomStart).offset(44.dp * scale, 0.dp), keys[1], scale)
                CKeys(Modifier.align(Alignment.TopEnd), scale)
            }
        }
    }
}

@Composable
private fun PadKitScope.FaceKey(
    modifier: Modifier,
    key: PadKey,
    scale: Float,
    size: Dp = ROUND_KEY,
) {
    ControlButton(
        modifier = modifier.size(size * scale),
        id = Id.Key(key.keyCode),
        foreground = { pressed ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(4.dp * scale)
                        .background(if (pressed.value) ClassicGamePad.pressedFill else Color.Transparent, CircleShape)
                        .border(ClassicGamePad.stroke, ClassicGamePad.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val glyph = key.glyph
                if (glyph != null) {
                    Glyph(Modifier.fillMaxSize(0.42f), glyph)
                } else {
                    val fontSize = if (key.label.length <= 2) 22 else 12
                    Text(text = key.label, color = ClassicGamePad.outline, fontSize = (fontSize * scale).sp, fontWeight = FontWeight.Normal)
                }
            }
        },
        background = { },
    )
}

@Composable
private fun Glyph(
    modifier: Modifier,
    glyph: KeyGlyph,
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = ClassicGamePad.stroke.toPx() * 1.15f, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        when (glyph) {
            KeyGlyph.CIRCLE -> drawCircle(ClassicGamePad.outline, radius = w * 0.46f, style = stroke)
            KeyGlyph.SQUARE -> drawRect(ClassicGamePad.outline, topLeft = Offset(w * 0.08f, h * 0.08f), size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.84f), style = stroke)
            KeyGlyph.CROSS -> {
                drawLine(ClassicGamePad.outline, Offset(w * 0.08f, h * 0.08f), Offset(w * 0.92f, h * 0.92f), stroke.width)
                drawLine(ClassicGamePad.outline, Offset(w * 0.92f, h * 0.08f), Offset(w * 0.08f, h * 0.92f), stroke.width)
            }
            KeyGlyph.TRIANGLE -> {
                val path =
                    Path().apply {
                        moveTo(w * 0.5f, h * 0.06f)
                        lineTo(w * 0.98f, h * 0.88f)
                        lineTo(w * 0.02f, h * 0.88f)
                        close()
                    }
                drawPath(path, ClassicGamePad.outline, style = stroke)
            }
        }
    }
}

/** The N64's four yellow C keys: one cross, sending the right stick, small round keys drawn. */
@Composable
private fun PadKitScope.CKeys(
    modifier: Modifier,
    scale: Float,
) {
    ControlCross(
        modifier = modifier.size(C_CROSS * scale),
        id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_RIGHT_STICK),
        allowDiagonals = false,
        background = { },
        foreground = { direction ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val key = maxWidth * 0.34f
                val mid = (maxWidth - key) / 2
                val far = maxWidth - key
                val positions =
                    listOf(
                        Triple(mid, 0.dp, direction.value.y > 0.5f),
                        Triple(0.dp, mid, direction.value.x < -0.5f),
                        Triple(far, mid, direction.value.x > 0.5f),
                        Triple(mid, far, direction.value.y < -0.5f),
                    )
                positions.forEach { (x, y, pressed) ->
                    Box(
                        modifier =
                            Modifier
                                .offset(x, y)
                                .size(key)
                                .background(if (pressed) ClassicGamePad.pressedFill else Color.Transparent, CircleShape)
                                .border(ClassicGamePad.stroke, ClassicGamePad.outline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("C", color = ClassicGamePad.outline, fontSize = (12 * scale).sp)
                    }
                }
                Box(Modifier.align(Alignment.Center))
            }
        },
    )
}
