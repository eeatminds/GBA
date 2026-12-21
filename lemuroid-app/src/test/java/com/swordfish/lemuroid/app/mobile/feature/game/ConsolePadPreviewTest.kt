package com.swordfish.lemuroid.app.mobile.feature.game

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.touchinput.radial.settings.TouchControllerID
import gg.padkit.PadKit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the console-style pad of every console in portrait and landscape and saves PNGs to
 * docs/previews/consoles. The game picture is a plain stand-in with the console's name.
 */
abstract class ConsolePadPreviewBase(private val id: TouchControllerID, private val isLandscape: Boolean) {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun render() {
        val spec = consolePadSpec(id) ?: return
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val gameArea = remember { mutableStateOf<Rect?>(null) }
            val density = LocalDensity.current
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                gameArea.value?.let { area ->
                    with(density) {
                        Box(
                            modifier =
                                Modifier
                                    .offset(area.left.toDp(), area.top.toDp())
                                    .size(area.width.toDp(), area.height.toDp())
                                    .background(Brush.verticalGradient(listOf(Color(0xFF2B3A55), Color(0xFF16202F))))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${spec.name} game", color = Color.White.copy(alpha = 0.55f), fontSize = 18.sp)
                        }
                    }
                }
                PadKit(modifier = Modifier.fillMaxSize(), onInputEvents = { }) {
                    ClassicGameLayout(
                        isLandscape = isLandscape,
                        gameAspectRatio = spec.aspect,
                        nativeWidth = spec.nativeWidth,
                        nativeHeight = spec.nativeHeight,
                        hasShoulderButtons = true,
                        showControls = true,
                        settings = null,
                        console = spec,
                        onGameAreaPositioned = { gameArea.value = it },
                    )
                }
            }
        }
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        var bitmap: Bitmap? = null
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val root = System.getProperty("previews.output") ?: "build/previews"
        val folder = File(root, "consoles").apply { mkdirs() }
        val name = "${id.name.lowercase()}-${if (isLandscape) "landscape" else "portrait"}.png"
        File(folder, name).outputStream().use { bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        fun consoles(): List<Array<Any>> = TouchControllerID.values().filter { consolePadSpec(it) != null }.map { arrayOf(it) }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w412dp-h915dp-port-xhdpi")
class ConsolePadPortraitPreviewTest(id: TouchControllerID) : ConsolePadPreviewBase(id, isLandscape = false) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params() = consoles()
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w915dp-h412dp-land-xhdpi")
class ConsolePadLandscapePreviewTest(id: TouchControllerID) : ConsolePadPreviewBase(id, isLandscape = true) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params() = consoles()
    }
}
