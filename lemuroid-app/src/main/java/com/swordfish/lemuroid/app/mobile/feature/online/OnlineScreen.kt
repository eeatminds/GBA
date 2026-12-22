package com.swordfish.lemuroid.app.mobile.feature.online

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.SpeedSlider
import com.swordfish.lemuroid.app.shared.online.InputDelay
import com.swordfish.lemuroid.app.shared.online.RoomSpeed
import com.swordfish.lemuroid.app.shared.online.LinkMode
import com.swordfish.lemuroid.app.shared.online.LinkSystems
import com.swordfish.lemuroid.app.shared.online.RoomInfo
import com.swordfish.lemuroid.app.shared.online.RoomKind
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.db.entity.Game
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val Game.displayName: String get() = customName ?: title

@Composable
fun OnlineScreen(
    modifier: Modifier = Modifier,
    viewModel: OnlineViewModel,
    onHostLink: (game: Game, mode: LinkMode, isPublic: Boolean, playerName: String, serverUrl: String, speed: Int) -> Unit,
    onHostNetplay: (game: Game, delay: InputDelay, isPublic: Boolean, playerName: String, serverUrl: String, speed: Int) -> Unit,
    onJoin: (game: Game, room: RoomInfo, playerName: String, serverUrl: String) -> Unit,
    header: (@Composable () -> Unit)? = null,
) {
    val sameWorld = viewModel.sameWorld
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val text =
            when (message) {
                OnlineViewModel.Message.REPORT_SENT -> R.string.online_report_sent
                OnlineViewModel.Message.REPORT_FAILED -> R.string.online_report_failed
            }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.clearMessage()
    }

    // Coming back from a game: offer to go back into its room.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshRecentRoom()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (header != null) item { header() }
        item { IntroCard(sameWorld) }

        if (!state.serverConfigured) {
            item { ServerMissingCard(onSetServer = { viewModel.showDialog(OnlineViewModel.Dialog.Server) }) }
            return@LazyColumn
        }

        item {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = state.playerName,
                onValueChange = viewModel::setPlayerName,
                label = { Text(stringResource(R.string.online_name_label)) },
                placeholder = { Text(stringResource(R.string.online_name_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.showDialog(OnlineViewModel.Dialog.Host) },
                ) { Text(stringResource(R.string.online_host)) }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.showDialog(OnlineViewModel.Dialog.JoinCode()) },
                ) { Text(stringResource(R.string.online_join_code)) }
            }
        }

        state.recentRoom?.let { code ->
            item {
                RecentRoomCard(
                    code = code,
                    onRejoin = { viewModel.openInvite(code) },
                    onDismiss = { viewModel.forgetRecentRoom() },
                )
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.online_public_rooms),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (state.roomsStatus == OnlineViewModel.RoomsStatus.LOADING) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(14.dp))
                } else {
                    IconButton(onClick = viewModel::refreshRooms) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.online_refresh))
                    }
                }
            }
        }

        when {
            state.roomsStatus == OnlineViewModel.RoomsStatus.ERROR && state.publicRooms.isEmpty() ->
                item { HintText(stringResource(R.string.online_rooms_error)) }

            state.publicRooms.isEmpty() && state.roomsStatus != OnlineViewModel.RoomsStatus.LOADING ->
                item { HintText(stringResource(R.string.online_no_rooms)) }

            else ->
                items(state.publicRooms, key = { it.code }) { room ->
                    RoomItem(
                        room = room,
                        onJoin = { viewModel.showDialog(OnlineViewModel.Dialog.PickGame(room)) },
                        onReport = { viewModel.showDialog(OnlineViewModel.Dialog.Report(room)) },
                    )
                }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.online_server_label, state.serverUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = { viewModel.showDialog(OnlineViewModel.Dialog.Server) }) {
                    Text(stringResource(R.string.online_server_change))
                }
            }
        }
    }

    when (val dialog = state.dialog) {
        null -> Unit
        is OnlineViewModel.Dialog.Host ->
            HostDialog(
                sameWorld = sameWorld,
                linkGames = if (sameWorld) state.worldGames else state.linkGames,
                netplayGames = state.netplayGames,
                onDismiss = { viewModel.showDialog(null) },
                onStartLink = { game, mode, isPublic, speed ->
                    viewModel.showDialog(null)
                    onHostLink(game, mode, isPublic, state.playerName, state.serverUrl, speed)
                },
                onStartNetplay = { game, delay, isPublic, speed ->
                    viewModel.showDialog(null)
                    onHostNetplay(game, delay, isPublic, state.playerName, state.serverUrl, speed)
                },
            )

        is OnlineViewModel.Dialog.JoinCode ->
            JoinCodeDialog(
                dialog = dialog,
                onCodeChange = viewModel::updateJoinCode,
                onDismiss = { viewModel.showDialog(null) },
                onSubmit = { viewModel.lookupRoom(dialog.code) },
            )

        is OnlineViewModel.Dialog.PickGame ->
            PickGameDialog(
                room = dialog.room,
                games = state.gamesFor(dialog.room),
                onDismiss = { viewModel.showDialog(null) },
                onJoin = { game ->
                    viewModel.showDialog(null)
                    onJoin(game, dialog.room, state.playerName, state.serverUrl)
                },
            )

        is OnlineViewModel.Dialog.Server ->
            ServerDialog(
                currentUrl = state.serverUrl,
                onDismiss = { viewModel.showDialog(null) },
                onSave = viewModel::setServerUrl,
            )

        is OnlineViewModel.Dialog.Report ->
            ReportDialog(
                room = dialog.room,
                onDismiss = { viewModel.showDialog(null) },
                onSend = { reason -> viewModel.reportRoom(dialog.room, reason) },
            )
    }
}

