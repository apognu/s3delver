package com.github.apognu.s3delver.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.feature.browser.BrowserScreen
import com.github.apognu.s3delver.feature.buckets.editor.BucketEditorScreen
import com.github.apognu.s3delver.feature.buckets.list.BucketListScreen
import com.github.apognu.s3delver.feature.settings.SettingsScreen
import com.github.apognu.s3delver.feature.transfers.TransfersScreen
import com.github.apognu.s3delver.feature.viewer.ViewerScreen
import com.github.apognu.s3delver.ui.LocalSharedTransitionScope

@Composable
fun AppNavigation(showTransfers: Boolean, onTransfersShown: () -> Unit) {
  val backStack = rememberNavBackStack(BucketList)

  LaunchedEffect(showTransfers) {
    if (showTransfers) {
      backStack.openTransfers()
      onTransfersShown()
    }
  }

  SharedTransitionLayout {
    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
          rememberSaveableStateHolderNavEntryDecorator(),
          rememberViewModelStoreNavEntryDecorator(),
        ),
        sharedTransitionScope = this@SharedTransitionLayout,
        transitionSpec = { slide(forward = true) },
        popTransitionSpec = { slide(forward = false) },
        predictivePopTransitionSpec = { slide(forward = false) },
        entryProvider = entryProvider {
          entry<BucketList> {
            BucketListScreen(
              onAddBucket = { backStack.add(BucketEditor()) },
              onOpenBucket = { backStack.openFolder(it.id, "") },
              onEditBucket = { backStack.add(BucketEditor(bucketId = it.id)) },
              onDuplicateBucket = { backStack.add(BucketEditor(bucketId = it.id, duplicate = true)) },
              onOpenTransfers = { backStack.openTransfers() },
              onOpenSettings = { backStack.add(Settings) },
            )
          }

          entry<BucketEditor> { route ->
            BucketEditorScreen(
              route = route,
              onBack = { backStack.removeLastOrNull() },
            )
          }

          entry<Browser> { route ->
            BrowserScreen(
              route = route,
              onBack = { backStack.removeLastOrNull() },
              onOpenFolder = { path -> backStack.openFolder(route.bucketId, path) },
              onOpenTransfers = { backStack.openTransfers() },
              onView = { file -> backStack.add(Viewer(route.bucketId, file.path, file.size, file.lastModified)) },
            )
          }

          entry<Viewer> { route ->
            ViewerScreen(
              route = route,
              onBack = { backStack.removeLastOrNull() },
            )
          }

          entry<Transfers> {
            TransfersScreen(
              onBack = { backStack.removeLastOrNull() },
              onOpenFolder = { bucketId, path ->
                backStack.remove(Transfers)
                backStack.openFolder(bucketId, path)
              },
            )
          }

          entry<Settings> {
            SettingsScreen(onBack = { backStack.removeLastOrNull() })
          }
        },
      )
    }
  }
}

private fun AnimatedContentTransitionScope<Scene<NavKey>>.slide(forward: Boolean): ContentTransform {
  val direction = if (forward) 1 else -1
  val spec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)

  return slideInHorizontally(spec) { direction * it } togetherWith slideOutHorizontally(spec) { -direction * it }
}

// Keeps one entry per ancestor folder so that back always goes up a level, whichever way the folder was reached.
private fun NavBackStack<NavKey>.openFolder(bucketId: Long, path: String) {
  val target = ObjectPath.ancestors(path).map { Browser(bucketId, it) }
  val start = indexOfFirst { it is Browser }.takeIf { it >= 0 } ?: size
  val common = subList(start, size).zip(target).takeWhile { (current, wanted) -> current == wanted }.size

  repeat(size - start - common) { removeAt(lastIndex) }
  addAll(target.drop(common))
}

private fun NavBackStack<NavKey>.openTransfers() {
  if (lastOrNull() != Transfers) {
    remove(Transfers)
    add(Transfers)
  }
}
