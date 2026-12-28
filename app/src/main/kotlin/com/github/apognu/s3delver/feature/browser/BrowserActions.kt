package com.github.apognu.s3delver.feature.browser

import android.net.Uri
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.s3.PresignMethod
import com.github.apognu.s3delver.data.s3.S3Entry
import com.github.apognu.s3delver.data.s3.S3File
import com.github.apognu.s3delver.data.s3.SortOrder
import java.util.UUID
import kotlin.time.Duration

interface BrowserActions {
  fun refresh()
  fun retry()
  fun loadMore()
  fun setSort(order: SortOrder)
  fun dismissMessage()

  fun openDetails(file: S3File)
  fun retryDetails()
  fun closeDetails()

  fun openSearch()
  fun closeSearch()
  fun setRecursiveSearch(recursive: Boolean)
  fun stopSearch()

  fun toggleSelection(entry: S3Entry)
  fun selectAll()
  fun clearSelection()

  fun deleteSelection()
  fun renameSelection(name: String)
  fun startMove()
  fun moveSelection(destination: String)
  fun startCopy()
  fun selectDestination(bucket: Bucket)
  fun copySelection()
  fun createFolder(name: String)
  fun cancelOperation()

  fun uploadFiles(uris: List<Uri>)
  fun uploadFolder(tree: Uri)
  fun cancelUpload(id: UUID)

  fun downloadFile(file: S3File, destination: Uri)
  fun downloadSelection(destination: Uri)
  fun openWith(file: S3File)
  fun cancelOpening()
  fun consumeOpenRequest()

  fun openShareLink(file: S3File)
  fun createUploadLink(name: String)
  fun setShareMethod(method: PresignMethod)
  fun setShareExpiry(expiry: Duration)
  fun closeShareLink()
}

object PreviewBrowserActions : BrowserActions {
  override fun refresh() = Unit
  override fun retry() = Unit
  override fun loadMore() = Unit
  override fun setSort(order: SortOrder) = Unit
  override fun dismissMessage() = Unit
  override fun openDetails(file: S3File) = Unit
  override fun retryDetails() = Unit
  override fun closeDetails() = Unit
  override fun openSearch() = Unit
  override fun closeSearch() = Unit
  override fun setRecursiveSearch(recursive: Boolean) = Unit
  override fun stopSearch() = Unit
  override fun toggleSelection(entry: S3Entry) = Unit
  override fun selectAll() = Unit
  override fun clearSelection() = Unit
  override fun deleteSelection() = Unit
  override fun renameSelection(name: String) = Unit
  override fun startMove() = Unit
  override fun moveSelection(destination: String) = Unit
  override fun startCopy() = Unit
  override fun selectDestination(bucket: Bucket) = Unit
  override fun copySelection() = Unit
  override fun createFolder(name: String) = Unit
  override fun cancelOperation() = Unit
  override fun uploadFiles(uris: List<Uri>) = Unit
  override fun uploadFolder(tree: Uri) = Unit
  override fun cancelUpload(id: UUID) = Unit
  override fun downloadFile(file: S3File, destination: Uri) = Unit
  override fun downloadSelection(destination: Uri) = Unit
  override fun openWith(file: S3File) = Unit
  override fun cancelOpening() = Unit
  override fun consumeOpenRequest() = Unit
  override fun openShareLink(file: S3File) = Unit
  override fun createUploadLink(name: String) = Unit
  override fun setShareMethod(method: PresignMethod) = Unit
  override fun setShareExpiry(expiry: Duration) = Unit
  override fun closeShareLink() = Unit
}
