package com.music.bitchord.ui.melodic

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.subsonic.Subsonic
import kotlinx.coroutines.launch

private val ServerSlateBlue = Color(0xFF334155)
private val ServerConnectedGreen = Color(0xFF34C759)
private val ServerDangerRed = Color(0xFFF07A70)

/**
 * Music Server (Subsonic / OpenSubsonic) connection screen in Melodic Dark,
 * matching MelodicYouTubeMusicScreen's #1A1A1A cards, 24.dp corners, and pill buttons.
 */
@Composable
fun MelodicServerScreen(
    onOpenLibrary: () -> Unit = {},
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val palette = rememberMelodicSettingsPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val server by Subsonic.server.collectAsStateWithLifecycle()
    val connected = server != null

    var showConnectSheet by remember { mutableStateOf(false) }
    var testingConnection by remember { mutableStateOf(false) }
    var testStatusMessage by remember { mutableStateOf<String?>(null) }
    var testStatusError by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.cardBg)
                .border(1.dp, palette.border, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.melodic_server_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = palette.textPrimary,
        )

        Spacer(Modifier.height(20.dp))

        // Status card
        val cardShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardBg)
                .border(0.75.dp, palette.border, cardShape)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ServerSlateBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val activeServer = server
                    Text(
                        text = activeServer?.serverType?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.melodic_server_card_title),
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (activeServer != null) {
                            "${activeServer.user} · ${activeServer.url}"
                        } else {
                            stringResource(R.string.melodic_server_card_subtitle)
                        },
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    val pillColor = if (connected) ServerConnectedGreen else palette.textSecondary
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (connected) ServerConnectedGreen.copy(alpha = 0.16f) else palette.rowBg,
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        if (connected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ServerConnectedGreen),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = stringResource(
                                if (connected) R.string.connected else R.string.melodic_spotify_disconnected,
                            ),
                            color = pillColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (connected) {
            val browseInteraction = remember { MutableInteractionSource() }
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
                    .clickable(
                        interactionSource = browseInteraction,
                        indication = null,
                        onClick = onOpenLibrary,
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = palette.background,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.melodic_server_browse_library),
                    color = palette.background,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(10.dp))

            val testInteraction = remember { MutableInteractionSource() }
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable(
                        interactionSource = testInteraction,
                        indication = null,
                        enabled = !testingConnection,
                    ) {
                        testingConnection = true
                        testStatusMessage = null
                        scope.launch {
                            Subsonic.ping()
                                .onSuccess { pinged ->
                                    val okMsg = context.getString(
                                        R.string.melodic_server_ping_ok,
                                        pinged.serverType?.takeIf { it.isNotBlank() } ?: "Subsonic",
                                    )
                                    testStatusError = false
                                    testStatusMessage = okMsg
                                    Toast.makeText(context, okMsg, Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    val failMsg = err.message ?: context.getString(R.string.melodic_server_ping_failed)
                                    testStatusError = true
                                    testStatusMessage = failMsg
                                    Toast.makeText(context, failMsg, Toast.LENGTH_SHORT).show()
                                }
                            testingConnection = false
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                if (testingConnection) {
                    CircularProgressIndicator(
                        color = palette.textPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(
                        if (testingConnection) R.string.melodic_server_testing else R.string.melodic_server_test_connection,
                    ),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            testStatusMessage?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = msg,
                    color = if (testStatusError) ServerDangerRed else ServerConnectedGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.melodic_server_footer),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(22.dp))

            val disconnectInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(0.75.dp, palette.border, CircleShape)
                    .clickable(
                        interactionSource = disconnectInteraction,
                        indication = null,
                    ) {
                        Subsonic.disconnect()
                        testStatusMessage = null
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.disconnect),
                    color = ServerDangerRed,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            val connectInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
                    .clickable(
                        interactionSource = connectInteraction,
                        indication = null,
                        onClick = { showConnectSheet = true },
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.melodic_server_connect_button),
                    color = palette.background,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.melodic_server_footer),
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (showConnectSheet) {
        MelodicServerConnectSheet(
            initialUrl = server?.url.orEmpty(),
            initialUser = server?.user.orEmpty(),
            palette = palette,
            onDismiss = { showConnectSheet = false },
            onConnected = {
                testStatusMessage = null
                showConnectSheet = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MelodicServerConnectSheet(
    initialUrl: String,
    initialUser: String,
    palette: MelodicSettingsPalette,
    onDismiss: () -> Unit,
    onConnected: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val fieldBg = if (palette.isLight) palette.searchBg else Color(0xFF2A2A2A)

    var address by remember { mutableStateOf(initialUrl) }
    var username by remember { mutableStateOf(initialUser) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.melodic_server_connect_button),
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.melodic_server_sheet_subtitle),
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))

            ServerRoundedInputField(
                value = address,
                onValueChange = { address = it; error = null },
                placeholder = stringResource(R.string.melodic_server_url_hint),
                icon = Icons.Rounded.Link,
                fieldBg = fieldBg,
                palette = palette,
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(10.dp))

            ServerRoundedInputField(
                value = username,
                onValueChange = { username = it; error = null },
                placeholder = stringResource(R.string.melodic_server_user_hint),
                icon = Icons.Rounded.Person,
                fieldBg = fieldBg,
                palette = palette,
            )
            Spacer(Modifier.height(10.dp))

            ServerRoundedInputField(
                value = password,
                onValueChange = { password = it; error = null },
                placeholder = stringResource(R.string.melodic_server_password_hint),
                icon = Icons.Rounded.Lock,
                fieldBg = fieldBg,
                palette = palette,
                keyboardType = KeyboardType.Password,
                visualTransformation = PasswordVisualTransformation(),
            )

            error?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = msg,
                    color = ServerDangerRed,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }

            Spacer(Modifier.height(18.dp))

            val canSubmit = !busy && address.isNotBlank() && username.isNotBlank() && password.isNotEmpty()
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(palette.rowBg)
                        .border(0.75.dp, palette.border, CircleShape)
                        .clickable(enabled = !busy, onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSubmit) palette.textPrimary else palette.textPrimary.copy(alpha = 0.45f),
                        )
                        .clickable(enabled = canSubmit) {
                            busy = true
                            error = null
                            scope.launch {
                                Subsonic.connect(address, username, password)
                                    .onSuccess { onConnected() }
                                    .onFailure { err ->
                                        error = err.message ?: "Connection failed"
                                    }
                                busy = false
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            color = palette.background,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.melodic_server_connect_action),
                        color = palette.background,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerRoundedInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    fieldBg: Color,
    palette: MelodicSettingsPalette,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(fieldBg)
            .border(0.75.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = palette.textSecondary,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = visualTransformation,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(palette.textPrimary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
