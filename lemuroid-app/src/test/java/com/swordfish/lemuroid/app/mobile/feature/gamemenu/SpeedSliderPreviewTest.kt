package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the speed slider as it shows in the game menu (on your own, and in an online room) and in
 * the "host a room" window, and saves docs/previews/speed-slider.png.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w412dp-h915dp-port-xhdpi")
class SpeedSliderPreviewTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun speedSlider() {
        val speeds = listOf(1, 2, 4)
        compose.setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Caption("Game menu, playing on your own")
                        GameMenuSliderRow("Fast forward", "2×") {
                            SpeedSlider(speed = 2, speeds = speeds, onSpeedPicked = { })
                        }
                        HorizontalDivider()
                        Caption("Game menu, in an online room")
                        GameMenuSliderRow("Room speed", "2× · set by host") {
                            SpeedSlider(speed = 2, speeds = speeds, onSpeedPicked = { }, enabled = false)
                        }
                        HorizontalDivider()
                        Caption("Host a room")
                        Column(Modifier.padding(horizontal = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Game speed", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Everyone in the room plays at this speed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SpeedSlider(speed = 4, speeds = speeds, onSpeedPicked = { })
                        }
                        HorizontalDivider()
                        Caption("Host a room, console that stays at normal speed")
                        Column(Modifier.padding(horizontal = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Game speed", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "This console plays online at normal speed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SpeedSlider(speed = 1, speeds = speeds, onSpeedPicked = { }, enabled = false)
                        }
                    }
                }
            }
        }
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        var bitmap: Bitmap? = null
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val folder = File(System.getProperty("previews.output") ?: "build/previews").apply { mkdirs() }
        File(folder, "speed-slider.png").outputStream().use { bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @androidx.compose.runtime.Composable
    private fun Caption(text: String) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 26.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
