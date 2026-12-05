package com.atharok.btremote.ui.screens

import android.bluetooth.BluetoothHidDevice
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import com.atharok.btremote.R
import com.atharok.btremote.common.utils.AppIcons
import com.atharok.btremote.common.utils.TOUCHPAD_WEIGHT_MAX
import com.atharok.btremote.common.utils.TOUCHPAD_WEIGHT_MIN
import com.atharok.btremote.common.utils.getKeyboardLayout
import com.atharok.btremote.domain.entities.DeviceHidConnectionState
import com.atharok.btremote.domain.entities.remoteInput.MouseAction
import com.atharok.btremote.domain.entities.remoteInput.keyboard.virtualKeyboard.VirtualKeyboardLayout
import com.atharok.btremote.domain.entities.settings.RemoteSettings
import com.atharok.btremote.presentation.services.BluetoothHidService
import com.atharok.btremote.presentation.viewmodel.RemoteViewModel
import com.atharok.btremote.ui.components.AppScaffold
import com.atharok.btremote.ui.components.BasicDropdownMenuItem
import com.atharok.btremote.ui.components.BasicIconButton
import com.atharok.btremote.ui.components.FadeAnimatedContent
import com.atharok.btremote.ui.components.LoadingDialog
import com.atharok.btremote.ui.components.MoreOverflowMenu
import com.atharok.btremote.ui.theme.surfaceElevationMedium
import com.atharok.btremote.ui.views.RemoteScreenHelpModalBottomSheet
import com.atharok.btremote.ui.views.keyboard.AdvancedKeyboard
import com.atharok.btremote.ui.views.keyboard.VirtualKeyboardModalBottomSheet
import com.atharok.btremote.ui.views.mouse.MousePadLayout
import org.koin.androidx.compose.koinViewModel

private const val DIVIDER_WIDTH = 40

