package com.music.bitchord.ui.melodic

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.PlaylistCoverChoice
import com.music.bitchord.data.PlaylistCoverEngine
import com.music.bitchord.data.PlaylistCoverGenerator
import com.music.bitchord.data.PlaylistCoverStore
import com.music.bitchord.data.PlaylistCoverStyle
import com.music.bitchord.data.canvas.PlaylistMotionStore
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.components.PlaylistCoverCarousel
import com.music.bitchord.ui.components.PlaylistCoverNoticeDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

private val MelodicSheetBg = Color(0xFF050505)
private val MelodicFieldBg = Color(0xFF232220)
private val MelodicCardBg = Color(0xFF141416)
private val MelodicCardBorder = Color.White.copy(alpha = 0.08f)
private val MelodicLabelGray = Color(0xFF9E9EA8)
private val MelodicDeleteRed = Color(0xFFFF453A)

@Composable
internal fun MelodicCreatePlaylistForm(
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
    onCreate: (String, String?, PlaylistPrivacy, PlaylistCoverChoice?) -> Unit,
    offline: Boolean,
    artworkUrl: String? = null,
    onOpenDriveBackup: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showDescription by remember { mutableStateOf(false) }
    var isCollaborative by remember { mutableStateOf(false) }
    var isPrivate by remember { mutableStateOf(true) }
    var coverChoice by remember {
        mutableStateOf<PlaylistCoverChoice?>(PlaylistCoverChoice.Generated(PlaylistCoverStyle.GRADIENT_TOP))
    }
    var showCoverPicker by remember { mutableStateOf(false) }
    var showCoverNotice by remember { mutableStateOf(false) }
    val previewSeed = remember { UUID.randomUUID().toString() }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val privacy = when {
        isPrivate -> PlaylistPrivacy.PRIVATE
        isCollaborative -> PlaylistPrivacy.UNLISTED
        else -> PlaylistPrivacy.PUBLIC
    }
    val canCreate = name.isNotBlank()
    val submit: () -> Unit = {
        if (canCreate) {
            focusManager.clearFocus()
            onCreate(
                name.trim(),
                description.trim().ifBlank { null },
                privacy,
                coverChoice ?: PlaylistCoverChoice.Generated(PlaylistCoverStyle.GRADIENT_TOP),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MelodicSheetBg)
            .imePadding(),
    ) {
        MelodicEditorTopBar(
            title = stringResource(R.string.new_playlist),
            actionLabel = stringResource(R.string.melodic_playlist_create_action),
            actionEnabled = canCreate,
            onBack = {
                focusManager.clearFocus()
                (onBack ?: onClose)()
            },
            onAction = submit,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))

            MelodicCoverPreviewBlock(
                title = name.ifBlank { stringResource(R.string.new_playlist) },
                seed = previewSeed,
                artworkUrl = artworkUrl,
                choice = coverChoice,
                existingImage = null,
                pillLabel = stringResource(R.string.melodic_playlist_customize),
                onOpenCustomizer = { showCoverPicker = true },
            )

            Spacer(Modifier.height(26.dp))

            MelodicEditorFields(
                name = name,
                onNameChange = { name = it.take(80) },
                description = description,
                onDescriptionChange = { description = it.take(300) },
                showDescription = showDescription,
                onShowDescription = { showDescription = true },
                focusRequester = focusRequester,
                onSubmit = submit,
            )

            if (!offline) {
                Spacer(Modifier.height(24.dp))
                MelodicPreferencesCard(
                    isCollaborative = isCollaborative,
                    onCollaborativeChange = { isCollaborative = it },
                    isPrivate = isPrivate,
                    onPrivateChange = { isPrivate = it },
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showCoverPicker) {
        val currentStyle = (coverChoice as? PlaylistCoverChoice.Generated)?.style
        val startPage = when {
            coverChoice is PlaylistCoverChoice.Picked -> 0
            currentStyle != null -> PlaylistCoverStyle.entries.indexOf(currentStyle) + 1
            else -> 1
        }
        MelodicCoverCustomizerSheet(
            title = name.ifBlank { stringResource(R.string.new_playlist) },
            seed = previewSeed,
            artworkUrl = artworkUrl,
            startPage = startPage,
            existingImage = (coverChoice as? PlaylistCoverChoice.Picked)?.uri?.toString(),
            keepAllowed = false,
            onPickedPhoto = { showCoverNotice = true },
            onConfirm = { picked ->
                if (picked != null) coverChoice = picked
                showCoverPicker = false
            },
            onDismiss = { showCoverPicker = false },
        )
    }

    PlaylistCoverNoticeDialog(
        visible = showCoverNotice,
        onDismiss = { showCoverNotice = false },
        onOpenDriveBackup = onOpenDriveBackup,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MelodicEditPlaylistSheet(
    playlist: UserPlaylist,
    customCoverUri: Uri?,
    topSongArtworkUrl: String? = null,
    initialSongs: List<Song> = emptyList(),
    loadSongs: (UserPlaylist, (Result<List<Song>>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String?,
        coverChoice: PlaylistCoverChoice?,
        removeCover: Boolean,
        removedSongs: List<Song>,
        originalSongs: List<Song>,
        reorderedSongs: List<Song>,
    ) -> Unit,
    onOpenDriveBackup: (() -> Unit)? = null,
) {
    val initialDescription = remember(playlist.playlistId) {
        PlaylistMotionStore.getDescription(playlist.playlistId).orEmpty()
    }
    var name by remember(playlist.playlistId) { mutableStateOf(playlist.title) }
    var description by remember(playlist.playlistId) { mutableStateOf(initialDescription) }
    var showDescription by remember(playlist.playlistId) { mutableStateOf(initialDescription.isNotBlank()) }
    var isCollaborative by remember(playlist.playlistId) { mutableStateOf(false) }
    var isPrivate by remember(playlist.playlistId) { mutableStateOf(true) }
    var selectedChoice by remember(playlist.playlistId) { mutableStateOf<PlaylistCoverChoice?>(null) }
    var removeCover by remember(playlist.playlistId) { mutableStateOf(false) }
    var showCoverPicker by remember(playlist.playlistId) { mutableStateOf(false) }
    var showCoverNotice by remember(playlist.playlistId) { mutableStateOf(false) }

    val loadedSongs = remember(playlist.playlistId) { mutableStateListOf<Song>().apply { addAll(initialSongs) } }
    val editableSongs = remember(playlist.playlistId) { mutableStateListOf<Song>().apply { addAll(initialSongs) } }
    val removedSongs = remember(playlist.playlistId) { mutableStateListOf<Song>() }
    var songsLoading by remember(playlist.playlistId) { mutableStateOf(initialSongs.isEmpty()) }

    LaunchedEffect(playlist.playlistId) {
        if (initialSongs.isEmpty()) {
            songsLoading = true
            loadSongs(playlist) { result ->
                songsLoading = false
                result.onSuccess { list ->
                    loadedSongs.clear()
                    loadedSongs.addAll(list)
                    editableSongs.clear()
                    editableSongs.addAll(list)
                }
            }
        }
    }

    val parsedGenerated = remember(playlist.playlistId, customCoverUri, playlist.thumbnailUrl) {
        PlaylistCoverStore.parse(customCoverUri?.toString() ?: playlist.thumbnailUrl)
    }
    val startPage = remember(playlist.playlistId, parsedGenerated, customCoverUri, selectedChoice) {
        when (val c = selectedChoice) {
            is PlaylistCoverChoice.Picked -> 0
            is PlaylistCoverChoice.Generated -> PlaylistCoverStyle.entries.indexOf(c.style) + 1
            null -> when {
                parsedGenerated != null -> PlaylistCoverStyle.entries.indexOf(parsedGenerated.style) + 1
                customCoverUri != null -> 0
                else -> 1
            }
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

    val hasOrderChange = remember(loadedSongs.toList(), editableSongs.toList(), removedSongs.toList()) {
        val remainingOriginal = loadedSongs.filter { orig ->
            removedSongs.none { rem ->
                (rem.setVideoId != null && rem.setVideoId == orig.setVideoId) || rem.videoId == orig.videoId
            }
        }
        remainingOriginal.map { it.setVideoId ?: it.videoId } != editableSongs.map { it.setVideoId ?: it.videoId }
    }

    val canSave = name.trim().isNotEmpty() && (
        name.trim() != playlist.title ||
            description.trim() != initialDescription.trim() ||
            selectedChoice != null ||
            removeCover ||
            removedSongs.isNotEmpty() ||
            hasOrderChange
        )

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(0.dp),
        containerColor = MelodicSheetBg,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            MelodicEditorTopBar(
                title = stringResource(R.string.edit_playlist),
                actionLabel = stringResource(R.string.save),
                actionEnabled = canSave,
                onBack = onDismiss,
                onAction = {
                    val remainingOriginal = loadedSongs.filter { orig ->
                        removedSongs.none { rem ->
                            (rem.setVideoId != null && rem.setVideoId == orig.setVideoId) || rem.videoId == orig.videoId
                        }
                    }
                    onSave(
                        name.trim(),
                        description.trim().ifBlank { null },
                        selectedChoice,
                        removeCover,
                        removedSongs.toList(),
                        remainingOriginal,
                        editableSongs.toList(),
                    )
                },
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(14.dp))

                val previewChoice = selectedChoice ?: parsedGenerated?.let { PlaylistCoverChoice.Generated(it.style) }
                val effectiveArtwork = topSongArtworkUrl
                    ?: editableSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                    ?: playlist.thumbnailUrl?.takeUnless { PlaylistCoverStore.isManaged(it) }

                MelodicCoverPreviewBlock(
                    title = name.ifBlank { playlist.title },
                    seed = playlist.playlistId,
                    artworkUrl = effectiveArtwork,
                    choice = previewChoice,
                    existingImage = existingImage,
                    pillLabel = stringResource(R.string.melodic_playlist_create_cover),
                    onOpenCustomizer = { showCoverPicker = true },
                )

                Spacer(Modifier.height(26.dp))

                MelodicEditorFields(
                    name = name,
                    onNameChange = { name = it.take(80) },
                    description = description,
                    onDescriptionChange = { description = it.take(300) },
                    showDescription = showDescription,
                    onShowDescription = { showDescription = true },
                )

                Spacer(Modifier.height(24.dp))

                MelodicPreferencesCard(
                    isCollaborative = isCollaborative,
                    onCollaborativeChange = { isCollaborative = it },
                    isPrivate = isPrivate,
                    onPrivateChange = { isPrivate = it },
                )

                Spacer(Modifier.height(22.dp))

                if (songsLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else if (editableSongs.isNotEmpty()) {
                    MelodicEditableSongsList(
                        songs = editableSongs,
                        onRemove = { index ->
                            if (index in editableSongs.indices) {
                                val removed = editableSongs.removeAt(index)
                                removedSongs.add(removed)
                            }
                        },
                        onMove = { from, to ->
                            if (from in editableSongs.indices && to in editableSongs.indices && from != to) {
                                val item = editableSongs.removeAt(from)
                                editableSongs.add(to, item)
                            }
                        },
                    )
                }

                Spacer(Modifier.height(36.dp))
            }
        }
    }

    if (showCoverPicker) {
        val effectiveArtwork = topSongArtworkUrl
            ?: editableSongs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            ?: playlist.thumbnailUrl?.takeUnless { PlaylistCoverStore.isManaged(it) }
        MelodicCoverCustomizerSheet(
            title = name.ifBlank { playlist.title },
            seed = playlist.playlistId,
            artworkUrl = effectiveArtwork,
            startPage = startPage,
            existingImage = existingImage,
            keepAllowed = true,
            onPickedPhoto = { showCoverNotice = true },
            onConfirm = { picked ->
                if (picked != null) {
                    selectedChoice = picked
                    removeCover = false
                }
                showCoverPicker = false
            },
            onDismiss = { showCoverPicker = false },
        )
    }

    PlaylistCoverNoticeDialog(
        visible = showCoverNotice,
        onDismiss = { showCoverNotice = false },
        onOpenDriveBackup = onOpenDriveBackup,
    )
}

@Composable
private fun MelodicEditorTopBar(
    title: String,
    actionLabel: String,
    actionEnabled: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = Color.White,
            )
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = actionLabel,
            color = if (actionEnabled) Color.White else Color.White.copy(alpha = 0.35f),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(enabled = actionEnabled, onClick = onAction)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun MelodicCoverPreviewBlock(
    title: String,
    seed: String,
    artworkUrl: String?,
    choice: PlaylistCoverChoice?,
    existingImage: String?,
    pillLabel: String,
    onOpenCustomizer: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val style = (choice as? PlaylistCoverChoice.Generated)?.style
    val pickedUri = (choice as? PlaylistCoverChoice.Picked)?.uri

    var settledTitle by remember { mutableStateOf(title) }
    LaunchedEffect(title) {
        delay(220L)
        settledTitle = title
    }

    val artwork by produceState<Bitmap?>(initialValue = null, artworkUrl) {
        value = PlaylistCoverEngine.loadArtwork(context, artworkUrl)
    }

    val generatedBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        style,
        settledTitle,
        seed,
        artwork,
    ) {
        if (style == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            val palette = PlaylistCoverEngine.paletteFor(artwork, seed)
            PlaylistCoverGenerator.render(style, settledTitle, palette, artwork, 480).asImageBitmap()
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .size(196.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MelodicFieldBg)
                .clickable(onClick = onOpenCustomizer),
        ) {
            when {
                pickedUri != null -> AsyncImage(
                    model = pickedUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                generatedBitmap != null -> Image(
                    bitmap = generatedBitmap!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                existingImage != null -> AsyncImage(
                    model = existingImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onOpenCustomizer)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = pillLabel,
                color = Color.Black,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MelodicEditorFields(
    name: String,
    onNameChange: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    showDescription: Boolean,
    onShowDescription: () -> Unit,
    focusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null,
) {
    Text(
        text = stringResource(R.string.melodic_playlist_name_label),
        color = MelodicLabelGray,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MelodicFieldBg)
            .padding(horizontal = 16.dp, vertical = 15.dp),
    ) {
        if (name.isEmpty()) {
            Text(
                text = stringResource(R.string.playlist_name),
                color = MelodicLabelGray,
                fontSize = 16.sp,
            )
        }
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (onSubmit != null) ImeAction.Done else ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        )
    }

    Spacer(Modifier.height(14.dp))

    if (!showDescription && description.isEmpty()) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onShowDescription)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.melodic_playlist_add_description),
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }

    AnimatedVisibility(visible = showDescription || description.isNotEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MelodicFieldBg)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (description.isEmpty()) {
                Text(
                    text = stringResource(R.string.melodic_playlist_description_hint),
                    color = MelodicLabelGray,
                    fontSize = 15.sp,
                )
            }
            BasicTextField(
                value = description,
                onValueChange = onDescriptionChange,
                maxLines = 4,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MelodicPreferencesCard(
    isCollaborative: Boolean,
    onCollaborativeChange: (Boolean) -> Unit,
    isPrivate: Boolean,
    onPrivateChange: (Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.melodic_playlist_preferences),
        color = MelodicLabelGray,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MelodicCardBg)
            .border(0.5.dp, MelodicCardBorder, RoundedCornerShape(14.dp)),
    ) {
        MelodicPreferenceRow(
            icon = Icons.Rounded.Group,
            label = stringResource(R.string.melodic_playlist_collaborative),
            checked = isCollaborative,
            onCheckedChange = onCollaborativeChange,
        )
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MelodicCardBorder,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        MelodicPreferenceRow(
            icon = Icons.Rounded.Lock,
            label = stringResource(R.string.melodic_playlist_private),
            checked = isPrivate,
            onCheckedChange = onPrivateChange,
        )
    }
}

@Composable
private fun MelodicPreferenceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color(0xFFB0B0B6),
                uncheckedTrackColor = Color(0xFF232327),
                uncheckedBorderColor = Color.White.copy(alpha = 0.45f),
            ),
        )
    }
}

@Composable
internal fun MelodicEditableSongsList(
    songs: List<Song>,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        songs.forEachIndexed { index, song ->
            val isDragging = draggingIndex == index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .zIndex(if (isDragging) 1f else 0f)
                    .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                    .graphicsLayer {
                        if (isDragging) {
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = song.thumbnailUrl.artworkAt(ROW_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MelodicFieldBg),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (song.isExplicit == true) {
                            MelodicExplicitBadge()
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song.artist,
                        color = MelodicLabelGray,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.remove_from_playlist),
                        tint = MelodicDeleteRed,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .pointerInput(songs.size, index) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingIndex = index
                                    dragOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingIndex = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val active = draggingIndex ?: return@detectDragGestures
                                    dragOffsetY += dragAmount.y
                                    val shift = (dragOffsetY / rowHeightPx).toInt()
                                    if (shift != 0) {
                                        val target = (active + shift).coerceIn(0, songs.lastIndex)
                                        if (target != active) {
                                            onMove(active, target)
                                            draggingIndex = target
                                            dragOffsetY -= (target - active) * rowHeightPx
                                        }
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MelodicLabelGray,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicCoverCustomizerSheet(
    title: String,
    seed: String,
    artworkUrl: String?,
    startPage: Int,
    existingImage: String?,
    keepAllowed: Boolean,
    onPickedPhoto: () -> Unit,
    onConfirm: (PlaylistCoverChoice?) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingChoice by remember { mutableStateOf<PlaylistCoverChoice?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color(0xFF121214),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.melodic_playlist_create_cover),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(8.dp))
            PlaylistCoverCarousel(
                title = title,
                seed = seed,
                artworkUrl = artworkUrl,
                startPage = startPage,
                existingImage = existingImage,
                keepAllowed = keepAllowed,
                onChoice = { pendingChoice = it },
                onPickedPhoto = onPickedPhoto,
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = { onConfirm(pendingChoice) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .height(48.dp),
            ) {
                Text(
                    text = stringResource(R.string.done),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

/**
 * Melodic Dark full-screen song reorder page (opened from "Reordenar canciones").
 * Reuses [MelodicEditableSongsList] with a clean top bar (no cover/name/preferences).
 */
@Composable
internal fun MelodicReorderPlaylistPage(
    playlist: UserPlaylist,
    entries: com.music.bitchord.data.model.UiState<List<Song>>,
    saving: Boolean,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    onClose: () -> Unit,
    onSave: (reordered: List<Song>, removed: List<Song>) -> Unit,
) {
    BackHandler(enabled = !saving) { onClose() }

    val loadedSongs = remember(playlist.playlistId) { mutableStateListOf<Song>() }
    val editableSongs = remember(playlist.playlistId) { mutableStateListOf<Song>() }
    val removedSongs = remember(playlist.playlistId) { mutableStateListOf<Song>() }

    LaunchedEffect(entries) {
        if (entries is com.music.bitchord.data.model.UiState.Success) {
            loadedSongs.clear()
            loadedSongs.addAll(entries.data)
            editableSongs.clear()
            editableSongs.addAll(entries.data)
            removedSongs.clear()
        }
    }

    val hasOrderChange = remember(loadedSongs.toList(), editableSongs.toList(), removedSongs.toList()) {
        val remainingOriginal = loadedSongs.filter { orig ->
            removedSongs.none { rem ->
                (rem.setVideoId != null && rem.setVideoId == orig.setVideoId) || rem.videoId == orig.videoId
            }
        }
        remainingOriginal.map { it.setVideoId ?: it.videoId } != editableSongs.map { it.setVideoId ?: it.videoId }
    }
    val canSave = !saving &&
        entries is com.music.bitchord.data.model.UiState.Success &&
        (hasOrderChange || removedSongs.isNotEmpty())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MelodicSheetBg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, enabled = !saving) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.reorder_songs),
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playlist.title,
                    color = MelodicLabelGray,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (saving) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.padding(horizontal = 16.dp).size(18.dp),
                )
            } else {
                Text(
                    text = stringResource(R.string.save),
                    color = if (canSave) Color.White else Color.White.copy(alpha = 0.35f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = canSave) {
                            onSave(editableSongs.toList(), removedSongs.toList())
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MelodicCardBorder)

        when (entries) {
            is com.music.bitchord.data.model.UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    com.music.bitchord.ui.components.ThreeDotsLoadingIndicator(color = Color.White)
                }
            }
            is com.music.bitchord.data.model.UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    com.music.bitchord.ui.components.MessageState(message = entries.message)
                }
            }
            is com.music.bitchord.data.model.UiState.Success -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    MelodicEditableSongsList(
                        songs = editableSongs,
                        onRemove = { index ->
                            if (index in editableSongs.indices) {
                                val removed = editableSongs.removeAt(index)
                                removedSongs.add(removed)
                            }
                        },
                        onMove = { from, to ->
                            if (from in editableSongs.indices && to in editableSongs.indices && from != to) {
                                val item = editableSongs.removeAt(from)
                                editableSongs.add(to, item)
                            }
                        },
                    )
                    Spacer(Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
                }
            }
        }
    }
}
