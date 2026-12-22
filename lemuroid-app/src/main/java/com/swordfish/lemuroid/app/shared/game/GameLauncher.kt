package com.swordfish.lemuroid.app.shared.game

import android.app.Activity
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.main.GameLaunchTaskHandler
import com.swordfish.lemuroid.common.displayToast
import com.swordfish.lemuroid.lib.core.CoreUpdater
import com.swordfish.lemuroid.lib.core.CoresSelection
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class GameLauncher(
    private val coresSelection: CoresSelection,
    private val gameLaunchTaskHandler: GameLaunchTaskHandler,
    private val coreUpdater: CoreUpdater,
) {
    @OptIn(DelicateCoroutinesApi::class)
    fun launchGameAsync(
        activity: Activity,
        game: Game,
        loadSave: Boolean,
        leanback: Boolean,
    ): Boolean {
        if (GameProcessLock.isHeldByAnotherProcess(activity.applicationContext)) {
            activity.displayToast(R.string.game_process_another_game_running)
            return false
        }

        GlobalScope.launch(Dispatchers.Main) {
            val system = GameSystem.findById(game.systemId)
            val coreConfig = coresSelection.getCoreConfigForSystem(system)
            val context = activity.applicationContext

            // The emulator for this console may not be downloaded yet (Google Play delivers each
            // one separately, after the games are added): get it now instead of failing.
            if (!withContext(Dispatchers.IO) { InstalledCores.has(context, coreConfig.coreID) }) {
                activity.displayToast(R.string.game_launcher_downloading_core)
                withContext(Dispatchers.IO) {
                    runCatching { coreUpdater.downloadCores(context, listOf(coreConfig.coreID)) }
                        .onFailure { Timber.e(it, "Could not download the core for ${game.title}") }
                }
                if (!withContext(Dispatchers.IO) { InstalledCores.has(context, coreConfig.coreID) }) {
                    activity.displayToast(R.string.game_launcher_core_download_failed)
                    return@launch
                }
            }

            gameLaunchTaskHandler.handleGameStart(context)
            BaseGameActivity.launchGame(activity, coreConfig, game, loadSave, leanback)
        }

        return true
    }
}
