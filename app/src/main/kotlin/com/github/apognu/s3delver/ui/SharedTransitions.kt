package com.github.apognu.s3delver.ui

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

// Elements sharing a key between two screens stay in place during navigation, so only the rest of the screen moves.
@Composable
fun Modifier.navSharedBounds(key: String): Modifier {
  val shared = LocalSharedTransitionScope.current ?: return this
  val animated = LocalNavAnimatedContentScope.current

  return with(shared) {
    sharedBounds(rememberSharedContentState(key), animated)
  }
}

// Bounds crossfade their content, which visibly dims anything identical on both screens. Elements do not.
// Without the lookahead size, buttons are stretched to their touch target, and rounding can shift their icon by a pixel.
@Composable
fun Modifier.navSharedElement(key: String): Modifier {
  val shared = LocalSharedTransitionScope.current ?: return this
  val animated = LocalNavAnimatedContentScope.current

  return with(shared) {
    sharedElement(rememberSharedContentState(key), animated).skipToLookaheadSize()
  }
}
