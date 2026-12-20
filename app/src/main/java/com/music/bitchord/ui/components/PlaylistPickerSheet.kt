package com.music.bitchord.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.music.bitchord.data.PlaylistCoverChoice
import com.music.bitchord.data.PlaylistCoverStore
import com.music.bitchord.data.PlaylistCoverStyle
import java.util.UUID
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import com.music.bitchord.ui.icons.SfIcons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.CuratedPlaylistClassifier
import com.music.bitchord.data.backup.DriveBackup
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.spotify.LocalPlaylistStore
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.ConfirmationAlert
import com.music.bitchord.ui.components.InfoAlert
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.AppVisualTheme
import com.music.bitchord.ui.theme.FLOATING_SECTION_CORNER
import com.music.bitchord.ui.theme.FLOATING_SHEET_CORNER
import com.music.bitchord.ui.theme.LocalSoundChordVisualConfig
import java.util.Locale
import kotlinx.coroutines.launch
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi

/**
 * Where a track goes: one of the account's playlists, or a new one.
 *
 * Two panels in one sheet rather than a sheet that opens a dialog. Creating a
 * playlist here is nearly always in service of adding the track that opened
 * this — so the form comes back to the same place, and the create request
 * carries the track with it instead of leaving a new empty playlist behind
 * for the user to add to a second time. The sheet is full height from the
 * start, so swapping panels never moves the window.
 *
 * [song] is null when the flow started from the Library tab rather than from a
 * track, which is the one case where the header has no track to draw and
 * "New playlist" is the whole point of the sheet.
 *
 * Playlists are ticked rather than picked: one track often belongs in more
 * than one list, and a sheet that closed on the first tap meant opening it
 * again for each. [onAdd] gets every ticked playlist at once.
 *
 * [offline] is the same sheet over the device's own playlists, for a track
 * that is a file on it: nothing is saved to the account, so the new-playlist
 * form says where it goes instead and has no visibility to pick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistPickerSheet(
    playlists: List<UserPlaylist>,
    loading: Boolean,
    onAdd: (List<UserPlaylist>) -> Unit,
    onCreate: (String, PlaylistPrivacy, Uri?) -> Unit,
    onDismiss: () -> Unit,
    song: Song? = null,
    startCreating: Boolean = false,
    offline: Boolean = false,
    onOpenDriveBackup: (() -> Unit)? = null,
    headerTitle: String? = null,
    ownedPlaylists: Map<String, Boolean> = emptyMap(),
    onCreateWithChoice: ((String, PlaylistPrivacy, PlaylistCoverChoice?) -> Unit)? = null,
    onCreateWithDetails: ((String, String?, PlaylistPrivacy, PlaylistCoverChoice?) -> Unit)? = null,
) {
    var creating by remember { mutableStateOf(startCreating) }
    // By id rather than by value: the list is re-fetched under an open sheet,
    // and a refreshed row must stay ticked.
    var selected by remember { mutableStateOf(emptySet<String>()) }
    // Find a playlist: narrows the list as it's typed. Ticks on playlists it
    // hides are kept, so a search can't quietly drop one already chosen.
    var query by remember { mutableStateOf("") }

    val localPlaylists by LocalPlaylistStore.playlists.collectAsStateWithLifecycle()
    val motionEntries by PlaylistMotionStore.entryMap.collectAsStateWithLifecycle()
    val editablePlaylists = remember(playlists, localPlaylists, motionEntries, ownedPlaylists) {
        CuratedPlaylistClassifier.filterEditableUserPlaylists(
            playlists = playlists,
            localPlaylists = localPlaylists,
            motionEntries = motionEntries,
            ownedPlaylists = ownedPlaylists,
        )
    }

    LaunchedEffect(editablePlaylists) {
        val validIds = editablePlaylists.mapTo(HashSet()) { it.playlistId }
        if (selected.any { it !in validIds }) {
            selected = selected.filterTo(LinkedHashSet()) { it in validIds }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Once only: the sheet is still up, and tappable, while it slides away, and
    // a second tap on the tick would file the track a second time.
    var closing by remember { mutableStateOf(false) }
    val closeAfter: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            action()
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // It reaches the top of the screen, where corners would only cut two
        // notches out of the status bar's background.
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        // Back is this sheet's to carry out, below: left to M3 it closes the whole
        // sheet from either panel, and takes the ticks with it.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        BackHandler {
            if (creating && !startCreating) creating = false else closeAfter {}
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            if (creating) {
                val isMelodicDark = LocalSoundChordVisualConfig.current.visualTheme == AppVisualTheme.MELODIC_DARK
                if (isMelodicDark) {
                    com.music.bitchord.ui.melodic.MelodicCreatePlaylistForm(
                        onBack = if (startCreating) null else ({ creating = false }),
                        onClose = { closeAfter {} },
                        onCreate = { name, desc, privacy, choice ->
                            closeAfter {
                                when {
                                    onCreateWithDetails != null -> onCreateWithDetails(name, desc, privacy, choice)
                                    onCreateWithChoice != null -> onCreateWithChoice(name, privacy, choice)
                                    else -> onCreate(name, privacy, (choice as? PlaylistCoverChoice.Picked)?.uri)
                                }
                            }
                        },
                        offline = offline,
                        artworkUrl = song?.thumbnailUrl,
                        onOpenDriveBackup = onOpenDriveBackup,
                    )
                } else {
                    NewPlaylistForm(
                        // Nowhere to go back to when the sheet opened straight onto
                        // the form, so that bar closes it instead.
                        onBack = if (startCreating) null else ({ creating = false }),
                        onClose = { closeAfter {} },
                        onCreate = { name, privacy, choice ->
                            closeAfter {
                                if (onCreateWithChoice != null) {
                                    onCreateWithChoice(name, privacy, choice)
                                } else {
                                    onCreate(name, privacy, (choice as? PlaylistCoverChoice.Picked)?.uri)
                                }
                            }
                        },
                        offline = offline,
                        artworkUrl = song?.thumbnailUrl,
                        onOpenDriveBackup = onOpenDriveBackup,
                    )
                }
            } else {
                SheetTopBar(
                    leadingIcon = SfIcons.Close,
                    leadingDescription = stringResource(R.string.close),
                    onLeading = { closeAfter {} },
                    confirmDescription = if (selected.isEmpty()) {
                        stringResource(R.string.add_to_playlist)
                    } else {
                        pluralStringResource(R.plurals.add_to_playlists_count, selected.size, selected.size)
                    },
                    confirmEnabled = selected.isNotEmpty(),
                    onConfirm = { closeAfter { onAdd(editablePlaylists.filter { it.playlistId in selected }) } },
                )
                if (song != null) {
                    SheetTrackHeader(song, title = headerTitle)
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                }
                SheetHeading(
                    stringResource(if (song != null) R.string.add_to_playlist else R.string.your_playlists)
                        .uppercase(Locale.getDefault()),
                )

                ActionRow(
                    icon = BitChordIcons.Plus,
                    label = stringResource(R.string.new_playlist),
                    onClick = { creating = true },
                )

                when {
                    // Only while there is nothing to show: re-fetching under a
                    // list that is already up would replace it with a spinner
                    // for no gain.
                    loading && editablePlaylists.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    editablePlaylists.isEmpty() -> Text(
                        text = stringResource(R.string.no_playlists_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    )

                    else -> {
                        PlaylistSearchField(query = query, onQueryChange = { query = it })
                        val shown = remember(editablePlaylists, query) {
                            filterPlaylists(editablePlaylists, query) { it.title }
                        }
                        if (shown.isEmpty()) {
                            Text(
                                text = stringResource(R.string.no_playlists_match, query.trim()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                        ) {
                            items(shown, key = { it.playlistId }) { playlist ->
                                val ticked = playlist.playlistId in selected
                                PlaylistRow(
                                    playlist = playlist,
                                    selected = ticked,
                                    onClick = {
                                        selected = if (ticked) selected - playlist.playlistId else selected + playlist.playlistId
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Find a playlist: the search box over the picker's list. */
@Composable
private fun PlaylistSearchField(query: String, onQueryChange: (String) -> Unit) {
    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .liquidGlassControlSurface(
                shape = if (isLiquidGlass) CircleShape else RoundedCornerShape(11.dp),
                preset = OpticalLensPreset.PLAYER_CONTROL,
                useLightOnDarkVeil = visualConfig.darkTheme,
                darkFillAlpha = 0.44f,
                lightFillAlpha = 0.72f,
                editorialFallbackColor = MaterialTheme.colorScheme.surfaceVariant,
                editorialBorderColor = Color.Transparent,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.find_a_playlist),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Way out on the left, tick on the right, and whatever the panel wants to say
 * in between: the sheet's two panels share these, so the tick stays put when
 * one swaps for the other.
 */
@Composable
private fun SheetTopBar(
    leadingIcon: ImageVector,
    leadingDescription: String,
    onLeading: () -> Unit,
    confirmDescription: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    title: @Composable RowScope.() -> Unit = { Spacer(Modifier.weight(1f)) },
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onLeading) {
            Icon(
                leadingIcon,
                contentDescription = leadingDescription,
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        title()
        IconButton(onClick = onConfirm, enabled = confirmEnabled) {
            Icon(
                SfIcons.Check,
                contentDescription = confirmDescription,
                tint = if (confirmEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                },
            )
        }
    }
}

@Composable
private fun PlaylistRow(playlist: UserPlaylist, selected: Boolean, onClick: () -> Unit) {
    val covers by com.music.bitchord.data.PlaylistCovers.covers.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val customCover = covers[com.music.bitchord.data.PlaylistCovers.normalizePlaylistId(playlist.playlistId)]
        ?: com.music.bitchord.data.PlaylistCovers.getCoverUri(context, playlist.playlistId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = customCover ?: playlist.thumbnailUrl.artworkAt(ROW_ART_PX),
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(7.dp))
                .thumbnailBorder(RoundedCornerShape(7.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (playlist.subtitle.isNotBlank()) {
                Text(
                    text = playlist.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Name and visibility, and nothing else. YouTube also takes a description,
 * which nobody fills in from a phone at the moment of saving a song.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun NewPlaylistForm(
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
    onCreate: (String, PlaylistPrivacy, PlaylistCoverChoice?) -> Unit,
    offline: Boolean,
    artworkUrl: String? = null,
    onOpenDriveBackup: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var selectedPrivacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    var coverChoice by remember {
        mutableStateOf<PlaylistCoverChoice?>(PlaylistCoverChoice.Generated(PlaylistCoverStyle.GRADIENT_TOP))
    }
    val previewSeed = remember { UUID.randomUUID().toString() }
    var showCoverNotice by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // The form exists to be typed into; opening it with the keyboard already
    // up saves the tap that would otherwise always follow.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val submit: () -> Unit = {
        if (name.isNotBlank()) {
            focusManager.clearFocus()
            onCreate(
                name.trim(),
                selectedPrivacy,
                coverChoice ?: PlaylistCoverChoice.Generated(PlaylistCoverStyle.GRADIENT_TOP),
            )
        }
    }

    Column(Modifier.fillMaxWidth().imePadding()) {
        SheetTopBar(
            leadingIcon = if (onBack != null) SfIcons.ArrowBack else SfIcons.Close,
            leadingDescription = stringResource(if (onBack != null) R.string.back else R.string.close),
            onLeading = {
                focusManager.clearFocus()
                (onBack ?: onClose)()
            },
            confirmDescription = stringResource(R.string.create_playlist),
            confirmEnabled = name.isNotBlank(),
            onConfirm = submit,
            title = {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.new_playlist),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(
                            if (offline) R.string.saved_on_this_device else R.string.saved_to_youtube_music_account,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)

        val visualConfig = LocalSoundChordVisualConfig.current
        val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            PlaylistCoverCarousel(
                title = name.ifBlank { stringResource(R.string.new_playlist) },
                seed = previewSeed,
                artworkUrl = artworkUrl,
                startPage = 1,
                existingImage = null,
                keepAllowed = false,
                onChoice = { coverChoice = it },
                onPickedPhoto = { showCoverNotice = true },
                modifier = Modifier.padding(top = 20.dp),
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp).focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.playlist_name)) },
                trailingIcon = if (name.isNotEmpty()) {
                    { IconButton(onClick = { name = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear_name)) } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )

        if (!offline) {
            val privacyCardShape = remember(isLiquidGlass) {
                RoundedCornerShape(if (isLiquidGlass) FLOATING_SECTION_CORNER else 14.dp)
            }
            val createButtonShape = remember { RoundedCornerShape(28.dp) }
            val createEnabled = name.isNotBlank()
            SheetHeading(stringResource(R.string.who_can_see_it).uppercase(Locale.getDefault()))
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistPrivacy.entries.forEach { option ->
                    val isSelected = option == selectedPrivacy
                    val cardModifier = if (isLiquidGlass && visualConfig.blurEnabled) {
                        val cardTint = when {
                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = if (visualConfig.darkTheme) 0.18f else 0.14f)
                            visualConfig.darkTheme -> Color.White.copy(alpha = 0.10f)
                            else -> Color(0xFFF6F6FA).copy(alpha = 0.72f)
                        }
                        Modifier.opticalLiquidGlassLens(
                            shape = privacyCardShape,
                            preset = OpticalLensPreset.PLAYER_CONTROL,
                            isLifted = isSelected,
                            tintOverride = cardTint,
                            enableRuntimeLens = false,
                        )
                    } else {
                        Modifier
                            .clip(privacyCardShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .then(cardModifier)
                            .clickable { selectedPrivacy = option }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(option.icon, null, tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(option.titleRes), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(stringResource(option.subtitleRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { selectedPrivacy = option }) {
                            Icon(
                                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = stringResource(option.titleRes),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val createSurface = when {
                isLiquidGlass && createEnabled && visualConfig.blurEnabled -> Modifier
                    .clip(createButtonShape)
                    .background(MaterialTheme.colorScheme.primary, createButtonShape)
                    .opticalLiquidGlassLens(
                        shape = createButtonShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        isLifted = true,
                        tintOverride = Color.Transparent,
                        enableRuntimeLens = false,
                    )
                isLiquidGlass -> Modifier.liquidGlassControlSurface(
                    shape = createButtonShape,
                    preset = OpticalLensPreset.PLAYER_CONTROL,
                    useLightOnDarkVeil = visualConfig.darkTheme,
                    darkFillAlpha = 0.42f,
                    lightFillAlpha = 0.68f,
                    editorialFallbackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    editorialBorderColor = Color.Transparent,
                )
                else -> Modifier
                    .clip(createButtonShape)
                    .background(
                        if (createEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp)
                    .height(52.dp)
                    .then(createSurface)
                    .clickable(enabled = createEnabled, onClick = submit),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.create_playlist),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (createEnabled) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    },
                )
            }
        }
        }

    }

    PlaylistCoverNoticeDialog(
        visible = showCoverNotice,
        onDismiss = { showCoverNotice = false },
        onOpenDriveBackup = onOpenDriveBackup,
    )
}

/**
 * Renaming one of the account's playlists: what [BrowseActionsMenu]'s Rename
 * hands on to, raised by the host as a sheet of its own — a text field and its
 * keyboard have no place on a floating menu. Same reason the create form lives
 * inside [PlaylistPickerSheet].
 */
@Composable
internal fun RenamePlaylistForm(
    playlist: UserPlaylist,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(playlist.title) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val submit: () -> Unit = {
        if (name.isNotBlank()) {
            focusManager.clearFocus()
            onRename(name)
        }
    }

    // The form opens with the keyboard already up, which on a bottom sheet
    // would otherwise sit over the button the form exists to reach.
    Column(
        modifier
            .fillMaxWidth()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 22.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    SfIcons.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = stringResource(R.string.rename_playlist),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
            )
        }
        Button(
            onClick = submit,
            enabled = name.isNotBlank() && name != playlist.title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
        ) {
            Text(stringResource(R.string.save_name))
        }
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun EditPlaylistSheet(
    playlist: UserPlaylist,
    customCoverUri: Uri?,
    topSongArtworkUrl: String? = null,
    onDismiss: () -> Unit,
    onSave: (String, PlaylistCoverChoice?, Boolean) -> Unit,
    onOpenDriveBackup: (() -> Unit)? = null,
) {
    var name by remember(playlist.playlistId) { mutableStateOf(playlist.title) }
    var selectedChoice by remember(playlist.playlistId) { mutableStateOf<PlaylistCoverChoice?>(null) }
    var removeCover by remember(playlist.playlistId) { mutableStateOf(false) }
    var showCoverNotice by remember { mutableStateOf(false) }

    val parsedGenerated = remember(playlist.playlistId, customCoverUri, playlist.thumbnailUrl) {
        PlaylistCoverStore.parse(customCoverUri?.toString() ?: playlist.thumbnailUrl)
    }
    val startPage = remember(playlist.playlistId, parsedGenerated, customCoverUri) {
        when {
            parsedGenerated != null -> PlaylistCoverStyle.entries.indexOf(parsedGenerated.style) + 1
            customCoverUri != null -> 0
            else -> 1
        }
    }
    val existingImage = remember(customCoverUri, playlist.thumbnailUrl, removeCover) {
        if (removeCover) {
            null
        } else {
            customCoverUri?.toString()
                ?: playlist.thumbnailUrl?.takeIf { !PlaylistCoverStore.isManaged(it) }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val changed = name.trim().isNotEmpty() &&
        (name.trim() != playlist.title || selectedChoice != null || removeCover)

    val visualConfig = LocalSoundChordVisualConfig.current
    val isLiquidGlass = visualConfig.visualTheme == AppVisualTheme.LIQUID_GLASS
    val saveButtonShape = remember { RoundedCornerShape(28.dp) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = FLOATING_SHEET_CORNER, topEnd = FLOATING_SHEET_CORNER),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 22.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(SfIcons.ArrowBack, stringResource(R.string.back), tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    stringResource(R.string.edit_playlist),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)

            PlaylistCoverCarousel(
                title = name.ifBlank { playlist.title },
                seed = playlist.playlistId,
                artworkUrl = topSongArtworkUrl ?: playlist.thumbnailUrl?.takeUnless { PlaylistCoverStore.isManaged(it) },
                startPage = startPage,
                existingImage = existingImage,
                keepAllowed = true,
                onChoice = { choice ->
                    selectedChoice = choice
                    if (choice != null) removeCover = false
                },
                onPickedPhoto = { showCoverNotice = true },
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
            )

            if (!removeCover && (customCoverUri != null || selectedChoice != null)) {
                FilledTonalButton(
                    onClick = {
                        removeCover = true
                        selectedChoice = null
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.playlist_cover_delete))
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = if (name.isNotEmpty()) {
                    { IconButton(onClick = { name = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear_name)) } }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                ),
            )

            val saveSurface = when {
                isLiquidGlass && changed && visualConfig.blurEnabled -> Modifier
                    .clip(saveButtonShape)
                    .background(MaterialTheme.colorScheme.primary, saveButtonShape)
                    .opticalLiquidGlassLens(
                        shape = saveButtonShape,
                        preset = OpticalLensPreset.PLAYER_CONTROL,
                        isLifted = true,
                        tintOverride = Color.Transparent,
                        enableRuntimeLens = false,
                    )
                isLiquidGlass -> Modifier.liquidGlassControlSurface(
                    shape = saveButtonShape,
                    preset = OpticalLensPreset.PLAYER_CONTROL,
                    useLightOnDarkVeil = visualConfig.darkTheme,
                    darkFillAlpha = 0.42f,
                    lightFillAlpha = 0.68f,
                    editorialFallbackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    editorialBorderColor = Color.Transparent,
                )
                else -> Modifier
                    .clip(saveButtonShape)
                    .background(
                        if (changed) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp)
                    .height(52.dp)
                    .then(saveSurface)
                    .clickable(enabled = changed) {
                        onSave(name.trim(), selectedChoice, removeCover)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.save),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (changed) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    },
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    PlaylistCoverNoticeDialog(
        visible = showCoverNotice,
        onDismiss = { showCoverNotice = false },
        onOpenDriveBackup = onOpenDriveBackup,
    )
}

@Composable
internal fun PlaylistCoverNoticeDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenDriveBackup: (() -> Unit)? = null,
) {
    if (!visible) return
    val driveSettings by DriveBackup.settings.collectAsStateWithLifecycle()
    val isDriveConnected = driveSettings.account != null && !driveSettings.needsSignIn
    if (isDriveConnected) {
        InfoAlert(
            hazeState = remember { HazeState() },
            title = stringResource(R.string.playlist_cover_local_notice_title),
            description = stringResource(R.string.playlist_cover_drive_connected_message),
            onDismiss = onDismiss,
            inOwnWindow = true,
            actionLabel = stringResource(R.string.accept),
        )
    } else {
        ConfirmationAlert(
            hazeState = remember { HazeState() },
            title = stringResource(R.string.playlist_cover_local_notice_title),
            description = stringResource(R.string.playlist_cover_local_notice_message),
            confirmLabel = stringResource(R.string.playlist_cover_configure_drive),
            cancelLabel = stringResource(R.string.playlist_cover_understood),
            onConfirm = {
                onDismiss()
                onOpenDriveBackup?.invoke()
            },
            onDismiss = onDismiss,
            inOwnWindow = true,
        )
    }
}

/**
 * The glyph that says what a visibility actually means — a padlock, a shared
 * link, a globe. Three words that all sound like degrees of the same thing
 * read much faster as three different shapes.
 */
private val PlaylistPrivacy.icon: ImageVector
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> Icons.Rounded.Lock
        PlaylistPrivacy.UNLISTED -> Icons.Rounded.Link
        PlaylistPrivacy.PUBLIC -> Icons.Rounded.Public
    }

private val PlaylistPrivacy.titleRes: Int
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> R.string.playlist_privacy_private
        PlaylistPrivacy.UNLISTED -> R.string.playlist_privacy_unlisted
        PlaylistPrivacy.PUBLIC -> R.string.playlist_privacy_public
    }

private val PlaylistPrivacy.subtitleRes: Int
    get() = when (this) {
        PlaylistPrivacy.PRIVATE -> R.string.playlist_privacy_private_subtitle
        PlaylistPrivacy.UNLISTED -> R.string.playlist_privacy_unlisted_subtitle
        PlaylistPrivacy.PUBLIC -> R.string.playlist_privacy_public_subtitle
    }
