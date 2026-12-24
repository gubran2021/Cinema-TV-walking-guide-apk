package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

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

