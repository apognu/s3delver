package com.github.apognu.s3delver.data.s3

import aws.sdk.kotlin.services.s3.model.NoSuchBucket
import aws.sdk.kotlin.services.s3.model.NoSuchKey
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.smithy.kotlin.runtime.ServiceException
import aws.smithy.kotlin.runtime.http.response.HttpResponse
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable

@Serializable
sealed interface S3Failure {
  @Serializable data object InvalidCredentials : S3Failure
  @Serializable data object AccessDenied : S3Failure
  @Serializable data object BucketNotFound : S3Failure
  @Serializable data object ObjectNotFound : S3Failure
  @Serializable data object HostNotFound : S3Failure
  @Serializable data object ConnectionRefused : S3Failure
  @Serializable data object Timeout : S3Failure
  @Serializable data object Tls : S3Failure
  @Serializable data class AlreadyExists(val name: String) : S3Failure
  @Serializable data object MoveIntoItself : S3Failure
  @Serializable data object ReadOnly : S3Failure
  @Serializable data object RangeUnsupported : S3Failure
  @Serializable data object NotViewable : S3Failure
  @Serializable data object PasswordProtected : S3Failure
  @Serializable data object FileUnreadable : S3Failure
  @Serializable data object FileUnwritable : S3Failure
  @Serializable data class Other(val message: String?) : S3Failure
}

class S3FailureException(val failure: S3Failure) : Exception(failure.toString())

sealed interface S3Result<out T> {
  data class Success<T>(val value: T) : S3Result<T>
  data class Failure(val failure: S3Failure) : S3Result<Nothing>
}

suspend fun <T> s3Call(block: suspend () -> T): S3Result<T> =
  try {
    S3Result.Success(block())
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    S3Result.Failure(e.toS3Failure())
  }

fun Throwable.toS3Failure(): S3Failure {
  if (this is S3FailureException) {
    return failure
  }

  generateSequence(this) { it.cause }.forEach { cause ->
    when (cause) {
      is UnknownHostException -> return S3Failure.HostNotFound
      is ConnectException -> return S3Failure.ConnectionRefused
      is SocketTimeoutException -> return S3Failure.Timeout
      is SSLException -> return S3Failure.Tls
    }
  }

  if (this is NoSuchKey) {
    return S3Failure.ObjectNotFound
  }

  if (this is NoSuchBucket || this is NotFound) {
    return S3Failure.BucketNotFound
  }

  if (this is ServiceException) {
    val code = sdkErrorMetadata.errorCode
    val status = (sdkErrorMetadata.protocolResponse as? HttpResponse)?.status?.value

    return when {
      code in INVALID_CREDENTIALS_CODES -> S3Failure.InvalidCredentials
      code == "NoSuchKey" -> S3Failure.ObjectNotFound
      code == "NoSuchBucket" || status == 404 -> S3Failure.BucketNotFound
      code == "AccessDenied" || status == 403 -> S3Failure.AccessDenied
      else -> S3Failure.Other(sdkErrorMetadata.errorMessage ?: code ?: message)
    }
  }

  return S3Failure.Other(message)
}

private val INVALID_CREDENTIALS_CODES = setOf(
  "InvalidAccessKeyId",
  "SignatureDoesNotMatch",
  "InvalidToken",
  "AuthorizationHeaderMalformed",
)
