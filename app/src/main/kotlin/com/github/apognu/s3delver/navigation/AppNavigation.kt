package com.github.apognu.s3delver.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.github.apognu.s3delver.feature.buckets.editor.BucketEditorScreen
import com.github.apognu.s3delver.feature.buckets.list.BucketListScreen

@Composable
fun AppNavigation() {
  val backStack = rememberNavBackStack(BucketList)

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
          onOpenBucket = { backStack.add(BucketEditor(bucketId = it.id)) },
          onEditBucket = { backStack.add(BucketEditor(bucketId = it.id)) },
          onDuplicateBucket = { backStack.add(BucketEditor(bucketId = it.id, duplicate = true)) },
        )
      }

      entry<BucketEditor> { route ->
        BucketEditorScreen(
          route = route,
          onBack = { backStack.removeLastOrNull() },
        )
      }
    },
  )
}