@Composable
fun RemoteScreen(
    bluetoothDeviceHidConnectionState: DeviceHidConnectionState,
    closeApp: () -> Unit,
    navigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    remoteViewModel: RemoteViewModel = koinViewModel(),
    context: Context = LocalContext.current
) {
    val remoteSettings by remoteViewModel
        .remoteSettingsFlow.collectAsStateWithLifecycle(RemoteSettings())

    // Keyboard
    var isKeyboardVisible: Boolean by rememberSaveable { mutableStateOf(true) }

    // Touchpad visibility (synced with persisted settings)
    var isTouchpadVisible: Boolean by remember { mutableStateOf(remoteSettings.touchpadEnabled) }
    LaunchedEffect(remoteSettings.touchpadEnabled) {
        isTouchpadVisible = remoteSettings.touchpadEnabled
    }

    // Text input (virtual keyboard)
    var isTextInputVisible: Boolean by rememberSaveable { mutableStateOf(false) }

    // Help
    var isHelpBottomSheetVisible: Boolean by remember { mutableStateOf(false) }

    BackHandler(enabled = true, onBack = closeApp)

    StatelessRemoteScreen(
        deviceName = bluetoothDeviceHidConnectionState.deviceName,
        topBarActions = {
            TopBarActions(
                navigateToSettings = navigateToSettings,
                disconnectDevice = {
                    remoteViewModel.disconnectDevice()
                },
                isKeyboardVisible = isKeyboardVisible,
                onKeyboardVisibleChanged = { visible ->
                    isKeyboardVisible = visible
                    if(!visible) {
                        remoteViewModel.saveTouchpadEnabled(true) // keyboard hidden -> touchpad on
                    }
                },
                isTouchpadVisible = isTouchpadVisible,
                onTouchpadVisibleChanged = { visible ->
                    remoteViewModel.saveTouchpadEnabled(visible)
                    if(!visible) {
                        isKeyboardVisible = true // touchpad hidden -> keyboard on
                    }
                },
                onTextInputVisibleChanged = { isTextInputVisible = true },
                isHelpBottomSheetVisible = isHelpBottomSheetVisible,
                onHelpBottomSheetVisibleChanged = { isHelpBottomSheetVisible = it }
            )
        },
        keyMouseLayout = {
            KeyMouseLayout(
                touchpadWeight = remoteSettings.touchpadWeight,
                onTouchpadWeightChangeFinished = {
                    remoteViewModel.saveTouchpadWeight(it)
                },
                isKeyboardVisible = isKeyboardVisible,
                isTouchpadVisible = isTouchpadVisible,
                remoteSettings = remoteSettings,
                sendKeyboardKeyReport = remoteViewModel.sendKeyboardReport,
                sendMouseKeyReport = remoteViewModel.sendMouseReport,
                sendGestureReport = remoteViewModel.sendGestureReport
            )
        },
        overlayView = {
            // Dialog / ModalBottomSheet
            when {
                bluetoothDeviceHidConnectionState.state == BluetoothHidDevice.STATE_DISCONNECTING -> {
                    LoadingDialog(
                        title = stringResource(id = R.string.connection),
                        message = stringResource(id = R.string.bluetooth_device_disconnecting_message, bluetoothDeviceHidConnectionState.deviceName),
                        buttonText = stringResource(id = R.string.disconnect),
                        onButtonClick = {
                            remoteViewModel.disconnectDevice()
                            BluetoothHidService.stop(context) // force disconnection
                        }
                    )
                }
                isHelpBottomSheetVisible -> {
                    RemoteScreenHelpModalBottomSheet(
                        onDismissRequest = { isHelpBottomSheetVisible = false },
                        modifier = modifier
                    )
                }
                isTextInputVisible -> {
                    var virtualKeyboardLayout: VirtualKeyboardLayout by remember {
                        mutableStateOf(getKeyboardLayout(remoteSettings.keyboardLanguage))
                    }

                    LaunchedEffect(remoteSettings.keyboardLanguage) {
                        virtualKeyboardLayout = getKeyboardLayout(remoteSettings.keyboardLanguage)
                    }

                    VirtualKeyboardModalBottomSheet(
                        mustClearInputField = remoteSettings.mustClearInputField,
                        sendKeyboardKeyReport = remoteViewModel.sendKeyboardReport,
                        sendTextReport = { text: String, shouldSendEnter: Boolean ->
                            remoteViewModel.sendTextReport(text, virtualKeyboardLayout, shouldSendEnter)
                        },
                        onShowKeyboardBottomSheetChanged = { isTextInputVisible = false },
                        virtualKeyboardLayout = virtualKeyboardLayout
                    )
                }
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatelessRemoteScreen(
    deviceName: String,
    topBarActions: @Composable (RowScope.() -> Unit),
    keyMouseLayout: @Composable () -> Unit,
    overlayView: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    AppScaffold(
        title = deviceName,
        modifier = modifier,
        scrollBehavior = null,
        topBarActions = topBarActions
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            keyMouseLayout()
        }

        // Dialog / ModalBottomSheet
        overlayView()
    }
}

/**
 * Landscape split view: keyboard on the left, touchpad on the right.
 *
 * The split ratio is adjusted by dragging the divider between the two areas
 * (persisted on drag end). Either area can be hidden from the top bar.
 */
@Composable
private fun KeyMouseLayout(
    touchpadWeight: Float,
    onTouchpadWeightChangeFinished: (Float) -> Unit,
    isKeyboardVisible: Boolean,
    isTouchpadVisible: Boolean,
    remoteSettings: RemoteSettings,
    sendKeyboardKeyReport: (ByteArray) -> Unit,
    sendMouseKeyReport: (input: MouseAction, x: Float, y: Float, wheel: Float) -> Unit,
    sendGestureReport: (reportId: Int, press: ByteArray, release: ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    // Split ratio held as primitive state and read during the MEASURE phase
    // only (see keyboardPaneWidth): dragging re-measures the panes without
    // recomposing the (heavy) keyboard, which keeps the drag jank-free.
    val weight = remember { mutableFloatStateOf(touchpadWeight) }
    LaunchedEffect(touchpadWeight) {
        weight.floatValue = touchpadWeight
    }

    // Absolute anchor: the divider tracks the finger 1:1 (no touch slop and
    // no delta accumulation) using window-root coordinates, so the divider
    // moving under the finger cannot feed back into the measurement.
    var dragAnchorX: Float by remember { mutableStateOf(0f) }
    var dragAnchorWeight: Float by remember { mutableStateOf(0f) }

    val dividerWidthPx = with(LocalDensity.current) { DIVIDER_WIDTH.dp.roundToPx() }

    BoxWithConstraints(
        modifier = modifier.padding(dimensionResource(id = R.dimen.padding_large))
    ) {
        val totalWidthPx = constraints.maxWidth

        Row(modifier = Modifier.fillMaxSize()) {
            if (isKeyboardVisible) {
                Box(
                    modifier = Modifier
                        .keyboardPaneWidth(weight, dividerWidthPx, isFullWidth = !isTouchpadVisible)
                        .fillMaxHeight()
                ) {
                    AdvancedKeyboard(
                        keyboardLanguage = remoteSettings.keyboardLanguage,
                        sendKeyboardKeyReport = sendKeyboardKeyReport,
                        modifier = Modifier.fillMaxSize(),
                        keyElevation = surfaceElevationMedium()
                    )
                }
            }

            if (isKeyboardVisible && isTouchpadVisible) {
                TouchpadDivider(
                    usableWidth = (totalWidthPx - dividerWidthPx).toFloat(),
                    onDragStarted = { x ->
                        dragAnchorX = x
                        dragAnchorWeight = weight.floatValue
                    },
                    onDragMoved = { x ->
                        weight.floatValue = (dragAnchorWeight + (dragAnchorX - x) / (totalWidthPx - dividerWidthPx))
                            .coerceIn(TOUCHPAD_WEIGHT_MIN, TOUCHPAD_WEIGHT_MAX)
                    },
                    onDragEnded = {
                        onTouchpadWeightChangeFinished(weight.floatValue)
                    },
                    modifier = Modifier.fillMaxHeight()
                )
            }

            if (isTouchpadVisible) {
                TouchpadArea(
                    remoteSettings = remoteSettings,
                    sendMouseKeyReport = sendMouseKeyReport,
                    sendGestureReport = sendGestureReport,
                    modifier = Modifier.fillMaxSize() // takes the remaining width
                )
            }
        }
    }
}

/**
 * Keyboard pane width driven by the [fraction] state. The state is read
 * during the measure phase only, so drag updates re-measure without
 * recomposing the (heavy) keyboard.
 */
private fun Modifier.keyboardPaneWidth(
    fraction: FloatState,
    dividerWidthPx: Int,
    isFullWidth: Boolean
): Modifier = layout { measurable, constraints ->
    val width = if (isFullWidth) {
        constraints.maxWidth
    } else {
        ((constraints.maxWidth - dividerWidthPx) * (1f - fraction.floatValue))
            .roundToInt()
            .coerceIn(0, constraints.maxWidth)
    }
    val placeable = measurable.measure(
        Constraints(
            minWidth = width,
            maxWidth = width,
            minHeight = 0,
            maxHeight = constraints.maxHeight
        )
    )
    layout(width, constraints.maxHeight) {
        placeable.placeRelative(0, 0)
    }
}

/**
 * Draggable divider between keyboard and touchpad areas. Dragging left
 * enlarges the touchpad, dragging right enlarges the keyboard. The divider
 * tracks the finger 1:1 from the first movement (no touch slop).
 */
@Composable
private fun TouchpadDivider(
    usableWidth: Float,
    onDragStarted: (Float) -> Unit,
    onDragMoved: (Float) -> Unit,
    onDragEnded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current
    var isDragging: Boolean by remember { mutableStateOf(false) }

    // The divider node moves while dragging, so the finger position must be
    // reconstructed in window space: node position (last completed layout) +
    // finger offset within the node. Local positions alone would feed the
    // node's own movement back into the drag and cause a rubber-band.
    var dividerRootX: Float by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .width(DIVIDER_WIDTH.dp)
            .onGloballyPositioned { dividerRootX = it.positionInRoot().x }
            .pointerInput(usableWidth) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDragStarted(dividerRootX + down.position.x)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        onDragMoved(dividerRootX + change.position.x)
                    }

                    isDragging = false
                    onDragEnded()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(84.dp)
                .graphicsLayer {
                    scaleX = if (isDragging) 1.5f else 1f
                    alpha = if (isDragging) 1f else 0.55f
                }
                .background(
                    color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(3.dp)
                )
        )
    }
}

@Composable
private fun TouchpadArea(
    remoteSettings: RemoteSettings,
    sendMouseKeyReport: (input: MouseAction, x: Float, y: Float, wheel: Float) -> Unit,
    sendGestureReport: (reportId: Int, press: ByteArray, release: ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    MousePadLayout(
        mouseSpeed = remoteSettings.mouseSpeed,
        scrollSpeed = remoteSettings.mouseScrollSpeed,
        shouldInvertMouseScrollingDirection = remoteSettings.shouldInvertMouseScrollingDirection,
        useGyroscope = remoteSettings.useGyroscope,
        gestureScheme = remoteSettings.gestureScheme,
        sendMouseInput = sendMouseKeyReport,
        sendGestureReport = sendGestureReport,
        modifier = modifier
    )
}

@Composable
private fun TopBarActions(
    navigateToSettings: () -> Unit,
    disconnectDevice: () -> Unit,
    isKeyboardVisible: Boolean,
    onKeyboardVisibleChanged: (Boolean) -> Unit,
    isTouchpadVisible: Boolean,
    onTouchpadVisibleChanged: (Boolean) -> Unit,
    onTextInputVisibleChanged: () -> Unit,
    isHelpBottomSheetVisible: Boolean,
    onHelpBottomSheetVisibleChanged: (Boolean) -> Unit
) {
    // Keyboard show/hide
    FadeAnimatedContent(targetState = isKeyboardVisible) {
        when (it) {
            true -> {
                // Hide keyboard -> touchpad-only mode
                BasicIconButton(
                    onClick = { onKeyboardVisibleChanged(false) },
                    icon = AppIcons.Mouse,
                    contentDescription = stringResource(id = R.string.mouse)
                )
            }

            false -> {
                // Show keyboard
                BasicIconButton(
                    onClick = { onKeyboardVisibleChanged(true) },
                    icon = AppIcons.Keyboard,
                    contentDescription = stringResource(id = R.string.keyboard)
                )
            }
        }
    }

    // Touchpad show/hide
    FadeAnimatedContent(targetState = isTouchpadVisible) {
        when (it) {
            true -> {
                // Hide touchpad -> keyboard-only mode
                BasicIconButton(
                    onClick = { onTouchpadVisibleChanged(false) },
                    icon = AppIcons.Cancel,
                    contentDescription = stringResource(id = R.string.touchpad_hide)
                )
            }

            false -> {
                // Show touchpad
                BasicIconButton(
                    onClick = { onTouchpadVisibleChanged(true) },
                    icon = AppIcons.Touchpad,
                    contentDescription = stringResource(id = R.string.touchpad_show)
                )
            }
        }
    }

    MoreOverflowMenu { closeDropdownMenu: () -> Unit ->

        // Text input (virtual keyboard)
        BasicDropdownMenuItem(
            text = stringResource(id = R.string.text_input),
            icon = AppIcons.Key,
            onClick = {
                closeDropdownMenu()
                onTextInputVisibleChanged()
            }
        )

        // Disconnect
        BasicDropdownMenuItem(
            text = stringResource(id = R.string.disconnect),
            icon = AppIcons.Disconnect,
            onClick = {
                closeDropdownMenu()
                disconnectDevice()
            }
        )

        // Divider
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(id = R.dimen.padding_medium))
        )

        // Help
        BasicDropdownMenuItem(
            text = stringResource(id = R.string.help),
            icon = AppIcons.Help,
            onClick = {
                closeDropdownMenu()
                onHelpBottomSheetVisibleChanged(!isHelpBottomSheetVisible)
            }
        )

        // Settings
        BasicDropdownMenuItem(
            text = stringResource(id = R.string.settings),
            icon = AppIcons.Settings,
            onClick = {
                closeDropdownMenu()
                navigateToSettings()
            }
        )
    }
}
