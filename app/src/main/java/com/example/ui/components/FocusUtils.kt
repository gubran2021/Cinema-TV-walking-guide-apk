package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout

/**
 * Safely intercepts D-Pad Up/Down presses and moves focus to [up]/[down] only if
 * the target FocusRequester is currently initialized and attached to the composition.
 * If the target is unattached or disposed (e.g., scrolled offscreen in a LazyRow or
 * LazyVerticalGrid, or recreated during recomposition), catches the exception and
 * returns false so Compose's default spatial focus finder takes over without crashing.
 */
fun Modifier.safeDpadVerticalFocus(
    up: FocusRequester? = null,
    down: FocusRequester? = null
): Modifier = this.onPreviewKeyEvent { keyEvent ->
    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (keyEvent.key) {
        Key.DirectionUp -> {
            if (up != null) {
                runCatching {
                    up.requestFocus()
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }
        Key.DirectionDown -> {
            if (down != null) {
                runCatching {
                    down.requestFocus()
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }
        else -> false
    }
}

/**
 * Intercepts D-Pad Right presses on elements sitting at the physical right edge of a screen
 * and invokes [onOpenSideMenu] to reveal the hidden right-side navigation drawer.
 */
fun Modifier.openSideMenuOnRightEdge(
    onOpenSideMenu: ((FocusRequester?) -> Unit)?,
    returnTarget: FocusRequester? = null
): Modifier = if (onOpenSideMenu == null) {
    this
} else {
    this.onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type == KeyEventType.KeyDown &&
            keyEvent.key == Key.DirectionRight &&
            keyEvent.nativeKeyEvent.repeatCount == 0
        ) {
            onOpenSideMenu(returnTarget)
            true
        } else {
            false
        }
    }
}

/**
 * Keeps a screen's composition, scroll states, and remembered objects alive in memory while
 * skipping measurement, placement, drawing, and D-Pad focus participation when [hidden] is true.
 * This makes returning from details/category/tab overlays instantaneous on Android TV.
 */
fun Modifier.keepAliveHidden(hidden: Boolean): Modifier = this
    .layout { measurable, constraints ->
        if (hidden) {
            layout(0, 0) {}
        } else {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
    }
    .then(
        if (hidden) Modifier.focusProperties { canFocus = false } else Modifier
    )
