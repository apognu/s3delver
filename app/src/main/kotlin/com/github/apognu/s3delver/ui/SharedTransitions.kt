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
