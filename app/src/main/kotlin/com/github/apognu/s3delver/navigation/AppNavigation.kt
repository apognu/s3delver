package com.github.apognu.s3delver.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.github.apognu.s3delver.data.s3.ObjectPath
import com.github.apognu.s3delver.feature.browser.BrowserScreen
import com.github.apognu.s3delver.feature.buckets.editor.BucketEditorScreen
import com.github.apognu.s3delver.feature.buckets.list.BucketListScreen
import com.github.apognu.s3delver.feature.transfers.TransfersScreen

@Composable
fun AppNavigation(showTransfers: Boolean, onTransfersShown: () -> Unit) {
  val backStack = rememberNavBackStack(BucketList)

  LaunchedEffect(showTransfers) {
    if (showTransfers) {
      backStack.openTransfers()
      onTransfersShown()
    }
  }

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryDecorators = listOf(
      rememberSaveableStateHolderNavEntryDecorator(),
      rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = entryProvider {
      entry<BucketList> {
        BucketListScreen(
          onAddBucket = { backStack.add(BucketEditor()) },
          onOpenBucket = { backStack.openFolder(it.id, "") },
          onEditBucket = { backStack.add(BucketEditor(bucketId = it.id)) },
          onDuplicateBucket = { backStack.add(BucketEditor(bucketId = it.id, duplicate = true)) },
          onOpenTransfers = { backStack.openTransfers() },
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
    },
  )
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
