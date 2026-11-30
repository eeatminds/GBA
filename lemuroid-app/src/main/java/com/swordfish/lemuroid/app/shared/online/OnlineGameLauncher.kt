package com.swordfish.lemuroid.app.shared.online

import android.app.Activity
import android.content.Context
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.game.BaseGameActivity
import com.swordfish.lemuroid.app.shared.game.GameProcessLock
import com.swordfish.lemuroid.app.shared.main.GameLaunchTaskHandler
import com.swordfish.lemuroid.common.displayToast
import com.swordfish.lemuroid.lib.core.CoreUpdater
import com.swordfish.lemuroid.lib.core.CoresSelection
import com.swordfish.lemuroid.lib.library.CoreID
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.SystemCoreConfig
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/** Starts a game connected to an online room. */
class OnlineGameLauncher(
    private val coreUpdater: CoreUpdater,
    private val coresSelection: CoresSelection,
    private val gameLaunchTaskHandler: GameLaunchTaskHandler,
) {
    /**
     * Trade & battle room for a GBA, Game Boy or Game Boy Color game. [sameWorld]: players also
     * see each other on the map and talk to trade or battle.
     */
    fun hostLink(
        activity: Activity,
        game: Game,
        mode: LinkMode,
        isPublic: Boolean,
        playerName: String,
        serverUrl: String,
        sameWorld: Boolean = false,
    ) {
        if (LinkSystems.isDs(game.systemId)) {
            hostDs(activity, game, isPublic, playerName, serverUrl)
            return
        }
        val isGameBoy = LinkSystems.isGameBoy(game.systemId)
        val linkMode = if (isGameBoy) LinkMode.GAME_BOY else mode
        val coreConfig =
            if (isGameBoy) OnlineConfig.gbLinkCoreConfig(game.systemId) else OnlineConfig.gpspCoreConfig(linkMode)
        if (coreConfig == null) {
            activity.displayToast(R.string.online_error_core_missing)
            return
        }
        val config =
            OnlineConfig(
                serverUrl = serverUrl,
                playerName = playerName,
                isHost = true,
                roomCode = null,
                kind = RoomKind.LINK,
                mode = linkMode,
                isPublic = isPublic,
                gameTitle = game.displayName(),
                systemId = if (isGameBoy) game.systemId else SystemID.GBA.dbname,
                coreName = coreConfig.coreID.coreName,
                inputDelayFrames = 0,
                maxPlayers = LinkSystems.ROOM_CAPACITY,
                sameWorld = sameWorld,
            )
        launch(activity, game, config) { coreConfig }
    }

    /** DS rooms: Same World only, each player on the DS core they picked. */
    private fun hostDs(
        activity: Activity,
        game: Game,
        isPublic: Boolean,
        playerName: String,
        serverUrl: String,
    ) {
        val config =
            OnlineConfig(
                serverUrl = serverUrl,
                playerName = playerName,
                isHost = true,
                roomCode = null,
                kind = RoomKind.LINK,
                mode = LinkMode.DS,
                isPublic = isPublic,
                gameTitle = game.displayName(),
                systemId = game.systemId,
                coreName = "",
                inputDelayFrames = 0,
                maxPlayers = LinkSystems.ROOM_CAPACITY,
                sameWorld = true,
            )
        launch(activity, game, config) { dsCoreConfig(game) }
    }

    private suspend fun dsCoreConfig(game: Game): SystemCoreConfig = coresSelection.getCoreConfigForSystem(GameSystem.findById(game.systemId))

    /** Play together room: everyone plays the host's game. */
    @OptIn(DelicateCoroutinesApi::class)
    fun hostNetplay(
        activity: Activity,
        game: Game,
        inputDelay: InputDelay,
        isPublic: Boolean,
        playerName: String,
        serverUrl: String,
    ) {
        GlobalScope.launch(Dispatchers.Main) {
            val system = GameSystem.findById(game.systemId)
            val coreConfig = coresSelection.getCoreConfigForSystem(system)
            val config =
                OnlineConfig(
                    serverUrl = serverUrl,
                    playerName = playerName,
                    isHost = true,
                    roomCode = null,
                    kind = RoomKind.NETPLAY,
                    mode = LinkMode.AUTO,
                    isPublic = isPublic,
                    gameTitle = game.displayName(),
                    systemId = game.systemId,
                    coreName = coreConfig.coreID.coreName,
                    inputDelayFrames = inputDelay.frames,
                    maxPlayers = NetplaySystems.maxPlayers(game.systemId),
                )
            launch(activity, game, config) { coreConfig }
        }
    }

    fun join(
        activity: Activity,
        game: Game,
        room: RoomInfo,
        playerName: String,
        serverUrl: String,
    ) {
        if (room.mode == LinkMode.DS) {
            val config =
                OnlineConfig(
                    serverUrl = serverUrl,
                    playerName = playerName,
                    isHost = false,
                    roomCode = room.code,
                    kind = room.kind,
                    mode = room.mode,
                    isPublic = room.isPublic,
                    gameTitle = game.displayName(),
                    systemId = game.systemId,
                    coreName = "",
                    inputDelayFrames = 0,
                    maxPlayers = room.maxPlayers,
                    sameWorld = true,
                )
            launch(activity, game, config) { dsCoreConfig(game) }
            return
        }
        val coreConfig =
            when {
                room.kind == RoomKind.NETPLAY -> OnlineConfig.netplayCoreConfig(room.system, room.core)
                // Each player runs their own Game Boy or Game Boy Color game.
                room.mode == LinkMode.GAME_BOY -> OnlineConfig.gbLinkCoreConfig(game.systemId)
                else -> OnlineConfig.gpspCoreConfig(room.mode)
            }
        if (coreConfig == null) {
            activity.displayToast(R.string.online_error_core_missing)
            return
        }
        val config =
            OnlineConfig(
                serverUrl = serverUrl,
                playerName = playerName,
                isHost = false,
                roomCode = room.code,
                kind = room.kind,
                mode = room.mode,
                isPublic = room.isPublic,
                gameTitle = game.displayName(),
                systemId = if (room.mode == LinkMode.GAME_BOY) game.systemId else room.system,
                coreName = coreConfig.coreID.coreName,
                inputDelayFrames = room.delay,
                maxPlayers = room.maxPlayers,
                sameWorld = room.world,
            )
        launch(activity, game, config) { coreConfig }
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun launch(
        activity: Activity,
        game: Game,
        config: OnlineConfig,
        coreConfig: suspend () -> SystemCoreConfig,
    ) {
        if (GameProcessLock.isHeldByAnotherProcess(activity.applicationContext)) {
            activity.displayToast(R.string.online_another_game_running)
            return
        }

        GlobalScope.launch(Dispatchers.Main) {
            val systemCoreConfig = coreConfig()
            // Make sure the room's core is installed before the game starts. Cores that come
            // with the app are there already; asking Google Play for them anyway fails slowly
            // (it retries for about 20 seconds).
            val context = activity.applicationContext
            val installed = withContext(Dispatchers.IO) { isCoreInstalled(context, systemCoreConfig.coreID) }
            if (!installed) {
                activity.displayToast(R.string.online_preparing)
                withContext(Dispatchers.IO) {
                    runCatching { coreUpdater.downloadCores(context, listOf(systemCoreConfig.coreID)) }
                        .onFailure { Timber.e(it, "Could not install the core for the online room") }
                }
            }
            gameLaunchTaskHandler.handleGameStart(activity.applicationContext)
            BaseGameActivity.launchGame(
                activity = activity,
                systemCoreConfig = systemCoreConfig,
                game = game,
                // A joining player's game is replaced by the host's, so skip loading their own state.
                loadSave = config.isHost || config.kind == RoomKind.LINK,
                useLeanback = false,
                onlineConfig = config,
            )
        }
    }

    private fun Game.displayName(): String = customName ?: title

    // Same places the game loader looks for a core.
    private fun isCoreInstalled(
        context: Context,
        coreID: CoreID,
    ): Boolean {
        if (File(context.applicationInfo.nativeLibraryDir, coreID.libretroFileName).exists()) return true
        return runCatching {
            context.filesDir.walkBottomUp().any { it.name == coreID.libretroFileName }
        }.getOrDefault(false)
    }
}
