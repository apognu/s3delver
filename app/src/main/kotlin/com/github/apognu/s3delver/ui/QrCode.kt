package com.github.apognu.s3delver.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(
  text,
  BarcodeFormat.QR_CODE,
  0,
  0,
  mapOf(
    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
    EncodeHintType.MARGIN to 0,
  ),
)

@Composable
fun rememberQrCode(text: String?, color: Color = Color.Black): ImageBitmap? = remember(text, color) {
  text?.let { qrBitmap(qrMatrix(it), color.toArgb()) }
}

@Composable
fun QrCode(
  bitmap: ImageBitmap,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  // One pixel per module, scaled up without filtering so that modules keep sharp edges.
  Image(
    bitmap = bitmap,
    contentDescription = contentDescription,
    contentScale = ContentScale.Fit,
    filterQuality = FilterQuality.None,
    modifier = modifier.aspectRatio(1f),
  )
}

private fun qrBitmap(matrix: BitMatrix, color: Int): ImageBitmap {
  val pixels = IntArray(matrix.width * matrix.height) { index ->
    if (matrix[index % matrix.width, index / matrix.width]) color else android.graphics.Color.TRANSPARENT
  }

  return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