@Composable
private fun IntroCard(sameWorld: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(if (sameWorld) R.string.world_intro_title else R.string.online_intro_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(if (sameWorld) R.string.world_intro_message else R.string.online_intro_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            val points =
                if (sameWorld) {
                    listOf(R.string.world_intro_point_1, R.string.world_intro_point_2)
                } else {
                    listOf(R.string.online_intro_point_1, R.string.online_intro_point_2)
                }
            points.forEach { point ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        text = stringResource(point),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/** The two ways to play with friends, both in the Online tab. */
enum class PlayMode {
    // Each player in their own world; trade and battle at the Pokémon Center's link desk.
    ONLINE,

    // Guests join the host's world; trade and battle where you meet.
    MULTIPLAYER,
}

/** Two big cards side by side: what each mode is, in a few words; the chosen one is highlighted. */
@Composable
fun PlayModePicker(
    mode: PlayMode,
    onModeChange: (PlayMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.mode_choose),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayModeCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                selected = mode == PlayMode.ONLINE,
                icon = Icons.Filled.SwapHoriz,
                title = stringResource(R.string.mode_online_title),
                subtitle = stringResource(R.string.mode_online_subtitle),
                onClick = { onModeChange(PlayMode.ONLINE) },
            )
            PlayModeCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                selected = mode == PlayMode.MULTIPLAYER,
                icon = Icons.Filled.Groups,
                title = stringResource(R.string.mode_multiplayer_title),
                subtitle = stringResource(R.string.mode_multiplayer_subtitle),
                onClick = { onModeChange(PlayMode.MULTIPLAYER) },
            )
        }
    }
}

