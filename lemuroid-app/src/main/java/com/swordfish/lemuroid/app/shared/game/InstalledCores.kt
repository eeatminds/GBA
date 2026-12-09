package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import com.swordfish.lemuroid.lib.library.CoreID
import java.io.File

/** Whether an emulator core is on the phone, in the same places the game loader looks. */
object InstalledCores {
    fun has(
        context: Context,
        coreID: CoreID,
    ): Boolean {
        if (File(context.applicationInfo.nativeLibraryDir, coreID.libretroFileName).exists()) return true
        return runCatching {
            context.filesDir.walkBottomUp().any { it.name == coreID.libretroFileName }
        }.getOrDefault(false)
    }
}