@Composable
private fun PlayModeCard(
    modifier: Modifier,
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        modifier = modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) colors.secondaryContainer else colors.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = if (selected) colors.primary else colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.onSecondaryContainer else colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecentRoomCard(
    code: String,
    onRejoin: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.online_recent_room_title, code), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.online_recent_room_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRejoin) { Text(stringResource(R.string.online_recent_room_rejoin)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

@Composable
private fun ServerMissingCard(onSetServer: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.online_server_missing_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.online_server_missing_message), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onSetServer) { Text(stringResource(R.string.online_server_set)) }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** " · 2× speed" for rooms that play faster than normal, empty otherwise. */
@Composable
private fun roomSpeedTag(room: RoomInfo): String =
    if (room.speed > 1) " · " + stringResource(R.string.online_room_speed_tag, room.speed) else ""

@Composable
private fun RoomItem(
    room: RoomInfo,
    onJoin: () -> Unit,
    onReport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(room.game, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(
                    text = stringResource(R.string.online_room_host, room.host) + " · " + roomTypeLabel(room) + roomSpeedTag(room),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.online_room_players, room.players, room.maxPlayers),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    TextButton(onClick = onJoin) { Text(stringResource(R.string.online_join)) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.online_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.online_report)) },
                                onClick = {
                                    menuOpen = false
                                    onReport()
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun roomTypeLabel(room: RoomInfo): String {
    return when (room.kind) {
        RoomKind.LINK -> stringResource(room.mode.titleId)
        RoomKind.NETPLAY ->
            stringResource(R.string.online_kind_netplay) + " · " + systemShortName(room.system)
    }
}

@Composable
private fun systemShortName(systemId: String): String {
    val system = runCatching { GameSystem.findById(systemId) }.getOrNull() ?: return systemId.uppercase()
    return stringResource(system.shortTitleResId)
}

@Composable
private fun GamePicker(
    games: List<Game>,
    selected: Game?,
    emptyMessage: String,
    showSystem: Boolean = false,
    onSelect: (Game) -> Unit,
) {
    if (games.isEmpty()) {
        HintText(emptyMessage)
        return
    }
    Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
        games.forEach { game ->
            OptionRow(selected = selected?.id == game.id, onClick = { onSelect(game) }) {
                Column {
                    Text(game.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showSystem) {
                        Text(
                            systemShortName(game.systemId),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun HostDialog(
    sameWorld: Boolean,
    linkGames: List<Game>,
    netplayGames: List<Game>,
    onDismiss: () -> Unit,
    onStartLink: (Game, LinkMode, Boolean, Int) -> Unit,
    onStartNetplay: (Game, InputDelay, Boolean, Int) -> Unit,
) {
    // Same world rooms are always trade & battle rooms with a link cable.
    var kind by rememberSaveable { mutableStateOf(if (sameWorld) RoomKind.LINK else RoomKind.NETPLAY) }
    var selectedGameId by rememberSaveable { mutableStateOf<Int?>(null) }
    var mode by rememberSaveable { mutableStateOf(LinkMode.LINK_CABLE) }
    var delay by rememberSaveable { mutableStateOf(InputDelay.NORMAL) }
    var isPublic by rememberSaveable { mutableStateOf(true) }
    var speed by rememberSaveable { mutableStateOf(1) }
    val games = if (kind == RoomKind.LINK) linkGames else netplayGames
    val selectedGame = games.firstOrNull { it.id == selectedGameId } ?: games.singleOrNull()
    val canSpeedUp = selectedGame != null && RoomSpeed.canSpeedUp(selectedGame.systemId)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.online_host_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (sameWorld) {
                    Text(
                        stringResource(R.string.world_host_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                Text(stringResource(R.string.online_room_type), style = MaterialTheme.typography.titleSmall)
                listOf(
                    Triple(RoomKind.NETPLAY, R.string.online_kind_netplay, R.string.online_kind_netplay_description),
                    Triple(RoomKind.LINK, R.string.online_kind_link, R.string.online_kind_link_description),
                ).forEach { (option, title, description) ->
                    OptionRow(
                        selected = kind == option,
                        onClick = {
                            kind = option
                            selectedGameId = null
                        },
                    ) {
                        Column {
                            Text(stringResource(title))
                            Text(
                                stringResource(description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                }
                HorizontalDivider()
                Text(stringResource(R.string.online_pick_game), style = MaterialTheme.typography.titleSmall)
                GamePicker(
                    games = games,
                    selected = selectedGame,
                    emptyMessage =
                        stringResource(
                            when {
                                sameWorld -> R.string.world_no_games
                                kind == RoomKind.LINK -> R.string.online_no_link_games
                                else -> R.string.online_no_netplay_games
                            },
                        ),
                    showSystem = true,
                ) { selectedGameId = it.id }
                HorizontalDivider()
                if (sameWorld) {
                    // The link type is the link cable: no choice to get wrong.
                } else if (kind == RoomKind.LINK && selectedGame != null && LinkSystems.isGameBoy(selectedGame.systemId)) {
                    Text(stringResource(R.string.online_link_type), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.online_mode_game_boy_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (kind == RoomKind.LINK) {
                    Text(stringResource(R.string.online_link_type), style = MaterialTheme.typography.titleSmall)
                    OnlineViewModel.HOST_MODES.forEach { option ->
                        OptionRow(selected = mode == option, onClick = { mode = option }) {
                            Column {
                                Text(stringResource(option.titleId))
                                Text(
                                    stringResource(option.descriptionId),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.online_input_delay), style = MaterialTheme.typography.titleSmall)
                    InputDelay.values().forEach { option ->
                        OptionRow(selected = delay == option, onClick = { delay = option }) {
                            Text(stringResource(option.titleId))
                        }
                    }
                }
                HorizontalDivider()
                // Game speed for everyone in the room.
                Text(stringResource(R.string.online_room_speed), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(if (canSpeedUp || selectedGame == null) R.string.online_room_speed_description else R.string.online_room_speed_normal_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SpeedSlider(
                    speed = if (canSpeedUp) speed else 1,
                    speeds = RoomSpeed.SPEEDS,
                    onSpeedPicked = { speed = it },
                    enabled = canSpeedUp,
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { isPublic = !isPublic },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.online_public_room))
                        Text(
                            stringResource(R.string.online_public_room_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedGame != null,
                onClick = {
                    val game = selectedGame ?: return@TextButton
                    val roomSpeed = if (canSpeedUp) speed else 1
                    if (kind == RoomKind.LINK) onStartLink(game, mode, isPublic, roomSpeed) else onStartNetplay(game, delay, isPublic, roomSpeed)
                },
            ) { Text(stringResource(R.string.online_start)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.online_cancel)) }
        },
    )
}

@Composable
private fun JoinCodeDialog(
    dialog: OnlineViewModel.Dialog.JoinCode,
    onCodeChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val errorText =
        when (dialog.error) {
            null -> null
            OnlineViewModel.JoinError.INVALID_CODE -> stringResource(R.string.online_join_code_invalid)
            OnlineViewModel.JoinError.NOT_FOUND -> stringResource(R.string.online_room_not_found)
            OnlineViewModel.JoinError.FULL -> stringResource(R.string.online_room_full)
            OnlineViewModel.JoinError.NETWORK -> stringResource(R.string.online_rooms_error)
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.online_join_dialog_title)) },
        text = {
            OutlinedTextField(
                value = dialog.code,
                onValueChange = onCodeChange,
                label = { Text(stringResource(R.string.online_join_code_label)) },
                singleLine = true,
                isError = errorText != null,
                supportingText = if (errorText != null) ({ Text(errorText) }) else null,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Go,
                    ),
            )
        },
        confirmButton = {
            if (dialog.checking) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp).padding(end = 8.dp), strokeWidth = 2.dp)
            } else {
                TextButton(enabled = dialog.code.length == 6, onClick = onSubmit) {
                    Text(stringResource(R.string.online_join))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.online_cancel)) }
        },
    )
}

@Composable
private fun PickGameDialog(
    room: RoomInfo,
    games: List<Game>,
    onDismiss: () -> Unit,
    onJoin: (Game) -> Unit,
) {
    var selectedGameId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selectedGame =
        games.firstOrNull { it.id == selectedGameId }
            ?: games.firstOrNull { it.displayName.equals(room.game, ignoreCase = true) }
            ?: games.singleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.online_join_room_title, room.code)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.online_join_room_details,
                        room.game,
                        roomTypeLabel(room) + roomSpeedTag(room),
                        room.players,
                        room.maxPlayers,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(
                        if (room.kind == RoomKind.LINK) R.string.online_join_pick_game else R.string.online_join_pick_game_netplay,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GamePicker(
                    games = games,
                    selected = selectedGame,
                    emptyMessage =
                        if (room.kind == RoomKind.LINK) {
                            stringResource(
                                when (room.system) {
                                    "gb" -> R.string.online_no_gb_games
                                    "nds" -> R.string.world_no_games
                                    else -> R.string.online_no_gba_games
                                },
                            )
                        } else {
                            stringResource(R.string.online_no_matching_games, systemShortName(room.system))
                        },
                ) { selectedGameId = it.id }
            }
        },
        confirmButton = {
            TextButton(enabled = selectedGame != null, onClick = { selectedGame?.let(onJoin) }) {
                Text(stringResource(R.string.online_join))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.online_cancel)) }
        },
    )
}

@Composable
private fun ServerDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var url by rememberSaveable { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.online_server_dialog_title)) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it.trim() },
                placeholder = { Text(stringResource(R.string.online_server_dialog_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(url) }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.online_server_reset)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.online_cancel)) }
            }
        },
    )
}

@Composable
private fun ReportDialog(
    room: RoomInfo,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.online_report_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${room.game} · ${room.host}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    placeholder = { Text(stringResource(R.string.online_report_hint)) },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(reason) }) { Text(stringResource(R.string.online_report_send)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.online_cancel)) }
        },
    )
}
